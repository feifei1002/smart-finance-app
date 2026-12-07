package com.smart_finance_app.server.dashboard

import com.smart_finance_app.server.ErrorResponse
import com.smart_finance_app.server.common.userIdOrNull
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.CancellationException
import java.sql.SQLException
import java.util.UUID

internal fun Route.manualDashboardRoutes() {
    rateLimit(RateLimitName("dashboard-read")) {
        get("/api/dashboard/manual/accounts") {
            call.manualDashboardResponse {
                val query = call.request.queryParameters
                manualDashboardAccounts(call.dashboardOwner(), manualDashboardWindow(query["from"], query["to"]),
                    query["cursor"], query["revision"]?.also { require(Regex("[0-9a-f]{32}").matches(it)) })
            }
        }
        get("/api/dashboard/manual/transactions") {
            call.manualDashboardResponse {
                val query = call.request.queryParameters
                val revision = requireNotNull(query["revision"])
                require(Regex("[0-9a-f]{32}").matches(revision))
                manualDashboardTransactions(call.dashboardOwner(), manualDashboardWindow(query["from"], query["to"]),
                    query["cursor"], revision)
            }
        }
    }
}

private class DashboardAuthenticationRequired : IllegalStateException()

private fun ApplicationCall.dashboardOwner(): UUID =
    principal<JWTPrincipal>()?.userIdOrNull()
        ?: throw DashboardAuthenticationRequired()

private suspend inline fun <reified T : Any> ApplicationCall.manualDashboardResponse(block: () -> T) {
    val value = try { block() }
    catch (exception: CancellationException) { throw exception }
    catch (_: DashboardAuthenticationRequired) {
        respond(HttpStatusCode.Unauthorized, ErrorResponse("Invalid token"))
        return
    }
    catch (_: ManualDashboardChanged) {
        respond(HttpStatusCode.Conflict, ErrorResponse("DASHBOARD_CHANGED")); return
    } catch (_: IllegalArgumentException) {
        respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid dashboard parameters")); return
    } catch (exception: SQLException) {
        application.environment.log.error("Manual dashboard read failed; SQLState={}", exception.sqlState)
        respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("Dashboard unavailable")); return
    } catch (exception: Exception) {
        application.environment.log.error("Manual dashboard read failed; type={}", exception.javaClass.simpleName)
        respond(HttpStatusCode.InternalServerError, ErrorResponse("Dashboard unavailable")); return
    }
    respond(HttpStatusCode.OK, value)
}
