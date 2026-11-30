package com.smart_finance_app.server.manual

import com.smart_finance_app.server.ErrorResponse
import com.smart_finance_app.server.common.userIdOrNull
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import java.sql.SQLException
import java.util.UUID

// Register INSIDE the existing authenticated, body-limited /api/accounts route.
internal fun Route.manualAccountManagementRoutes() {
    rateLimit(RateLimitName("accounts-read")) {
        get("/{id}") {
            call.accountManagementResponse {
                Json.encodeToString(getManagedAccount(call.managementOwner(), call.managementAccountId()))
            }
        }
        get("/{id}/adjustments") {
            call.accountManagementResponse {
                val limit = parseManualAccountLimit(call.request.queryParameters["limit"] ?: "20")
                val cursor = parseManualAccountCursor(call.request.queryParameters["cursor"])
                Json.encodeToString(getManagedAccountAdjustments(
                    call.managementOwner(), call.managementAccountId(), limit, cursor
                ))
            }
        }
    }
    rateLimit(RateLimitName("accounts-write")) {
        patch("/{id}") {
            call.accountManagementResponse {
                val owner = call.managementOwner()
                val accountId = call.managementAccountId()
                val key = parseManualAccountRequestId(call.request.headers["Idempotency-Key"])
                val request = call.receive<UpdateManualAccountRequest>()
                executeManualAccountCommand(owner, accountId, key, ManualAccountCommand(
                    "edit", accountId.toString(), request.expectedVersion,
                    name = request.name, type = request.type
                ))
            }
        }
        post("/{id}/adjustments") {
            call.accountManagementResponse {
                val owner = call.managementOwner()
                val accountId = call.managementAccountId()
                val key = parseManualAccountRequestId(call.request.headers["Idempotency-Key"])
                val request = call.receive<AdjustManualAccountBalanceRequest>()
                executeManualAccountCommand(owner, accountId, key, ManualAccountCommand(
                    "adjust", accountId.toString(), request.expectedVersion,
                    targetBalance = request.targetBalance, reason = request.reason
                ))
            }
        }
        delete("/{id}") {
            call.accountManagementResponse {
                val owner = call.managementOwner()
                val accountId = call.managementAccountId()
                val key = parseManualAccountRequestId(call.request.headers["Idempotency-Key"])
                val version = parseAccountIfMatch(call.request.headers[HttpHeaders.IfMatch])
                executeManualAccountCommand(owner, accountId, key,
                    ManualAccountCommand("delete", accountId.toString(), version))
            }
        }
    }
}

private fun ApplicationCall.managementOwner(): UUID = principal<JWTPrincipal>()?.userIdOrNull()
    ?: throw ManualAccountManagementException(HttpStatusCode.Unauthorized, "Invalid token")

private fun ApplicationCall.managementAccountId(): UUID = parseManagedAccountId(parameters["id"])

private suspend fun ApplicationCall.accountManagementResponse(block: suspend () -> String) {
    val body = try {
        block()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: ManualAccountManagementException) {
        respond(exception.status, ErrorResponse(exception.message))
        return
    } catch (_: PayloadTooLargeException) {
        respond(HttpStatusCode.PayloadTooLarge, ErrorResponse("Request body is too large"))
        return
    } catch (_: BadRequestException) {
        respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid request body"))
        return
    } catch (_: IllegalArgumentException) {
        respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid account request"))
        return
    } catch (exception: SQLException) {
        application.environment.log.error("Manual account management failed; SQLState={}", exception.sqlState)
        val status = when (exception.sqlState) {
            "P0002" -> HttpStatusCode.NotFound
            "23514", "22003" -> HttpStatusCode.BadRequest
            "55P03", "57014", "40P01", "40001" -> HttpStatusCode.ServiceUnavailable
            else -> HttpStatusCode.InternalServerError
        }
        respond(status, ErrorResponse("Could not complete account request"))
        return
    } catch (exception: Exception) {
        application.environment.log.error("Manual account management failed; type={}", exception.javaClass.simpleName)
        respond(HttpStatusCode.InternalServerError, ErrorResponse("Could not complete account request"))
        return
    }
    // Do not turn a response-write failure after COMMIT into a definitive 400.
    respondText(body, ContentType.Application.Json, HttpStatusCode.OK)
}