package com.example.ui.money

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AnalyticsEngine
import com.example.data.CategoryKind
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.DEFAULT_CATEGORIES
import com.example.data.DateAndFormat
import com.example.data.MoneyTransaction
import com.example.data.StatsRange
import com.example.data.TransactionType
import com.example.ui.components.AnimatedMoneyCounter
import com.example.ui.components.BarChartCard
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DaylogCard
import com.example.ui.components.DaylogDatePickerDialog
import com.example.ui.components.DonutChartCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GradientHeroCard
import com.example.ui.components.GroupedBarChartCard
import com.example.ui.components.LineChartCard
import com.example.ui.components.PillButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatPill
import com.example.ui.theme.DaylogThemeTokens
import com.example.ui.theme.MonoFontFamily

enum class MoneyTab(val label: String) {
    OVERVIEW("Overview"),
    STATS("Stats"),
    HISTORY("History"),
}

@Composable
fun MoneyTrackerScreen(
    transactions: List<MoneyTransaction>,
    customCategories: List<CustomCategory>,
    currency: CurrencyOption,
    statsRange: StatsRange,
    customStartKey: String,
    customEndKey: String,
    isBusy: Boolean,
    initialAction: String?,
    onConsumeInitialAction: () -> Unit,
    onSetRange: (StatsRange) -> Unit,
    onSetCustomRange: (String, String) -> Unit,
    onSaveTransaction: (
        type: TransactionType,
        amount: Double,
        description: String,
        category: String,
        dateKey: String,
        note: String,
        existingId: String?,
        onDone: (Boolean) -> Unit,
    ) -> Unit,
    onDeleteTransaction: (MoneyTransaction) -> Unit,
    onAddCategory: (String, CategoryKind, String, (Boolean) -> Unit) -> Unit,
    onUserInteraction: () -> Unit,
    onLockNow: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = DaylogThemeTokens.colors
    var activeTab by remember { mutableStateOf(MoneyTab.OVERVIEW) }
    var txDialogType by remember { mutableStateOf<TransactionType?>(null) }
    var editingTx by remember { mutableStateOf<MoneyTransaction?>(null) }
    var showAddCategory by remember { mutableStateOf(false) }
    var pendingDeleteTx by remember { mutableStateOf<MoneyTransaction?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("All") }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    LaunchedEffect(initialAction) {
        when (initialAction) {
            "ADD" -> txDialogType = TransactionType.INCOME
            "SPEND" -> txDialogType = TransactionType.EXPENSE
            "STATS" -> activeTab = MoneyTab.STATS
        }
        if (initialAction != null) onConsumeInitialAction()
    }

    val stats = remember(transactions, statsRange, customStartKey, customEndKey) {
        AnalyticsEngine.computeMoneyStats(transactions, statsRange, customStartKey, customEndKey)
    }

    val allCategoryNames = remember(customCategories) {
        (listOf("All") + DEFAULT_CATEGORIES + customCategories.map { it.name }).distinct()
    }

    val historyList = remember(transactions, searchQuery, selectedCategoryFilter) {
        transactions.filter { tx ->
            val matchesCat = selectedCategoryFilter == "All" || tx.category.equals(selectedCategoryFilter, ignoreCase = true)
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                tx.description.lowercase().contains(q) ||
                tx.category.lowercase().contains(q) ||
                tx.note.lowercase().contains(q)
            matchesCat && matchesQuery
        }.sortedByDescending { it.txTimeMillis }
    }

    if (txDialogType != null || editingTx != null) {
        TransactionFormDialog(
            initialType = txDialogType ?: editingTx?.parsedType ?: TransactionType.EXPENSE,
            currency = currency,
            customCategories = customCategories,
            editingTx = editingTx,
            isBusy = isBusy,
            onSave = { type, amount, desc, cat, dateKey, note, existingId ->
                onUserInteraction()
                onSaveTransaction(type, amount, desc, cat, dateKey, note, existingId) { ok ->
                    if (ok) {
                        txDialogType = null
                        editingTx = null
                    }
                }
            },
            onAddCustomCategory = { showAddCategory = true },
            onDismiss = {
                txDialogType = null
                editingTx = null
            },
        )
    }

    if (showAddCategory) {
        AddCategoryDialog(
            onSave = { name, kind, hex ->
                onAddCategory(name, kind, hex) { ok -> if (ok) showAddCategory = false }
            },
            onDismiss = { showAddCategory = false },
        )
    }

    pendingDeleteTx?.let { target ->
        ConfirmDialog(
            title = "Delete Transaction?",
            message = "Remove \"${target.description}\" (${DateAndFormat.formatMoney(target.amount, currency)})? Your balance and all statistics will update immediately.",
            confirmText = "Delete",
            destructive = true,
            onConfirm = {
                onDeleteTransaction(target)
                pendingDeleteTx = null
            },
            onDismiss = { pendingDeleteTx = null },
        )
    }

    if (pickingStartDate) {
        DaylogDatePickerDialog(
            initialDateKey = customStartKey,
            onDateSelected = { onSetCustomRange(it, customEndKey) },
            onDismiss = { pickingStartDate = false },
        )
    }
    if (pickingEndDate) {
        DaylogDatePickerDialog(
            initialDateKey = customEndKey,
            onDateSelected = { onSetCustomRange(customStartKey, it) },
            onDismiss = { pickingEndDate = false },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header + Lock Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Money Vault", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                    Text("Private finances · ${currency.label}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                Surface(
                    onClick = onLockNow,
                    shape = RoundedCornerShape(14.dp),
                    color = colors.cardElevated,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.testTag("money_lock_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Lock money section", tint = colors.accentSecondary, modifier = Modifier.size(16.dp))
                        Text("Lock", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                    }
                }
            }
        }

        // Segmented Sub-navigation
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MoneyTab.entries.forEach { tab ->
                    PillButton(
                        text = tab.label,
                        selected = activeTab == tab,
                        accent = colors.accentSecondary,
                        onClick = {
                            onUserInteraction()
                            activeTab = tab
                        },
                        modifier = Modifier.weight(1f).testTag("money_tab_${tab.name.lowercase()}"),
                    )
                }
            }
        }

        when (activeTab) {
            MoneyTab.OVERVIEW -> {
                item {
                    GradientHeroCard(
                        startColor = colors.accentSecondary.copy(alpha = 0.24f),
                        endColor = colors.accent.copy(alpha = 0.12f),
                    ) {
                        Text("CURRENT TOTAL BALANCE", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Spacer(Modifier.height(6.dp))
                        AnimatedMoneyCounter(
                            amount = stats.totalBalance,
                            currency = currency,
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 38.sp),
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StatPill(
                                label = "TOTAL ADDED",
                                value = DateAndFormat.formatCompactMoney(stats.allTimeIncome, currency),
                                accent = colors.income,
                                modifier = Modifier.weight(1f),
                            )
                            StatPill(
                                label = "TOTAL SPENT",
                                value = DateAndFormat.formatCompactMoney(stats.allTimeExpense, currency),
                                accent = colors.expense,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { onUserInteraction(); txDialogType = TransactionType.INCOME },
                                modifier = Modifier.weight(1f).height(52.dp).testTag("money_add_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.income),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Money", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onUserInteraction(); txDialogType = TransactionType.EXPENSE },
                                modifier = Modifier.weight(1f).height(52.dp).testTag("money_spend_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.expense),
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Spend", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Period Breakdown Cards
                item {
                    SectionHeader(title = "Cashflow Snapshots", subtitle = "Today, this week & this month")
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PeriodRowCard("Today", stats.todayIncome, stats.todayExpense, currency)
                        PeriodRowCard("This Week", stats.weekIncome, stats.weekExpense, currency)
                        PeriodRowCard("This Month", stats.monthIncome, stats.monthExpense, currency)
                    }
                }

                // Recent Transactions
                item {
                    SectionHeader(
                        title = "Recent Transactions",
                        subtitle = "${transactions.size} total saved",
                        actionLabel = "View all",
                        onActionClick = { activeTab = MoneyTab.HISTORY },
                    )
                }
                if (transactions.isEmpty()) {
                    item {
                        DaylogCard {
                            EmptyStatePanel(
                                icon = Icons.Rounded.AccountBalanceWallet,
                                title = "No transactions yet",
                                description = "Tap Add Money or Spend to begin tracking your real balance.",
                                actionLabel = "Add First Entry",
                                onAction = { txDialogType = TransactionType.INCOME },
                            )
                        }
                    }
                } else {
                    items(transactions.take(6), key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            currency = currency,
                            onEdit = { editingTx = tx },
                            onDelete = { pendingDeleteTx = tx },
                        )
                    }
                }
            }

            MoneyTab.STATS -> {
                // Range filter chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatsRange.entries.forEach { r ->
                            FilterChip(
                                selected = statsRange == r,
                                onClick = { onSetRange(r) },
                                label = { Text(r.label) },
                            )
                        }
                    }
                    if (statsRange == StatsRange.CUSTOM) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { pickingStartDate = true },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(DateAndFormat.shortDateLabel(customStartKey))
                            }
                            OutlinedButton(
                                onClick = { pickingEndDate = true },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(DateAndFormat.shortDateLabel(customEndKey))
                            }
                        }
                    }
                }

                // Filtered Summary Pills
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatPill("IN RANGE +", DateAndFormat.formatCompactMoney(stats.filteredIncome, currency), colors.income, Modifier.weight(1f))
                        StatPill("IN RANGE -", DateAndFormat.formatCompactMoney(stats.filteredExpense, currency), colors.expense, Modifier.weight(1f))
                        StatPill(
                            "NET",
                            DateAndFormat.formatCompactMoney(stats.filteredIncome - stats.filteredExpense, currency),
                            colors.accent,
                            Modifier.weight(1f),
                        )
                    }
                }

                // 1. Income vs Expenses Bar Chart
                item {
                    GroupedBarChartCard(
                        title = "1. Income vs Expenses",
                        subtitle = "Filtered by ${statsRange.label}",
                        points = stats.incomeVsExpenseBars,
                        primaryColor = colors.income,
                        secondaryColor = colors.expense,
                    )
                }
                // 2. Daily Spending Line Graph
                item {
                    LineChartCard(
                        title = "2. Daily Spending Trend",
                        subtitle = "Expenses logged in ${statsRange.label}",
                        points = stats.dailySpendingLine,
                        lineColor = colors.expense,
                        valueFormatter = { DateAndFormat.formatCompactMoney(it, currency) },
                        emptyText = "No expenses in the selected date range.",
                    )
                }
                // 3. Monthly Income Graph
                item {
                    BarChartCard(
                        title = "3. Monthly Income",
                        subtitle = "Rolling 6-month income totals",
                        points = stats.monthlyIncomeBars,
                        barColor = colors.income,
                        valueFormatter = { DateAndFormat.formatCompactMoney(it, currency) },
                        emptyText = "Add income transactions to populate monthly bars.",
                    )
                }
                // 4. Monthly Expense Graph
                item {
                    BarChartCard(
                        title = "4. Monthly Expenses",
                        subtitle = "Rolling 6-month spending totals",
                        points = stats.monthlyExpenseBars,
                        barColor = colors.expense,
                        valueFormatter = { DateAndFormat.formatCompactMoney(it, currency) },
                        emptyText = "Record expenses to populate monthly bars.",
                    )
                }
                // 5. Balance Growth Graph
                item {
                    LineChartCard(
                        title = "5. Balance Growth",
                        subtitle = "Cumulative balance across ${statsRange.label}",
                        points = stats.balanceGrowthLine,
                        lineColor = colors.accent,
                        valueFormatter = { DateAndFormat.formatCompactMoney(it, currency) },
                        emptyText = "Add transactions to chart your balance trajectory.",
                    )
                }
                // 6. Category-wise Spending Pie Chart
                item {
                    DonutChartCard(
                        title = "6. Spending by Category",
                        subtitle = "Share of expenses in ${statsRange.label}",
                        slices = stats.categorySlices,
                        currency = currency,
                    )
                }
            }

            MoneyTab.HISTORY -> {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search description, category, or note") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("money_search_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        allCategoryNames.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryFilter == cat,
                                onClick = { selectedCategoryFilter = cat },
                                label = { Text(cat) },
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { showAddCategory = true },
                            label = { Text("+ New") },
                        )
                    }
                }
                if (historyList.isEmpty()) {
                    item {
                        DaylogCard {
                            EmptyStatePanel(
                                icon = Icons.Rounded.ReceiptLong,
                                title = "No matching transactions",
                                description = "Try clearing your search or add a new transaction.",
                                actionLabel = "Add Transaction",
                                onAction = { txDialogType = TransactionType.EXPENSE },
                            )
                        }
                    }
                } else {
                    items(historyList, key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            currency = currency,
                            onEdit = { editingTx = tx },
                            onDelete = { pendingDeleteTx = tx },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodRowCard(
    label: String,
    income: Double,
    expense: Double,
    currency: CurrencyOption,
) {
    val colors = DaylogThemeTokens.colors
    DaylogCard(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = DateAndFormat.formatMoney(income, currency, true),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    color = colors.income,
                )
                Text(
                    text = "-${DateAndFormat.formatMoney(expense, currency)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    color = colors.expense,
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: MoneyTransaction,
    currency: CurrencyOption,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val colors = DaylogThemeTokens.colors
    val isIncome = tx.parsedType == TransactionType.INCOME
    val tint = if (isIncome) colors.income else colors.expense
    val tintBg = if (isIncome) colors.incomeContainer else colors.expenseContainer

    DaylogCard(padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(tintBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isIncome) Icons.Rounded.Add else Icons.Rounded.Remove,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.description,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = "${tx.category} · ${DateAndFormat.compactDateLabel(tx.dateKey)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                    )
                    if (tx.note.isNotBlank()) {
                        Text(
                            text = tx.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                            maxLines = 1,
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = DateAndFormat.formatMoney(if (isIncome) tx.amount else -tx.amount, currency, showSign = true),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = tint,
                )
                if (onEdit != null || onDelete != null) {
                    Row {
                        if (onEdit != null) {
                            IconButton(onClick = onEdit) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit transaction", tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (onDelete != null) {
                            IconButton(onClick = onDelete) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete transaction", tint = colors.textTertiary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
