package com.smart_finance_app.accounts.manual

import com.smart_finance_app.StringKey
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlin.coroutines.cancellation.CancellationException

class ManualAccountManagementApi(baseUrl: String, private val client: HttpClient) {
    private val url = baseUrl.trimEnd('/') + "/api/accounts"

    suspend fun getDetails(token: String, accountId: String):
            ManualAccountManagementResult<ManualAccountDetailsResponse> =
        request(token, HttpMethod.Get, "/$accountId")

    suspend fun getAdjustments(token: String, accountId: String, cursor: String? = null):
            ManualAccountManagementResult<ManualBalanceAdjustmentsPageResponse> =
        request(token, HttpMethod.Get, "/$accountId/adjustments", cursor = cursor)

    // The saved JSON is deliberately reused byte-for-byte on retries.
    suspend fun update(token: String, accountId: String, payload: String, requestId: String):
            ManualAccountManagementResult<ManualAccountDetailsResponse> =
        request(token, HttpMethod.Patch, "/$accountId", payload, requestId)

    suspend fun adjust(token: String, accountId: String, payload: String, requestId: String):
            ManualAccountManagementResult<ManualAccountDetailsResponse> =
        request(token, HttpMethod.Post, "/$accountId/adjustments", payload, requestId)

    suspend fun delete(token: String, accountId: String, version: String, requestId: String):
            ManualAccountManagementResult<DeleteManualAccountResponse> =
        request(token, HttpMethod.Delete, "/$accountId", requestId = requestId, version = version)

    private suspend inline fun <reified T> request(
        token: String,
        method: HttpMethod,
        path: String,
        payload: String? = null,
        requestId: String? = null,
        version: String? = null,
        cursor: String? = null
    ): ManualAccountManagementResult<T> {
        if (token.isBlank()) return ManualAccountManagementResult.Failure(StringKey.COMMON_SESSION_EXPIRED)
        return try {
            val response = client.request(url + path) {
                this.method = method
                expectSuccess = false
                bearerAuth(token)
                requestId?.let { header("Idempotency-Key", it) }
                version?.let { header(HttpHeaders.IfMatch, "\"$it\"") }
                if (method == HttpMethod.Get && path.endsWith("/adjustments")) {
                    parameter("limit", 20)
                    cursor?.let { parameter("cursor", it) }
                }
                payload?.let {
                    contentType(ContentType.Application.Json)
                    setBody(it)
                }
            }
            when (response.status) {
                HttpStatusCode.OK, HttpStatusCode.Created ->
                    ManualAccountManagementResult.Success(response.body<T>())
                else -> failure(response.status, method)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: ResponseException) {
            failure(exception.response.status, method)
        } catch (_: Exception) {
            ManualAccountManagementResult.Failure(
                StringKey.MANUAL_ACCOUNT_NETWORK_ERROR,
                uncertain = method != HttpMethod.Get
            )
        }
    }

    private fun failure(status: HttpStatusCode, method: HttpMethod):
            ManualAccountManagementResult.Failure {
        val message = when (status) {
            HttpStatusCode.Unauthorized -> StringKey.COMMON_SESSION_EXPIRED
            HttpStatusCode.Forbidden -> StringKey.MANUAL_ACCOUNT_FORBIDDEN
            HttpStatusCode.NotFound -> StringKey.MANUAL_ACCOUNT_NOT_FOUND
            HttpStatusCode.Conflict -> StringKey.MANUAL_ACCOUNT_REQUEST_CONFLICT
            HttpStatusCode.PreconditionFailed -> StringKey.MANUAL_ACCOUNT_CHANGED
            HttpStatusCode.TooManyRequests -> StringKey.MANUAL_ACCOUNT_RATE_LIMIT
            HttpStatusCode.BadRequest, HttpStatusCode.UnprocessableEntity ->
                StringKey.MANUAL_ACCOUNTS_VALIDATION_ERROR
            else -> StringKey.MANUAL_ACCOUNT_ACTION_ERROR
        }
        val uncertain = method != HttpMethod.Get &&
                (status.value >= 500 || status == HttpStatusCode.RequestTimeout ||
                        status == HttpStatusCode.Conflict)
        return ManualAccountManagementResult.Failure(message, uncertain)
    }
}