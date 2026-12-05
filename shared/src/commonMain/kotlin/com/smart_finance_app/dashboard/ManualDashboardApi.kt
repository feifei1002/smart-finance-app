package com.smart_finance_app.dashboard

import com.smart_finance_app.StringKey
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

@Serializable
private data class ManualDashboardAccount(
    val id: String, val name: String, val currency: String,
    val currentBalance: String?, val deleted: Boolean
)
@Serializable
private data class ManualDashboardTransaction(
    val id: String, val date: String, val description: String, val category: String,
    val accountId: String, val amount: String, val currency: String, val type: String, val createdAt: String
)
@Serializable
private data class ManualDashboardAccountsPage(
    val revision: String, val accounts: List<ManualDashboardAccount>, val nextCursor: String? = null,
    val recent: List<ManualDashboardTransaction> = emptyList()
)
@Serializable
private data class ManualDashboardTransactionsPage(
    val revision: String, val transactions: List<ManualDashboardTransaction>, val nextCursor: String? = null
)

internal data class ManualDashboardData(
    val balances: List<BalanceData>, val accounts: List<AccountData>, val transactions: List<TransactionData>
)
private class DashboardPageChanged : Exception()
private class DashboardReadFailed(val key: StringKey) : Exception()

internal class ManualDashboardApi(baseUrl: String, private val client: HttpClient) {
    private val url = baseUrl.trimEnd('/') + "/api/dashboard/manual"

    suspend fun load(token: String, from: String, to: String): DashboardResult<ManualDashboardData> {
        if (token.isBlank()) return DashboardResult.Failure(StringKey.COMMON_SESSION_EXPIRED)
        return try {
            withTimeoutOrNull(45_000.milliseconds) {
                var data: ManualDashboardData? = null
                repeat(2) {
                    if (data == null) {
                        try { data = readAll(token, from, to) }
                        catch (_: DashboardPageChanged) { /* Restart once; never publish partial pages. */ }
                    }
                }
                data?.let { DashboardResult.Success(it) }
                    ?: DashboardResult.Failure(StringKey.MANUAL_DASHBOARD_CHANGED)
            } ?: DashboardResult.Failure(StringKey.MANUAL_DASHBOARD_LOAD_FAILED)
        } catch (exception: CancellationException) { throw exception }
        catch (exception: DashboardReadFailed) { DashboardResult.Failure(exception.key) }
        catch (_: Exception) { DashboardResult.Failure(StringKey.MANUAL_DASHBOARD_LOAD_FAILED) }
    }

    private suspend inline fun <reified T> page(
        path: String, token: String, from: String, to: String, cursor: String?, revision: String?
    ): T {
        val response = client.get("$url/$path") {
            expectSuccess = false
            bearerAuth(token)
            parameter("from", from); parameter("to", to)
            cursor?.let { parameter("cursor", it) }
            revision?.let { parameter("revision", it) }
        }
        return when (response.status) {
            HttpStatusCode.OK -> response.body()
            HttpStatusCode.Conflict -> throw DashboardPageChanged()
            HttpStatusCode.Unauthorized -> throw DashboardReadFailed(StringKey.COMMON_SESSION_EXPIRED)
            else -> throw DashboardReadFailed(StringKey.MANUAL_DASHBOARD_LOAD_FAILED)
        }
    }

    private suspend fun readAll(token: String, from: String, to: String): ManualDashboardData {
        val accounts = mutableListOf<ManualDashboardAccount>()
        val transactions = mutableListOf<ManualDashboardTransaction>()
        var revision: String? = null
        var cursor: String? = null
        val seen = mutableSetOf<String>()
        do {
            val result = page<ManualDashboardAccountsPage>("accounts", token, from, to, cursor, revision)
            if (revision != null && revision != result.revision) throw DashboardPageChanged()
            revision = result.revision
            accounts += result.accounts
            transactions += result.recent
            cursor = result.nextCursor
            require(cursor == null || seen.add(cursor)) { "Repeated account cursor" }
        } while (cursor != null)
        cursor = null
        seen.clear()
        do {
            val result = page<ManualDashboardTransactionsPage>("transactions", token, from, to, cursor, revision)
            if (revision != result.revision) throw DashboardPageChanged()
            transactions += result.transactions
            cursor = result.nextCursor
            require(cursor == null || seen.add(cursor)) { "Repeated transaction cursor" }
        } while (cursor != null)
        currentCoroutineContext().ensureActive()
        return ManualDashboardData(
            balances = accounts.filterNot { it.deleted }.map { row ->
                val balance = requireNotNull(row.currentBalance).toDouble()
                require(balance.isFinite())
                BalanceData(row.id, balance, balance, row.currency)
            },
            accounts = accounts.map { AccountData(it.id, it.name, it.currency, "manual", it.deleted) },
            transactions = transactions.distinctBy { it.id }.sortedWith(
                compareByDescending<ManualDashboardTransaction> { it.date }
                    .thenByDescending { Instant.parse(it.createdAt) }.thenByDescending { it.id }
            ).map { row ->
                val amount = row.amount.toDouble()
                require(amount.isFinite())
                TransactionData(row.id, row.date, row.description, amount, row.currency,
                    if (row.type == "income") "CREDIT" else "DEBIT", row.description, row.category, row.accountId)
            }
        )
    }
}