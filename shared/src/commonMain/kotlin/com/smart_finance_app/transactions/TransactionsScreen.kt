package com.smart_finance_app.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.smart_finance_app.AppErrorMessage
import com.smart_finance_app.AppPageHeader
import org.jetbrains.compose.resources.painterResource
import smart_finance_app.shared.generated.resources.Res
import smart_finance_app.shared.generated.resources.edit
import smart_finance_app.shared.generated.resources.search
import com.smart_finance_app.StringKey
import com.smart_finance_app.appStringResource
import com.smart_finance_app.config.AppFeatures
import kotlin.math.ceil
import com.smart_finance_app.localiseCategory
import kotlinx.coroutines.launch
import smart_finance_app.shared.generated.resources.sync
import androidx.compose.material3.Button
import smart_finance_app.shared.generated.resources.add
import com.smart_finance_app.currency.getCurrencySymbol
import smart_finance_app.shared.generated.resources.close

data class TransactionUI(
    val id: String,
    val dateLabel: String,
    val merchantName: String,
    val category: String,
    val accountName: String,
    val amount: Double,
    val currency: String,
    val merchantLogoUrl: String? = null,
    val accountId: String? = null,
    val transactionStatus: String = "settled",
    val accountDeleted: Boolean = false
)
enum class TransactionNoticeKind { CREATED, UPDATED, DELETED }
data class TransactionNotice(
    val transaction: TransactionUI,
    val filterChanged: Boolean,
    val kind: TransactionNoticeKind = TransactionNoticeKind.CREATED
)

