package com.example.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateAndFormat {
    private val locale = Locale.getDefault()

    fun todayKey(): String = dateKeyFromMillis(System.currentTimeMillis())

    fun dateKeyFromMillis(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(millis))
    }

    fun millisFromDateKey(dateKey: String, hourOfDay: Int = 12, minute: Int = 0): Long {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = runCatching { sdf.parse(dateKey) }.getOrNull() ?: return System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun shiftDateKey(dateKey: String, days: Int): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millisFromDateKey(dateKey)
            add(Calendar.DAY_OF_YEAR, days)
        }
        return dateKeyFromMillis(cal.timeInMillis)
    }

    fun monthKey(dateKey: String): String =
        if (dateKey.length >= 7) dateKey.substring(0, 7) else todayKey().substring(0, 7)

    fun shiftMonth(year: Int, monthZeroBased: Int, delta: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun monthDisplayLabel(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", locale).format(cal.time)
    }

    fun shortMonthLabel(monthKey: String): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        val parsed = runCatching { sdf.parse(monthKey) }.getOrNull() ?: return monthKey
        return SimpleDateFormat("MMM", locale).format(parsed)
    }

    fun shortDayLabel(dateKey: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = runCatching { sdf.parse(dateKey) }.getOrNull() ?: return dateKey
        return SimpleDateFormat("EEE", locale).format(parsed)
    }

    fun shortDateLabel(dateKey: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = runCatching { sdf.parse(dateKey) }.getOrNull() ?: return dateKey
        return SimpleDateFormat("dd MMM", locale).format(parsed)
    }

    fun fullDateLabel(dateKey: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = runCatching { sdf.parse(dateKey) }.getOrNull() ?: return dateKey
        return SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(parsed)
    }

    fun compactDateLabel(dateKey: String): String {
        val today = todayKey()
        if (dateKey == today) return "Today"
        if (dateKey == shiftDateKey(today, -1)) return "Yesterday"
        return shortDateLabel(dateKey)
    }

    fun timeLabel(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("hh:mm a", locale).format(Date(millis))
    }

    fun greetingForNow(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour < 5 -> "Still awake"
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            hour < 21 -> "Good evening"
            else -> "Good night"
        }
    }

    fun formatMoney(amount: Double, currency: CurrencyOption, showSign: Boolean = false): String {
        val absVal = kotlin.math.abs(amount)
        val symbols = DecimalFormatSymbols(
            if (currency == CurrencyOption.INR) Locale("en", "IN") else Locale.US
        )
        val pattern = when {
            currency == CurrencyOption.JPY -> "#,##0"
            absVal % 1.0 == 0.0 -> "#,##0"
            else -> "#,##0.00"
        }
        val formatted = if (currency == CurrencyOption.INR) {
            formatIndianNumber(absVal, absVal % 1.0 != 0.0)
        } else {
            DecimalFormat(pattern, symbols).format(absVal)
        }
        val sign = when {
            amount < 0 -> "-"
            showSign && amount > 0 -> "+"
            else -> ""
        }
        return "$sign${currency.symbol}$formatted"
    }

    fun formatCompactMoney(amount: Double, currency: CurrencyOption): String {
        val absVal = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 100000 && currency == CurrencyOption.INR ->
                "$sign${currency.symbol}${String.format(Locale.US, "%.1fL", absVal / 100000.0)}"
            absVal >= 1000 ->
                "$sign${currency.symbol}${String.format(Locale.US, "%.1fk", absVal / 1000.0)}"
            else -> "$sign${currency.symbol}${absVal.toInt()}"
        }
    }

    private fun formatIndianNumber(value: Double, showDecimals: Boolean): String {
        val whole = value.toLong()
        val wholeStr = whole.toString()
        val grouped = if (wholeStr.length <= 3) {
            wholeStr
        } else {
            val last3 = wholeStr.takeLast(3)
            val rest = wholeStr.dropLast(3)
            val sb = StringBuilder()
            var count = 0
            for (i in rest.length - 1 downTo 0) {
                sb.append(rest[i])
                count++
                if (count == 2 && i != 0) {
                    sb.append(',')
                    count = 0
                }
            }
            "${sb.reverse()},$last3"
        }
        return if (showDecimals) {
            val dec = String.format(Locale.US, "%.2f", value - whole).drop(1)
            "$grouped$dec"
        } else {
            grouped
        }
    }

    fun daysInMonth(year: Int, monthZeroBased: Int): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun firstDayOfWeekOffset(year: Int, monthZeroBased: Int): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        // Sunday = 0 .. Saturday = 6
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    fun buildDateKey(year: Int, monthZeroBased: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day)

    fun startOfWeekKey(dateKey: String = todayKey()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millisFromDateKey(dateKey)
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        return dateKeyFromMillis(cal.timeInMillis)
    }

    fun startOfYearKey(dateKey: String = todayKey()): String =
        "${dateKey.take(4)}-01-01"
}
