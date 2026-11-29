package com.smart_finance_app.accounts.manual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smart_finance_app.AppErrorMessage
import com.smart_finance_app.StringKey
import com.smart_finance_app.appStringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualAccountEditForm(
    account: ManualAccountResponse,
    name: String,
    type: ManualAccountType,
    onNameChange: (String) -> Unit,
    onTypeChange: (ManualAccountType) -> Unit,
    enabled: Boolean,
    submitted: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    val error = validateManualAccountEdit(name, type, account).takeIf { submitted }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        error?.let { AppErrorMessage(appStringResource(it)) }
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            enabled = enabled,
            singleLine = true,
            label = { Text(appStringResource(StringKey.MANUAL_ACCOUNTS_NAME)) },
            modifier = Modifier.fillMaxWidth()
        )
        ExposedDropdownMenuBox(
            expanded = expanded && enabled,
            onExpandedChange = { if (enabled) expanded = it }
        ) {
            OutlinedTextField(
                value = appStringResource(type.labelKey),
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                label = { Text(appStringResource(StringKey.MANUAL_ACCOUNTS_TYPE)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded && enabled) },
                modifier = Modifier.fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
            )
            ExposedDropdownMenu(
                expanded = expanded && enabled,
                onDismissRequest = { expanded = false }
            ) {
                ManualAccountType.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(appStringResource(option.labelKey)) },
                        enabled = enabled,
                        onClick = { onTypeChange(option); expanded = false }
                    )
                }
            }
        }
        Text(appStringResource(StringKey.MANUAL_ACCOUNTS_CURRENCY) + ": " + account.currency)
        Text(
            appStringResource(StringKey.MANUAL_ACCOUNTS_STARTING_BALANCE) + ": " +
                    formatManualAccountBalance(account.startingBalance, account.currency)
        )
    }
}