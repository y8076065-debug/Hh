package com.example.data

import kotlin.math.max

data class ChartPoint(
    val label: String,
    val value: Double,
    val secondaryValue: Double = 0.0,
    val key: String = "",
)

data class CategorySlice(
    val category: String,
    val amount: Double,
    val share: Float,
)

data class GumStats(
    val todayTotal: Int,
    val weeklyTotal: Int,
    val monthlyTotal: Int,
    val dailyAverage: Double,
    val highestDay: Pair<String, Int>?,
    val lowestDay: Pair<String, Int>?,
    val dailyBars: List<ChartPoint>,
    val weeklyTrend: List<ChartPoint>,
    val monthlyBars: List<ChartPoint>,
    val totalsByDate: Map<String, Int>,
)

data class MoneyStats(
    val totalBalance: Double,
    val allTimeIncome: Double,
    val allTimeExpense: Double,
    val todayIncome: Double,
    val todayExpense: Double,
    val weekIncome: Double,
    val weekExpense: Double,
    val monthIncome: Double,
    val monthExpense: Double,
    val filteredIncome: Double,
    val filteredExpense: Double,
    val incomeVsExpenseBars: List<ChartPoint>,
    val dailySpendingLine: List<ChartPoint>,
    val monthlyIncomeBars: List<ChartPoint>,
    val monthlyExpenseBars: List<ChartPoint>,
    val balanceGrowthLine: List<ChartPoint>,
    val categorySlices: List<CategorySlice>,
    val filteredTransactions: List<MoneyTransaction>,
)

data class StreakStats(
    val currentStreak: Int,
    val bestStreak: Int,
    val weeklyActiveDays: Int,
    val monthlyActiveDays: Int,
    val activeDateKeys: Set<String>,
)

object AnalyticsEngine {

    fun computeGumStats(entries: List<GumEntry>, todayKey: String = DateAndFormat.todayKey()): GumStats {
        val rawByDate = mutableMapOf<String, Int>()
        entries.forEach { e ->
            rawByDate[e.dateKey] = (rawByDate[e.dateKey] ?: 0) + e.delta.toInt()
        }
        val totalsByDate = rawByDate.mapValues { (_, v) -> max(0, v) }

        val todayTotal = totalsByDate[todayKey] ?: 0
        val weekStart = DateAndFormat.shiftDateKey(todayKey, -6)
        val monthPrefix = DateAndFormat.monthKey(todayKey)

        val weeklyTotal = totalsByDate.entries
            .filter { it.key in weekStart..todayKey }
            .sumOf { it.value }

        val monthlyTotal = totalsByDate.entries
            .filter { it.key.startsWith(monthPrefix) }
            .sumOf { it.value }

        val activeDays = totalsByDate.filterValues { it > 0 }
        val dailyAverage = if (activeDays.isEmpty()) 0.0 else activeDays.values.average()
        val highestDay = activeDays.maxByOrNull { it.value }?.toPair()
        val lowestDay = activeDays.minByOrNull { it.value }?.toPair()

        // Daily bar graph (last 10 days)
        val dailyBars = (9 downTo 0).map { offset ->
            val key = DateAndFormat.shiftDateKey(todayKey, -offset)
            ChartPoint(
                label = if (offset == 0) "Today" else DateAndFormat.shortDayLabel(key).take(2),
                value = (totalsByDate[key] ?: 0).toDouble(),
                key = key,
            )
        }

        // Weekly trend line (last 8 weeks)
        val weeklyTrend = (7 downTo 0).map { w ->
            val endKey = DateAndFormat.shiftDateKey(todayKey, -(w * 7))
            val startKey = DateAndFormat.shiftDateKey(endKey, -6)
            val sum = totalsByDate.entries
                .filter { it.key in startKey..endKey }
                .sumOf { it.value }
            ChartPoint(
                label = if (w == 0) "Now" else "W-${w}",
                value = sum.toDouble(),
                key = endKey,
            )
        }

        // Monthly bar graph (last 6 months)
        val (curYear, curMonth) = DateAndFormat.currentYearMonth()
        val monthlyBars = (5 downTo 0).map { m ->
            val (y, mo) = DateAndFormat.shiftMonth(curYear, curMonth, -m)
            val prefix = String.format(java.util.Locale.US, "%04d-%02d", y, mo + 1)
            val sum = totalsByDate.entries
                .filter { it.key.startsWith(prefix) }
                .sumOf { it.value }
            ChartPoint(
                label = DateAndFormat.shortMonthLabel(prefix),
                value = sum.toDouble(),
                key = prefix,
            )
        }

        return GumStats(
            todayTotal = todayTotal,
            weeklyTotal = weeklyTotal,
            monthlyTotal = monthlyTotal,
            dailyAverage = dailyAverage,
            highestDay = highestDay,
            lowestDay = lowestDay,
            dailyBars = dailyBars,
            weeklyTrend = weeklyTrend,
            monthlyBars = monthlyBars,
            totalsByDate = totalsByDate,
        )
    }

