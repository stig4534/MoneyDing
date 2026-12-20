package com.autoledgermy.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

object TimeRanges {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun thisWeekRange(today: LocalDate = LocalDate.now()): Pair<Long, Long> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val nextMonday = monday.plusWeeks(1)
        return monday.toEpochStart() to nextMonday.toEpochStart()
    }

    fun lastWeekRange(today: LocalDate = LocalDate.now()): Pair<Long, Long> {
        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val prevMonday = thisMonday.minusWeeks(1)
        return prevMonday.toEpochStart() to thisMonday.toEpochStart()
    }

    fun thisMonthRange(today: LocalDate = LocalDate.now()): Pair<Long, Long> {
        val first = today.withDayOfMonth(1)
        val nextFirst = first.plusMonths(1)
        return first.toEpochStart() to nextFirst.toEpochStart()
    }

    fun lastMonthRange(today: LocalDate = LocalDate.now()): Pair<Long, Long> {
        val thisFirst = today.withDayOfMonth(1)
        val prevFirst = thisFirst.minusMonths(1)
        return prevFirst.toEpochStart() to thisFirst.toEpochStart()
    }

    fun twoMonthsAgoRange(today: LocalDate = LocalDate.now()): Pair<Long, Long> {
        val prevFirst = today.withDayOfMonth(1).minusMonths(1)
        val prev2First = prevFirst.minusMonths(1)
        return prev2First.toEpochStart() to prevFirst.toEpochStart()
    }

    private fun LocalDate.toEpochStart(): Long =
        atStartOfDay(zone).toInstant().toEpochMilli()
}
