package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object FormatUtils {
    private val englishMonths = arrayOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    private val shortEnglishMonths = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    private val marathiMonths = arrayOf(
        "जानेवारी", "फेब्रुवारी", "मार्च", "एप्रिल", "मे", "जून",
        "जुलै", "ऑगस्ट", "सप्टेंबर", "ऑक्टोबर", "नोव्हेंबर", "डिसेंबर"
    )

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        return makeMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun todayStartMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun makeMonthKey(year: Int, month1Based: Int): String {
        return String.format(Locale.US, "%04d-%02d", year, month1Based.coerceIn(1, 12))
    }

    fun parseMonthKey(monthKey: String): Pair<Int, Int> {
        val parts = monthKey.split("-")
        if (parts.size == 2) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            if (y != null && m != null && m in 1..12) return y to m
        }
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val (year, month) = parseMonthKey(monthKey)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 15)
            add(Calendar.MONTH, deltaMonths)
        }
        return makeMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun previousMonthKey(monthKey: String): String = shiftMonth(monthKey, -1)

    fun monthKeyFromMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return makeMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthEnglish(monthKey: String): String {
        val (year, month) = parseMonthKey(monthKey)
        return "${englishMonths[month - 1]} $year"
    }

    fun formatMonthShort(monthKey: String): String {
        val (year, month) = parseMonthKey(monthKey)
        return "${shortEnglishMonths[month - 1]} $year"
    }

    fun formatMonthMarathi(monthKey: String): String {
        val (year, month) = parseMonthKey(monthKey)
        return "${marathiMonths[month - 1]} $year"
    }

    fun formatMonthBilingual(monthKey: String): String {
        val (year, month) = parseMonthKey(monthKey)
        return "${englishMonths[month - 1]} $year (${marathiMonths[month - 1]})"
    }

    fun formatMonthLocalized(monthKey: String, strings: AppStrings): String {
        val (year, month) = parseMonthKey(monthKey)
        return "${strings.monthsFull[month - 1]} $year"
    }

    fun formatMonthShortLocalized(monthKey: String, strings: AppStrings): String {
        val (year, month) = parseMonthKey(monthKey)
        return "${strings.monthsShort[month - 1]} $year"
    }

    fun formatDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun formatDateGroupHeader(millis: Long, strings: AppStrings): String {
        val cal = Calendar.getInstance()
        val todayY = cal.get(Calendar.YEAR)
        val todayD = cal.get(Calendar.DAY_OF_YEAR)
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val targetY = target.get(Calendar.YEAR)
        val targetD = target.get(Calendar.DAY_OF_YEAR)
        val base = SimpleDateFormat("dd MMM yyyy, EEE", Locale.ENGLISH).format(Date(millis))
        return when {
            targetY == todayY && targetD == todayD -> "${strings.today} • $base"
            targetY == todayY && targetD == todayD - 1 -> "${strings.yesterday} • $base"
            else -> base
        }
    }

    fun dayKeyFromMillis(millis: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    /** Formats amount using Indian numbering commas (e.g., ₹1,24,500 or ₹850.50). */
    fun formatRupee(amount: Double): String {
        val negative = amount < -0.004
        val absVal = abs(amount)
        val rounded = (absVal * 100.0).roundToLong()
        val whole = rounded / 100
        val paise = rounded % 100
        val formattedWhole = formatIndianInteger(whole)
        val sign = if (negative) "-" else ""
        return if (paise == 0L) {
            "${sign}₹$formattedWhole"
        } else {
            "${sign}₹$formattedWhole.${String.format(Locale.US, "%02d", paise)}"
        }
    }

    fun formatRupeeAscii(amount: Double): String {
        val negative = amount < -0.004
        val absVal = abs(amount)
        val rounded = (absVal * 100.0).roundToLong()
        val whole = rounded / 100
        val paise = rounded % 100
        val formattedWhole = formatIndianInteger(whole)
        val sign = if (negative) "-" else ""
        return if (paise == 0L) {
            "${sign}Rs. $formattedWhole"
        } else {
            "${sign}Rs. $formattedWhole.${String.format(Locale.US, "%02d", paise)}"
        }
    }

    private fun formatIndianInteger(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val rest = s.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count == 2 && i > 0) {
                sb.append(',')
                count = 0
            }
        }
        return "${sb.reverse()},$lastThree"
    }

    fun formatCleanNumber(value: Double): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat("#.##", symbols)
        return df.format(value)
    }

    fun formatEditableNumber(value: Double?): String {
        if (value == null) return ""
        return formatCleanNumber(value)
    }

    fun sanitizeDecimalInput(raw: String): String {
        val sb = StringBuilder()
        var hasDot = false
        for (ch in raw) {
            if (ch.isDigit()) {
                sb.append(ch)
            } else if (ch == '.' && !hasDot) {
                hasDot = true
                if (sb.isEmpty()) sb.append('0')
                sb.append('.')
            }
        }
        return sb.toString()
    }
}
