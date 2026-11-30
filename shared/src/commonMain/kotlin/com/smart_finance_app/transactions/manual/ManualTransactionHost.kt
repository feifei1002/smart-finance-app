package com.smart_finance_app.transactions.manual

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smart_finance_app.StringKey
import com.smart_finance_app.accounts.manual.ManualAccountResponse
import com.smart_finance_app.accounts.manual.ManualAccountsApi
import com.smart_finance_app.accounts.manual.ManualAccountsResult
import com.smart_finance_app.appStringResource
import com.smart_finance_app.transactions.ImportedTransactionResponse
import com.smart_finance_app.transactions.TransactionUI
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.uuid.Uuid

private enum class FormMode { ADD, EDIT }

private val DraftSaver = listSaver<ManualTransactionDraft, String>(
    save = { listOf(it.type.name, it.amount, it.description, it.category, it.date, it.accountId) },
    restore = {
        ManualTransactionDraft(
            type = ManualTransactionType.entries.firstOrNull { type -> type.name == it[0] }
                ?: ManualTransactionType.EXPENSE,
            amount = it[1],
            description = it[2],
            category = it[3],
            date = it[4],
            accountId = it[5]
        )
    }
)

private val TransactionSaver = listSaver<TransactionUI?, String>(
    save = { transaction ->
        if (transaction == null) emptyList() else listOf(
            transaction.id, transaction.dateLabel, transaction.merchantName,
            transaction.category, transaction.accountName, transaction.amount.toString(),
            transaction.currency, transaction.merchantLogoUrl.orEmpty(),
            transaction.accountId.orEmpty(), transaction.transactionStatus
        )
    },
    restore = { values ->
        if (values.size < 10) null else TransactionUI(
            id = values[0],
            dateLabel = values[1],
            merchantName = values[2],
            category = values[3],
            accountName = values[4],
            amount = values[5].toDoubleOrNull() ?: 0.0,
            currency = values[6],
            merchantLogoUrl = values[7].ifEmpty { null },
            accountId = values[8].ifEmpty { null },
            transactionStatus = values[9]
        )
    }
)

/**
 * Owns the add / edit / delete flows for manual transactions and wraps the Transactions screen.
 *
 * Mirrors the Add Account flow: a popup [Dialog] on wide layouts, a full-screen form on compact
 * layouts. [content] receives callbacks that open the form to add or to edit a transaction.
 *
 * Add (POST, Idempotency-Key):
 * - Uncertain failure (network/server error): the request and its key are kept and the form
 *   stays locked, so Retry resends the exact same request and can't create a duplicate.
 * - Definite rejection (validation, account not found): unlock with a fresh key.
 * - Conflict (key already used with different details): this request was never saved. The user
 *   can check their transactions, then explicitly discard it to edit and save with a fresh key.
 *
 * Edit (PUT) and delete (DELETE) are naturally safe to retry, so the form stays editable after
 * a failure. The list is only changed after the server confirms success.
 */
