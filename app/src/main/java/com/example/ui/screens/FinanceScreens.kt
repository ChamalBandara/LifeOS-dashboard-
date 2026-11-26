package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.domain.LifeOsAnalyticsEngine
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.LifeOsUiState
import com.example.viewmodel.LifeOsViewModel
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun FinancesScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val fin = state.financialSummary
    val base = fin.baseCurrency
    var filterType by remember { mutableStateOf("ALL") }
    var showAddTx by remember { mutableStateOf(false) }

    val filtered = remember(state.transactions, filterType) {
        if (filterType == "ALL") state.transactions else state.transactions.filter { it.txType == filterType }
    }

    val expenseByCategory = remember(state.transactions, base) {
        state.transactions.filter { it.txType == "EXPENSE" }
            .groupBy { it.category }
            .map { (cat, items) ->
                cat to items.sumOf { LifeOsAnalyticsEngine.convertCurrency(it.amount, it.currency, base) }.toFloat()
            }
            .sortedByDescending { it.second }
            .take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Personal Finances",
                subtitle = "Income, expenses, recurring subscriptions & budgets ($base)",
                actionLabel = "Add Record",
                onAction = { showAddTx = true }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(LifeOsAnalyticsEngine.formatMoney(fin.monthlyIncome, base), style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily, color = StatusPositive)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Expenses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(LifeOsAnalyticsEngine.formatMoney(fin.monthlyExpense, base), style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily, color = StatusDanger)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Remaining Budget", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(LifeOsAnalyticsEngine.formatMoney(fin.remainingBudget, base), style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Savings Rate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${String.format(Locale.UK, "%.1f", fin.savingsRatePercent)}%", style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (expenseByCategory.isNotEmpty()) {
            item {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Expense Breakdown ($base)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    BarSeriesChart(values = expenseByCategory, barColor = IndigoSecondaryDark)
                }
            }
        }

        item {
            ChoiceChipRow(listOf("ALL", "INCOME", "EXPENSE", "SAVING", "BUDGET"), filterType) { filterType = it }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "No Financial Records Yet",
                    description = "Manually record salary, expenses, subscriptions, savings, and monthly spending limits. No bank connection required.",
                    actionLabel = "Log First Entry",
                    onAction = { showAddTx = true },
                    testTag = "add_finance_empty_btn"
                )
            }
        } else {
            items(filtered, key = { it.id }) { tx ->
                val color = when (tx.txType) {
                    "INCOME" -> StatusPositive
                    "EXPENSE" -> StatusDanger
                    "SAVING" -> MaterialTheme.colorScheme.primary
                    else -> StatusWarning
                }
                TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.title, style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(tx.txType, color)
                                Text("${tx.category} · ${LifeOsAnalyticsEngine.formatDate(tx.dateMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (tx.recurring || tx.subscription) {
                                Text(
                                    if (tx.subscription) "Recurring Subscription" else "Recurring Commitment",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusInfo
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                LifeOsAnalyticsEngine.formatMoney(tx.amount, tx.currency),
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = color
                            )
                            IconButton(onClick = { viewModel.deleteItem("transactions", tx.id, "Transaction") }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete transaction", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddTx) {
        var txType by remember { mutableStateOf("EXPENSE") }
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Living") }
        var amountText by remember { mutableStateOf("") }
        var currency by remember { mutableStateOf(base) }
        var recurring by remember { mutableStateOf(false) }
        var subscription by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddTx = false },
            title = { Text("Add Financial Record") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChipRow(listOf("INCOME", "EXPENSE", "SAVING", "BUDGET"), txType) { txType = it }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (e.g. Salary, Rent, Food)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth())
                    ChoiceChipRow(LifeOsConstants.CURRENCIES, currency) { currency = it }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = recurring, onCheckedChange = { recurring = it })
                        Text("Recurring", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(12.dp))
                        Checkbox(checked = subscription, onCheckedChange = { subscription = it })
                        Text("Subscription", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (title.isNotBlank() && amt != null && amt >= 0.0) {
                        viewModel.addTransaction(
                            FinanceTransaction(
                                txType = txType,
                                title = title,
                                category = category.ifBlank { "General" },
                                amount = amt,
                                currency = currency,
                                dateMs = System.currentTimeMillis(),
                                recurring = recurring,
                                subscription = subscription
                            )
                        )
                        showAddTx = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddTx = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun FinancialIndependenceScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val fin = state.financialSummary
    val base = fin.baseCurrency
    val p = state.profile

    var showAddAssetLiability by remember { mutableStateOf(false) }
    var monthlyContribText by remember { mutableStateOf("800") }
    var annualReturnText by remember { mutableStateOf("6.0") }
    var yearsText by remember { mutableStateOf("10") }

    val projection = remember(fin.estimatedNetWorth, monthlyContribText, annualReturnText, yearsText) {
        LifeOsAnalyticsEngine.projectFinancialIndependence(
            currentWealth = fin.estimatedNetWorth.coerceAtLeast(0.0),
            monthlyContribution = monthlyContribText.toDoubleOrNull() ?: 0.0,
            annualReturnPercent = (annualReturnText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 20.0),
            years = (yearsText.toIntOrNull() ?: 10).coerceIn(1, 35)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Financial Independence Roadmap",
                subtitle = "Net Worth = Total Assets - Total Liabilities ($base)",
                actionLabel = "Add Asset/Debt",
                onAction = { showAddAssetLiability = true }
            )
        }

        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Estimated Net Worth", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    LifeOsAnalyticsEngine.formatMoney(fin.estimatedNetWorth, base),
                    style = MaterialTheme.typography.displayLarge,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Total Assets (incl. Investments)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(LifeOsAnalyticsEngine.formatMoney(fin.totalAssets, base), style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, color = StatusPositive)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Liabilities", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(LifeOsAnalyticsEngine.formatMoney(fin.totalLiabilities, base), style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, color = StatusDanger)
                    }
                }
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = { viewModel.recordNetWorthSnapshot() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Monthly Net Worth Snapshot")
                }
            }
        }

        // Milestone Progress Bars
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("FI Milestones (Target Date: ${p.fiTargetDate})", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                MilestoneProgressRow("Emergency Fund", fin.totalAssets - fin.investmentPortfolioValue, p.emergencyFundTarget, base)
                Spacer(Modifier.height(8.dp))
                MilestoneProgressRow("Investment Portfolio Goal", fin.investmentPortfolioValue, p.investmentTarget, base)
                Spacer(Modifier.height(8.dp))
                MilestoneProgressRow("Long-Term Wealth Target", fin.estimatedNetWorth, p.wealthTarget, base)
            }
        }

        // Illustrative Projection Simulator
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Illustrative FI Projection Simulator", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Estimates only — not guaranteed returns or personalized financial advice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarning
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = monthlyContribText, onValueChange = { monthlyContribText = it }, label = { Text("Monthly ($base)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = annualReturnText, onValueChange = { annualReturnText = it }, label = { Text("Est. %/yr") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = yearsText, onValueChange = { yearsText = it }, label = { Text("Years") }, singleLine = true, modifier = Modifier.weight(0.8f))
                }
                Spacer(Modifier.height(12.dp))
                val endVal = projection.lastOrNull()?.second ?: 0.0
                Text(
                    "Projected in ${yearsText.toIntOrNull() ?: 10} yrs: ${LifeOsAnalyticsEngine.formatMoney(endVal, base)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                BarSeriesChart(
                    values = projection.filterIndexed { i, _ -> i == 0 || i == projection.lastIndex || i % maxOf(1, projection.size / 6) == 0 }
                        .take(7)
                        .map { (yr, amt) -> "Y$yr" to amt.toFloat() },
                    barColor = StatusPositive
                )
            }
        }

        items(state.netWorthItems, key = { it.id }) { item ->
            val col = when (item.itemType) {
                "ASSET" -> StatusPositive
                "LIABILITY" -> StatusDanger
                else -> StatusInfo
            }
            TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall)
                        Text("${item.itemType} · ${LifeOsAnalyticsEngine.formatDate(item.recordedDateMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(LifeOsAnalyticsEngine.formatMoney(item.amount, item.currency), style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, color = col)
                        IconButton(onClick = { viewModel.deleteItem("netWorthItems", item.id, "Net worth record") }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete item", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddAssetLiability) {
        var itemType by remember { mutableStateOf("ASSET") }
        var name by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var currency by remember { mutableStateOf(base) }

        AlertDialog(
            onDismissRequest = { showAddAssetLiability = false },
            title = { Text("Record Asset or Liability") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChipRow(listOf("ASSET", "LIABILITY"), itemType) { itemType = it }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (e.g. UK Cash ISA, Student Loan)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth())
                    ChoiceChipRow(LifeOsConstants.CURRENCIES, currency) { currency = it }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amount.toDoubleOrNull()
                    if (name.isNotBlank() && amt != null) {
                        viewModel.addNetWorthItem(
                            NetWorthItem(itemType = itemType, name = name, category = itemType, amount = amt, currency = currency, recordedDateMs = System.currentTimeMillis())
                        )
                        showAddAssetLiability = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddAssetLiability = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MilestoneProgressRow(label: String, current: Double, target: Double, currency: String) {
    val pct = if (target > 0) (current / target).toFloat().coerceIn(0f, 1f) else 0f
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("${(pct * 100).roundToInt()}% (${LifeOsAnalyticsEngine.formatMoney(current, currency)} / ${LifeOsAnalyticsEngine.formatMoney(target, currency)})", style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth().height(7.dp))
    }
}

@Composable
fun InvestmentsScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val fin = state.financialSummary
    val base = fin.baseCurrency
    var selectedExchange by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingHolding by remember { mutableStateOf<InvestmentHolding?>(null) }

    val filtered = remember(state.investments, selectedExchange) {
        if (selectedExchange == "ALL") state.investments else state.investments.filter { it.exchange == selectedExchange }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Investment Portfolio",
                subtitle = "CSE (Sri Lanka - LKR), US (USD) & UK (GBP) · Reported in $base",
                actionLabel = "Add Purchase",
                onAction = { showAddDialog = true }
            )
        }

        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Total Portfolio Market Value ($base)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(LifeOsAnalyticsEngine.formatMoney(fin.investmentPortfolioValue, base), style = MaterialTheme.typography.headlineLarge, fontFamily = JetBrainsMonoFontFamily)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Unrealised P&L", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            LifeOsAnalyticsEngine.formatMoney(fin.investmentUnrealisedPnl, base),
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = if (fin.investmentUnrealisedPnl >= 0) StatusPositive else StatusDanger
                        )
                    }
                    Column {
                        Text("Dividends", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(LifeOsAnalyticsEngine.formatMoney(fin.totalDividends, base), style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, color = StatusInfo)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Invested Cost", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(LifeOsAnalyticsEngine.formatMoney(fin.investmentCostBasis, base), style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Note: Prices are tagged as MANUAL, API, or ESTIMATE. Multi-currency totals use reference FX rates; no daily automated market polling.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            ChoiceChipRow(listOf("ALL", "CSE", "US", "UK"), selectedExchange) { selectedExchange = it }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.CandlestickChart,
                    title = "Record Your First Investment",
                    description = "Track Colombo Stock Exchange (LKR), US (USD), and UK (GBP) holdings, fees, dividends, and manual valuations.",
                    actionLabel = "Record Stock Purchase",
                    onAction = { showAddDialog = true },
                    testTag = "add_investment_empty_btn"
                )
            }
        } else {
            items(filtered, key = { it.id }) { h ->
                val invested = h.shares * h.averageBuyPrice + h.transactionFees
                val currentVal = h.shares * h.currentPrice
                val pnl = currentVal - invested
                val pnlPct = if (invested > 0) (pnl / invested) * 100.0 else 0.0

                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(h.ticker, style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily)
                                StatusPill(h.exchange, IndigoSecondaryDark)
                                StatusPill(h.priceSource, StatusWarning)
                            }
                            Text(h.companyName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deleteItem("investments", h.id, "Holding") }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete holding")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("${h.shares} shares @ ${LifeOsAnalyticsEngine.formatMoney(h.averageBuyPrice, h.currency)}", style = MaterialTheme.typography.bodySmall)
                            Text("Now: ${LifeOsAnalyticsEngine.formatMoney(h.currentPrice, h.currency)} · Updated ${LifeOsAnalyticsEngine.formatDate(h.priceUpdatedAtMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(LifeOsAnalyticsEngine.formatMoney(currentVal, h.currency), style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily)
                            Text(
                                "${if (pnl >= 0) "+" else ""}${String.format(Locale.UK, "%.1f", pnlPct)}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (pnl >= 0) StatusPositive else StatusDanger
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { editingHolding = h }) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Update Manual Price / Dividends")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddDialog) {
        var company by remember { mutableStateOf("") }
        var ticker by remember { mutableStateOf("") }
        var exchange by remember { mutableStateOf("CSE") }
        var currency by remember { mutableStateOf("LKR") }
        var sharesText by remember { mutableStateOf("") }
        var buyText by remember { mutableStateOf("") }
        var currentText by remember { mutableStateOf("") }
        var feesText by remember { mutableStateOf("0") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Record Investment Purchase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChipRow(LifeOsConstants.EXCHANGES, exchange) { ex ->
                        exchange = ex
                        currency = when (ex) {
                            "CSE" -> "LKR"
                            "US" -> "USD"
                            else -> "GBP"
                        }
                    }
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company name (e.g. John Keells Holdings)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ticker, onValueChange = { ticker = it }, label = { Text("Ticker symbol (e.g. JKH, AAPL, VUSA)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = sharesText, onValueChange = { sharesText = it }, label = { Text("Shares") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = buyText, onValueChange = { buyText = it }, label = { Text("Buy ($currency)") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = currentText, onValueChange = { currentText = it }, label = { Text("Current ($currency)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = feesText, onValueChange = { feesText = it }, label = { Text("Fees ($currency)") }, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val sh = sharesText.toDoubleOrNull()
                    val bp = buyText.toDoubleOrNull()
                    val cp = currentText.toDoubleOrNull() ?: bp
                    if (company.isNotBlank() && ticker.isNotBlank() && sh != null && sh > 0 && bp != null && cp != null) {
                        val now = System.currentTimeMillis()
                        viewModel.addInvestment(
                            InvestmentHolding(
                                companyName = company,
                                stockName = ticker.uppercase(),
                                ticker = ticker.uppercase(),
                                exchange = exchange,
                                purchaseDateMs = now,
                                shares = sh,
                                averageBuyPrice = bp,
                                currentPrice = cp,
                                priceSource = "MANUAL",
                                transactionFees = feesText.toDoubleOrNull() ?: 0.0,
                                currency = currency,
                                priceUpdatedAtMs = now
                            )
                        )
                        showAddDialog = false
                    }
                }) { Text("Save Holding") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }

    editingHolding?.let { h ->
        var priceText by remember(h.id) { mutableStateOf(h.currentPrice.toString()) }
        var divText by remember(h.id) { mutableStateOf(h.dividendsReceived.toString()) }
        var source by remember(h.id) { mutableStateOf(h.priceSource) }

        AlertDialog(
            onDismissRequest = { editingHolding = null },
            title = { Text("Update ${h.ticker} (${h.exchange})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Current Price (${h.currency})") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = divText, onValueChange = { divText = it }, label = { Text("Total Dividends Received (${h.currency})") }, modifier = Modifier.fillMaxWidth())
                    ChoiceChipRow(listOf("MANUAL", "API", "ESTIMATE"), source) { source = it }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = priceText.toDoubleOrNull()
                    if (p != null && p >= 0.0) {
                        viewModel.updateInvestmentPrice(h.id, p, source, divText.toDoubleOrNull() ?: h.dividendsReceived)
                        editingHolding = null
                    }
                }) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { editingHolding = null }) { Text("Cancel") } }
        )
    }
}
