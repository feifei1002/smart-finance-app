package com.smart_finance_app.server.manual

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.sql.Connection
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.ZoneOffset
import java.util.HexFormat
import java.util.UUID

private const val MANUAL_TRANSACTION_COLUMNS = """
    t.id, t.account_id, t.amount, t.description, t.category,
    to_char(t.transaction_timestamp AT TIME ZONE 'UTC', 'YYYY-MM-DD') AS transaction_date,
    t.transaction_type, a.name AS account_name, a.currency,
    a.deleted_at IS NOT NULL AS account_deleted
""${'"'}
"""

internal suspend fun createManualTransaction(
    userId: UUID,
    transaction: ValidatedManualTransaction,
    requestId: UUID
): ManualTransactionCreateResult = withContext(Dispatchers.IO) {
    val canonical = CreateManualTransactionRequest(
        accountId = transaction.accountId.toString(),
        type = transaction.type,
        amount = transaction.signedAmount.abs().toPlainString(),
        description = transaction.description,
        category = transaction.category,
        date = transaction.date.toString()
    )
    val requestHash = MessageDigest.getInstance("SHA-256")
        .digest(Json.encodeToString(canonical).toByteArray(Charsets.UTF_8))
        .let { HexFormat.of().formatHex(it) }
    val transactionId = UUID.randomUUID()

    withManualAccountConnection { connection ->
        connection.transactionIsolation = Connection.TRANSACTION_READ_COMMITTED

        val claimed = connection.prepareStatement(
            """
            INSERT INTO public.manual_transaction_create_requests
                (user_id, request_id, request_hash, transaction_id)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (user_id, request_id) DO NOTHING
            """.trimIndent()
        ).use { statement ->
            statement.queryTimeout = 10
            statement.setObject(1, userId)
            statement.setObject(2, requestId)
            statement.setString(3, requestHash)
            statement.setObject(4, transactionId)
            statement.executeUpdate() == 1
        }
        if (!claimed) {
            return@withManualAccountConnection replayManualTransactionCreate(
                connection, userId, requestId, requestHash
            )
        }


        val inserted = connection.prepareStatement(
            """
            WITH account AS (
               SELECT id, user_id, name, currency, deleted_at
                FROM public.manual_accounts
                WHERE user_id = ? AND id = ? AND deleted_at IS NULL
                FOR UPDATE
            ),
            inserted AS (
                INSERT INTO public.manual_transactions (
                    id, user_id, account_id, amount, description, category, transaction_type,
                    transaction_timestamp, create_request_id, create_request_hash
                )
                SELECT ?, a.user_id, a.id, ?, ?, ?, ?, ?, ?, ?
                FROM account a
                RETURNING id, account_id, amount, description, category, transaction_type,
                          transaction_timestamp
            )
            SELECT $MANUAL_TRANSACTION_COLUMNS
            FROM inserted t
            JOIN account a ON a.id = t.account_id
            """.trimIndent()
        ).use { statement ->
            statement.queryTimeout = 10
            var parameter = 1
            statement.setObject(parameter++, userId)
            statement.setObject(parameter++, transaction.accountId)
            statement.setObject(parameter++, transactionId)
            statement.setBigDecimal(parameter++, transaction.signedAmount)
            statement.setString(parameter++, transaction.description)
            statement.setString(parameter++, transaction.category)
            statement.setString(parameter++, transaction.type.databaseValue)
            statement.setTimestamp(
                parameter++,
                Timestamp.from(transaction.date.atStartOfDay(ZoneOffset.UTC).toInstant())
            )
            statement.setObject(parameter++, requestId)
            statement.setString(parameter, requestHash)
            statement.executeQuery().use { result ->
                if (result.next()) result.toManualTransactionResponse() else null
            }
        } ?: throw ManualTransactionAccountNotFound()

        ManualTransactionCreateResult(inserted, true)
    }
}


