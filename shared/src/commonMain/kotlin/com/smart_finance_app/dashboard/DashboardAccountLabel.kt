package com.smart_finance_app.dashboard

import androidx.compose.runtime.Composable
import com.smart_finance_app.StringKey
import com.smart_finance_app.appStringResource

@Composable
internal fun dashboardAccountLabel(account: AccountOverview, choices: List<AccountOverview>): String {
    val duplicate = choices.count { it.bankName == account.bankName } > 1
    val disambiguator = if (duplicate) " | ${account.maskedNumber} ${account.accountId.takeLast(4)}" else ""
    val deleted = if (account.isDeleted) " (${appStringResource(StringKey.MANUAL_DASHBOARD_DELETED)})" else ""
    return account.bankName + disambiguator + deleted
}