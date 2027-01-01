package com.example.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.data.DaylogSnapshot
import com.example.data.StatsRange
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.AnimatedMoneyCounter
import com.example.ui.components.DaylogCard
import com.example.ui.components.GradientHeroCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DaylogThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun HomeScreen(
    snapshot: DaylogSnapshot,
    isMoneyUnlocked: Boolean,
    onQuickAddGum: (Long) -> Unit,
    onOpenGumTracker: () -> Unit,
    onOpenGumCustomAdd: () -> Unit,
    onOpenMoneySection: (initialAction: String?) -> Unit,
    onLockMoney: () -> Unit,
    onOpenHistory: () -> Unit,
    contentPadding: PaddingValues,
) {
    val colors = DaylogThemeTokens.colors
    val todayKey = remember { DateAndFormat.todayKey() }
    val gumStats = remember(snapshot.gumEntries, todayKey) {
        AnalyticsEngine.computeGumStats(snapshot.gumEntries, todayKey)
    }
    val moneyStats = remember(snapshot.transactions, todayKey) {
        AnalyticsEngine.computeMoneyStats(snapshot.transactions, StatsRange.TODAY, todayKey = todayKey)
    }
    val streaks = remember(snapshot.gumEntries, snapshot.transactions, snapshot.dailyNotes, todayKey) {
        AnalyticsEngine.computeStreaks(snapshot.gumEntries, snapshot.transactions, snapshot.dailyNotes, todayKey)
    }
    val todayNote = remember(snapshot.dailyNotes, todayKey) {
        snapshot.dailyNotes.firstOrNull { it.dateKey == todayKey }
    }
    val currency = snapshot.settings.parsedCurrency
    val gumTarget = snapshot.settings.dailyGumTarget.toInt().coerceAtLeast(1)
    val spendLimit = snapshot.settings.dailySpendLimit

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
        // Greeting Header + Streak Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DateAndFormat.greetingForNow(),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.textPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = DateAndFormat.fullDateLabel(todayKey),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
                Surface(
                    onClick = onOpenHistory,
                    shape = RoundedCornerShape(16.dp),
                    color = colors.accentContainer,
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Current streak",
                            tint = colors.warning,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${streaks.currentStreak}d",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.textPrimary,
                        )
                    }
                }
            }
        }

        // Weekly Progress Strip
        item {
            DaylogCard(
                padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                onClick = onOpenHistory,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "WEEKLY PROGRESS",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                    Text(
                        text = "${streaks.weeklyActiveDays}/7 days logged",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accent,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    (6 downTo 0).forEach { offset ->
                        val dk = DateAndFormat.shiftDateKey(todayKey, -offset)
                        val isActive = streaks.activeDateKeys.contains(dk)
                        val isToday = offset == 0
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = DateAndFormat.shortDayLabel(dk).take(1),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isToday) colors.accent else colors.textTertiary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isActive -> colors.accent
                                            isToday -> colors.accentContainer
                                            else -> colors.cardElevated
                                        }
                                    )
                                    .border(
                                        width = if (isToday) 1.5.dp else 1.dp,
                                        color = if (isToday || isActive) colors.accent else colors.borderSubtle,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isActive) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Logged",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // MAIN INTERACTIVE CARD 1: CHEWING GUM
        item {
            GradientHeroCard(
                startColor = colors.accent.copy(alpha = 0.20f),
                endColor = colors.accentSecondary.copy(alpha = 0.08f),
                onClick = onOpenGumTracker,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.BubbleChart,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                "Chewing Gum",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                            )
                            Text(
                                "Target $gumTarget/day",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    TextButton(
                        onClick = onOpenGumTracker,
                        modifier = Modifier.testTag("home_gum_stats_button"),
                    ) {
                        Text("Stats", color = colors.accent)
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        AnimatedIntCounter(
                            value = gumStats.todayTotal,
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 52.sp),
                            color = colors.textPrimary,
                        )
                        Text(
                            text = if (gumStats.todayTotal > gumTarget) {
                                "+${gumStats.todayTotal - gumTarget} over target"
                            } else {
                                "${gumTarget - gumStats.todayTotal} remaining today"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (gumStats.todayTotal > gumTarget) colors.warning else colors.textSecondary,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalIconButton(
                            onClick = { onQuickAddGum(-1L) },
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("home_gum_minus_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colors.cardElevated,
                                contentColor = colors.textPrimary,
                            ),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Remove one gum", modifier = Modifier.size(28.dp))
                        }

                        FilledTonalIconButton(
                            onClick = { onQuickAddGum(1L) },
                            modifier = Modifier
                                .size(60.dp)
                                .testTag("home_gum_plus_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = colors.accent,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add one gum", modifier = Modifier.size(30.dp))
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                val progress = (gumStats.todayTotal.toFloat() / gumTarget.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (gumStats.todayTotal > gumTarget) colors.warning else colors.accent,
                    trackColor = colors.borderSubtle,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(2L, 5L).forEach { qty ->
                        OutlinedButton(
                            onClick = { onQuickAddGum(qty) },
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Text("+$qty", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenGumCustomAdd,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("home_gum_custom_button"),
                    ) {
                        Text("Custom", color = colors.accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // MAIN INTERACTIVE CARD 2: PROTECTED MONEY CARD
        item {
            GradientHeroCard(
                startColor = colors.accentSecondary.copy(alpha = 0.20f),
                endColor = colors.card,
                onClick = { onOpenMoneySection(null) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accentSecondary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = colors.accentSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                "Money Vault",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                            )
                            Text(
                                if (isMoneyUnlocked) "Unlocked · ${currency.code}" else "Protected · Passcode required",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    if (isMoneyUnlocked) {
                        TextButton(
                            onClick = onLockMoney,
                            modifier = Modifier.testTag("home_lock_money_button"),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Lock", color = colors.textSecondary)
                        }
                    } else {
                        Surface(
                            color = colors.accentSecondary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.accentSecondary, modifier = Modifier.size(14.dp))
                                Text("Hidden", style = MaterialTheme.typography.labelSmall, color = colors.accentSecondary)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                AnimatedContent(
                    targetState = isMoneyUnlocked,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "money_privacy_mask",
                ) { unlocked ->
                    if (!unlocked) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "••••••",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    letterSpacing = 4.sp,
                                ),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "Balance, income, and today's spending stay hidden until you unlock the Money section.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                            Button(
                                onClick = { onOpenMoneySection(null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("home_unlock_money_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentSecondary),
                            ) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Unlock Money Section", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AnimatedMoneyCounter(
                                amount = moneyStats.totalBalance,
                                currency = currency,
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp),
                                color = colors.textPrimary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.incomeContainer)
                                        .padding(12.dp),
                                ) {
                                    Column {
                                        Text("TODAY ADDED", style = MaterialTheme.typography.labelSmall, color = colors.income)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = DateAndFormat.formatMoney(moneyStats.todayIncome, currency, true),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = colors.income,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.expenseContainer)
                                        .padding(12.dp),
                                ) {
                                    Column {
                                        Text("TODAY SPENT", style = MaterialTheme.typography.labelSmall, color = colors.expense)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = DateAndFormat.formatMoney(moneyStats.todayExpense, currency),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = colors.expense,
                                        )
                                    }
                                }
                            }
                            if (spendLimit > 0.0) {
                                val spentRatio = (moneyStats.todayExpense / spendLimit).toFloat().coerceIn(0f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("Daily spend limit", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                                        Text(
                                            "${DateAndFormat.formatMoney(moneyStats.todayExpense, currency)} / ${DateAndFormat.formatMoney(spendLimit, currency)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (moneyStats.todayExpense > spendLimit) colors.expense else colors.textSecondary,
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { spentRatio },
                                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                        color = if (moneyStats.todayExpense > spendLimit) colors.expense else colors.income,
                                        trackColor = colors.borderSubtle,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { onOpenMoneySection("ADD") },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("home_money_add_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.income),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = { onOpenMoneySection("SPEND") },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("home_money_spend_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.expense),
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Spend", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { onOpenMoneySection("STATS") },
                                    modifier = Modifier.height(48.dp).testTag("home_money_stats_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                                ) {
                                    Icon(Icons.Rounded.TrendingUp, contentDescription = "Money stats", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Activity Summary
        item {
            SectionHeader(
                title = "Today's Activity Summary",
                subtitle = "Overview of what you've recorded today",
                actionLabel = "Calendar",
                onActionClick = onOpenHistory,
            )
            Spacer(Modifier.height(8.dp))
            DaylogCard(onClick = onOpenHistory) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SummaryMiniTile(
                        label = "GUM",
                        value = "${gumStats.todayTotal} pcs",
                        sub = "${gumStats.weeklyTotal} this week",
                        color = colors.accent,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMiniTile(
                        label = "STREAK",
                        value = "${streaks.currentStreak} days",
                        sub = "Best ${streaks.bestStreak}d",
                        color = colors.warning,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMiniTile(
                        label = "FINANCE",
                        value = if (isMoneyUnlocked) "${moneyStats.filteredTransactions.size} tx" else "Locked",
                        sub = if (isMoneyUnlocked) "Today" else "Hidden",
                        color = colors.accentSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardElevated)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.EditNote,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = todayNote?.content?.takeIf { it.isNotBlank() }
                            ?: "No note written for today yet. Tap to jot down a quick thought.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (todayNote != null) colors.textPrimary else colors.textSecondary,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniTile(
    label: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val colors = DaylogThemeTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.cardElevated)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
        )
        Text(sub, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary, maxLines = 1)
    }
}
