package com.smart_finance_app.server.manual

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.HexFormat
import java.util.UUID

internal fun parseManagedAccountId(raw: String?): UUID {
    val id = raw?.takeIf { it.length == 36 }?.let {
        try { UUID.fromString(it) } catch (_: IllegalArgumentException) { null }
    } ?: invalidAccountManagement("Invalid account ID")
    if (!id.toString().equals(raw, ignoreCase = true)) invalidAccountManagement("Invalid account ID")
    return id
}

internal fun parseAccountVersion(raw: String): Long {
    if (!Regex("0|[1-9][0-9]{0,18}").matches(raw)) invalidAccountManagement("Invalid account version")
    return raw.toLongOrNull() ?: invalidAccountManagement("Invalid account version")
}

internal fun parseAccountIfMatch(raw: String?): String {
    if (raw == null || raw.length !in 3..21 || raw.first() != '"' || raw.last() != '"') {
        invalidAccountManagement("A quoted account version is required in If-Match")
    }
    return raw.substring(1, raw.length - 1).also { parseAccountVersion(it) }
}

private fun PreparedStatement.owners(userId: UUID, accountId: UUID) {
    queryTimeout = 10
    setObject(1, userId)
    setObject(2, accountId)
}

private fun Connection.managementTimeouts() {
    createStatement().use {
        it.execute("SET LOCAL lock_timeout = '3s'")
        it.execute("SET LOCAL statement_timeout = '10s'")
    }
}

private fun ResultSet.managementDetails(): ManualAccountDetailsResponse =
    ManualAccountDetailsResponse(
        ManualAccountResponse(
            getObject("id", UUID::class.java).toString(), getString("name"),
            ManualAccountType.entries.first { it.databaseValue == getString("account_type") },
            getString("currency"), getBigDecimal("starting_balance").moneyText(),
            getBigDecimal("current_balance").moneyText()
        ),
        getLong("balance_version").toString()
    )

private fun BigDecimal.moneyText(): String = setScale(2, RoundingMode.UNNECESSARY).toPlainString()

private fun loadManagedAccount(connection: Connection, userId: UUID, accountId: UUID): ManualAccountDetailsResponse =
    connection.prepareStatement(
        """
        SELECT a.id, a.name, a.account_type, a.currency, a.starting_balance, a.balance_version,
            a.starting_balance
              + COALESCE((SELECT SUM(t.amount) FROM public.manual_transactions t
                          WHERE t.user_id = a.user_id AND t.account_id = a.id), 0)
              + COALESCE((SELECT SUM(j.amount) FROM public.manual_balance_adjustments j
                          WHERE j.user_id = a.user_id AND j.account_id = a.id), 0) AS current_balance
        FROM public.manual_accounts a
        WHERE a.user_id = ? AND a.id = ? AND a.deleted_at IS NULL
        """.trimIndent()
    ).use { statement ->
        statement.owners(userId, accountId)
        statement.executeQuery().use { result ->
            if (!result.next()) throw ManualAccountManagementException(HttpStatusCode.NotFound, "ACCOUNT_NOT_FOUND")
            result.managementDetails()
        }
    }

internal suspend fun getManagedAccount(userId: UUID, accountId: UUID): ManualAccountDetailsResponse =
    withContext(Dispatchers.IO) {
        withManualAccountConnection { connection ->
            connection.managementTimeouts()
            loadManagedAccount(connection, userId, accountId)
        }
    }

