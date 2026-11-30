package com.smart_finance_app.accounts.manual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smart_finance_app.AppErrorMessage
import com.smart_finance_app.AppPageHeader
import com.smart_finance_app.StringKey
import com.smart_finance_app.appStringResource
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlin.time.Instant
import kotlin.uuid.Uuid

@Composable
fun ManualAccountDetailsScreen(
    accountId: String,
    authToken: String,
    api: ManualAccountManagementApi,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onAccountChanged: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var details by remember { mutableStateOf<ManualAccountDetailsResponse?>(null) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<StringKey?>(null) }
    var readVersion by remember { mutableStateOf(0) }
    var history by remember { mutableStateOf(emptyList<ManualBalanceAdjustmentResponse>()) }
    var nextCursor by remember { mutableStateOf<String?>(null) }
    var historyLoading by remember { mutableStateOf(false) }
    var historyLoaded by remember { mutableStateOf(false) }
    var historyError by remember { mutableStateOf<StringKey?>(null) }
    var historyVersion by remember { mutableStateOf(0) }
    var historyAppend by remember { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var typeName by rememberSaveable { mutableStateOf(ManualAccountType.BANK_ACCOUNT.name) }
    var target by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var formVersion by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var pendingJson by rememberSaveable { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<StringKey?>(null) }
    var notice by remember { mutableStateOf<StringKey?>(null) }
    var saving by remember { mutableStateOf(false) }
    val pending = pendingJson?.let { Json.decodeFromString<PendingManualAccountAction>(it) }

    suspend fun loadHistory(append: Boolean = false) {
        if (append && historyLoading) return
        val cursor = if (append) nextCursor ?: return else null
        val version = ++historyVersion
        historyLoading = true
        historyAppend = append
        historyError = null
        try {
            when (val result = api.getAdjustments(authToken, accountId, cursor)) {
                is ManualAccountManagementResult.Success -> if (version == historyVersion) {
                    history = if (append) (history + result.value.adjustments).distinctBy { it.id }
                    else result.value.adjustments
                    nextCursor = result.value.nextCursor
                    historyLoaded = true
                }
                is ManualAccountManagementResult.Failure -> if (version == historyVersion) {
                    historyError = result.message
                }
            }
        } finally {
            if (version == historyVersion) historyLoading = false
        }
    }

    suspend fun loadDetails(allowWhileSaving: Boolean = false) {
        if (saving && !allowWhileSaving) return
        val version = ++readVersion
        loading = true
        loadError = null
        try {
            when (val result = api.getDetails(authToken, accountId)) {
                is ManualAccountManagementResult.Success -> if (version == readVersion) {
                    details = result.value
                }
                is ManualAccountManagementResult.Failure -> if (version == readVersion) {
                    loadError = result.message
                }
            }
        } finally {
            if (version == readVersion) loading = false
        }
    }

    fun closeForm() { if (!saving) mode = null }

    fun openForm(action: ManualAccountAction) {
        if (saving || loading || loadError != null) return
        val current = details ?: return
        if (pending != null) {
            mode = pending.action.name
            return
        }
        name = current.account.name
        typeName = current.account.type.name
        target = current.account.currentBalance
        reason = ""
        formVersion = current.version
        submitted = false
        actionError = null
        notice = null
        mode = action.name
    }

    fun saveAction() {
        if (saving || loading) return
        val action = mode?.let { ManualAccountAction.valueOf(it) } ?: pending?.action ?: return
        submitted = true
        val attempt = pending ?: run {
            val current = details ?: return
            val selectedType = ManualAccountType.entries.firstOrNull { it.name == typeName }
                ?: current.account.type
            val payload = when (action) {
                ManualAccountAction.EDIT -> {
                    if (validateManualAccountEdit(name, selectedType, current.account) != null) return
                    Json.encodeToString(UpdateManualAccountRequest(name.trim(), selectedType, formVersion))
                }
                ManualAccountAction.ADJUST -> {
                    if (validateManualBalanceAdjustment(target, reason, current.account.type) != null) return
                    Json.encodeToString(
                        AdjustManualAccountBalanceRequest(
                            manualMoneyToDecimal(requireNotNull(parseManualMoney(target))),
                            reason.trim().ifEmpty { null },
                            formVersion
                        )
                    )
                }
                ManualAccountAction.DELETE -> null
            }
            PendingManualAccountAction(action, Uuid.random().toString(), payload, formVersion)
        }
        pendingJson = Json.encodeToString(attempt)
        saving = true
        actionError = null
        readVersion++
        scope.launch {
            try {
                if (attempt.action == ManualAccountAction.DELETE) {
                    when (val result = api.delete(authToken, accountId, attempt.version, attempt.requestId)) {
                        is ManualAccountManagementResult.Success -> {
                            if (result.value.deleted) {
                                pendingJson = null
                                mode = null
                                onDeleted()
                            } else {
                                actionError = StringKey.MANUAL_ACCOUNT_ACTION_ERROR
                            }
                        }
                        is ManualAccountManagementResult.Failure -> {
                            actionError = result.message
                            if (!result.uncertain && (pending == null ||
                                        result.message == StringKey.MANUAL_ACCOUNT_CHANGED ||
                                        result.message == StringKey.MANUAL_ACCOUNTS_VALIDATION_ERROR)) {
                                pendingJson = null
                            }
                            if (result.message == StringKey.MANUAL_ACCOUNT_CHANGED) mode = null
                        }
                    }
                } else {
                    val payload = requireNotNull(attempt.payload)
                    val result = if (attempt.action == ManualAccountAction.EDIT) {
                        api.update(authToken, accountId, payload, attempt.requestId)
                    } else {
                        api.adjust(authToken, accountId, payload, attempt.requestId)
                    }
                    when (result) {
                        is ManualAccountManagementResult.Success -> {
                            val knownVersion = details?.version?.toLongOrNull()
                            val returnedVersion = result.value.version.toLongOrNull()
                            if (returnedVersion != null &&
                                (knownVersion == null || returnedVersion >= knownVersion)) {
                                details = result.value
                            }
                            pendingJson = null
                            mode = null
                            notice = if (attempt.action == ManualAccountAction.ADJUST)
                                StringKey.MANUAL_ACCOUNT_BALANCE_UPDATED else StringKey.MANUAL_ACCOUNT_UPDATED
                            if (attempt.action == ManualAccountAction.EDIT) onAccountChanged()
                            loadDetails(allowWhileSaving = true)
                            scope.launch { loadHistory() }
                        }
                        is ManualAccountManagementResult.Failure -> {
                            actionError = result.message
                            if (!result.uncertain && (pending == null ||
                                        result.message == StringKey.MANUAL_ACCOUNT_CHANGED ||
                                        result.message == StringKey.MANUAL_ACCOUNTS_VALIDATION_ERROR)) {
                                pendingJson = null
                            }
                            if (result.message == StringKey.MANUAL_ACCOUNT_CHANGED) mode = null
                        }
                    }
                }
            } finally {
                saving = false
            }
        }
    }

    LaunchedEffect(accountId, authToken) {
        if (authToken.isNotBlank()) {
            loadDetails()
            if (details != null) loadHistory()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 700.dp
        val form: @Composable (Modifier) -> Unit = { modifier ->
            val current = details
            val action = mode?.let { ManualAccountAction.valueOf(it) }
            if (current != null && action != null) {
                val canEdit = !saving && pending == null
                val title = when (action) {
                    ManualAccountAction.EDIT -> StringKey.MANUAL_ACCOUNT_EDIT
                    ManualAccountAction.ADJUST -> StringKey.MANUAL_ACCOUNT_ADJUST
                    ManualAccountAction.DELETE -> StringKey.MANUAL_ACCOUNT_DELETE
                }
                Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AppPageHeader(
                        title = appStringResource(title), compact = compact,
                        onBack = if (
                            compact &&
                            action != ManualAccountAction.DELETE &&
                            !saving
                        ) ::closeForm else null
                    )
                    actionError?.let { AppErrorMessage(appStringResource(it)) }
                    if (pending != null && !saving) Text(appStringResource(StringKey.MANUAL_ACCOUNT_RETRY_NOTICE))
                    when (action) {
                        ManualAccountAction.EDIT -> ManualAccountEditForm(
                            account = current.account, name = name,
                            type = ManualAccountType.entries.firstOrNull { it.name == typeName }
                                ?: current.account.type,
                            onNameChange = { if (canEdit) name = it },
                            onTypeChange = { if (canEdit) typeName = it.name },
                            enabled = canEdit, submitted = submitted
                        )
                        ManualAccountAction.ADJUST -> ManualBalanceAdjustmentForm(
                            account = current.account, target = target, reason = reason,
                            onTargetChange = { if (canEdit) target = it },
                            onReasonChange = { if (canEdit) reason = it },
                            enabled = canEdit, submitted = submitted
                        )
                        ManualAccountAction.DELETE -> {
                            Text(current.account.name, style = MaterialTheme.typography.headlineSmall)
                            Text(appStringResource(StringKey.MANUAL_ACCOUNT_DELETE_CONFIRMATION))
                        }
                    }
                    Button(
                        onClick = ::saveAction, enabled = !saving && !loading,
                        colors = if (action == ManualAccountAction.DELETE) ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ) else ButtonDefaults.buttonColors(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        if (saving) CircularProgressIndicator(
                            color = if (action == ManualAccountAction.DELETE) MaterialTheme.colorScheme.onError
                            else MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp), strokeWidth = 2.dp
                        ) else Text(appStringResource(
                            if (pending != null) StringKey.COMMON_RETRY
                            else if (action == ManualAccountAction.DELETE) StringKey.MANUAL_ACCOUNT_DELETE
                            else StringKey.MANUAL_ACCOUNT_CONFIRM
                        ))
                    }
                    OutlinedButton(
                        onClick = ::closeForm, enabled = !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(appStringResource(
                        if (pending != null) StringKey.COMMON_BACK else StringKey.COMMON_CANCEL
                    )) }
                }
            }
        }
        if (
            compact &&
            mode != null &&
            mode != ManualAccountAction.DELETE.name &&
            details != null
        ) {
            form(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp))
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = if (compact) 20.dp else 40.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AppPageHeader(
                    title = details?.account?.name ?: appStringResource(StringKey.MANUAL_ACCOUNT_DETAILS),
                    compact = compact, onBack = if (saving) null else onBack
                )
                if (loading) CircularProgressIndicator()
                loadError?.let { AppErrorMessage(appStringResource(it)) }
                if (mode == null) actionError?.let { AppErrorMessage(appStringResource(it)) }
                notice?.let { Text(appStringResource(it)) }
                if (loadError != null || actionError == StringKey.MANUAL_ACCOUNT_CHANGED) {
                    TextButton(
                        enabled = !saving && !loading,
                        onClick = {
                            scope.launch {
                                loadDetails()
                                if (loadError == null && details != null) {
                                    actionError = null
                                    if (!historyLoaded) {
                                        loadHistory()
                                    }
                                }
                            }
                        }
                    ) {
                        Text(appStringResource(StringKey.MANUAL_ACCOUNT_RELOAD))
                    }
                }
                if (pending != null && (mode == null || details == null)) {
                    Text(appStringResource(StringKey.MANUAL_ACCOUNT_RETRY_NOTICE))
                    Button(enabled = !saving && !loading, onClick = {
                        if (details == null) saveAction() else mode = pending.action.name
                    }) { Text(appStringResource(StringKey.MANUAL_ACCOUNT_RESUME)) }
                }
                details?.let { current ->
                    Text(appStringResource(current.account.type.labelKey) + " | " + current.account.currency)
                    Text(appStringResource(StringKey.MANUAL_ACCOUNTS_CURRENT_BALANCE))
                    Text(
                        formatManualAccountBalance(current.account.currentBalance, current.account.currency),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    val actionsEnabled = !saving && !loading && loadError == null && pending == null &&
                            actionError != StringKey.MANUAL_ACCOUNT_CHANGED
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            enabled = actionsEnabled,
                            onClick = { openForm(ManualAccountAction.EDIT) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(appStringResource(StringKey.MANUAL_ACCOUNT_EDIT))
                        }

                        OutlinedButton(
                            enabled = actionsEnabled,
                            onClick = { openForm(ManualAccountAction.ADJUST) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(appStringResource(StringKey.MANUAL_ACCOUNT_ADJUST))
                        }
                    }
                    HorizontalDivider()
                    Text(appStringResource(StringKey.MANUAL_ACCOUNT_HISTORY), style = MaterialTheme.typography.titleMedium)
                    if (historyLoading) CircularProgressIndicator()
                    if (historyLoaded && !historyLoading && historyError == null && history.isEmpty()) {
                        Text(appStringResource(StringKey.MANUAL_ACCOUNT_HISTORY_EMPTY))
                    }
                    history.forEach { adjustment ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    adjustmentDateLabel(adjustment.createdAt), modifier = Modifier.weight(1f),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                val amountLabel = formatManualAccountBalance(adjustment.amount, current.account.currency)
                                Text(
                                    if (adjustment.amount.startsWith("-")) amountLabel else "+$amountLabel",
                                    modifier = Modifier.weight(1f), maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End
                                )
                            }
                            Text(
                                formatManualAccountBalance(adjustment.balanceBefore, current.account.currency) +
                                        " -> " + formatManualAccountBalance(adjustment.balanceAfter, current.account.currency),
                                style = MaterialTheme.typography.bodySmall
                            )
                            adjustment.reason?.takeIf { it.isNotBlank() }?.let { Text(it) }
                            HorizontalDivider()
                        }
                    }
                    historyError?.let {
                        AppErrorMessage(appStringResource(it))
                        TextButton(enabled = !historyLoading && !saving, onClick = {
                            scope.launch { loadHistory(historyAppend) }
                        }) { Text(appStringResource(StringKey.COMMON_RETRY)) }
                    }
                    if (nextCursor != null && historyError == null) {
                        TextButton(enabled = !historyLoading && !saving, onClick = {
                            scope.launch { loadHistory(append = true) }
                        }) { Text(appStringResource(StringKey.MANUAL_ACCOUNTS_LOAD_MORE)) }
                    }

                    TextButton(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        enabled = actionsEnabled, onClick = { openForm(ManualAccountAction.DELETE) },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text(appStringResource(StringKey.MANUAL_ACCOUNT_DELETE)) }
                }
            }
            if (mode != null && details != null) {
                Dialog(
                    onDismissRequest = ::closeForm,
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        modifier = Modifier.padding(24.dp).widthIn(max = 520.dp).fillMaxWidth()
                            .heightIn(max = (maxHeight - 48.dp).coerceAtLeast(120.dp)),
                        shape = RoundedCornerShape(8.dp)
                    ) { form(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) }
                }
            }
        }
    }
}

private fun adjustmentDateLabel(value: String): String = try {
    val local = Instant.parse(value).toLocalDateTime(TimeZone.currentSystemDefault())
    "${local.date} ${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
} catch (_: IllegalArgumentException) {
    value
}