package com.zenkit.notes.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class WeekDay(
    val date: LocalDate,
    val isToday: Boolean,
)

object WeekCalendar {
    fun currentWeek(today: LocalDate): List<WeekDay> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0L..6L).map { offset ->
            val date = monday.plusDays(offset)
            WeekDay(date = date, isToday = date == today)
        }
    }
}
