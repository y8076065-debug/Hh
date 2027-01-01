package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AccentOption

@Immutable
data class DaylogColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val card: Color,
    val cardElevated: Color,
    val border: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentContainer: Color,
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val warning: Color,
)

val LocalDaylogColors = staticCompositionLocalOf {
    DaylogColors(
        isDark = true,
        background = ObsidianBg,
        surface = ObsidianSurface,
        card = ObsidianCard,
        cardElevated = ObsidianCardElevated,
        border = ObsidianBorder,
        borderSubtle = ObsidianBorderSubtle,
        textPrimary = ObsidianTextPrimary,
        textSecondary = ObsidianTextSecondary,
        textTertiary = ObsidianTextTertiary,
        accent = ElectricBlue,
        accentSecondary = SoftPurple,
        accentContainer = ElectricBlueContainer,
        income = IncomeGreen,
        incomeContainer = IncomeGreenSoft,
        expense = ExpenseRose,
        expenseContainer = ExpenseRoseSoft,
        warning = WarningAmber,
    )
}

val DaylogShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

private fun accentTokens(accent: AccentOption, isDark: Boolean): Triple<Color, Color, Color> = when (accent) {
    AccentOption.ELECTRIC_BLUE -> Triple(
        ElectricBlue,
        SoftPurple,
        if (isDark) ElectricBlueContainer else Color(0xFFE5EEFF),
    )
    AccentOption.SOFT_PURPLE -> Triple(
        SoftPurple,
        ElectricBlue,
        if (isDark) SoftPurpleContainer else Color(0xFFF0EAFF),
    )
    AccentOption.MINT_PULSE -> Triple(
        MintPulse,
        CyanAccent,
        if (isDark) MintPulseContainer else Color(0xFFE0F7F4),
    )
    AccentOption.SOLAR_AMBER -> Triple(
        SolarAmber,
        ExpenseRose,
        if (isDark) SolarAmberContainer else Color(0xFFFFF3DD),
    )
}

private fun buildColorScheme(isDark: Boolean, primary: Color, secondary: Color, primaryContainer: Color): ColorScheme =
    if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = if (primary == SolarAmber || primary == MintPulse) Color(0xFF0A0D14) else Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = ObsidianTextPrimary,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = ObsidianCardElevated,
            onSecondaryContainer = ObsidianTextPrimary,
            tertiary = IncomeGreen,
            onTertiary = Color(0xFF0A0D14),
            background = ObsidianBg,
            onBackground = ObsidianTextPrimary,
            surface = ObsidianSurface,
            onSurface = ObsidianTextPrimary,
            surfaceVariant = ObsidianCard,
            onSurfaceVariant = ObsidianTextSecondary,
            surfaceContainerLowest = ObsidianBg,
            surfaceContainerLow = ObsidianSurface,
            surfaceContainer = ObsidianCard,
            surfaceContainerHigh = ObsidianCardElevated,
            surfaceContainerHighest = Color(0xFF232D42),
            outline = ObsidianBorder,
            outlineVariant = ObsidianBorderSubtle,
            error = ExpenseRose,
            onError = Color.White,
            errorContainer = ExpenseRoseSoft,
            onErrorContainer = Color(0xFFFFCCD5),
        )
    } else {
        lightColorScheme(
            primary = if (primary == MintPulse) MintPulseDark else if (primary == SolarAmber) SolarAmberDark else primary,
            onPrimary = Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = LightTextPrimary,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = LightCardElevated,
            onSecondaryContainer = LightTextPrimary,
            tertiary = IncomeGreen,
            onTertiary = Color.White,
            background = LightBg,
            onBackground = LightTextPrimary,
            surface = LightSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = LightCardElevated,
            onSurfaceVariant = LightTextSecondary,
            surfaceContainerLowest = LightSurface,
            surfaceContainerLow = Color(0xFFF8FAFD),
            surfaceContainer = LightSurface,
            surfaceContainerHigh = LightCardElevated,
            surfaceContainerHighest = Color(0xFFE3E9F4),
            outline = LightBorder,
            outlineVariant = LightBorderSubtle,
            error = ExpenseRose,
            onError = Color.White,
            errorContainer = ExpenseRoseLightBg,
            onErrorContainer = Color(0xFF9F1239),
        )
    }

@Composable
fun DaylogTheme(
    darkTheme: Boolean = true,
    accentOption: AccentOption = AccentOption.ELECTRIC_BLUE,
    content: @Composable () -> Unit,
) {
    val (primary, secondary, container) = accentTokens(accentOption, darkTheme)
    val daylogColors = if (darkTheme) {
        DaylogColors(
            isDark = true,
            background = ObsidianBg,
            surface = ObsidianSurface,
            card = ObsidianCard,
            cardElevated = ObsidianCardElevated,
            border = ObsidianBorder,
            borderSubtle = ObsidianBorderSubtle,
            textPrimary = ObsidianTextPrimary,
            textSecondary = ObsidianTextSecondary,
            textTertiary = ObsidianTextTertiary,
            accent = primary,
            accentSecondary = secondary,
            accentContainer = container,
            income = IncomeGreen,
            incomeContainer = IncomeGreenSoft,
            expense = ExpenseRose,
            expenseContainer = ExpenseRoseSoft,
            warning = WarningAmber,
        )
    } else {
        DaylogColors(
            isDark = false,
            background = LightBg,
            surface = LightSurface,
            card = LightCard,
            cardElevated = LightCardElevated,
            border = LightBorder,
            borderSubtle = LightBorderSubtle,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textTertiary = LightTextTertiary,
            accent = if (primary == MintPulse) MintPulseDark else if (primary == SolarAmber) SolarAmberDark else primary,
            accentSecondary = secondary,
            accentContainer = container,
            income = Color(0xFF16A34A),
            incomeContainer = IncomeGreenLightBg,
            expense = Color(0xFFE11D48),
            expenseContainer = ExpenseRoseLightBg,
            warning = SolarAmberDark,
        )
    }

    val colorScheme = buildColorScheme(darkTheme, primary, secondary, container)

    CompositionLocalProvider(LocalDaylogColors provides daylogColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DaylogTypography,
            shapes = DaylogShapes,
            content = content,
        )
    }
}

object DaylogThemeTokens {
    val colors: DaylogColors
        @Composable
        get() = LocalDaylogColors.current
}
