package com.gmscreen.accessible.util

import java.util.Calendar
import java.util.Date

object JalaliCalendar {

    val JALALI_MONTH_NAMES = listOf(
        "", "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gDm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy else gy - 1
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gDm[gm - 1]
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
        return Triple(jy, jm, jd)
    }

    fun formatRecordingFilename(
        pattern: String,
        recCounter: Int,
        channelName: String,
        ext: String,
        customName: String = ""
    ): String {
        val cal = Calendar.getInstance()
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)

        val (jy, jm, jd) = gregorianToJalali(gy, gm, gd)
        val safeCh = channelName.replace(Regex("[\\\\/*?:\"<>|]"), "_").trim().ifEmpty { "Channel" }
        val cntStr = "%02d".format(recCounter)
        val cleanExt = if (ext.startsWith(".")) ext else ".$ext"

        if (pattern == "custom" && customName.isNotBlank()) {
            val safeCustom = customName.replace(Regex("[\\\\/*?:\"<>|]"), "_").trim()
            if (safeCustom.isNotBlank()) {
                val dateStr = "%04d-%02d-%02d".format(jy, jm, jd)
                return "%s_%s_%s%s".format(cntStr, safeCustom, dateStr, cleanExt)
            }
        }

        val mName = if (jm in 1..12) JALALI_MONTH_NAMES[jm] else jm.toString()

        return when (pattern) {
            "jalali_month_year" -> {
                val dateStr = "$jd $mName $jy"
                "${cntStr}_${safeCh}_${dateStr}${cleanExt}"
            }
            "jalali_month" -> {
                val dateStr = "$jd $mName"
                "${cntStr}_${safeCh}_${dateStr}${cleanExt}"
            }
            "gregorian" -> {
                val dateStr = "%04d-%02d-%02d".format(gy, gm, gd)
                "${cntStr}_${safeCh}_${dateStr}${cleanExt}"
            }
            else -> { // "jalali_numeric" (default)
                val dateStr = "%04d-%02d-%02d".format(jy, jm, jd)
                "${cntStr}_${safeCh}_${dateStr}${cleanExt}"
            }
        }
    }

    fun formatJalaliLogFilename(ext: String): String {
        val cal = Calendar.getInstance()
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)

        val (jy, jm, jd) = gregorianToJalali(gy, gm, gd)
        val mName = if (jm in 1..12) JALALI_MONTH_NAMES[jm] else "$jm"
        val cleanExt = if (ext.startsWith(".")) ext else ".$ext"
        return "گزارش_سیستم_${jd}_${mName}_${jy}_ساعت_${hour}_و_${minute}$cleanExt"
    }

    fun isJalaliLeapYear(jy: Int): Boolean {
        val breaks = intArrayOf(1, 5, 9, 13, 17, 22, 26, 30)
        val mod = ((jy - 474) % 128 + 128) % 128
        val rem33 = ((jy + 2346) % 33 + 33) % 33
        return rem33 in breaks || mod == 0
    }

    fun daysInJalaliMonth(jy: Int, jm: Int): Int {
        return when {
            jm in 1..6 -> 31
            jm in 7..11 -> 30
            jm == 12 -> if (isJalaliLeapYear(jy)) 30 else 29
            else -> 30
        }
    }

    fun daysInGregorianMonth(gy: Int, gm: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, gy)
        cal.set(Calendar.MONTH, (gm - 1).coerceIn(0, 11))
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        var jYear = jy - 979
        val jMonth = jm - 1
        val jDay = jd - 1
        var jDayNo = 365 * jYear + (jYear / 33) * 8 + ((jYear % 33 + 3) / 4)
        for (i in 0 until jMonth) {
            jDayNo += if (i < 6) 31 else 30
        }
        jDayNo += jDay

        var gDayNo = jDayNo + 79
        var gy = 1600 + 400 * (gDayNo / 146097)
        gDayNo %= 146097
        var leap = true
        if (gDayNo >= 36525) {
            gDayNo--
            gy += 100 * (gDayNo / 36524)
            gDayNo %= 36524
            if (gDayNo >= 365) {
                gDayNo++
            } else {
                leap = false
            }
        }
        gy += 4 * (gDayNo / 1461)
        gDayNo %= 1461
        if (gDayNo >= 366) {
            leap = false
            gDayNo--
            gy += gDayNo / 365
            gDayNo %= 365
        }
        val gDm = intArrayOf(31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gmIdx = 0
        while (gmIdx < 12 && gDayNo >= gDm[gmIdx]) {
            gDayNo -= gDm[gmIdx]
            gmIdx++
        }
        return Triple(gy, gmIdx + 1, gDayNo + 1)
    }

    fun formatDateLabel(gy: Int, gm: Int, gd: Int, useJalali: Boolean): String {
        return if (useJalali) {
            val (jy, jm, jd) = gregorianToJalali(gy, gm, gd)
            val mName = if (jm in 1..12) JALALI_MONTH_NAMES[jm] else "%02d".format(jm)
            "$jd $mName $jy (%04d-%02d-%02d)".format(jy, jm, jd)
        } else {
            "%04d-%02d-%02d".format(gy, gm, gd)
        }
    }
}