internal suspend fun getManagedAccountAdjustments(
    userId: UUID, accountId: UUID, limit: Int, cursor: ManualAccountCursor?
): ManualBalanceAdjustmentsPageResponse = withContext(Dispatchers.IO) {
    require(limit in 1..100)
    withManualAccountConnection { connection ->
        connection.managementTimeouts()
        // Audit history remains owner-readable after soft deletion.
        connection.prepareStatement("SELECT 1 FROM public.manual_accounts WHERE user_id = ? AND id = ?").use {
            it.owners(userId, accountId)
            it.executeQuery().use { rows ->
                if (!rows.next()) throw ManualAccountManagementException(HttpStatusCode.NotFound, "ACCOUNT_NOT_FOUND")
            }
        }
        val cursorSql = if (cursor == null) "" else "AND (created_at, id) < (?, ?)"
        val rows = connection.prepareStatement(
            """
            SELECT id, amount, balance_before, balance_after, created_at, reason
            FROM public.manual_balance_adjustments
            WHERE user_id = ? AND account_id = ? $cursorSql
            ORDER BY created_at DESC, id DESC LIMIT ?
            """.trimIndent()
        ).use { statement ->
            statement.owners(userId, accountId)
            var parameter = 3
            if (cursor != null) {
                statement.setTimestamp(parameter++, Timestamp.from(cursor.createdAt))
                statement.setObject(parameter++, cursor.id)
            }
            statement.setInt(parameter, limit + 1)
            statement.executeQuery().use { result ->
                buildList {
                    while (result.next()) {
                        val id = result.getObject("id", UUID::class.java)
                        val created = result.getTimestamp("created_at").toInstant()
                        add(ManualBalanceAdjustmentResponse(
                            id.toString(), result.getBigDecimal("amount").moneyText(),
                            result.getBigDecimal("balance_before").moneyText(),
                            result.getBigDecimal("balance_after").moneyText(), created.toString(),
                            result.getString("reason")
                        ) to ManualAccountCursor(created, id))
                    }
                }
            }
        }
        val visible = rows.take(limit)
        ManualBalanceAdjustmentsPageResponse(
            visible.map { it.first },
            if (rows.size > limit) encodeManualAccountCursor(visible.last().second) else null
        )
    }
}

