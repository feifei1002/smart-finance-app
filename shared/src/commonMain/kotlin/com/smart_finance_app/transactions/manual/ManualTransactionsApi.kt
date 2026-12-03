package com.smart_finance_app.transactions.manual

import com.smart_finance_app.StringKey
import com.smart_finance_app.transactions.ImportedTransactionResponse
import com.smart_finance_app.transactions.PaginatedTransactionsResponse
import com.smart_finance_app.transactions.TransactionsResult
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.Serializable
import kotlin.coroutines.cancellation.CancellationException

sealed interface CreateManualTransactionResult {
    data class Success(val transaction: ImportedTransactionResponse) : CreateManualTransactionResult
    data class Failure(val message: StringKey) : CreateManualTransactionResult
    data object Conflict : CreateManualTransactionResult
    data object AlreadyDeleted : CreateManualTransactionResult
}

sealed interface UpdateManualTransactionResult {
    data class Success(val transaction: ImportedTransactionResponse) : UpdateManualTransactionResult
    /** The transaction no longer exists (deleted elsewhere) or isn't the user's. */
    data object TransactionNotFound : UpdateManualTransactionResult
    /** The selected account no longer exists or isn't the user's. */
    data object AccountNotFound : UpdateManualTransactionResult
    data class Failure(val message: StringKey) : UpdateManualTransactionResult
}

sealed interface DeleteManualTransactionResult {
    /** Deleted now, or already gone (for example a retry after a lost response). */
    data object Success : DeleteManualTransactionResult
    data class Failure(val message: StringKey) : DeleteManualTransactionResult
}

@Serializable
private data class ManualTransactionErrorResponse(val message: String = "")

class ManualTransactionsApi(baseUrl: String, private val client: HttpClient) {
    private val url = baseUrl.trimEnd('/') + "/api/transactions"

    private fun transactionUrl(id: String) = "$url/${id.encodeURLPathPart()}"

