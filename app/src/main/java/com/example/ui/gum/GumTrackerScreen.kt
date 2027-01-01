package com.example.ui.gum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.DateAndFormat
import com.example.data.GumEntry
import com.example.data.UndoGumAction
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.BarChartCard
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DaylogCard
import com.example.ui.components.DaylogDatePickerDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.GradientHeroCard
import com.example.ui.components.LineChartCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatPill
import com.example.ui.theme.DaylogThemeTokens
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

@Composable
fun GumTrackerScreen(
    entries: List<GumEntry>,
    dailyTarget: Int,
    lastUndoAction: UndoGumAction?,
    showCustomAddInitially: Boolean,
    onDismissInitialCustom: () -> Unit,
    onAddGum: (delta: Long, dateKey: String, note: String) -> Unit,
    onDeleteEntry: (GumEntry) -> Unit,
    onUndo: () -> Unit,
    onResetDate: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = DaylogThemeTokens.colors
    val todayKey = remember { DateAndFormat.todayKey() }
    var selectedDateKey by remember { mutableStateOf(todayKey) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCustomDialog by remember(showCustomAddInitially) { mutableStateOf(showCustomAddInitially) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val stats = remember(entries, todayKey) { AnalyticsEngine.computeGumStats(entries, todayKey) }
    val dayEntries = remember(entries, selectedDateKey) {
        entries.filter { it.dateKey == selectedDateKey }.sortedByDescending { it.entryTimeMillis }
    }
    val selectedDayTotal = stats.totalsByDate[selectedDateKey] ?: 0

    if (showDatePicker) {
        DaylogDatePickerDialog(
            initialDateKey = selectedDateKey,
            onDateSelected = { selectedDateKey = it },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showCustomDialog) {
        CustomGumEntryDialog(
            initialDateKey = selectedDateKey,
            onSave = { delta, dk, note ->
                onAddGum(delta, dk, note)
                selectedDateKey = dk
                showCustomDialog = false
                onDismissInitialCustom()
            },
            onDismiss = {
                showCustomDialog = false
                onDismissInitialCustom()
            },
        )
    }

    if (showResetConfirm) {
        ConfirmDialog(
            title = "Reset Gum Count?",
            message = "This will delete all chewing gum entries recorded on ${DateAndFormat.fullDateLabel(selectedDateKey)}.",
            confirmText = "Reset",
            destructive = true,
            onConfirm = {
                onResetDate(selectedDateKey)
                showResetConfirm = false
            },
            onDismiss = { showResetConfirm = false },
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
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Gum Tracker", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                    Text("Tap once to log every piece", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (lastUndoAction != null) {
                        IconButton(
                            onClick = onUndo,
                            modifier = Modifier.testTag("gum_undo_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo last action", tint = colors.accent)
                        }
                    }
                    IconButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.testTag("gum_reset_button"),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset selected day", tint = colors.textSecondary)
                    }
                }
            }
        }

        // Date Switcher Bar
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.card,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { selectedDateKey = DateAndFormat.shiftDateKey(selectedDateKey, -1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous day", tint = colors.textPrimary)
                    }
                    TextButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.testTag("gum_date_picker_button"),
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = DateAndFormat.compactDateLabel(selectedDateKey) + " · " + DateAndFormat.shortDateLabel(selectedDateKey),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                        )
                    }
                    IconButton(
                        onClick = {
                            if (selectedDateKey < todayKey) {
                                selectedDateKey = DateAndFormat.shiftDateKey(selectedDateKey, 1)
                            }
                        },
                        enabled = selectedDateKey < todayKey,
                    ) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = "Next day",
                            tint = if (selectedDateKey < todayKey) colors.textPrimary else colors.textTertiary,
                        )
                    }
                }
            }
        }

        // Hero Counter Card
        item {
            GradientHeroCard(
                startColor = colors.accent.copy(alpha = 0.22f),
                endColor = colors.accentSecondary.copy(alpha = 0.10f),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (selectedDateKey == todayKey) "TODAY'S TOTAL" else DateAndFormat.shortDateLabel(selectedDateKey).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent,
                    )
                    Spacer(Modifier.height(6.dp))
                    AnimatedIntCounter(
                        value = selectedDayTotal,
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 68.sp),
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "pieces · daily target $dailyTarget",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { (selectedDayTotal.toFloat() / dailyTarget.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (selectedDayTotal > dailyTarget) colors.warning else colors.accent,
                        trackColor = colors.borderSubtle,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalIconButton(
                            onClick = { onAddGum(-1L, selectedDateKey, "") },
                            modifier = Modifier.size(64.dp).testTag("gum_minus_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colors.cardElevated,
                                contentColor = colors.textPrimary,
                            ),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Subtract one gum", modifier = Modifier.size(32.dp))
                        }

                        FilledTonalIconButton(
                            onClick = { onAddGum(1L, selectedDateKey, "") },
                            modifier = Modifier.size(72.dp).testTag("gum_plus_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colors.accent,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add one gum", modifier = Modifier.size(36.dp))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(1L, 2L, 5L, 10L).forEach { qty ->
                            OutlinedButton(
                                onClick = { onAddGum(qty, selectedDateKey, "") },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("gum_quick_$qty"),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text("+$qty", color = colors.textPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { showCustomDialog = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("gum_custom_add_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.cardElevated, contentColor = colors.accent),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Custom Entry with Date & Note", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Statistics Grid (6 metrics)
        item {
            SectionHeader(title = "Gum Statistics", subtitle = "Real-time calculations from all saved logs")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatPill("Today", "${stats.todayTotal}", colors.accent, Modifier.weight(1f))
                    StatPill("Weekly", "${stats.weeklyTotal}", colors.accentSecondary, Modifier.weight(1f))
                    StatPill("Monthly", "${stats.monthlyTotal}", colors.income, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatPill(
                        "Daily Avg",
                        String.format(Locale.US, "%.1f", stats.dailyAverage),
                        colors.textPrimary,
                        Modifier.weight(1f),
                    )
                    StatPill(
                        "Highest",
                        stats.highestDay?.let { "${it.second} (${DateAndFormat.shortDateLabel(it.first)})" } ?: "—",
                        colors.warning,
                        Modifier.weight(1f),
                    )
                    StatPill(
                        "Lowest",
                        stats.lowestDay?.let { "${it.second} (${DateAndFormat.shortDateLabel(it.first)})" } ?: "—",
                        colors.income,
                        Modifier.weight(1f),
                    )
                }
            }
        }

        // Graphs (3 real graphs)
        item {
            BarChartCard(
                title = "Daily Consumption",
                subtitle = "Last 10 days with target line ($dailyTarget/day)",
                points = stats.dailyBars,
                barColor = colors.accent,
                targetLineValue = dailyTarget.toDouble(),
                emptyText = "Tap +1 to start plotting your daily chewing gum chart.",
            )
        }
        item {
            LineChartCard(
                title = "Weekly Trend",
                subtitle = "Rolling 8-week gum consumption",
                points = stats.weeklyTrend,
                lineColor = colors.accentSecondary,
                emptyText = "Your weekly trend appears automatically as you log days.",
            )
        }
        item {
            BarChartCard(
                title = "Monthly Consumption",
                subtitle = "Totals across the last 6 months",
                points = stats.monthlyBars,
                barColor = colors.income,
                emptyText = "Monthly bars update automatically with every saved entry.",
            )
        }

        // Entries for selected day
        item {
            SectionHeader(
                title = "Entries for ${DateAndFormat.compactDateLabel(selectedDateKey)}",
                subtitle = "${dayEntries.size} timestamped records",
            )
        }
        if (dayEntries.isEmpty()) {
            item {
                DaylogCard {
                    EmptyStatePanel(
                        icon = Icons.Rounded.BubbleChart,
                        title = "No entries on this day",
                        description = "Use +1 or custom add to record chewing gum for ${DateAndFormat.shortDateLabel(selectedDateKey)}.",
                    )
                }
            }
        } else {
            items(dayEntries, key = { it.id }) { entry ->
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
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (entry.delta > 0) colors.accentContainer else colors.expenseContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (entry.delta > 0) "+${entry.delta}" else "${entry.delta}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (entry.delta > 0) colors.accent else colors.expense,
                                )
                            }
                            Column {
                                Text(
                                    text = if (entry.delta > 0) "Added ${entry.delta} piece${if (entry.delta == 1L) "" else "s"}"
                                    else "Removed ${-entry.delta} piece${if (entry.delta == -1L) "" else "s"}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = DateAndFormat.timeLabel(entry.entryTimeMillis) +
                                        if (entry.note.isNotBlank()) " · ${entry.note}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteEntry(entry) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete entry", tint = colors.textTertiary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomGumEntryDialog(
    initialDateKey: String,
    onSave: (delta: Long, dateKey: String, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = DaylogThemeTokens.colors
    var countText by remember { mutableStateOf("2") }
    var isAdd by remember { mutableStateOf(true) }
    var dateKey by remember { mutableStateOf(initialDateKey) }
    var note by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        DaylogDatePickerDialog(
            initialDateKey = dateKey,
            onDateSelected = { dateKey = it },
            onDismiss = { showDatePicker = false },
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = { Text("Custom Gum Entry", color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { isAdd = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isAdd) colors.accentContainer else Color.Transparent,
                        ),
                    ) { Text("Add (+)", color = if (isAdd) colors.accent else colors.textSecondary) }
                    OutlinedButton(
                        onClick = { isAdd = false },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (!isAdd) colors.expenseContainer else Color.Transparent,
                        ),
                    ) { Text("Remove (-)", color = if (!isAdd) colors.expense else colors.textSecondary) }
                }
                OutlinedTextField(
                    value = countText,
                    onValueChange = { s -> if (s.all { it.isDigit() } && s.length <= 2) { countText = s; error = null } },
                    label = { Text("Quantity (1–50)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_gum_amount_input"),
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Date: ${DateAndFormat.shortDateLabel(dateKey)} ($dateKey)")
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 300) note = it },
                    label = { Text("Optional note (flavor, mood...)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) Text(error.orEmpty(), color = colors.expense, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = countText.toLongOrNull()
                    if (qty == null || qty !in 1L..50L) {
                        error = "Enter a number between 1 and 50."
                    } else {
                        onSave(if (isAdd) qty else -qty, dateKey, note)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.testTag("custom_gum_save_button"),
            ) { Text("Save", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        },
    )
}
