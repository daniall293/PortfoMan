package com.portfoman.data

import java.time.LocalDate
import java.time.ZoneId

data class JalaliDate(val year: Int, val month: Int, val day: Int)

object PersianCalendar {
    val monthNames = listOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور", "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")

    fun fromGregorian(date: LocalDate): JalaliDate {
        val gy = date.year
        val gm = date.monthValue
        val gd = date.dayOfMonth
        val g = intArrayOf(0,31,59,90,120,151,181,212,243,273,304,334)
        val y2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + 365 * gy + (y2 + 3) / 4 - (y2 + 99) / 100 + (y2 + 399) / 400 + gd + g[gm - 1]
        var jy = -1595 + 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        return if (days < 186) JalaliDate(jy, 1 + days / 31, 1 + days % 31)
        else JalaliDate(jy, 7 + (days - 186) / 30, 1 + (days - 186) % 30)
    }

    fun currentMonthBoundsMillis(zone: ZoneId = ZoneId.of("Asia/Tehran")): Pair<Long, Long> {
        val today = LocalDate.now(zone)
        val jalali = fromGregorian(today)
        val startDate = today.minusDays((jalali.day - 1).toLong())
        var endDate = startDate.plusDays(28)
        while (fromGregorian(endDate).month == jalali.month && fromGregorian(endDate).year == jalali.year) endDate = endDate.plusDays(1)
        return startDate.atStartOfDay(zone).toInstant().toEpochMilli() to endDate.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun currentMonthTitle(): String {
        val date = fromGregorian(java.time.Instant.now().atZone(ZoneId.of("Asia/Tehran")).toLocalDate())
        return "${monthNames[date.month - 1]} ${date.year}"
    }
}
