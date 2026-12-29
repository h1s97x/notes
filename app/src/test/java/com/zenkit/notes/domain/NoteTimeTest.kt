package com.zenkit.notes.domain

import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class NoteTimeTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `uses 24 hour clock for today`() {
        val label = NoteTime.label(
            timestampMillis = millis(2026, 12, 28, 17, 5),
            nowMillis = millis(2026, 12, 28, 20, 0),
            zone = zone,
        )

        assertEquals(NoteTimeKind.TODAY, label.kind)
        assertEquals("17:05", label.time)
    }

    @Test
    fun `yesterday is decided by calendar date rather than 24 hours`() {
        val label = NoteTime.label(
            timestampMillis = millis(2026, 12, 27, 23, 55),
            nowMillis = millis(2026, 12, 28, 0, 30),
            zone = zone,
        )

        assertEquals(NoteTimeKind.YESTERDAY, label.kind)
        assertEquals("23:55", label.time)
    }

    @Test
    fun `same year and earlier year expose date parts`() {
        val sameYear = NoteTime.label(
            timestampMillis = millis(2026, 1, 2, 8, 7),
            nowMillis = millis(2026, 12, 28, 9, 0),
            zone = zone,
        )
        val lastDayOfPreviousYear = NoteTime.label(
            timestampMillis = millis(2025, 12, 31, 22, 0),
            nowMillis = millis(2026, 1, 1, 0, 1),
            zone = zone,
        )
        val earlier = NoteTime.label(
            timestampMillis = millis(2025, 12, 30, 0, 0),
            nowMillis = millis(2026, 1, 1, 0, 1),
            zone = zone,
        )

        assertEquals(NoteTimeKind.THIS_YEAR, sameYear.kind)
        assertEquals(listOf(2026, 1, 2, "08:07"), listOf(sameYear.year, sameYear.month, sameYear.day, sameYear.time))
        assertEquals(NoteTimeKind.YESTERDAY, lastDayOfPreviousYear.kind)
        assertEquals("22:00", lastDayOfPreviousYear.time)
        assertEquals(NoteTimeKind.EARLIER, earlier.kind)
        assertEquals(listOf(2025, 12, 30, "00:00"), listOf(earlier.year, earlier.month, earlier.day, earlier.time))
    }

    @Test
    fun `clock pads midnight and single digit minutes`() {
        assertEquals("00:00", NoteTime.clock(millis(2026, 1, 2, 0, 0), zone))
        assertEquals("00:05", NoteTime.clock(millis(2026, 1, 2, 0, 5), zone))

        val label = NoteTime.label(
            timestampMillis = millis(2026, 12, 28, 0, 0),
            nowMillis = millis(2026, 12, 28, 0, 1),
            zone = zone,
        )
        assertEquals(NoteTimeKind.TODAY, label.kind)
        assertEquals("00:00", label.time)
    }

    @Test
    fun `label resolves the calendar day in the provided zone`() {
        val timestamp = ZonedDateTime.of(2026, 12, 28, 23, 30, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        val now = ZonedDateTime.of(2026, 12, 29, 0, 10, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

        val inShanghai = NoteTime.label(timestamp, now, zone)
        assertEquals(NoteTimeKind.TODAY, inShanghai.kind)
        assertEquals("07:30", inShanghai.time)
        assertEquals(listOf(2026, 12, 29), listOf(inShanghai.year, inShanghai.month, inShanghai.day))

        val inUtc = NoteTime.label(timestamp, now, ZoneOffset.UTC)
        assertEquals(NoteTimeKind.YESTERDAY, inUtc.kind)
        assertEquals("23:30", inUtc.time)
        assertEquals(listOf(2026, 12, 28), listOf(inUtc.year, inUtc.month, inUtc.day))
    }

    @Test
    fun `future timestamps on the same day are today and later dates stay this year`() {
        val laterToday = NoteTime.label(
            timestampMillis = millis(2026, 12, 28, 23, 59),
            nowMillis = millis(2026, 12, 28, 8, 0),
            zone = zone,
        )
        assertEquals(NoteTimeKind.TODAY, laterToday.kind)
        assertEquals("23:59", laterToday.time)

        val tomorrow = NoteTime.label(
            timestampMillis = millis(2026, 12, 29, 0, 0),
            nowMillis = millis(2026, 12, 28, 23, 59),
            zone = zone,
        )
        assertEquals(NoteTimeKind.THIS_YEAR, tomorrow.kind)
        assertEquals(listOf(2026, 12, 29, "00:00"), listOf(tomorrow.year, tomorrow.month, tomorrow.day, tomorrow.time))

        val nextYear = NoteTime.label(
            timestampMillis = millis(2027, 1, 1, 0, 0),
            nowMillis = millis(2026, 12, 31, 23, 59),
            zone = zone,
        )
        assertEquals(NoteTimeKind.EARLIER, nextYear.kind)
    }
}
