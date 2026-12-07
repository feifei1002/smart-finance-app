package com.smart_finance_app.server.dashboard

import kotlinx.serialization.Serializable

@Serializable
internal data class ManualDashboardAccount(
    val id: String, val name: String, val currency: String,
    val currentBalance: String?, val deleted: Boolean
)

@Serializable
internal data class ManualDashboardTransaction(
    val id: String, val date: String, val description: String, val category: String,
    val accountId: String, val amount: String, val currency: String, val type: String, val createdAt: String
)

@Serializable
internal data class ManualDashboardAccountsPage(
    val revision: String, val accounts: List<ManualDashboardAccount>, val nextCursor: String? = null,
    val recent: List<ManualDashboardTransaction> = emptyList()
)

@Serializable
internal data class ManualDashboardTransactionsPage(
    val revision: String, val transactions: List<ManualDashboardTransaction>, val nextCursor: String? = null
)
