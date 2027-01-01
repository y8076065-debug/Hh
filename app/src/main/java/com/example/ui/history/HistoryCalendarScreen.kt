package com.example.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AnalyticsEngine
import com.example.data.DateAndFormat
import com.example.data.DaylogSnapshot
import com.example.data.TransactionType
import com.example.ui.components.DaylogCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatPill
import com.example.ui.money.TransactionRowCard
import com.example.ui.theme.DaylogThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun HistoryCalendarScreen(
    snapshot: DaylogSnapshot,
    isMoneyUnlocked: Boolean,
    onSaveDailyNote: (dateKey: String, content: String) -> Unit,
    onOpenMoneyToUnlock: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = DaylogThemeTokens.colors
    val todayKey = remember { DateAndFormat.todayKey() }
    val (initYear, initMonth) = remember { DateAndFormat.currentYearMonth() }
    var displayYear by remember { mutableIntStateOf(initYear) }
    var displayMonth by remember { mutableIntStateOf(initMonth) }
    var selectedDateKey by remember { mutableStateOf(todayKey) }

    val streaks = remember(snapshot.gumEntries, snapshot.transactions, snapshot.dailyNotes, todayKey) {
        AnalyticsEngine.computeStreaks(snapshot.gumEntries, snapshot.transactions, snapshot.dailyNotes, todayKey)
    }
    val gumByDate = remember(snapshot.gumEntries) {
        snapshot.gumEntries.groupBy { it.dateKey }.mapValues { (_, list) ->
            list.sumOf { it.delta }.toInt().coerceAtLeast(0)
        }
    }
    val txByDate = remember(snapshot.transactions) {
        snapshot.transactions.groupBy { it.dateKey }
    }
    val notesByDate = remember(snapshot.dailyNotes) {
        snapshot.dailyNotes.associateBy { it.dateKey }
    }

    var noteDraft by remember(selectedDateKey) {
        mutableStateOf(notesByDate[selectedDateKey]?.content ?: "")
    }
    LaunchedEffect(notesByDate[selectedDateKey]?.content) {
        noteDraft = notesByDate[selectedDateKey]?.content ?: ""
    }

    val selectedGumCount = gumByDate[selectedDateKey] ?: 0
    val selectedTxList = txByDate[selectedDateKey].orEmpty()
    val currency = snapshot.settings.parsedCurrency

    // Weekly summary anchored on selectedDateKey
    val weekStart = remember(selectedDateKey) { DateAndFormat.startOfWeekKey(selectedDateKey) }
    val weekEnd = remember(weekStart) { DateAndFormat.shiftDateKey(weekStart, 6) }
    val weekGumTotal = remember(gumByDate, weekStart, weekEnd) {
        gumByDate.entries.filter { it.key in weekStart..weekEnd }.sumOf { it.value }
    }
    val weekTx = remember(snapshot.transactions, weekStart, weekEnd) {
        snapshot.transactions.filter { it.dateKey in weekStart..weekEnd }
    }
    val weekIncome = weekTx.filter { it.parsedType == TransactionType.INCOME }.sumOf { it.amount }
    val weekExpense = weekTx.filter { it.parsedType == TransactionType.EXPENSE }.sumOf { it.amount }

    val daysInMonth = DateAndFormat.daysInMonth(displayYear, displayMonth)
    val startOffset = DateAndFormat.firstDayOfWeekOffset(displayYear, displayMonth)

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
        item {
            Column {
                Text("Activity History", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                Text("Calendar, daily notes & consistency streaks", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }

        // Streak & Consistency Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatPill("STREAK", "${streaks.currentStreak}d", colors.warning, Modifier.weight(1f))
                StatPill("THIS WEEK", "${streaks.weeklyActiveDays}/7d", colors.accent, Modifier.weight(1f))
                StatPill("THIS MONTH", "${streaks.monthlyActiveDays}d", colors.income, Modifier.weight(1f))
            }
        }

        // Monthly Calendar Card
        item {
            DaylogCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            val (y, m) = DateAndFormat.shiftMonth(displayYear, displayMonth, -1)
                            displayYear = y
                            displayMonth = m
                        }
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = colors.textPrimary)
                    }
                    Text(
                        text = DateAndFormat.monthDisplayLabel(displayYear, displayMonth),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                    )
                    IconButton(
                        onClick = {
                            val (y, m) = DateAndFormat.shiftMonth(displayYear, displayMonth, 1)
                            displayYear = y
                            displayMonth = m
                        }
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = colors.textPrimary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                        Text(
                            text = d,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                val totalCells = startOffset + daysInMonth
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - startOffset + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val dk = DateAndFormat.buildDateKey(displayYear, displayMonth, dayNum)
                                    val isSelected = dk == selectedDateKey
                                    val isToday = dk == todayKey
                                    val hasGum = (gumByDate[dk] ?: 0) > 0
                                    val hasTx = isMoneyUnlocked && txByDate[dk].orEmpty().isNotEmpty()
                                    val hasNote = !notesByDate[dk]?.content.isNullOrBlank()
                                    val hasActivity = hasGum || hasTx || hasNote

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isSelected -> colors.accent
                                                    hasActivity -> colors.cardElevated
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (isToday && !isSelected) 1.5.dp else if (hasActivity && !isSelected) 1.dp else 0.dp,
                                                color = when {
                                                    isToday && !isSelected -> colors.accent
                                                    hasActivity && !isSelected -> colors.border
                                                    else -> Color.Transparent
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                            )
                                            .clickable { selectedDateKey = dk },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$dayNum",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                color = if (isSelected) Color.White else colors.textPrimary,
                                            )
                                            if (hasGum || hasTx || hasNote) {
                                                Spacer(Modifier.height(2.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    if (hasGum) Dot(if (isSelected) Color.White else colors.accent)
                                                    if (hasTx) Dot(if (isSelected) Color.White else colors.accentSecondary)
                                                    if (hasNote) Dot(if (isSelected) Color.White else colors.warning)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendItem("Gum", colors.accent)
                    Spacer(Modifier.width(12.dp))
                    LegendItem("Money", colors.accentSecondary)
                    Spacer(Modifier.width(12.dp))
                    LegendItem("Note", colors.warning)
                }
            }
        }

        // Daily Summary Card
        item {
            SectionHeader(
                title = DateAndFormat.fullDateLabel(selectedDateKey),
                subtitle = "Daily summary & note",
            )
            Spacer(Modifier.height(8.dp))
            DaylogCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.accentContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.BubbleChart, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text("Chewing Gum", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("Logged on this date", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                    Text(
                        text = "$selectedGumCount pcs",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = colors.accent,
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, tint = colors.warning, modifier = Modifier.size(20.dp))
                    Text("Daily Note", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { if (it.length <= 1000) noteDraft = it },
                    placeholder = { Text("Write a short reflection or reminder for this day...") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("daily_note_input"),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onSaveDailyNote(selectedDateKey, noteDraft) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_daily_note_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save Note", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Money Activity for selected date (protected)
        item {
            if (!isMoneyUnlocked) {
                DaylogCard(onClick = onOpenMoneyToUnlock) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(colors.accentSecondary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.accentSecondary, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Money Activity Hidden", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            Text("Tap to unlock the Money section and inspect this day's transactions.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                }
            } else {
                SectionHeader(
                    title = "Money Activity",
                    subtitle = "${selectedTxList.size} transaction${if (selectedTxList.size == 1) "" else "s"} on ${DateAndFormat.shortDateLabel(selectedDateKey)}",
                )
                Spacer(Modifier.height(8.dp))
                if (selectedTxList.isEmpty()) {
                    DaylogCard {
                        Text(
                            text = "No money transactions recorded on this date.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedTxList.forEach { tx ->
                            TransactionRowCard(tx = tx, currency = currency)
                        }
                    }
                }
            }
        }

        // Weekly Summary Card
        item {
            SectionHeader(
                title = "Weekly Summary",
                subtitle = "${DateAndFormat.shortDateLabel(weekStart)} – ${DateAndFormat.shortDateLabel(weekEnd)}",
            )
            Spacer(Modifier.height(8.dp))
            DaylogCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatPill("WEEK GUM", "$weekGumTotal pcs", colors.accent, Modifier.weight(1f))
                    StatPill(
                        "WEEK +",
                        if (isMoneyUnlocked) DateAndFormat.formatCompactMoney(weekIncome, currency) else "••••",
                        colors.income,
                        Modifier.weight(1f),
                    )
                    StatPill(
                        "WEEK -",
                        if (isMoneyUnlocked) DateAndFormat.formatCompactMoney(weekExpense, currency) else "••••",
                        colors.expense,
                        Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = colors.warning, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Best streak so far: ${streaks.bestStreak} consecutive day${if (streaks.bestStreak == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(
        modifier = Modifier
            .size(4.5.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun LegendItem(label: String, color: Color) {
    val colors = DaylogThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Dot(color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
    }
}
