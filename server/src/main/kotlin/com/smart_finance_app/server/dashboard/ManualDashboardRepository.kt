package com.smart_finance_app.server.dashboard

import com.smart_finance_app.server.manual.ManualAccountCursor
import com.smart_finance_app.server.manual.encodeManualAccountCursor
import com.smart_finance_app.server.manual.parseManualAccountCursor
import com.smart_finance_app.server.manual.withManualAccountConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.math.RoundingMode
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.UUID

internal class ManualDashboardChanged : IllegalStateException()
internal data class ManualDashboardWindow(val from: LocalDate, val to: LocalDate) {
    val start: Timestamp get() = Timestamp.from(from.atStartOfDay(ZoneOffset.UTC).toInstant())
    val end: Timestamp get() = Timestamp.from(to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant())
}

internal fun manualDashboardWindow(from: String?, to: String?): ManualDashboardWindow {
    require(from?.length == 10 && to?.length == 10) { "Dates must use YYYY-MM-DD" }
    val first: LocalDate
    val last: LocalDate
    try { first = LocalDate.parse(from); last = LocalDate.parse(to) }
    catch (exception: java.time.DateTimeException) { throw IllegalArgumentException("Invalid date", exception) }
    require(first.toString() == from && last.toString() == to)
    require(!first.isAfter(last) && ChronoUnit.DAYS.between(first, last) <= 400)
    require(first >= LocalDate.of(1, 1, 1) && last <= LocalDate.of(9999, 12, 31))
    // Phone-local today can be one calendar day ahead of UTC.
    require(!last.isAfter(LocalDate.now(ZoneOffset.UTC).plusDays(1)))
    return ManualDashboardWindow(first, last)
}

private inline fun <T> dashboardSnapshot(
    userId: UUID, expected: String?, block: (Connection, String) -> T
): T = withManualAccountConnection { connection ->
    connection.transactionIsolation = Connection.TRANSACTION_REPEATABLE_READ
    connection.isReadOnly = true
    connection.createStatement().use {
        it.execute("SET LOCAL statement_timeout = '10s'")
        it.execute("SET LOCAL lock_timeout = '3s'")
    }
    val revision = connection.prepareStatement(
        """
        SELECT md5(COALESCE(string_agg(id::text || ':' || balance_version::text, '|' ORDER BY id), ''))
        FROM public.manual_accounts WHERE user_id = ?
        """.trimIndent()
    ).use {
        it.queryTimeout = 10; it.setObject(1, userId)
        it.executeQuery().use { rows -> check(rows.next()); rows.getString(1) }
    }
    // A consistency marker, not an authentication credential. Each query is owner-scoped.
    if (expected != null && revision != expected) throw ManualDashboardChanged()
    block(connection, revision)
}

internal suspend fun manualDashboardAccounts(
    userId: UUID, window: ManualDashboardWindow, cursor: String?, expected: String?
): ManualDashboardAccountsPage = withContext(Dispatchers.IO) {
    val after = parseManualAccountCursor(cursor)
    require(after == null || expected != null)
    dashboardSnapshot(userId, expected) { connection, revision ->
        val cursorSql = if (after == null) "" else "AND (a.created_at, a.id) < (?, ?)"
        val rows = connection.prepareStatement(
            """
            SELECT a.id, a.name, a.currency, a.created_at, a.deleted_at,
                CASE WHEN a.deleted_at IS NULL THEN a.starting_balance
                    + COALESCE((SELECT SUM(t.amount) FROM public.manual_transactions t
                        WHERE t.user_id = a.user_id AND t.account_id = a.id), 0)
                    + COALESCE((SELECT SUM(j.amount) FROM public.manual_balance_adjustments j
                        WHERE j.user_id = a.user_id AND j.account_id = a.id), 0)
                ELSE NULL END AS current_balance
            FROM public.manual_accounts a
            WHERE a.user_id = ? $cursorSql
            ORDER BY a.created_at DESC, a.id DESC LIMIT 501
            """.trimIndent()
        ).use {
            it.queryTimeout = 10; it.setObject(1, userId)
            if (after != null) {
                it.setTimestamp(2, Timestamp.from(after.createdAt)); it.setObject(3, after.id)
            }
            it.executeQuery().use { result -> buildList {
                while (result.next()) {
                    val id = result.getObject("id", UUID::class.java)
                    add(ManualDashboardAccount(
                        id.toString(), result.getString("name"), result.getString("currency"),
                        result.getBigDecimal("current_balance")?.setScale(2, RoundingMode.UNNECESSARY)?.toPlainString(),
                        result.getTimestamp("deleted_at") != null
                    ) to ManualAccountCursor(result.getTimestamp("created_at").toInstant(), id))
                }
            } }
        }
        val visible = rows.take(500)
        val recent = if (visible.isEmpty()) emptyList() else {
            val ids = connection.createArrayOf("uuid", visible.map { UUID.fromString(it.first.id) }.toTypedArray())
            try {
                connection.prepareStatement(
                    """
                    SELECT t.id, t.account_id, t.description, t.category, t.amount, t.transaction_type,
                        t.transaction_timestamp, t.created_at, a.currency
                    FROM public.manual_accounts a
                    CROSS JOIN LATERAL (
                        SELECT * FROM public.manual_transactions r
                        WHERE r.user_id = a.user_id AND r.account_id = a.id AND r.transaction_timestamp < ?
                        ORDER BY r.transaction_timestamp DESC, r.created_at DESC, r.id DESC LIMIT 10
                    ) t
                    WHERE a.user_id = ? AND a.id = ANY (?)
                    """.trimIndent()
                ).use {
                    it.queryTimeout = 10; it.setTimestamp(1, window.end); it.setObject(2, userId); it.setArray(3, ids)
                    it.executeQuery().use { result -> buildList { while (result.next()) add(result.dashboardTransaction()) } }
                }
            } finally { ids.free() }
        }
        ManualDashboardAccountsPage(revision, visible.map { it.first },
            if (rows.size > 500) encodeManualAccountCursor(visible.last().second) else null, recent)
    }
}

