package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CategorySlice
import com.example.data.ChartPoint
import com.example.data.CurrencyOption
import com.example.data.DateAndFormat
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.DaylogThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.max

@Composable
fun BarChartCard(
    title: String,
    subtitle: String,
    points: List<ChartPoint>,
    barColor: Color,
    modifier: Modifier = Modifier,
    targetLineValue: Double? = null,
    valueFormatter: (Double) -> String = { it.toInt().toString() },
    emptyText: String = "Log entries to see this graph come alive.",
) {
    val colors = DaylogThemeTokens.colors
    val progress = remember { Animatable(0f) }
    LaunchedEffect(points) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }

    DaylogCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            val peak = points.maxOfOrNull { it.value } ?: 0.0
            if (peak > 0.0) {
                Text(
                    text = "Peak ${valueFormatter(peak)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = barColor,
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        val hasData = points.any { it.value > 0.0 }
        if (!hasData) {
            EmptyStatePanel(
                icon = Icons.Rounded.BarChart,
                title = "No data yet",
                description = emptyText,
            )
        } else {
            val maxVal = max(
                points.maxOfOrNull { it.value } ?: 1.0,
                targetLineValue ?: 0.0,
            ).coerceAtLeast(1.0)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
            ) {
                val h = size.height
                val w = size.width
                val barCount = points.size
                val slotW = w / barCount
                val barW = (slotW * 0.56f).coerceAtMost(28.dp.toPx())

                // Horizontal gridlines
                for (i in 0..2) {
                    val y = h * (i / 2f)
                    drawLine(
                        color = colors.borderSubtle,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                // Target line if provided
                if (targetLineValue != null && targetLineValue > 0.0) {
                    val ty = h - (targetLineValue / maxVal).toFloat() * (h * 0.9f)
                    drawLine(
                        color = colors.warning.copy(alpha = 0.85f),
                        start = Offset(0f, ty),
                        end = Offset(w, ty),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                    )
                }

                // Bars
                points.forEachIndexed { idx, pt ->
                    val ratio = (pt.value / maxVal).toFloat().coerceIn(0f, 1f) * progress.value
                    val bh = (ratio * h * 0.9f).coerceAtLeast(if (pt.value > 0) 4.dp.toPx() else 0f)
                    val x = idx * slotW + (slotW - barW) / 2f
                    val y = h - bh
                    if (bh > 0f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(barColor, barColor.copy(alpha = 0.55f))
                            ),
                            topLeft = Offset(x, y),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                points.forEach { pt ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GroupedBarChartCard(
    title: String,
    subtitle: String,
    points: List<ChartPoint>,
    primaryLabel: String = "Income",
    secondaryLabel: String = "Expenses",
    primaryColor: Color = DaylogThemeTokens.colors.income,
    secondaryColor: Color = DaylogThemeTokens.colors.expense,
    modifier: Modifier = Modifier,
) {
    val colors = DaylogThemeTokens.colors
    val progress = remember { Animatable(0f) }
    LaunchedEffect(points) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
    }

    DaylogCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(primaryLabel, primaryColor)
                LegendDot(secondaryLabel, secondaryColor)
            }
        }
        Spacer(Modifier.height(14.dp))

        val hasData = points.any { it.value > 0.0 || it.secondaryValue > 0.0 }
        if (!hasData) {
            EmptyStatePanel(
                icon = Icons.Rounded.BarChart,
                title = "No transactions in range",
                description = "Add income or spending to compare cash flow.",
            )
        } else {
            val maxVal = points.maxOf { max(it.value, it.secondaryValue) }.coerceAtLeast(1.0)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
            ) {
                val h = size.height
                val w = size.width
                for (i in 0..2) {
                    val y = h * (i / 2f)
                    drawLine(
                        color = colors.borderSubtle,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                val slotW = w / points.size
                val barW = (slotW * 0.28f).coerceAtMost(18.dp.toPx())
                val gap = 4.dp.toPx()

                points.forEachIndexed { idx, pt ->
                    val centerX = idx * slotW + slotW / 2f
                    val h1 = ((pt.value / maxVal).toFloat() * progress.value * h * 0.9f)
                        .coerceAtLeast(if (pt.value > 0) 4.dp.toPx() else 0f)
                    val h2 = ((pt.secondaryValue / maxVal).toFloat() * progress.value * h * 0.9f)
                        .coerceAtLeast(if (pt.secondaryValue > 0) 4.dp.toPx() else 0f)

                    if (h1 > 0f) {
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(centerX - barW - gap / 2f, h - h1),
                            size = Size(barW, h1),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }
                    if (h2 > 0f) {
                        drawRoundRect(
                            color = secondaryColor,
                            topLeft = Offset(centerX + gap / 2f, h - h2),
                            size = Size(barW, h2),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                points.forEach { pt ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(pt.label, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun LineChartCard(
    title: String,
    subtitle: String,
    points: List<ChartPoint>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    valueFormatter: (Double) -> String = { it.toInt().toString() },
    emptyText: String = "More entries are needed to plot this trend.",
) {
    val colors = DaylogThemeTokens.colors
    val progress = remember { Animatable(0f) }
    LaunchedEffect(points) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(480, easing = FastOutSlowInEasing))
    }

    DaylogCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            points.lastOrNull()?.let { latest ->
                Text(
                    text = valueFormatter(latest.value),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = lineColor,
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        if (points.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.ShowChart,
                title = "No trend yet",
                description = emptyText,
            )
        } else {
            val minVal = points.minOf { it.value }.coerceAtMost(0.0)
            val maxVal = points.maxOf { it.value }.coerceAtLeast(minVal + 1.0)
            val span = (maxVal - minVal).coerceAtLeast(1.0)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
            ) {
                val h = size.height
                val w = size.width
                val padY = 12.dp.toPx()
                val usableH = (h - padY * 2).coerceAtLeast(1f)

                for (i in 0..2) {
                    val y = padY + usableH * (i / 2f)
                    drawLine(
                        color = colors.borderSubtle,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                val coords = points.mapIndexed { idx, pt ->
                    val x = if (points.size == 1) w / 2f else (idx.toFloat() / (points.size - 1)) * w
                    val norm = ((pt.value - minVal) / span).toFloat()
                    val y = padY + usableH * (1f - norm * progress.value)
                    Offset(x, y)
                }

                if (coords.size >= 2) {
                    val fillPath = Path().apply {
                        moveTo(coords.first().x, h)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                        ),
                    )
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            val prev = coords[i - 1]
                            val cur = coords[i]
                            val cx = (prev.x + cur.x) / 2f
                            cubicTo(cx, prev.y, cx, cur.y, cur.x, cur.y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(
                            width = 2.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                coords.forEach { c ->
                    drawCircle(color = colors.card, radius = 5.dp.toPx(), center = c)
                    drawCircle(color = lineColor, radius = 3.2.dp.toPx(), center = c)
                }
            }
            Spacer(Modifier.height(8.dp))
            val labelsToShow = if (points.size <= 6) points else listOf(
                points.first(),
                points[points.size / 2],
                points.last(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                labelsToShow.forEach { pt ->
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                }
            }
        }
    }
}

@Composable
fun DonutChartCard(
    title: String,
    subtitle: String,
    slices: List<CategorySlice>,
    currency: CurrencyOption,
    modifier: Modifier = Modifier,
) {
    val colors = DaylogThemeTokens.colors
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(500, easing = FastOutSlowInEasing))
    }

    DaylogCard(modifier = modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.textPrimary)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        Spacer(Modifier.height(14.dp))

        if (slices.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.PieChart,
                title = "No spending breakdown",
                description = "Record expenses to see your spending by category.",
            )
        } else {
            val total = slices.sumOf { it.amount }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Box(
                    modifier = Modifier.size(136.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(132.dp)) {
                        var startAngle = -90f
                        val stroke = 20.dp.toPx()
                        slices.forEachIndexed { idx, slice ->
                            val sweep = slice.share * 360f * progress.value
                            drawArc(
                                color = ChartPalette[idx % ChartPalette.size],
                                startAngle = startAngle,
                                sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Butt),
                            )
                            startAngle += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "TOTAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                        )
                        Text(
                            text = DateAndFormat.formatCompactMoney(total, currency),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.textPrimary,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    slices.take(6).forEachIndexed { idx, slice ->
                        val color = ChartPalette[idx % ChartPalette.size]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Text(
                                    text = slice.category,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = "${(slice.share * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    val colors = DaylogThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
    }
}