    fun computeMoneyStats(
        transactions: List<MoneyTransaction>,
        range: StatsRange,
        customStartKey: String? = null,
        customEndKey: String? = null,
        todayKey: String = DateAndFormat.todayKey(),
    ): MoneyStats {
        val allTimeIncome = transactions.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val allTimeExpense = transactions.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
        val totalBalance = allTimeIncome - allTimeExpense

        val weekStart = DateAndFormat.startOfWeekKey(todayKey)
        val monthPrefix = DateAndFormat.monthKey(todayKey)

        val todayIncome = transactions.filter { it.dateKey == todayKey && it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val todayExpense = transactions.filter { it.dateKey == todayKey && it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
        val weekIncome = transactions.filter { it.dateKey in weekStart..todayKey && it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val weekExpense = transactions.filter { it.dateKey in weekStart..todayKey && it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
        val monthIncome = transactions.filter { it.dateKey.startsWith(monthPrefix) && it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val monthExpense = transactions.filter { it.dateKey.startsWith(monthPrefix) && it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }

        val (startKey, endKey) = when (range) {
            StatsRange.TODAY -> todayKey to todayKey
            StatsRange.LAST_7 -> DateAndFormat.shiftDateKey(todayKey, -6) to todayKey
            StatsRange.LAST_30 -> DateAndFormat.shiftDateKey(todayKey, -29) to todayKey
            StatsRange.LAST_90 -> DateAndFormat.shiftDateKey(todayKey, -89) to todayKey
            StatsRange.THIS_YEAR -> DateAndFormat.startOfYearKey(todayKey) to todayKey
            StatsRange.CUSTOM -> {
                val s = customStartKey?.takeIf { it.length == 10 } ?: DateAndFormat.shiftDateKey(todayKey, -29)
                val e = customEndKey?.takeIf { it.length == 10 } ?: todayKey
                if (s <= e) s to e else e to s
            }
        }

        val filtered = transactions.filter { it.dateKey in startKey..endKey }
        val filteredIncome = filtered.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
        val filteredExpense = filtered.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }

        // 1. Income vs Expenses grouped bar points (up to 6 buckets by month or day)
        val sortedByDate = filtered.sortedBy { it.dateKey }
        val incomeVsExpenseBars = buildBucketComparison(sortedByDate, range, startKey, endKey)

        // 2. Daily spending line graph
        val spendByDate = filtered.filter { it.parsedType == TransactionType.EXPENSE }
            .groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val dailySpendingLine = when {
            range == StatsRange.TODAY -> listOf(
                ChartPoint("Today", spendByDate[todayKey] ?: 0.0, key = todayKey)
            )
            spendByDate.isEmpty() -> emptyList()
            else -> spendByDate.keys.sorted().map { dk ->
                ChartPoint(DateAndFormat.shortDateLabel(dk), spendByDate[dk] ?: 0.0, key = dk)
            }
        }

        // 3 & 4. Monthly income & expense graphs (6 months or filtered months)
        val (curYear, curMonth) = DateAndFormat.currentYearMonth()
        val monthKeys = (5 downTo 0).map { offset ->
            val (y, mo) = DateAndFormat.shiftMonth(curYear, curMonth, -offset)
            String.format(java.util.Locale.US, "%04d-%02d", y, mo + 1)
        }
        val monthlyIncomeBars = monthKeys.map { mk ->
            val sum = transactions.filter { it.dateKey.startsWith(mk) && it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
            ChartPoint(DateAndFormat.shortMonthLabel(mk), sum, key = mk)
        }
        val monthlyExpenseBars = monthKeys.map { mk ->
            val sum = transactions.filter { it.dateKey.startsWith(mk) && it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
            ChartPoint(DateAndFormat.shortMonthLabel(mk), sum, key = mk)
        }

        // 5. Balance growth line (running cumulative balance up to each date in filtered range)
        val priorBalance = transactions
            .filter { it.dateKey < startKey }
            .sumOf { if (it.parsedType == TransactionType.INCOME) it.amount else -it.amount }
        val netByDate = filtered
            .groupBy { it.dateKey }
            .mapValues { (_, list) ->
                list.sumOf { if (it.parsedType == TransactionType.INCOME) it.amount else -it.amount }
            }
        var running = priorBalance
        val balanceGrowthLine = netByDate.keys.sorted().map { dk ->
            running += netByDate[dk] ?: 0.0
            ChartPoint(DateAndFormat.shortDateLabel(dk), running, key = dk)
        }

        // 6. Category-wise spending slices
        val expByCat = filtered
            .filter { it.parsedType == TransactionType.EXPENSE }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
        val totalExpForPie = expByCat.sumOf { it.value }.coerceAtLeast(0.0001)
        val categorySlices = expByCat.map { (cat, amt) ->
            CategorySlice(
                category = cat,
                amount = amt,
                share = (amt / totalExpForPie).toFloat(),
            )
        }

        return MoneyStats(
            totalBalance = totalBalance,
            allTimeIncome = allTimeIncome,
            allTimeExpense = allTimeExpense,
            todayIncome = todayIncome,
            todayExpense = todayExpense,
            weekIncome = weekIncome,
            weekExpense = weekExpense,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            filteredIncome = filteredIncome,
            filteredExpense = filteredExpense,
            incomeVsExpenseBars = incomeVsExpenseBars,
            dailySpendingLine = dailySpendingLine,
            monthlyIncomeBars = monthlyIncomeBars,
            monthlyExpenseBars = monthlyExpenseBars,
            balanceGrowthLine = balanceGrowthLine,
            categorySlices = categorySlices,
            filteredTransactions = filtered.sortedByDescending { it.txTimeMillis },
        )
    }

    private fun buildBucketComparison(
        sortedTx: List<MoneyTransaction>,
        range: StatsRange,
        startKey: String,
        endKey: String,
    ): List<ChartPoint> {
        if (range == StatsRange.TODAY) {
            val inc = sortedTx.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
            val exp = sortedTx.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }
            return if (inc == 0.0 && exp == 0.0) emptyList()
            else listOf(ChartPoint("Today", inc, exp, startKey))
        }
        if (range == StatsRange.LAST_7) {
            return (6 downTo 0).map { offset ->
                val dk = DateAndFormat.shiftDateKey(endKey, -offset)
                val dayTx = sortedTx.filter { it.dateKey == dk }
                ChartPoint(
                    label = DateAndFormat.shortDayLabel(dk).take(3),
                    value = dayTx.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount },
                    secondaryValue = dayTx.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount },
                    key = dk,
                )
            }
        }
        val groupedByMonth = sortedTx.groupBy { DateAndFormat.monthKey(it.dateKey) }
        return groupedByMonth.keys.sorted().map { mk ->
            val mTx = groupedByMonth[mk].orEmpty()
            ChartPoint(
                label = DateAndFormat.shortMonthLabel(mk),
                value = mTx.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount },
                secondaryValue = mTx.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount },
                key = mk,
            )
        }
    }

    fun computeStreaks(
        gumEntries: List<GumEntry>,
        transactions: List<MoneyTransaction>,
        notes: List<DailyNote>,
        todayKey: String = DateAndFormat.todayKey(),
    ): StreakStats {
        val active = mutableSetOf<String>()
        gumEntries.forEach { if (it.dateKey.length == 10) active.add(it.dateKey) }
        transactions.forEach { if (it.dateKey.length == 10) active.add(it.dateKey) }
        notes.forEach { if (it.dateKey.length == 10 && it.content.isNotBlank()) active.add(it.dateKey) }

        var currentStreak = 0
        var cursor = if (active.contains(todayKey)) todayKey else DateAndFormat.shiftDateKey(todayKey, -1)
        while (active.contains(cursor)) {
            currentStreak++
            cursor = DateAndFormat.shiftDateKey(cursor, -1)
        }

        val sorted = active.sorted()
        var best = 0
        var run = 0
        var prev: String? = null
        for (dk in sorted) {
            if (prev != null && DateAndFormat.shiftDateKey(prev, 1) == dk) {
                run++
            } else {
                run = 1
            }
            if (run > best) best = run
            prev = dk
        }

        val weekStart = DateAndFormat.shiftDateKey(todayKey, -6)
        val weeklyActive = active.count { it in weekStart..todayKey }
        val monthPrefix = DateAndFormat.monthKey(todayKey)
        val monthlyActive = active.count { it.startsWith(monthPrefix) }

        return StreakStats(
            currentStreak = currentStreak,
            bestStreak = best,
            weeklyActiveDays = weeklyActive,
            monthlyActiveDays = monthlyActive,
            activeDateKeys = active,
        )
    }
}
