package com.zenkit.notes.domain

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NoteTimeFilterTest {
    private val sha = ZoneId.of("Asia/Shanghai")

    private fun at(iso: String, zone: ZoneId = ZoneOffset.UTC): Long =
        Instant.parse(iso).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `all never restricts results`() {
        assertNull(NoteTimeFilter.ALL.sinceMillis(at("2026-06-15T10:30:00Z"), ZoneOffset.UTC))
        assertNull(NoteTimeFilter.ALL.sinceMillis(0L, ZoneOffset.UTC))
    }

    @Test
    fun `ranges start at local midnight in utc`() {
        val now = at("2026-06-15T10:30:00Z")
        assertEquals(at("2026-06-15T00:00:00Z"), NoteTimeFilter.TODAY.sinceMillis(now, ZoneOffset.UTC))
        assertEquals(at("2026-06-09T00:00:00Z"), NoteTimeFilter.LAST_7_DAYS.sinceMillis(now, ZoneOffset.UTC))
        assertEquals(at("2026-05-17T00:00:00Z"), NoteTimeFilter.LAST_30_DAYS.sinceMillis(now, ZoneOffset.UTC))
    }

    @Test
    fun `ranges are computed in the local time zone`() {
        val now = at("2026-06-15T10:30:00Z")
        // 18:30 in Shanghai on June 15, whose midnight is 16:00Z on June 14.
        assertEquals(at("2026-06-14T16:00:00Z"), NoteTimeFilter.TODAY.sinceMillis(now, sha))
        assertEquals(at("2026-06-08T16:00:00Z"), NoteTimeFilter.LAST_7_DAYS.sinceMillis(now, sha))
        assertEquals(at("2026-05-16T16:00:00Z"), NoteTimeFilter.LAST_30_DAYS.sinceMillis(now, sha))
    }

    @Test
    fun `just after local midnight today starts at that midnight`() {
        // 00:30 on June 16 in Shanghai.
        val now = at("2026-06-15T16:30:00Z")
        assertEquals(at("2026-06-15T16:00:00Z"), NoteTimeFilter.TODAY.sinceMillis(now, sha))
        assertEquals(at("2026-06-09T16:00:00Z"), NoteTimeFilter.LAST_7_DAYS.sinceMillis(now, sha))
    }

    @Test
    fun `just before local midnight still belongs to the previous day`() {
        // 23:59 on June 15 in Shanghai.
        val now = at("2026-06-15T15:59:00Z")
        assertEquals(at("2026-06-14T16:00:00Z"), NoteTimeFilter.TODAY.sinceMillis(now, sha))
    }

    @Test
    fun `windows cover seven and thirty calendar days including today`() {
        val now = at("2026-06-15T10:30:00Z")
        val today = NoteTimeFilter.TODAY.sinceMillis(now, ZoneOffset.UTC)!!
        val week = NoteTimeFilter.LAST_7_DAYS.sinceMillis(now, ZoneOffset.UTC)!!
        val month = NoteTimeFilter.LAST_30_DAYS.sinceMillis(now, ZoneOffset.UTC)!!
        assertEquals(6L * 86_400_000L, today - week)
        assertEquals(29L * 86_400_000L, today - month)
    }

    @Test
    fun `default zone uses the device time zone`() {
        val now = at("2026-06-15T10:30:00Z")
        assertEquals(
            NoteTimeFilter.TODAY.sinceMillis(now, ZoneId.systemDefault()),
            NoteTimeFilter.TODAY.sinceMillis(now),
        )
    }
}