internal suspend fun executeManualAccountCommand(
    userId: UUID, accountId: UUID, requestId: UUID, command: ManualAccountCommand
): String = withContext(Dispatchers.IO) {
    require(command.accountId == accountId.toString())
    val hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
        .digest(Json.encodeToString(command).toByteArray(Charsets.UTF_8)))
    withManualAccountConnection { connection ->
        connection.transactionIsolation = Connection.TRANSACTION_READ_COMMITTED
        connection.managementTimeouts()
        // The transaction-scoped lock works across Railway replicas and is released
        // on commit/rollback. Hash collisions only serialize unrelated requests.
        connection.prepareStatement("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))").use {
            it.queryTimeout = 10
            it.setString(1, "manual-account:$userId:$requestId")
            it.executeQuery().use { result -> check(result.next()) }
        }
        val previous = connection.prepareStatement(
            "SELECT request_hash, response_json FROM public.manual_account_management_requests WHERE user_id = ? AND request_id = ?"
        ).use {
            it.queryTimeout = 10
            it.setObject(1, userId)
            it.setObject(2, requestId)
            it.executeQuery().use { result ->
                if (!result.next()) null else {
                    if (result.getString("request_hash") != hash) {
                        throw ManualAccountManagementException(HttpStatusCode.Conflict, "ACCOUNT_REQUEST_CONFLICT")
                    }
                    result.getString("response_json")
                }
            }
        }
        if (previous != null) return@withManualAccountConnection previous

        // Lock in a separate statement before reading sums. All child writers use
        // the same parent lock, so READ COMMITTED now sees their committed changes.
        val version = connection.prepareStatement(
            "SELECT balance_version, deleted_at FROM public.manual_accounts WHERE user_id = ? AND id = ? FOR UPDATE"
        ).use {
            it.owners(userId, accountId)
            it.executeQuery().use { result ->
                if (!result.next() || result.getTimestamp("deleted_at") != null) {
                    throw ManualAccountManagementException(HttpStatusCode.NotFound, "ACCOUNT_NOT_FOUND")
                }
                result.getLong("balance_version")
            }
        }
        val current = loadManagedAccount(connection, userId, accountId)
        val nameOnlyEdit =
            command.operation == "edit" &&
                    command.type == current.account.type

        if (parseAccountVersion(command.expectedVersion) != version && !nameOnlyEdit) {
            throw ManualAccountManagementException(
                HttpStatusCode.PreconditionFailed,
                "ACCOUNT_CHANGED"
            )
        }
        val response = when (command.operation) {
            "edit" -> {
                val name = command.name?.trim() ?: invalidAccountManagement("Account name is required")
                if (name.isEmpty() || name.length > 100) invalidAccountManagement("Account name must have 1 to 100 characters")
                if (name.any { it.isISOControl() }) invalidAccountManagement("Account name contains unsupported characters")
                val type = command.type ?: invalidAccountManagement("Account type is required")
                if (type != current.account.type &&
                    type != ManualAccountType.CREDIT_CARD &&
                    (BigDecimal(current.account.startingBalance).signum() < 0 ||
                            BigDecimal(current.account.currentBalance).signum() < 0)) {
                    invalidAccountManagement("This account needs a non-negative starting and current balance")
                }
                connection.prepareStatement(
                    "UPDATE public.manual_accounts SET name = ?, account_type = ? WHERE user_id = ? AND id = ?"
                ).use {
                    it.queryTimeout = 10
                    it.setString(1, name)
                    it.setString(2, type.databaseValue)
                    it.setObject(3, userId)
                    it.setObject(4, accountId)
                    check(it.executeUpdate() == 1)
                }
                Json.encodeToString(loadManagedAccount(connection, userId, accountId))
            }
            "adjust" -> {
                val raw = command.targetBalance?.trim() ?: invalidAccountManagement("Target balance is required")
                if (!Regex("[+-]?[0-9]{1,12}(?:\\.[0-9]{1,2})?").matches(raw)) {
                    invalidAccountManagement("Target balance must have up to 12 whole digits and two decimal places")
                }
                val target = BigDecimal(raw).setScale(2, RoundingMode.UNNECESSARY)
                val reason = command.reason?.trim()?.takeIf { it.isNotEmpty() }
                if (reason != null && reason.length > 500) invalidAccountManagement("Reason must have at most 500 characters")
                if (reason?.contains('\u0000') == true) invalidAccountManagement("Reason contains unsupported characters")
                if (target.signum() < 0 && current.account.type != ManualAccountType.CREDIT_CARD) {
                    invalidAccountManagement("Only credit cards can have a negative balance")
                }
                val before = BigDecimal(current.account.currentBalance)
                val delta = target.subtract(before)
                if (delta.signum() != 0) {
                    connection.prepareStatement(
                        """
                        INSERT INTO public.manual_balance_adjustments
                            (user_id, account_id, amount, balance_before, balance_after, reason)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """.trimIndent()
                    ).use {
                        it.owners(userId, accountId)
                        it.setBigDecimal(3, delta)
                        it.setBigDecimal(4, before)
                        it.setBigDecimal(5, target)
                        it.setString(6, reason)
                        check(it.executeUpdate() == 1)
                    }
                }
                Json.encodeToString(loadManagedAccount(connection, userId, accountId))
            }
            "delete" -> {
                connection.prepareStatement(
                    "UPDATE public.manual_accounts SET deleted_at = clock_timestamp() WHERE user_id = ? AND id = ?"
                ).use {
                    it.owners(userId, accountId)
                    check(it.executeUpdate() == 1)
                }
                Json.encodeToString(DeleteManualAccountResponse(true))
            }
            else -> invalidAccountManagement("Unsupported account operation")
        }
        connection.prepareStatement(
            """
            INSERT INTO public.manual_account_management_requests
                (user_id, request_id, account_id, request_hash, response_json)
            VALUES (?, ?, ?, ?, ?)
            """.trimIndent()
        ).use {
            it.queryTimeout = 10
            it.setObject(1, userId)
            it.setObject(2, requestId)
            it.setObject(3, accountId)
            it.setString(4, hash)
            it.setString(5, response)
            check(it.executeUpdate() == 1)
        }
        response
    }
}