private fun replayManualTransactionCreate(
    connection: Connection,
    userId: UUID,
    requestId: UUID,
    requestHash: String
): ManualTransactionCreateResult {
    val (storedHash, transactionId) = connection.prepareStatement(
        """
        SELECT request_hash, transaction_id
        FROM public.manual_transaction_create_requests
        WHERE user_id = ? AND request_id = ?
        """.trimIndent()
    ).use { statement ->
        statement.queryTimeout = 10
        statement.setObject(1, userId)
        statement.setObject(2, requestId)
        statement.executeQuery().use { result ->
            check(result.next()) { "Could not resolve existing create request" }
            result.getString("request_hash") to result.getObject("transaction_id", UUID::class.java)
        }
    }
    if (storedHash != requestHash) throw ManualTransactionCreateConflict()

    return connection.prepareStatement(
        """
        SELECT $MANUAL_TRANSACTION_COLUMNS
        FROM public.manual_transactions t
        JOIN public.manual_accounts a ON a.user_id = t.user_id AND a.id = t.account_id
        WHERE t.user_id = ? AND t.id = ?
        """.trimIndent()
    ).use { statement ->
        statement.queryTimeout = 10
        statement.setObject(1, userId)
        statement.setObject(2, transactionId)
        statement.executeQuery().use { result ->
            // The request completed earlier, but its transaction has since been deleted.
            if (!result.next()) throw ManualTransactionCreateDeleted()
            ManualTransactionCreateResult(result.toManualTransactionResponse(), false)
        }
    }
}
internal suspend fun getManualTransactionsForUser(
    userId: UUID,
    page: Int,
    pageSize: Int,
    type: ManualTransactionType?,
    accountId: UUID? = null
): ManualTransactionsPageResponse = withContext(Dispatchers.IO) {
    require(page >= 0 && pageSize in 1..100)
    val conditions = buildString {
        append("t.user_id = ?")
        if (type != null) append(" AND t.transaction_type = ?")
        if (accountId != null) append(" AND t.account_id = ?")
    }
    fun java.sql.PreparedStatement.bindFilters(): Int {
        var parameter = 1
        setObject(parameter++, userId)
        if (type != null) setString(parameter++, type.databaseValue)
        if (accountId != null) setObject(parameter++, accountId)
        return parameter
    }

    withManualAccountConnection { connection ->
        val totalCount = connection.prepareStatement(
            "SELECT COUNT(*) FROM public.manual_transactions t WHERE $conditions"
        ).use { statement ->
            statement.queryTimeout = 10
            statement.bindFilters()
            statement.executeQuery().use { result ->
                result.next()
                result.getLong(1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
        }

        val transactions = connection.prepareStatement(
            """
            SELECT $MANUAL_TRANSACTION_COLUMNS
            FROM public.manual_transactions t
            JOIN public.manual_accounts a ON a.user_id = t.user_id AND a.id = t.account_id
            WHERE $conditions
            ORDER BY t.transaction_timestamp DESC, t.created_at DESC, t.id DESC
            LIMIT ? OFFSET ?
            """.trimIndent()
        ).use { statement ->
            statement.queryTimeout = 10
            var parameter = statement.bindFilters()
            statement.setInt(parameter++, pageSize)
            statement.setLong(parameter, page.toLong() * pageSize)
            statement.executeQuery().use { result ->
                buildList { while (result.next()) add(result.toManualTransactionResponse()) }
            }
        }

        ManualTransactionsPageResponse(
            transactions = transactions,
            page = page,
            pageSize = pageSize,
            totalCount = totalCount,
            hasMore = (page.toLong() + 1) * pageSize < totalCount
        )
    }
}

internal suspend fun updateManualTransaction(
    userId: UUID,
    transactionId: UUID,
    transaction: ValidatedManualTransaction
): ManualTransactionResponse = withContext(Dispatchers.IO) {
    withManualAccountConnection { connection ->
        connection.transactionIsolation = Connection.TRANSACTION_READ_COMMITTED

        val accountDeleted = connection.prepareStatement(
            """
            SELECT a.deleted_at IS NOT NULL AS account_deleted
            FROM public.manual_transactions t
            JOIN public.manual_accounts a ON a.user_id = t.user_id AND a.id = t.account_id
            WHERE t.user_id = ? AND t.id = ?
            FOR UPDATE OF t
            """.trimIndent()
        ).use { statement ->
            statement.queryTimeout = 10
            statement.setObject(1, userId)
            statement.setObject(2, transactionId)
            statement.executeQuery().use { result ->
                if (result.next()) result.getBoolean("account_deleted") else null
            }
        } ?: throw ManualTransactionNotFound()
        if (accountDeleted) throw ManualTransactionAccountDeleted()

        connection.prepareStatement(
            """
                        WITH account AS (
               SELECT id, user_id, name, currency, deleted_at
                FROM public.manual_accounts
                WHERE user_id = ? AND id = ? AND deleted_at IS NULL
            ),
            updated AS (
                UPDATE public.manual_transactions t
                SET account_id = a.id,
                    amount = ?,
                    description = ?,
                    category = ?,
                    transaction_type = ?,
                    transaction_timestamp = ?
                FROM account a
                WHERE t.user_id = ? AND t.id = ?
                RETURNING t.id, t.account_id, t.amount, t.description, t.category,
                          t.transaction_type, t.transaction_timestamp
            )
            SELECT $MANUAL_TRANSACTION_COLUMNS
            FROM updated t
            JOIN account a ON a.id = t.account_id
            """.trimIndent()
        ).use { statement ->
            statement.queryTimeout = 10
            var parameter = 1
            statement.setObject(parameter++, userId)
            statement.setObject(parameter++, transaction.accountId)
            statement.setBigDecimal(parameter++, transaction.signedAmount)
            statement.setString(parameter++, transaction.description)
            statement.setString(parameter++, transaction.category)
            statement.setString(parameter++, transaction.type.databaseValue)
            statement.setTimestamp(
                parameter++,
                Timestamp.from(transaction.date.atStartOfDay(ZoneOffset.UTC).toInstant())
            )
            statement.setObject(parameter++, userId)
            statement.setObject(parameter, transactionId)
            statement.executeQuery().use { result ->
                if (!result.next()) throw ManualTransactionAccountNotFound()
                result.toManualTransactionResponse()
            }
        }
    }
}

internal suspend fun deleteManualTransaction(
    userId: UUID,
    transactionId: UUID
): ManualTransactionDeleteOutcome = withContext(Dispatchers.IO) {
    withManualAccountConnection { connection ->
        connection.transactionIsolation = Connection.TRANSACTION_READ_COMMITTED
        val accountDeleted = connection.prepareStatement(
            """
            SELECT a.deleted_at IS NOT NULL AS account_deleted
            FROM public.manual_transactions t
            JOIN public.manual_accounts a ON a.user_id = t.user_id AND a.id = t.account_id
            WHERE t.user_id = ? AND t.id = ?
            FOR UPDATE OF t
            """.trimIndent()
        ).use { statement ->
            statement.queryTimeout = 10
            statement.setObject(1, userId)
            statement.setObject(2, transactionId)
            statement.executeQuery().use { result ->
                if (result.next()) result.getBoolean("account_deleted") else null
            }
        } ?: return@withManualAccountConnection ManualTransactionDeleteOutcome.NOT_FOUND
        if (accountDeleted) return@withManualAccountConnection ManualTransactionDeleteOutcome.ACCOUNT_DELETED

        connection.prepareStatement(
            "DELETE FROM public.manual_transactions WHERE user_id = ? AND id = ?"
        ).use { statement ->
            statement.queryTimeout = 10
            statement.setObject(1, userId)
            statement.setObject(2, transactionId)
            if (statement.executeUpdate() > 0) ManualTransactionDeleteOutcome.DELETED
            else ManualTransactionDeleteOutcome.NOT_FOUND
        }
    }
}

private fun ResultSet.toManualTransactionResponse(): ManualTransactionResponse =
    ManualTransactionResponse(
        id = getObject("id", UUID::class.java).toString(),
        date = getString("transaction_date"),
        merchantName = getString("description"),
        category = getString("category"),
        accountName = getString("account_name"),
        accountId = getObject("account_id", UUID::class.java).toString(),
        amount = getBigDecimal("amount").toDouble(),
        type = ManualTransactionType.entries.first {
            it.databaseValue == getString("transaction_type")
        },
        currency = getString("currency"),
        accountDeleted = getBoolean("account_deleted")
    )