@Serializable
private data class DashboardTransactionCursor(val date: String, val created: String, val id: String)

private fun decodeTransactionCursor(raw: String?): DashboardTransactionCursor? {
    if (raw == null) return null
    require(raw.length in 1..512 && Regex("[A-Za-z0-9_-]+").matches(raw))
    return try {
        Json.decodeFromString<DashboardTransactionCursor>(String(Base64.getUrlDecoder().decode(raw), Charsets.UTF_8))
            .also { Instant.parse(it.date); Instant.parse(it.created); UUID.fromString(it.id) }
    } catch (exception: Exception) { throw IllegalArgumentException("Invalid cursor", exception) }
}

internal suspend fun manualDashboardTransactions(
    userId: UUID, window: ManualDashboardWindow, cursor: String?, expected: String
): ManualDashboardTransactionsPage = withContext(Dispatchers.IO) {
    val after = decodeTransactionCursor(cursor)
    dashboardSnapshot(userId, expected) { connection, revision ->
        val cursorSql = if (after == null) "" else "AND (t.transaction_timestamp, t.created_at, t.id) < (?, ?, ?)"
        val rows = connection.prepareStatement(
            """
            SELECT t.id, t.account_id, t.description, t.category, t.amount, t.transaction_type,
                t.transaction_timestamp, t.created_at, a.currency
            FROM public.manual_transactions t
            JOIN public.manual_accounts a ON a.user_id = t.user_id AND a.id = t.account_id
            WHERE t.user_id = ? AND t.transaction_timestamp >= ? AND t.transaction_timestamp < ?
              $cursorSql
            ORDER BY t.transaction_timestamp DESC, t.created_at DESC, t.id DESC LIMIT 501
            """.trimIndent()
        ).use {
            it.queryTimeout = 10; it.setObject(1, userId)
            it.setTimestamp(2, window.start); it.setTimestamp(3, window.end)
            if (after != null) {
                it.setTimestamp(4, Timestamp.from(Instant.parse(after.date)))
                it.setTimestamp(5, Timestamp.from(Instant.parse(after.created)))
                it.setObject(6, UUID.fromString(after.id))
            }
            it.executeQuery().use { result -> buildList {
                while (result.next()) {
                    val date = result.getTimestamp("transaction_timestamp").toInstant()
                    val id = result.getObject("id", UUID::class.java).toString()
                    add(result.dashboardTransaction() to DashboardTransactionCursor(
                        date.toString(), result.getTimestamp("created_at").toInstant().toString(), id))
                }
            } }
        }
        val visible = rows.take(500)
        val next = if (rows.size > 500) Base64.getUrlEncoder().withoutPadding()
            .encodeToString(Json.encodeToString(visible.last().second).toByteArray(Charsets.UTF_8)) else null
        ManualDashboardTransactionsPage(revision, visible.map { it.first }, next)
    }
}

private fun ResultSet.dashboardTransaction(): ManualDashboardTransaction = ManualDashboardTransaction(
    getObject("id", UUID::class.java).toString(),
    getTimestamp("transaction_timestamp").toInstant().atOffset(ZoneOffset.UTC).toLocalDate().toString(),
    getString("description"), getString("category"), getObject("account_id", UUID::class.java).toString(),
    getBigDecimal("amount").setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
    getString("currency"), getString("transaction_type"), getTimestamp("created_at").toInstant().toString()
)
