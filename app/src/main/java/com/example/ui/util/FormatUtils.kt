package com.example.ui.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object FormatUtils {
    private val currencyFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(Locale.US)

    private val compactCurrencyFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(Locale.US).apply {
            maximumFractionDigits = 0
        }

    fun formatCurrency(amount: Double): String = currencyFormat.format(amount)

    fun formatCompactCurrency(amount: Double): String {
        val rounded = abs(amount)
        return if (rounded >= 1000.0 && (amount % 1.0 == 0.0)) {
            compactCurrencyFormat.format(amount)
        } else {
            currencyFormat.format(amount)
        }
    }

    fun formatSignedCurrency(amount: Double): String {
        val formatted = currencyFormat.format(abs(amount))
        return when {
            amount > 0.005 -> "+$formatted"
            amount < -0.005 -> "-$formatted"
            else -> formatted
        }
    }

    fun formatDate(millis: Long): String {
        val formatter = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        return formatter.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        val formatter = SimpleDateFormat("MMM d", Locale.getDefault())
        return formatter.format(Date(millis))
    }

    fun formatMonthYear(millis: Long): String {
        val formatter = SimpleDateFormat("MMM yyyy", Locale.getDefault())
        return formatter.format(Date(millis))
    }

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun daysUntil(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val targetDay = startOfDayMillis(targetMillis)
        val today = startOfDayMillis(nowMillis)
        return TimeUnit.MILLISECONDS.toDays(targetDay - today).toInt()
    }

    fun dueDateRelativeLabel(dueMillis: Long, isPaidOff: Boolean): String {
        if (isPaidOff) return "Paid Off"
        val days = daysUntil(dueMillis)
        return when {
            days < -1 -> "${abs(days)}d overdue"
            days == -1 -> "1d overdue"
            days == 0 -> "Due today"
            days == 1 -> "Due tomorrow"
            days <= 7 -> "In ${days}d"
            else -> formatShortDate(dueMillis)
        }
    }
}