    suspend fun getTransactions(
        token: String,
        page: Int,
        pageSize: Int,
        type: String,
        accountId: String? = null
    ): TransactionsResult {
        if (token.isBlank()) return TransactionsResult.Failure(StringKey.COMMON_SESSION_EXPIRED)
        return try {
            val response = client.get(url) {
                bearerAuth(token)
                parameter("page", page)
                parameter("pageSize", pageSize.coerceIn(1, 100))
                if (type != "All") parameter("type", type.lowercase())
                accountId?.let { parameter("accountId", it) }
            }
            when (response.status) {
                HttpStatusCode.OK ->
                    TransactionsResult.Success(response.body<PaginatedTransactionsResponse>())
                HttpStatusCode.Unauthorized ->
                    TransactionsResult.Failure(StringKey.COMMON_SESSION_EXPIRED)
                else -> TransactionsResult.Failure(StringKey.TRANSACTIONS_ERROR_LOAD_FAILED)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: ResponseException) {
            TransactionsResult.Failure(
                if (exception.response.status == HttpStatusCode.Unauthorized) {
                    StringKey.COMMON_SESSION_EXPIRED
                } else {
                    StringKey.TRANSACTIONS_ERROR_LOAD_FAILED
                }
            )
        } catch (_: Exception) {
            TransactionsResult.Failure(StringKey.COMMON_ERROR_SERVER)
        }
    }

    suspend fun createTransaction(
        token: String,
        request: CreateManualTransactionRequest,
        requestId: String
    ): CreateManualTransactionResult {
        if (token.isBlank()) {
            return CreateManualTransactionResult.Failure(StringKey.COMMON_SESSION_EXPIRED)
        }
        return try {
            val response = client.post(url) {
                bearerAuth(token)
                header("Idempotency-Key", requestId)
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            when (response.status) {
                HttpStatusCode.Created, HttpStatusCode.OK ->
                    CreateManualTransactionResult.Success(response.body())
                HttpStatusCode.Conflict -> CreateManualTransactionResult.Conflict
                HttpStatusCode.Gone -> CreateManualTransactionResult.AlreadyDeleted
                else -> CreateManualTransactionResult.Failure(createFailureKey(response.status))
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: ResponseException) {
            when (exception.response.status) {
                HttpStatusCode.Conflict -> CreateManualTransactionResult.Conflict
                HttpStatusCode.Gone -> CreateManualTransactionResult.AlreadyDeleted
                else -> CreateManualTransactionResult.Failure(createFailureKey(exception.response.status))
            }
        } catch (_: Exception) {
            CreateManualTransactionResult.Failure(StringKey.MANUAL_TRANSACTIONS_CREATE_ERROR)
        }
    }

    /**
     * Replaces the transaction's editable fields. A PUT with the same body always produces the
     * same result, so retrying after an uncertain failure is safe.
     */
    suspend fun updateTransaction(
        token: String,
        transactionId: String,
        request: CreateManualTransactionRequest
    ): UpdateManualTransactionResult {
        if (token.isBlank()) {
            return UpdateManualTransactionResult.Failure(StringKey.COMMON_SESSION_EXPIRED)
        }
        return try {
            val response = client.put(transactionUrl(transactionId)) {
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(request)
            }
            when (response.status) {
                HttpStatusCode.OK -> UpdateManualTransactionResult.Success(response.body())
                HttpStatusCode.NotFound -> {
                    val error = runCatching { response.body<ManualTransactionErrorResponse>() }
                        .getOrNull()
                    if (error?.message == "ACCOUNT_NOT_FOUND") {
                        UpdateManualTransactionResult.AccountNotFound
                    } else {
                        UpdateManualTransactionResult.TransactionNotFound
                    }
                }
                else -> UpdateManualTransactionResult.Failure(updateFailureKey(response.status))
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: ResponseException) {
            UpdateManualTransactionResult.Failure(updateFailureKey(exception.response.status))
        } catch (_: Exception) {
            UpdateManualTransactionResult.Failure(StringKey.MANUAL_TRANSACTIONS_UPDATE_ERROR)
        }
    }

    suspend fun deleteTransaction(
        token: String,
        transactionId: String
    ): DeleteManualTransactionResult {
        if (token.isBlank()) {
            return DeleteManualTransactionResult.Failure(StringKey.COMMON_SESSION_EXPIRED)
        }
        return try {
            val response = client.delete(transactionUrl(transactionId)) {
                bearerAuth(token)
            }
            when (response.status) {
                // 404: already deleted, e.g. the first attempt succeeded but its response was lost.
                HttpStatusCode.NoContent, HttpStatusCode.OK, HttpStatusCode.NotFound ->
                    DeleteManualTransactionResult.Success
                HttpStatusCode.Unauthorized ->
                    DeleteManualTransactionResult.Failure(StringKey.COMMON_SESSION_EXPIRED)
                HttpStatusCode.Conflict ->
                    DeleteManualTransactionResult.Failure(StringKey.MANUAL_TRANSACTIONS_READ_ONLY)
                else -> DeleteManualTransactionResult.Failure(StringKey.MANUAL_TRANSACTIONS_DELETE_ERROR)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: ResponseException) {
            when (exception.response.status) {
                HttpStatusCode.NotFound -> DeleteManualTransactionResult.Success
                HttpStatusCode.Unauthorized ->
                    DeleteManualTransactionResult.Failure(StringKey.COMMON_SESSION_EXPIRED)
                HttpStatusCode.Conflict ->
                    DeleteManualTransactionResult.Failure(StringKey.MANUAL_TRANSACTIONS_READ_ONLY)
                else -> DeleteManualTransactionResult.Failure(StringKey.MANUAL_TRANSACTIONS_DELETE_ERROR)
            }
        } catch (_: Exception) {
            DeleteManualTransactionResult.Failure(StringKey.MANUAL_TRANSACTIONS_DELETE_ERROR)
        }
    }

    private fun createFailureKey(status: HttpStatusCode): StringKey = when (status) {
        HttpStatusCode.Unauthorized -> StringKey.COMMON_SESSION_EXPIRED
        HttpStatusCode.NotFound -> StringKey.MANUAL_TRANSACTIONS_ACCOUNT_NOT_FOUND
        HttpStatusCode.BadRequest, HttpStatusCode.UnprocessableEntity ->
            StringKey.MANUAL_TRANSACTIONS_VALIDATION_ERROR
        else -> StringKey.MANUAL_TRANSACTIONS_CREATE_ERROR
    }

    private fun updateFailureKey(status: HttpStatusCode): StringKey = when (status) {
        HttpStatusCode.Unauthorized -> StringKey.COMMON_SESSION_EXPIRED
        HttpStatusCode.Conflict -> StringKey.MANUAL_TRANSACTIONS_READ_ONLY
        HttpStatusCode.BadRequest, HttpStatusCode.UnprocessableEntity ->
            StringKey.MANUAL_TRANSACTIONS_VALIDATION_ERROR
        else -> StringKey.MANUAL_TRANSACTIONS_UPDATE_ERROR
    }
}