@Composable
fun ManualTransactionHost(
    authToken: String,
    transactionsApi: ManualTransactionsApi,
    accountsApi: ManualAccountsApi,
    onTransactionCreated: (ImportedTransactionResponse) -> Unit,
    onTransactionUpdated: (ImportedTransactionResponse) -> Unit,
    onTransactionDeleted: (TransactionUI) -> Unit,
    onReloadTransactions: () -> Unit,
    content: @Composable (
        openAddTransaction: () -> Unit,
        openEditTransaction: (TransactionUI) -> Unit
    ) -> Unit
) {
    val scope = rememberCoroutineScope()

    var showForm by rememberSaveable { mutableStateOf(false) }
    var formModeName by rememberSaveable { mutableStateOf(FormMode.ADD.name) }
    val formMode = FormMode.entries.firstOrNull { it.name == formModeName } ?: FormMode.ADD

    // Add flow
    var addDraft by rememberSaveable(stateSaver = DraftSaver) {
        mutableStateOf(ManualTransactionDraft())
    }
    var addSubmitted by rememberSaveable { mutableStateOf(false) }
    var pendingRequestJson by rememberSaveable { mutableStateOf<String?>(null) }
    var createRequestId by rememberSaveable { mutableStateOf(Uuid.random().toString()) }
    var requestConflict by rememberSaveable { mutableStateOf(false) }

    // Edit / delete flow. Kept separate from the add draft so editing never disturbs an
    // unresolved add request.
    var editDraft by rememberSaveable(stateSaver = DraftSaver) {
        mutableStateOf(ManualTransactionDraft())
    }
    var editSubmitted by rememberSaveable { mutableStateOf(false) }
    var editingOriginal by rememberSaveable(stateSaver = TransactionSaver) {
        mutableStateOf<TransactionUI?>(null)
    }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<StringKey?>(null) }
    var accounts by remember { mutableStateOf(emptyList<ManualAccountResponse>()) }
    var accountsLoading by remember { mutableStateOf(false) }
    var accountsError by remember { mutableStateOf<StringKey?>(null) }
    var accountsVersion by remember { mutableStateOf(0) }

    val busy = saving || deleting
    val accountIds = accounts.map { it.id }.toSet()

    suspend fun loadAccounts() {
        val version = ++accountsVersion
        accountsLoading = true
        accountsError = null
        try {
            val loaded = mutableListOf<ManualAccountResponse>()
            var cursor: String? = null
            var pages = 0
            do {
                when (val result = accountsApi.getAccounts(authToken, cursor = cursor)) {
                    is ManualAccountsResult.Success -> {
                        loaded += result.accounts
                        cursor = result.nextCursor
                    }
                    is ManualAccountsResult.Failure -> {
                        if (version == accountsVersion) accountsError = result.message
                        return
                    }
                }
            } while (cursor != null && ++pages < 10)
            if (version != accountsVersion) return
            accounts = loaded.distinctBy { it.id }
            if (formMode == FormMode.ADD && addDraft.accountId.isBlank() &&
                accounts.size == 1 && pendingRequestJson == null
            ) {
                addDraft = addDraft.copy(accountId = accounts.single().id)
            }
        } finally {
            if (version == accountsVersion) accountsLoading = false
        }
    }

    fun openAddForm() {
        if (busy) return
        if (pendingRequestJson == null) {
            addDraft = ManualTransactionDraft()
            addSubmitted = false
            requestConflict = false
            saveError = null
            createRequestId = Uuid.random().toString()
        }
        // With a pending request, the form reopens locked on it (Retry, or the conflict
        // recovery actions), exactly as it was left.
        formModeName = FormMode.ADD.name
        showForm = true
    }

    fun openEditForm(transaction: TransactionUI) {
        if (busy || transaction.accountId == null) return
        editingOriginal = transaction
        editDraft = transaction.toEditDraft()
        editSubmitted = false
        showDeleteConfirm = false
        saveError = null
        formModeName = FormMode.EDIT.name
        showForm = true
    }

    fun closeForm() {
        if (busy) return
        showForm = false
        showDeleteConfirm = false
        if (formMode == FormMode.EDIT) {
            editingOriginal = null
            saveError = null
        }
    }

    // ---- Add ----

    fun viewTransactions() {
        if (busy) return
        showForm = false
        onReloadTransactions()
    }

    fun discardPendingRequest() {
        if (busy || !requestConflict) return
        pendingRequestJson = null
        requestConflict = false
        saveError = null
        addSubmitted = false
        createRequestId = Uuid.random().toString()
    }

    fun saveNewTransaction() {
        if (busy || requestConflict) return
        addSubmitted = true
        val request = pendingRequestJson?.let {
            Json.decodeFromString<CreateManualTransactionRequest>(it)
        } ?: addDraft.toCreateRequestOrNull(accountIds) ?: return
        val requestId = createRequestId
        pendingRequestJson = Json.encodeToString(request)
        saving = true
        saveError = null
        scope.launch {
            try {
                when (val result = transactionsApi.createTransaction(authToken, request, requestId)) {
                    is CreateManualTransactionResult.Success -> {
                        pendingRequestJson = null
                        requestConflict = false
                        showForm = false
                        onTransactionCreated(result.transaction)
                    }
                    CreateManualTransactionResult.Conflict -> {
                        requestConflict = true
                        saveError = StringKey.MANUAL_TRANSACTIONS_CREATE_CONFLICT
                    }
                    is CreateManualTransactionResult.Failure -> {
                        saveError = result.message
                        if (result.message == StringKey.MANUAL_TRANSACTIONS_VALIDATION_ERROR ||
                            result.message == StringKey.MANUAL_TRANSACTIONS_ACCOUNT_NOT_FOUND
                        ) {
                            pendingRequestJson = null
                            createRequestId = Uuid.random().toString()
                        }
                        if (result.message == StringKey.MANUAL_TRANSACTIONS_ACCOUNT_NOT_FOUND) {
                            addDraft = addDraft.copy(accountId = "")
                            loadAccounts()
                        }
                        // Any other failure is uncertain: keep pendingRequestJson and
                        // createRequestId so Retry resends with the original key.
                    }
                }
            } finally {
                saving = false
            }
        }
    }

    // ---- Edit ----

    fun saveChanges() {
        if (busy) return
        val original = editingOriginal ?: return
        editSubmitted = true
        val request = editDraft.toCreateRequestOrNull(accountIds) ?: return
        // Nothing changed: close without a request.
        if (original.toEditDraft().toCreateRequestOrNull(accountIds) == request) {
            closeForm()
            return
        }
        saving = true
        saveError = null
        scope.launch {
            try {
                when (val result =
                    transactionsApi.updateTransaction(authToken, original.id, request)
                ) {
                    is UpdateManualTransactionResult.Success -> {
                        showForm = false
                        editingOriginal = null
                        onTransactionUpdated(result.transaction)
                    }
                    UpdateManualTransactionResult.TransactionNotFound -> {
                        // Deleted elsewhere: say so and refresh the list so it disappears.
                        saveError = StringKey.MANUAL_TRANSACTIONS_NOT_FOUND
                        onReloadTransactions()
                    }
                    UpdateManualTransactionResult.AccountNotFound -> {
                        saveError = StringKey.MANUAL_TRANSACTIONS_ACCOUNT_NOT_FOUND
                        editDraft = editDraft.copy(accountId = "")
                        loadAccounts()
                    }
                    is UpdateManualTransactionResult.Failure -> {
                        // Nothing changed on the server's side as far as the UI shows: the list
                        // and balances stay as they were, and the user can retry.
                        saveError = result.message
                    }
                }
            } finally {
                saving = false
            }
        }
    }

    // ---- Delete ----

    fun requestDelete() {
        if (!busy && editingOriginal != null) showDeleteConfirm = true
    }

    fun confirmDelete() {
        val original = editingOriginal ?: return
        if (busy) return
        showDeleteConfirm = false
        deleting = true
        saveError = null
        scope.launch {
            try {
                when (val result = transactionsApi.deleteTransaction(authToken, original.id)) {
                    DeleteManualTransactionResult.Success -> {
                        showForm = false
                        editingOriginal = null
                        onTransactionDeleted(original)
                    }
                    is DeleteManualTransactionResult.Failure -> {
                        saveError = result.message
                    }
                }
            } finally {
                deleting = false
            }
        }
    }

    LaunchedEffect(showForm, authToken) {
        if (showForm && authToken.isNotBlank()) loadAccounts()
    }

    // An edit form restored without its transaction can't be saved; close it.
    LaunchedEffect(showForm, formModeName, editingOriginal) {
        if (showForm && formMode == FormMode.EDIT && editingOriginal == null) showForm = false
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 700.dp
        val formContent: @Composable (Modifier) -> Unit = { modifier ->
            when (formMode) {
                FormMode.ADD -> ManualTransactionForm(
                    draft = addDraft,
                    onDraftChange = {
                        if (busy || pendingRequestJson != null) return@ManualTransactionForm
                        addDraft = it
                        saveError = null
                    },
                    accounts = accounts,
                    accountsLoading = accountsLoading,
                    accountsError = accountsError,
                    onRetryAccounts = { scope.launch { loadAccounts() } },
                    showValidationErrors = addSubmitted,
                    isSaving = saving,
                    retryPending = pendingRequestJson != null,
                    requestConflict = requestConflict,
                    serverError = saveError
                        ?: StringKey.MANUAL_TRANSACTIONS_CREATE_CONFLICT.takeIf { requestConflict },
                    compact = compact,
                    onCancel = ::closeForm,
                    onSave = ::saveNewTransaction,
                    onViewTransactions = ::viewTransactions,
                    onDiscardPending = ::discardPendingRequest,
                    modifier = modifier
                )

                FormMode.EDIT -> ManualTransactionForm(
                    draft = editDraft,
                    onDraftChange = {
                        if (busy) return@ManualTransactionForm
                        editDraft = it
                        saveError = null
                    },
                    accounts = accounts,
                    accountsLoading = accountsLoading,
                    accountsError = accountsError,
                    onRetryAccounts = { scope.launch { loadAccounts() } },
                    showValidationErrors = editSubmitted,
                    isSaving = saving,
                    serverError = saveError,
                    compact = compact,
                    onCancel = ::closeForm,
                    onSave = ::saveChanges,
                    modifier = modifier,
                    isEditing = true,
                    summary = editingOriginal,
                    onDelete = ::requestDelete,
                    isDeleting = deleting
                )
            }
        }

        if (compact && showForm) {
            formContent(
                Modifier.fillMaxSize().imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            )
        } else {
            content(::openAddForm, ::openEditForm)

            if (showForm) {
                val maximumFormHeight = (maxHeight - 48.dp).coerceAtLeast(120.dp)
                Dialog(
                    onDismissRequest = ::closeForm,
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        modifier = Modifier.padding(24.dp)
                            .widthIn(max = 520.dp).fillMaxWidth()
                            .heightIn(max = maximumFormHeight),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        formContent(
                            Modifier.verticalScroll(rememberScrollState()).padding(24.dp)
                        )
                    }
                }
            }
        }

        if (showDeleteConfirm && showForm && formMode == FormMode.EDIT) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = {
                    Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_DELETE_CONFIRM_TITLE))
                },
                text = {
                    Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_DELETE_CONFIRM_BODY))
                },
                confirmButton = {
                    TextButton(onClick = ::confirmDelete) {
                        Text(
                            appStringResource(StringKey.MANUAL_TRANSACTIONS_DELETE_CONFIRM),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                dismissButton = {
                    // Cancelling leaves the transaction untouched.
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text(appStringResource(StringKey.COMMON_CANCEL))
                    }
                }
            )
        }
    }
}