package com.smart_finance_app.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smart_finance_app.AppErrorMessage
import com.smart_finance_app.StringKey
import com.smart_finance_app.appStringResource
import com.smart_finance_app.budget.BudgetApi
import com.smart_finance_app.currency.CurrencyController
import com.smart_finance_app.currency.ExchangeRateService
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun ManualDashboardScreen(
    authToken: String,
    userId: String,
    userName: String,
    apiBaseUrl: String,
    refreshRequest: Int,
    api: DashboardApi,
    budgetApi: BudgetApi,
    onViewAllTransactionsClicked: () -> Unit,
    onAddAccountClicked: () -> Unit
) {
    val manualApi = remember(apiBaseUrl, api.client) { ManualDashboardApi(apiBaseUrl, api.client) }
    var data by remember { mutableStateOf<ManualDashboardData?>(null) }
    var rates by remember { mutableStateOf(emptyMap<String, Double>()) }
    var loading by remember { mutableStateOf(true) }
    var generation by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<StringKey?>(null) }
    var retry by remember { mutableStateOf(0) }
    var period by remember { mutableStateOf(SpendingPeriod.THIS_MONTH) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    val displayCurrency = CurrencyController.currentCurrency

    LaunchedEffect(authToken, userId, refreshRequest, retry, displayCurrency) {
        val version = ++generation
        loading = true
        error = null
        try {
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            val sixMonths = LocalDate(today.year, today.month.number, 1).minus(DatePeriod(months = 6))
            val from = minOf(sixMonths, LocalDate(today.year, 1, 1))
            when (val result = manualApi.load(authToken, from.toString(), today.toString())) {
                is DashboardResult.Success -> {
                    val freshRates = withTimeoutOrNull(10_000.milliseconds) {
                        ExchangeRateService.getRates(api.client, apiBaseUrl, forceRefresh = retry > 0)
                    }.orEmpty()
                    currentCoroutineContext().ensureActive()
                    if (version != generation) return@LaunchedEffect
                    data = result.data
                    rates = freshRates
                }
                is DashboardResult.Failure -> if (version == generation) error = result.message
            }
        } finally { if (version == generation) loading = false }
    }

    val selectedData = remember(data, selected) {
        data?.let { all ->
            if (selected.isEmpty()) all else ManualDashboardData(
                all.balances.filter { it.accountId in selected },
                all.accounts.filter { it.accountId in selected },
                all.transactions.filter { it.accountId in selected }
            )
        }
    }
    val conversionError = remember(selectedData, displayCurrency, rates) {
        val currencies = selectedData?.let { view ->
            (view.balances.map { it.currency } + view.transactions.map { it.currency }).toSet()
        }.orEmpty()
        val other = currencies.filter { !it.equals(displayCurrency, ignoreCase = true) }
        if (other.isNotEmpty() && (other + displayCurrency).any {
                val rate = rates[it.uppercase()]
                rate == null || !rate.isFinite() || rate <= 0.0
            }) StringKey.CURRENCY_RATES_UNAVAILABLE else null
    }
    val state = remember(selectedData, rates, displayCurrency, conversionError) {
        if (conversionError != null) null else selectedData?.let {
            computeDashboardState(it.balances, it.transactions, it.accounts, displayCurrency, rates)
                .copy(manualMode = true)
        }
    }
    val choices = remember(data) {
        data?.accounts?.map { AccountOverview(it.accountId, it.bankName, it.maskedNumber, "", null, it.isDeleted) }
            .orEmpty()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 700.dp
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            error != null || conversionError != null || state == null -> Box(
                Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppErrorMessage(appStringResource(error ?: conversionError ?: StringKey.MANUAL_DASHBOARD_LOAD_FAILED))
                    Button(onClick = { retry++ }) { Text(appStringResource(StringKey.COMMON_RETRY)) }
                }
            }
            else -> {
                Column(Modifier.fillMaxSize()) {
                    if (compact) MobileDashboard(
                        state = state,
                        userName = userName,
                        userId = userId,
                        api = api,
                        budgetApi = budgetApi,
                        authToken = authToken,
                        spendingPeriod = period,
                        selectedAccounts = selected,
                        onAccountsChanged = { selected = it },
                        onPeriodSelected = { period = it },
                        onViewAllTransactionsClicked = onViewAllTransactionsClicked,
                        exchangeRates = rates,
                        accountChoices = choices,
                        onRetryRates = { retry++ },
                        onAddAccountClicked =
                            if (data?.accounts?.none { !it.isDeleted } == true) {
                                onAddAccountClicked
                            } else {
                                null
                            },
                    ) else DesktopDashboard(
                        state = state,
                        userName = userName,
                        userId = userId,
                        api = api,
                        budgetApi = budgetApi,
                        authToken = authToken,
                        spendingPeriod = period,
                        selectedAccounts = selected,
                        onAccountsChanged = { selected = it },
                        onPeriodSelected = { period = it },
                        onViewAllTransactionsClicked = onViewAllTransactionsClicked,
                        exchangeRates = rates,
                        accountChoices = choices,
                        onRetryRates = { retry++ },
                        onOpenAccountsClicked = onAddAccountClicked,
                        onAddAccountClicked =
                            if (data?.accounts?.none { !it.isDeleted } == true) {
                                onAddAccountClicked
                            } else {
                                null
                            },
                    )
                }
            }
        }
    }
}