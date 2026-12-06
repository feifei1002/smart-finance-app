package com.smart_finance_app.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.smart_finance_app.StringKey
import com.smart_finance_app.appStringResource
import com.smart_finance_app.budget.AddBudgetDialog
import com.smart_finance_app.budget.BudgetApi
import com.smart_finance_app.budget.BudgetData
import com.smart_finance_app.budget.BudgetRequest
import com.smart_finance_app.budget.BudgetResult
import com.smart_finance_app.currency.CurrencyController
import com.smart_finance_app.currency.getCurrencySymbol
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

@Composable
internal fun DashboardAddBudgetDialog(
    authToken: String,
    api: BudgetApi,
    onDismiss: () -> Unit,
    onCreated: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var budgets by remember { mutableStateOf(emptyList<BudgetData>()) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }
    var loadError by remember { mutableStateOf<StringKey?>(null) }
    var saveError by remember { mutableStateOf<StringKey?>(null) }

    LaunchedEffect(authToken, api, retry) {
        loading = true
        loadError = null
        try {
            val result = api.getBudgets(authToken)
            currentCoroutineContext().ensureActive()
            when (result) {
                is BudgetResult.Success -> budgets = result.data
                is BudgetResult.Failure -> loadError = result.message
            }
        } finally {
            loading = false
        }
    }

    if (loading) {
        DashboardBudgetProgress(onDismiss, cancellable = true)
        return
    }

    val error = loadError
    if (error != null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(appStringResource(StringKey.BUDGETS_TITLE)) },
            text = { Text(appStringResource(error)) },
            confirmButton = {
                TextButton(onClick = { retry++ }) {
                    Text(appStringResource(StringKey.COMMON_RETRY))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(appStringResource(StringKey.COMMON_CANCEL))
                }
            }
        )
        return
    }

    AddBudgetDialog(
        existing = null,
        symbol = getCurrencySymbol(CurrencyController.currentCurrency),
        usedCategories = budgets.map { it.category },
        serverError = saveError?.let { appStringResource(it) },
        onDismiss = { if (!saving) onDismiss() },
        onConfirm = { category, amount, period, currency ->
            if (!saving) {
                saving = true
                saveError = null
                scope.launch {
                    try {
                        val result = api.createBudget(
                            authToken, BudgetRequest(category, amount, period, currency)
                        )
                        currentCoroutineContext().ensureActive()
                        when (result) {
                            is BudgetResult.Success -> onCreated()
                            is BudgetResult.Failure -> saveError = result.message
                        }
                    } finally {
                        saving = false
                    }
                }
            }
        }
    )

    if (saving) {
        DashboardBudgetProgress(onDismiss = {}, cancellable = false)
    }
}

@Composable
private fun DashboardBudgetProgress(onDismiss: () -> Unit, cancellable: Boolean) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(appStringResource(StringKey.BUDGETS_TITLE)) },
        text = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator()
                Text(appStringResource(StringKey.COMMON_LOADING))
            }
        },
        confirmButton = {},
        dismissButton = {
            if (cancellable) {
                TextButton(onClick = onDismiss) {
                    Text(appStringResource(StringKey.COMMON_CANCEL))
                }
            }
        }
    )
}