@Composable
private fun themedFilterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurface,
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
fun TransactionsScreen(
    transactions: List<TransactionUI>,
    isLoading: Boolean = false,
    isSyncing: Boolean = false,
    errorMessage: String? = null,
    syncMessage: String? = null,
    onSyncTransactions: () -> Unit = {},
    currentPage: Int = 0,
    totalCount: Int = 0,
    pageSize: Int = 25,
    hasMore: Boolean = false,
    selectedFilter: String = "All",
    onFilterSelected: (String) -> Unit = {},
    onLoadNextPage: () -> Unit = {},
    onPageSelected: (Int) -> Unit = {},
    isUpdatingCategory: Boolean = false,
    categoryUpdateError: String? = null,
    onUpdateCategory: suspend (String, String) -> Boolean = { _, _ -> false },
    onDismissCategoryUpdateError: () -> Unit = {},
    onAddTransaction: (() -> Unit)? = null,
    canEditCategory: Boolean = true,
    transactionNotice: TransactionNotice? = null,
    onDismissTransactionNotice: () -> Unit = {},
    onEditTransaction: ((TransactionUI) -> Unit)? = null,
    showAddFirstTransactionState: Boolean = false,
) {

    var editingTransaction by remember { mutableStateOf<TransactionUI?>(null) }

    val scope = rememberCoroutineScope()

    val highlightedTransactionId = transactionNotice
        ?.takeIf { it.kind != TransactionNoticeKind.DELETED }
        ?.transaction?.id

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxWidth < 700.dp

        when {
            compact -> {
                MobileTransactionsList(
                    transactions = transactions,
                    isLoading = isLoading,
                    isSyncing = isSyncing,
                    errorMessage = errorMessage,
                    syncMessage = syncMessage,
                    onSyncTransactions = onSyncTransactions,
                    hasMore = hasMore,
                    selectedFilter = selectedFilter,
                    onFilterSelected = onFilterSelected,
                    onLoadNextPage = onLoadNextPage,
                    onAddTransaction = onAddTransaction,
                    transactionNotice = transactionNotice,
                    onDismissTransactionNotice = onDismissTransactionNotice,
                    showAddFirstTransactionState = showAddFirstTransactionState,
                    highlightedTransactionId = highlightedTransactionId,
                    onEditCategory = onEditTransaction ?: if (canEditCategory) {
                        { transaction: TransactionUI ->
                            onDismissCategoryUpdateError()
                            editingTransaction = transaction
                        }
                    } else null
                )
            }
            else -> {
                DesktopTransactionsTable(
                    transactions = transactions,
                    isLoading = isLoading,
                    isSyncing = isSyncing,
                    errorMessage = errorMessage,
                    syncMessage = syncMessage,
                    onSyncTransactions = onSyncTransactions,
                    currentPage = currentPage,
                    totalCount = totalCount,
                    pageSize = pageSize,
                    selectedFilter = selectedFilter,
                    onFilterSelected = onFilterSelected,
                    onPageSelected = onPageSelected,
                    onAddTransaction = onAddTransaction,
                    transactionNotice = transactionNotice,
                    onDismissTransactionNotice = onDismissTransactionNotice,
                    showAddFirstTransactionState = showAddFirstTransactionState,
                    highlightedTransactionId = highlightedTransactionId,
                    onEditCategory = onEditTransaction ?: if (canEditCategory) {
                        { transaction: TransactionUI ->
                            editingTransaction = transaction
                        }
                    } else null
                )
            }
        }

        editingTransaction?.let { transaction ->
            EditTransactionCategoryDialog(
                transaction = transaction,
                isSaving = isUpdatingCategory,
                errorMessage = categoryUpdateError,
                onDismiss = {
                    editingTransaction = null
                    onDismissCategoryUpdateError()
                },
                onCategorySelected = { category ->
                    scope.launch {
                        val success = onUpdateCategory(transaction.id, category)

                        if (success) {
                            editingTransaction = null
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun MobileTransactionsList(
    transactions: List<TransactionUI>,
    isLoading: Boolean = false,
    isSyncing: Boolean = false,
    errorMessage: String? = null,
    syncMessage: String? = null,
    onSyncTransactions: () -> Unit = {},
    hasMore: Boolean = false,
    selectedFilter: String = "All",
    onFilterSelected: (String) -> Unit = {},
    onLoadNextPage: () -> Unit = {},
    onAddTransaction: (() -> Unit)? = null,
    transactionNotice: TransactionNotice? = null,
    onDismissTransactionNotice: () -> Unit = {},
    showAddFirstTransactionState: Boolean = false,
    highlightedTransactionId: String? = null,
    onEditCategory: ((TransactionUI) -> Unit)?
) {
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var lastRequestedPage by remember { mutableStateOf(-1) }

    val listState = rememberLazyListState()

    val filterAllLabel      = appStringResource(StringKey.TRANSACTIONS_FILTER_ALL)
    val filterIncomeLabel   = appStringResource(StringKey.TRANSACTIONS_FILTER_INCOME)
    val filterExpensesLabel = appStringResource(StringKey.TRANSACTIONS_FILTER_EXPENSES)
    val emptyLabel          = appStringResource(StringKey.TRANSACTIONS_EMPTY)
    val loadingLabel        = appStringResource(StringKey.TRANSACTIONS_LOADING)
    val searchPlaceholder   = appStringResource(StringKey.TRANSACTIONS_SEARCH_PLACEHOLDER)

    val shouldLoadMore by remember(
        hasMore, isLoading, transactions.size, lastRequestedPage
    ) {
        derivedStateOf {
            val lastVisibleItem = listState.layoutInfo.visibleItemsInfo.lastOrNull()
            val totalItems = listState.layoutInfo.totalItemsCount
            hasMore &&
                    !isLoading &&
                    lastVisibleItem != null &&
                    totalItems > 0 &&
                    lastVisibleItem.index >= totalItems - 3 &&
                    lastRequestedPage != transactions.size
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            lastRequestedPage = transactions.size
            onLoadNextPage()
        }
    }

    val searchTransactions = transactions.filter { transaction ->
        val query = searchQuery.trim()
        val matchesSearch = query.isBlank() ||
                transaction.merchantName.contains(query, ignoreCase = true) ||
                transaction.category.contains(query, ignoreCase = true) ||
                transaction.accountName.contains(query, ignoreCase = true) ||
                transaction.dateLabel.contains(query, ignoreCase = true)
        val matchesFilter = when (selectedFilter) {
            "Income"   -> transaction.amount > 0
            "Expenses" -> transaction.amount < 0
            else       -> true
        }
        matchesSearch && matchesFilter
    }.distinctBy { it.id }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 48.dp,
                bottom = 16.dp
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(1f)
            ) {
                AppPageHeader(
                    title = appStringResource(StringKey.TRANSACTIONS_TITLE),
                    compact = true
                )
            }

            if (AppFeatures.bankIntegrationEnabled) {
                IconButton(
                    enabled = !isSyncing,
                    onClick = onSyncTransactions
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            painter = painterResource(Res.drawable.sync),
                            contentDescription = "Sync transactions",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            IconButton(onClick = { showSearch = !showSearch }) {
                Icon(
                    painter = painterResource(Res.drawable.search),
                    contentDescription = searchPlaceholder
                )
            }
        }
        if (showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(
                        painter = painterResource(Res.drawable.search),
                        contentDescription = null
                    )
                },
                placeholder = { Text(searchPlaceholder) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == "All",
                onClick = { onFilterSelected("All") },
                colors = themedFilterChipColors(),
                label = {
                    Text(
                        text = filterAllLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
            FilterChip(
                selected = selectedFilter == "Income",
                onClick = { onFilterSelected("Income") },
                colors = themedFilterChipColors(),
                label = {
                    Text(
                        text = filterIncomeLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
            FilterChip(
                selected = selectedFilter == "Expenses",
                onClick = { onFilterSelected("Expenses") },
                colors = themedFilterChipColors(),
                label = {
                    Text(
                        text = filterExpensesLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
        onAddTransaction?.let { AddTransactionButton(onClick = it, modifier = Modifier.fillMaxWidth()) }

        syncMessage?.let {
            TransactionsSyncMessage(it)
        }


        transactionNotice?.let { notice ->
            TransactionNoticeBanner(
                notice = notice,
                visibleInList = isLoading || transactions.any { it.id == notice.transaction.id },
                onDismiss = onDismissTransactionNotice
            )
        }

        errorMessage?.let {
            AppErrorMessage(it)
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when {
                isSyncing && transactions.isEmpty() -> item { LoadingTransactionsState(loadingLabel) }
                isLoading && transactions.isEmpty()  -> item { LoadingTransactionsState(loadingLabel) }
                showAddFirstTransactionState -> item { AddFirstTransactionState() }
                searchTransactions.isEmpty() -> item {
                    TransactionsInlineMessage(message = emptyLabel)
                }
                else -> {
                    searchTransactions.groupBy { it.dateLabel }.forEach { (date, dayTransactions) ->
                        item {
                            Text(
                                text = date,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        items(items = dayTransactions, key = { it.id }) { transaction ->
                            MobileTransactionRow(
                                transaction = transaction,
                                onEditCategory = onEditCategory,
                                highlighted = transaction.id == highlightedTransactionId
                            )
                        }
                    }
                    if (hasMore && isLoading) {
                        item { LoadingTransactionsState(loadingLabel) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileTransactionRow(
    transaction: TransactionUI,
    onEditCategory: ((TransactionUI) -> Unit)?,
    highlighted: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (highlighted) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MerchantLogo(
            merchantName = transaction.merchantName,
            logoUrl = transaction.merchantLogoUrl,
            modifier = Modifier.size(40.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = transaction.merchantName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${localiseCategory(transaction.category)} • ${accountLabel(transaction)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (transaction.transactionStatus == "pending") {
                PendingChip()
            }
        }
        Text(
            text = formatAmount(transaction.amount, transaction.currency),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (transaction.amount >= 0) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface
        )

        if (onEditCategory != null) {
            IconButton(
                onClick = { onEditCategory(transaction) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    painter = painterResource(Res.drawable.edit),
                    contentDescription = "Edit transaction category",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun DesktopTransactionsTable(
    transactions: List<TransactionUI>,
    isLoading: Boolean = false,
    isSyncing: Boolean = false,
    errorMessage: String? = null,
    syncMessage: String? = null,
    onSyncTransactions: () -> Unit = {},
    currentPage: Int = 0,
    totalCount: Int = 0,
    pageSize: Int = 6,
    selectedFilter: String = "All",
    onFilterSelected: (String) -> Unit = {},
    onPageSelected: (Int) -> Unit = {},
    onAddTransaction: (() -> Unit)? = null,
    transactionNotice: TransactionNotice? = null,
    onDismissTransactionNotice: () -> Unit = {},
    showAddFirstTransactionState: Boolean = false,
    highlightedTransactionId: String? = null,
    onEditCategory: ((TransactionUI) -> Unit)?
) {
    var searchQuery by remember { mutableStateOf("") }

    val filterAllLabel      = appStringResource(StringKey.TRANSACTIONS_FILTER_ALL)
    val filterIncomeLabel   = appStringResource(StringKey.TRANSACTIONS_FILTER_INCOME)
    val filterExpensesLabel = appStringResource(StringKey.TRANSACTIONS_FILTER_EXPENSES)
    val emptyLabel          = appStringResource(StringKey.TRANSACTIONS_EMPTY)
    val loadingLabel        = appStringResource(StringKey.TRANSACTIONS_LOADING)
    val searchPlaceholder   = appStringResource(StringKey.TRANSACTIONS_SEARCH_PLACEHOLDER)
    val previousLabel       = appStringResource(StringKey.TRANSACTIONS_PREVIOUS)
    val nextLabel           = appStringResource(StringKey.TRANSACTIONS_NEXT)
    val dateHeader          = appStringResource(StringKey.TRANSACTIONS_COL_DATE)
    val merchantHeader      = appStringResource(StringKey.TRANSACTIONS_COL_MERCHANT)
    val categoryHeader      = appStringResource(StringKey.TRANSACTIONS_COL_CATEGORY)
    val accountHeader       = appStringResource(StringKey.TRANSACTIONS_COL_ACCOUNT)
    val amountHeader        = appStringResource(StringKey.TRANSACTIONS_COL_AMOUNT)
    val actionsHeader       = appStringResource(StringKey.TRANSACTIONS_COL_ACTIONS)
    val editLabel           = appStringResource(StringKey.TRANSACTIONS_EDIT)

    val searchTransactions = transactions.filter { transaction ->
        val query = searchQuery.trim()
        val matchesSearch = query.isBlank() ||
                transaction.merchantName.contains(query, ignoreCase = true) ||
                transaction.category.contains(query, ignoreCase = true) ||
                transaction.accountName.contains(query, ignoreCase = true) ||
                transaction.dateLabel.contains(query, ignoreCase = true)
        val matchesFilter = when (selectedFilter) {
            "Income"   -> transaction.amount > 0
            "Expenses" -> transaction.amount < 0
            else       -> true
        }
        matchesSearch && matchesFilter
    }.distinctBy { it.id }

    val totalPages = ceil(totalCount / pageSize.toDouble()).toInt().coerceAtLeast(1)

    Column(
        modifier = Modifier.fillMaxSize().padding(
            start = 40.dp,
            end = 40.dp,
            top = 32.dp,
            bottom = 32.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AppPageHeader(
            title = appStringResource(StringKey.TRANSACTIONS_TITLE),
            compact = false
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it; onPageSelected(0) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                leadingIcon = {
                    Icon(
                        painter = painterResource(Res.drawable.search),
                        contentDescription = null
                    )
                },
                placeholder = { Text(searchPlaceholder) }
            )

            if (AppFeatures.bankIntegrationEnabled) {
                IconButton(
                    enabled = !isSyncing,
                    onClick = onSyncTransactions
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            painter = painterResource(Res.drawable.sync),
                            contentDescription = "Sync transactions",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == "All",
                onClick = { onFilterSelected("All") },
                colors = themedFilterChipColors(),
                label = { Text(filterAllLabel) }
            )
            FilterChip(
                selected = selectedFilter == "Income",
                onClick = { onFilterSelected("Income"); onPageSelected(0) },
                colors = themedFilterChipColors(),
                label = { Text(filterIncomeLabel) }
            )
            FilterChip(
                selected = selectedFilter == "Expenses",
                onClick = { onFilterSelected("Expenses"); onPageSelected(0) },
                colors = themedFilterChipColors(),
                label = { Text(filterExpensesLabel) }
            )
        }

        onAddTransaction?.let { AddTransactionButton(onClick = it) }
        syncMessage?.let {
            TransactionsSyncMessage(it)
        }


        transactionNotice?.let { notice ->
            TransactionNoticeBanner(
                notice = notice,
                visibleInList = isLoading || transactions.any { it.id == notice.transaction.id },
                onDismiss = onDismissTransactionNotice
            )
        }

        errorMessage?.let { AppErrorMessage(it) }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            when {
                isSyncing && transactions.isEmpty() -> {
                    LoadingTransactionsState(loadingLabel)
                }

                isLoading -> {
                    LoadingTransactionsState(loadingLabel)
                }

                errorMessage != null && searchTransactions.isEmpty() -> {
                    TransactionsInlineMessage(
                        message = errorMessage,
                        isError = true
                    )
                }

                showAddFirstTransactionState -> {
                    AddFirstTransactionState()
                }

                searchTransactions.isEmpty() -> {
                    TransactionsInlineMessage(message = emptyLabel)
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        TransactionTableHeader(
                            dateHeader = dateHeader,
                            merchantHeader = merchantHeader,
                            categoryHeader = categoryHeader,
                            accountHeader = accountHeader,
                            amountHeader = amountHeader,
                            actionsHeader = actionsHeader.takeIf { onEditCategory != null }
                        )

                        searchTransactions.forEach { transaction ->
                            TransactionTableRow(
                                transaction = transaction,
                                editLabel = editLabel,
                                onEditCategory = onEditCategory,
                                highlighted = transaction.id == highlightedTransactionId
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                enabled = currentPage > 0,
                onClick = { onPageSelected(currentPage - 1) }
            ) {
                Text(previousLabel)
            }
            Text("${currentPage + 1} / $totalPages")
            TextButton(
                enabled = currentPage < totalPages - 1,
                onClick = { onPageSelected(currentPage + 1) }
            ) {
                Text(nextLabel)
            }
        }
    }
}

@Composable
private fun TransactionTableHeader(
    dateHeader: String,
    merchantHeader: String,
    categoryHeader: String,
    accountHeader: String,
    amountHeader: String,
    actionsHeader: String?
) {
    Row(
        modifier = Modifier.width(900.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TableCell(dateHeader,     1f,   bold = true)
        TableCell(merchantHeader, 1.5f, bold = true)
        TableCell(categoryHeader, 1.2f, bold = true)
        TableCell(accountHeader,  1.5f, bold = true)
        TableCell(amountHeader,   1f,   bold = true)
        actionsHeader?.let { TableCell(it, 0.8f, bold = true, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun TransactionTableRow(
    transaction: TransactionUI,
    editLabel: String,
    onEditCategory: ((TransactionUI) -> Unit)?,
    highlighted: Boolean = false
) {
    Row(
        modifier = Modifier.width(900.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (highlighted) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TableCell(transaction.dateLabel, 1f)
        MerchantTableCell(transaction, 1.5f)
        TableCell(localiseCategory(transaction.category), 1.2f)
        TableCell(accountLabel(transaction), 1.5f)

        TableCell(
            text = formatAmount(transaction.amount, transaction.currency),
            weight = 1f
        )

        if (onEditCategory != null) Box(
            modifier = Modifier.weight(0.8f),
            contentAlignment = Alignment.Center
        ) {

            IconButton(
                onClick = { onEditCategory(transaction) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    painter = painterResource(Res.drawable.edit),
                    contentDescription = editLabel,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun RowScope.TableCell(
    text: String,
    weight: Float,
    bold: Boolean = false,
    textAlign: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = textAlign
    )
}

@Composable
private fun RowScope.MerchantTableCell(transaction: TransactionUI, weight: Float) {
    Row(
        modifier = Modifier.weight(weight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MerchantLogo(
            merchantName = transaction.merchantName,
            logoUrl = transaction.merchantLogoUrl,
            modifier = Modifier.size(28.dp)
        )
        Text(
            text = transaction.merchantName,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
private fun LoadingTransactionsState(loadingLabel: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator()
        Text(
            text = loadingLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TransactionsInlineMessage(message: String, isError: Boolean = false) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isError) {
            AppErrorMessage(message)
        } else {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TransactionsSyncMessage(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MerchantLogo(
    merchantName: String,
    logoUrl: String?,
    modifier: Modifier = Modifier
) {
    var imageFailed by remember(logoUrl) { mutableStateOf(false) }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            if (!logoUrl.isNullOrBlank() && !imageFailed) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = "$merchantName logo",
                    contentScale = ContentScale.Fit,
                    onError = { imageFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = merchantName.firstOrNull()?.uppercase() ?: "?",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun EditTransactionCategoryDialog(
    transaction: TransactionUI,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onCategorySelected: (String) -> Unit
) {
    val categories = selectableCategories(transaction)

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(appStringResource(StringKey.TRANSACTIONS_EDIT_CATEGORY)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = transaction.merchantName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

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
                }

                errorMessage?.let { AppErrorMessage(it) }

                categories.forEach { category ->
                    val isCurrent = category == transaction.category

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isCurrent) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable(enabled = !isSaving) {
                                onCategorySelected(category)
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = localiseCategory(category),
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(
                    text = appStringResource(StringKey.COMMON_CANCEL),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

@Composable
private fun PendingChip() {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(30)
    ) {
        Text(
            text = appStringResource(StringKey.TRANSACTIONS_PENDING),
            modifier = Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

private fun selectableCategories(transaction: TransactionUI): List<String> {
    return if (transaction.amount < 0) {
        TransactionCategories.all.filter { it != TransactionCategories.INCOME }
    } else {
        TransactionCategories.all
    }
}

internal fun formatAmount(amount: Double, currency: String): String {
    val sign   = if (amount >= 0) "+" else "-"
    val symbol = getCurrencySymbol(currency.uppercase())
    // Always show two decimals (12.5 -> 12.50) without platform-specific String.format.
    val cents = kotlin.math.round(kotlin.math.abs(amount) * 100).toLong()
    val fraction = (cents % 100).toString().padStart(2, '0')
    return "$sign$symbol${cents / 100}.$fraction"
}

@Composable
private fun AddTransactionButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(Res.drawable.add), contentDescription = null)
            Text(appStringResource(StringKey.MANUAL_TRANSACTIONS_ADD))
        }
    }
}

@Composable
private fun TransactionNoticeBanner(
    notice: TransactionNotice,
    visibleInList: Boolean,
    onDismiss: () -> Unit
) {
    val transaction = notice.transaction
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = appStringResource(
                        when (notice.kind) {
                            TransactionNoticeKind.CREATED -> StringKey.MANUAL_TRANSACTIONS_SAVED_TITLE
                            TransactionNoticeKind.UPDATED -> StringKey.MANUAL_TRANSACTIONS_UPDATED_TITLE
                            TransactionNoticeKind.DELETED -> StringKey.MANUAL_TRANSACTIONS_DELETED_TITLE
                        }
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${transaction.merchantName} • " +
                            formatAmount(transaction.amount, transaction.currency),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "${transaction.dateLabel} • ${localiseCategory(transaction.category)}" +
                            " • ${transaction.accountName}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (notice.filterChanged) {
                    Text(
                        text = appStringResource(StringKey.MANUAL_TRANSACTIONS_SAVED_FILTER_CHANGED),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (!visibleInList && notice.kind != TransactionNoticeKind.DELETED) {
                    Text(
                        text = appStringResource(StringKey.MANUAL_TRANSACTIONS_SAVED_FURTHER_DOWN),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = painterResource(Res.drawable.close),
                    contentDescription = appStringResource(StringKey.MANUAL_TRANSACTIONS_SAVED_DISMISS)
                )
            }
        }
    }
}


/** Empty state for a user with no manual transactions yet. */
@Composable
private fun AddFirstTransactionState() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = appStringResource(StringKey.MANUAL_TRANSACTIONS_EMPTY_TITLE),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = appStringResource(StringKey.MANUAL_TRANSACTIONS_EMPTY_BODY),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}


@Composable
internal fun accountLabel(transaction: TransactionUI): String =
    if (transaction.accountDeleted) {
        transaction.accountName + " (" +
                appStringResource(StringKey.MANUAL_TRANSACTIONS_ACCOUNT_DELETED) + ")"
    } else {
        transaction.accountName
    }