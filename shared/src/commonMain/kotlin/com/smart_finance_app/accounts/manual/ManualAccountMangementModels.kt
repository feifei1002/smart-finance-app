package com.smart_finance_app.accounts.manual

import com.smart_finance_app.StringKey
import kotlinx.serialization.Serializable

@Serializable
data class ManualAccountDetailsResponse(
    val account: ManualAccountResponse,
    val version: String
)

@Serializable
data class UpdateManualAccountRequest(
    val name: String,
    val type: ManualAccountType,
    val expectedVersion: String
)

@Serializable
data class AdjustManualAccountBalanceRequest(
    val targetBalance: String,
    val reason: String? = null,
    val expectedVersion: String
)

@Serializable
data class ManualBalanceAdjustmentResponse(
    val id: String,
    val amount: String,
    val balanceBefore: String,
    val balanceAfter: String,
    val createdAt: String,
    val reason: String? = null
)

@Serializable
data class ManualBalanceAdjustmentsPageResponse(
    val adjustments: List<ManualBalanceAdjustmentResponse>,
    val nextCursor: String? = null
)

@Serializable
data class DeleteManualAccountResponse(val deleted: Boolean)

@Serializable
internal enum class ManualAccountAction { EDIT, ADJUST, DELETE }

@Serializable
internal data class PendingManualAccountAction(
    val action: ManualAccountAction,
    val requestId: String,
    val payload: String? = null,
    val version: String
)

sealed interface ManualAccountManagementResult<out T> {
    data class Success<T>(val value: T) : ManualAccountManagementResult<T>
    data class Failure(
        val message: StringKey,
        val uncertain: Boolean = false
    ) : ManualAccountManagementResult<Nothing>
}

private fun negativeDecimal(value: String): Boolean {
    val match = Regex("""-([0-9]+)(?:\.([0-9]+))?""").matchEntire(value.trim())
        ?: return false
    return match.groupValues[1].any { it != '0' } ||
            match.groupValues[2].any { it != '0' }
}

internal fun validateManualAccountEdit(
    name: String,
    type: ManualAccountType,
    account: ManualAccountResponse
): StringKey? = when {
    name.trim().isEmpty() -> StringKey.MANUAL_ACCOUNTS_NAME_REQUIRED
    name.trim().length > 100 -> StringKey.MANUAL_ACCOUNTS_NAME_TOO_LONG
    type != account.type && type != ManualAccountType.CREDIT_CARD &&
            (negativeDecimal(account.startingBalance) || negativeDecimal(account.currentBalance)) ->
        StringKey.MANUAL_ACCOUNT_TYPE_NEGATIVE
    else -> null
}

internal fun validateManualBalanceAdjustment(
    targetBalance: String,
    reason: String,
    type: ManualAccountType
): StringKey? {
    val target = parseManualMoney(targetBalance)
    return when {
        target == null -> StringKey.MANUAL_ACCOUNTS_BALANCE_INVALID
        target < 0 && type != ManualAccountType.CREDIT_CARD ->
            StringKey.MANUAL_ACCOUNTS_BALANCE_NEGATIVE
        reason.trim().length > 500 -> StringKey.MANUAL_ACCOUNT_REASON_TOO_LONG
        else -> null
    }
}