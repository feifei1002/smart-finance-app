package com.smart_finance_app.server.manual

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable

@Serializable
internal data class ManualAccountDetailsResponse(val account: ManualAccountResponse, val version: String)

@Serializable
internal data class UpdateManualAccountRequest(
    val name: String,
    val type: ManualAccountType,
    val expectedVersion: String
)

@Serializable
internal data class AdjustManualAccountBalanceRequest(
    val targetBalance: String,
    val reason: String? = null,
    val expectedVersion: String
)

@Serializable
internal data class ManualBalanceAdjustmentResponse(
    val id: String,
    val amount: String,
    val balanceBefore: String,
    val balanceAfter: String,
    val createdAt: String,
    val reason: String? = null
)

@Serializable
internal data class ManualBalanceAdjustmentsPageResponse(
    val adjustments: List<ManualBalanceAdjustmentResponse>,
    val nextCursor: String? = null
)

@Serializable
internal data class DeleteManualAccountResponse(val deleted: Boolean)

@Serializable
internal data class ManualAccountCommand(
    val operation: String,
    val accountId: String,
    val expectedVersion: String,
    val name: String? = null,
    val type: ManualAccountType? = null,
    val targetBalance: String? = null,
    val reason: String? = null
)

internal class ManualAccountManagementException(
    val status: HttpStatusCode,
    override val message: String
) : IllegalArgumentException(message)

internal fun invalidAccountManagement(message: String): Nothing =
    throw ManualAccountManagementException(HttpStatusCode.BadRequest, message)