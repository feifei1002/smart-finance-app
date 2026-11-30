package com.smart_finance_app.accounts.manual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.smart_finance_app.AppErrorMessage
import com.smart_finance_app.StringKey
import com.smart_finance_app.appStringResource
import com.smart_finance_app.currency.getCurrencySymbol

@Composable
fun ManualBalanceAdjustmentForm(
    account: ManualAccountResponse,
    target: String,
    reason: String,
    onTargetChange: (String) -> Unit,
    onReasonChange: (String) -> Unit,
    enabled: Boolean,
    submitted: Boolean
) {
    val error = validateManualBalanceAdjustment(target, reason, account.type).takeIf { submitted }
    val signLabel = appStringResource(StringKey.MANUAL_ACCOUNTS_CHANGE_SIGN)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            appStringResource(StringKey.MANUAL_ACCOUNTS_CURRENT_BALANCE) + ": " +
                    formatManualAccountBalance(account.currentBalance, account.currency)
        )
        error?.let { AppErrorMessage(appStringResource(it)) }
        OutlinedTextField(
            value = target,
            onValueChange = onTargetChange,
            label = { Text(appStringResource(StringKey.MANUAL_ACCOUNT_TARGET_BALANCE)) },
            prefix = { Text(getCurrencySymbol(account.currency)) },
            leadingIcon = if (account.type == ManualAccountType.CREDIT_CARD) {
                {
                    IconButton(
                        enabled = enabled,
                        modifier = Modifier.semantics { contentDescription = signLabel },
                        onClick = {
                            val value = target.trim()
                            onTargetChange(
                                if (value.startsWith("-")) value.removePrefix("-")
                                else "-" + value.removePrefix("+")
                            )
                        }
                    ) { Text("+/-") }
                }
            } else null,
            enabled = enabled,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = reason,
            onValueChange = onReasonChange,
            enabled = enabled,
            label = { Text(appStringResource(StringKey.MANUAL_ACCOUNT_REASON)) },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
    }
}