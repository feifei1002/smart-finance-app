package com.smart_finance_app.transactions.manual

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.smart_finance_app.AppErrorMessage
import com.smart_finance_app.AppPageHeader
import com.smart_finance_app.StringKey
import com.smart_finance_app.accounts.manual.ManualAccountResponse
import com.smart_finance_app.appStringResource
import com.smart_finance_app.currency.getCurrencySymbol
import com.smart_finance_app.localiseCategory
import com.smart_finance_app.transactions.TransactionUI
import com.smart_finance_app.transactions.accountLabel
import com.smart_finance_app.transactions.formatAmount
import org.jetbrains.compose.resources.painterResource
import smart_finance_app.shared.generated.resources.Res
import smart_finance_app.shared.generated.resources.calendar_month

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualTransactionForm(
    draft: ManualTransactionDraft,
    onDraftChange: (ManualTransactionDraft) -> Unit,
    accounts: List<ManualAccountResponse>,
    accountsLoading: Boolean,
    accountsError: StringKey?,
    onRetryAccounts: () -> Unit,
    showValidationErrors: Boolean,
    isSaving: Boolean,
    serverError: StringKey?,
    compact: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    retryPending: Boolean = false,
    requestConflict: Boolean = false,
    onViewTransactions: () -> Unit = {},
    onDiscardPending: () -> Unit = {},
    /** Edit mode: changes the title and Save label, and shows [summary] and Delete. */
    isEditing: Boolean = false,
    /** The saved version of the transaction being edited, shown above the form. */
    summary: TransactionUI? = null,
    onDelete: (() -> Unit)? = null,
    isDeleting: Boolean = false
) {
    val accountIds = accounts.map { it.id }.toSet()
    val validation = validateManualTransaction(draft, accountIds)
    val busy = isSaving || isDeleting
    val canEdit = !busy && !retryPending
    val selectedAccount = accounts.firstOrNull { it.id == draft.accountId }
    val noAccounts = !accountsLoading && accountsError == null && accounts.isEmpty()

    var categoryExpanded by remember { mutableStateOf(false) }
    var accountExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    fun <T> T?.ifShown(): T? = takeIf { showValidationErrors }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AppPageHeader(
            title = appStringResource(
                if (isEditing) StringKey.MANUAL_TRANSACTIONS_EDIT
                else StringKey.MANUAL_TRANSACTIONS_ADD
            ),
            compact = compact,
            onBack = if (compact && !busy) onCancel else null
        )
        summary?.let { TransactionSummaryCard(it) }
        serverError?.let { AppErrorMessage(appStringResource(it)) }

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val types = listOf(ManualTransactionType.EXPENSE, ManualTransactionType.INCOME)
            types.forEachIndexed { index, type ->
                SegmentedButton(
                    selected = draft.type == type,
                    enabled = canEdit,
                    onClick = {
                        if (draft.type != type) {
                            onDraftChange(
                                draft.copy(
                                    type = type,
                                    category = draft.category.takeIf { it in type.categories }
                                        ?: ""
                                )
                            )
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size)
                ) { Text(appStringResource(type.labelKey)) }
            }
        }

        val amountError = validation.amountError.ifShown()
        OutlinedTextField(
            value = draft.amount,
            onValueChange = { onDraftChange(draft.copy(amount = it)) },
            label = { Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_AMOUNT)) },
            prefix = selectedAccount?.let { account ->
                { Text(getCurrencySymbol(account.currency)) }
            },
            placeholder = { Text("0.00") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            enabled = canEdit,
            isError = amountError != null,
            supportingText = amountError?.let { key -> { Text(appStringResource(key)) } },
            modifier = Modifier.fillMaxWidth()
        )

        val descriptionError = validation.descriptionError.ifShown()
        OutlinedTextField(
            value = draft.description,
            onValueChange = { onDraftChange(draft.copy(description = it)) },
            label = { Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_DESCRIPTION)) },
            singleLine = true,
            enabled = canEdit,
            isError = descriptionError != null,
            supportingText = descriptionError?.let { key -> { Text(appStringResource(key)) } },
            modifier = Modifier.fillMaxWidth()
        )

        val categoryError = validation.categoryError.ifShown()
        ExposedDropdownMenuBox(
            expanded = categoryExpanded && canEdit,
            onExpandedChange = { if (canEdit) categoryExpanded = it }
        ) {
            OutlinedTextField(
                value = draft.category.takeIf { it.isNotEmpty() }?.let { localiseCategory(it) }
                    ?: "",
                onValueChange = {},
                readOnly = true,
                enabled = canEdit,
                isError = categoryError != null,
                label = { Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_CATEGORY)) },
                supportingText = categoryError?.let { key -> { Text(appStringResource(key)) } },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                modifier = Modifier.fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, canEdit)
            )
            ExposedDropdownMenu(
                expanded = categoryExpanded && canEdit,
                onDismissRequest = { categoryExpanded = false }
            ) {
                draft.type.categories.forEach { category ->
                    DropdownMenuItem(
                        text = { Text(localiseCategory(category)) },
                        onClick = {
                            onDraftChange(draft.copy(category = category))
                            categoryExpanded = false
                        },
                        enabled = canEdit
                    )
                }
            }
        }

        val dateError = validation.dateError.ifShown()
        Box(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = draft.date,
                onValueChange = {},
                readOnly = true,
                enabled = canEdit,
                isError = dateError != null,
                label = { Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_DATE)) },
                supportingText = dateError?.let { key -> { Text(appStringResource(key)) } },
                trailingIcon = {
                    Icon(painterResource(Res.drawable.calendar_month), contentDescription = null)
                },
                modifier = Modifier.fillMaxWidth()
            )
            Box(
                Modifier.matchParentSize()
                    .clickable(
                        enabled = canEdit,
                        onClickLabel = appStringResource(StringKey.MANUAL_TRANSACTIONS_PICK_DATE)
                    ) { showDatePicker = true }
            )
        }

        val accountError = validation.accountError.ifShown()
        when {
            accountsLoading && accounts.isEmpty() -> Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(
                    appStringResource(StringKey.MANUAL_TRANSACTIONS_ACCOUNTS_LOADING),
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            accountsError != null && accounts.isEmpty() -> Column {
                AppErrorMessage(appStringResource(accountsError))
                TextButton(onClick = onRetryAccounts) {
                    Text(appStringResource(StringKey.COMMON_RETRY))
                }
            }

            noAccounts -> Text(
                appStringResource(StringKey.MANUAL_TRANSACTIONS_NO_ACCOUNTS),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )

            else -> ExposedDropdownMenuBox(
                expanded = accountExpanded && canEdit,
                onExpandedChange = { if (canEdit) accountExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedAccount?.let { "${it.name} (${it.currency})" } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    enabled = canEdit,
                    isError = accountError != null,
                    label = { Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_ACCOUNT)) },
                    supportingText = accountError?.let { key -> { Text(appStringResource(key)) } },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(accountExpanded) },
                    modifier = Modifier.fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, canEdit)
                )
                ExposedDropdownMenu(
                    expanded = accountExpanded && canEdit,
                    onDismissRequest = { accountExpanded = false }
                ) {
                    accounts.forEach { account ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(account.name)
                                    Text(
                                        appStringResource(account.type.labelKey) +
                                                " | " + account.currency,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = {
                                onDraftChange(draft.copy(accountId = account.id))
                                accountExpanded = false
                            },
                            enabled = canEdit
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (requestConflict) {
                Button(
                    onClick = onViewTransactions,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_VIEW_TRANSACTIONS)) }
                OutlinedButton(
                    onClick = onDiscardPending,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_DISCARD_REQUEST)) }
            } else {
                Button(
                    onClick = onSave,
                    enabled = !busy && !noAccounts,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            appStringResource(
                                when {
                                    retryPending -> StringKey.COMMON_RETRY
                                    isEditing -> StringKey.MANUAL_TRANSACTIONS_SAVE_CHANGES
                                    else -> StringKey.MANUAL_TRANSACTIONS_SAVE
                                }
                            )
                        )
                    }
                }
            }
            if (onDelete != null) {
                OutlinedButton(
                    onClick = onDelete,
                    enabled = !busy,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    if (isDeleting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.error,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_DELETE))
                    }
                }
            }
            OutlinedButton(
                onClick = onCancel,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text(appStringResource(StringKey.COMMON_CANCEL)) }
        }
    }

    if (showDatePicker) {
        val today = todayIsoDate()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = isoDateToPickerMillis(draft.date),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    pickerMillisToIsoDate(utcTimeMillis) <= today
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        onDraftChange(draft.copy(date = pickerMillisToIsoDate(it)))
                    }
                    showDatePicker = false
                }) { Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_DATE_OK)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(appStringResource(StringKey.COMMON_CANCEL))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

/** Highlighted card showing the saved transaction, matching the staging edit dialog. */
@Composable
private fun TransactionSummaryCard(transaction: TransactionUI) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = transaction.merchantName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = formatAmount(transaction.amount, transaction.currency),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (transaction.amount >= 0) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Text(
            text = "${transaction.dateLabel} • ${localiseCategory(transaction.category)}" +
                    " • ${accountLabel(transaction)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ReadOnlyTransactionDetails(
    transaction: TransactionUI,
    compact: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AppPageHeader(
            title = appStringResource(StringKey.MANUAL_TRANSACTIONS_DETAILS),
            compact = compact,
            onBack = if (compact) onClose else null
        )
        TransactionSummaryCard(transaction)
        Text(
            text = appStringResource(StringKey.MANUAL_TRANSACTIONS_READ_ONLY),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_CLOSE)) }
    }
}