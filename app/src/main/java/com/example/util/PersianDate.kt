package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class JalaliDateParts(val year: Int, val month: Int, val day: Int) {
    fun formatSlash(): String =
        "${year}/${month.toString().padStart(2, '0')}/${day.toString().padStart(2, '0')}"

    fun formatPersianLong(): String =
        "${PersianDate.toPersianDigits(day.toString())} ${PersianDate.monthNames[month - 1]} ${PersianDate.toPersianDigits(year.toString())}"
}

object PersianDate {
    val monthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    private val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    fun todayParts(): JalaliDateParts {
        val cal = Calendar.getInstance()
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun todayString(): String = todayParts().formatSlash()

    fun todayPersianLong(): String = todayParts().formatPersianLong()

    fun fromMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        ).formatSlash()
    }

    /** Gregorian to Jalali conversion using the JDF algorithm. */
    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): JalaliDateParts {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) +
            ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDateParts(jy, jm, jd)
    }

    fun jalaliToMillis(year: Int, month: Int, day: Int): Long {
        val g = jalaliToGregorian(year, month, day)
        val cal = Calendar.getInstance().apply {
            set(g.first, g.second - 1, g.third, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun jalaliToGregorian(jyInput: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val jy = jyInput + 1595
        var days = -355668 + (365 * jy) + ((jy / 33) * 8) + (((jy % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(
            0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return Triple(gy, gm, gd)
    }

    fun parseJalali(slash: String): JalaliDateParts {
        val clean = toEnglishDigits(slash).trim().split("/")
        return if (clean.size == 3) {
            JalaliDateParts(
                year = clean[0].toIntOrNull() ?: todayParts().year,
                month = (clean[1].toIntOrNull() ?: 1).coerceIn(1, 12),
                day = (clean[2].toIntOrNull() ?: 1).coerceIn(1, 31)
            )
        } else todayParts()
    }

    /** Returns the Jalali Saturday that begins the week containing the given date. */
    fun startOfJalaliWeek(jalaliDate: String): String {
        val date = parseJalali(jalaliDate)
        val calendar = Calendar.getInstance().apply {
            timeInMillis = jalaliToMillis(date.year, date.month, date.day)
        }
        val daysSinceSaturday =
            (calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SATURDAY + 7) % 7
        calendar.add(Calendar.DAY_OF_MONTH, -daysSinceSaturday)
        return fromMillis(calendar.timeInMillis)
    }

    fun isJalaliLeapYear(year: Int): Boolean {
        val mod = ((year + 2346) % 2820) % 128
        return intArrayOf(
            0, 4, 8, 12, 16, 20, 24, 29, 33, 37, 41, 45, 49, 53, 57, 62,
            66, 70, 74, 78, 82, 86, 90, 95, 99, 103, 107, 111, 115, 119, 124
        ).contains(mod)
    }

    fun daysInJalaliMonth(year: Int, month: Int): Int = when {
        month <= 6 -> 31
        month <= 11 -> 30
        isJalaliLeapYear(year) -> 30
        else -> 29
    }

    fun toPersianDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') sb.append(persianDigits[ch - '0']) else sb.append(ch)
        }
        return sb.toString()
    }

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val pi = persianDigits.indexOf(ch)
            val ai = arabicDigits.indexOf(ch)
            when {
                pi >= 0 -> sb.append(('0' + pi))
                ai >= 0 -> sb.append(('0' + ai))
                ch == '٫' -> sb.append('.')
                ch == '٬' || ch == ',' -> {}
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatNumber(value: Long): String {
        val symbols = DecimalFormatSymbols(Locale.US).apply { groupingSeparator = '٬' }
        val df = DecimalFormat("#,###", symbols)
        val formatted = df.format(abs(value))
        val sign = if (value < 0) "-" else ""
        return sign + toPersianDigits(formatted)
    }

    fun formatToman(value: Long): String = "${formatNumber(value)} تومان"

    fun formatKg(kg: Double): String {
        val isNegative = kg < -0.0001
        val absVal = abs(kg)
        val formatted = if (absVal == absVal.toLong().toDouble()) {
            absVal.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", absVal).trimEnd('0').trimEnd('.')
        }
        val sign = if (isNegative) "-" else ""
        return sign + toPersianDigits(formatted)
    }

    /** Invoice weight format with exactly two decimal places. */
    fun formatKgInvoice(kg: Double): String {
        val isNegative = kg < -0.0001
        val absVal = abs(kg)
        val formatted = String.format(Locale.US, "%.2f", absVal)
        val sign = if (isNegative) "-" else ""
        return sign + toPersianDigits(formatted)
    }

    fun formatKgWithUnit(kg: Double): String = "${formatKg(kg)} کیلوگرم"

    fun parseLongSmart(raw: String): Long {
        val cleaned = toEnglishDigits(raw).replace(" ", "").trim()
        if (cleaned.isEmpty() || cleaned == "-") return 0L
        return cleaned.toDoubleOrNull()?.toLong() ?: 0L
    }

    fun parseDoubleSmart(raw: String): Double {
        val cleaned = toEnglishDigits(raw).replace(" ", "").replace("/", ".").trim()
        if (cleaned.isEmpty() || cleaned == "-") return 0.0
        return cleaned.toDoubleOrNull() ?: 0.0
    }

    private val ones = arrayOf("", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه")
    private val teens = arrayOf(
        "ده", "یازده", "دوازده", "سیزده", "چهارده",
        "پانزده", "شانزده", "هفده", "هجده", "نوزده"
    )
    private val tens = arrayOf("", "", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود")
    private val hundreds = arrayOf(
        "", "صد", "دویست", "سیصد", "چهارصد", "پانصد",
        "ششصد", "هفتصد", "هشتصد", "نهصد"
    )
    private val scales = arrayOf("", "هزار", "میلیون", "میلیارد", "تریلیون")

    fun numberToPersianWords(value: Long): String {
        if (value == 0L) return "صفر تومان"
        val isNeg = value < 0
        var num = abs(value)
        val parts = mutableListOf<String>()
        var scaleIdx = 0
        while (num > 0 && scaleIdx < scales.size) {
            val chunk = (num % 1000).toInt()
            if (chunk != 0) {
                val chunkWords = convertThreeDigits(chunk)
                val scale = scales[scaleIdx]
                parts.add(if (scale.isNotEmpty()) "$chunkWords $scale" else chunkWords)
            }
            num /= 1000
            scaleIdx++
        }
        val text = parts.reversed().joinToString(" و ")
        return (if (isNeg) "منفی " else "") + text + " تومان"
    }

    private fun convertThreeDigits(num: Int): String {
        val h = num / 100
        val rem = num % 100
        val parts = mutableListOf<String>()
        if (h > 0) parts.add(hundreds[h])
        if (rem in 10..19) {
            parts.add(teens[rem - 10])
        } else {
            val t = rem / 10
            val o = rem % 10
            if (t > 0) parts.add(tens[t])
            if (o > 0) parts.add(ones[o])
        }
        return parts.joinToString(" و ")
    }
}
