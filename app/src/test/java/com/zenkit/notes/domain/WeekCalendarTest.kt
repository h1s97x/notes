package com.zenkit.notes.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeekCalendarTest {
    @Test
    fun `week starts on Monday and marks today`() {
        val thursday = LocalDate.of(2026, 12, 31)

        val week = WeekCalendar.currentWeek(thursday)

        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 12, 28), week.first().date)
        assertEquals(LocalDate.of(2027, 1, 3), week.last().date)
        assertEquals(listOf(thursday), week.filter { it.isToday }.map { it.date })
        assertTrue(week[3].isToday)
        assertFalse(week[0].isToday)
    }

    @Test
    fun `sunday belongs to the week that began on Monday`() {
        val sunday = LocalDate.of(2027, 1, 3)

        val week = WeekCalendar.currentWeek(sunday)

        assertEquals(LocalDate.of(2026, 12, 28), week.first().date)
        assertEquals(sunday, week.last().date)
        assertTrue(week.last().isToday)
    }

    @Test
    fun `monday starts its own week and leap day stays in the monday based week`() {
        val monday = LocalDate.of(2026, 12, 28)
        val mondayWeek = WeekCalendar.currentWeek(monday)
        assertEquals(monday, mondayWeek.first().date)
        assertEquals(LocalDate.of(2027, 1, 3), mondayWeek.last().date)
        assertTrue(mondayWeek.first().isToday)
        assertEquals(1, mondayWeek.count { it.isToday })

        val leapDay = LocalDate.of(2028, 2, 29)
        val leapWeek = WeekCalendar.currentWeek(leapDay)
        assertEquals(LocalDate.of(2028, 2, 28), leapWeek.first().date)
        assertEquals(LocalDate.of(2028, 3, 5), leapWeek.last().date)
        assertTrue(leapWeek[1].isToday)
        assertEquals(1, leapWeek.count { it.isToday })
    }

    @Test
    fun `week dates are consecutive and unique across year boundary`() {
        val week = WeekCalendar.currentWeek(LocalDate.of(2026, 12, 31))

        assertEquals(7, week.map { it.date }.distinct().size)
        week.zipWithNext().forEach { (a, b) -> assertEquals(a.date.plusDays(1), b.date) }
        assertEquals(1, week.count { it.isToday })
    }
}
