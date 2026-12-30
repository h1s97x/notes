package com.zenkit.notes.domain

import java.time.Instant
import java.time.ZoneId

/** Quick time ranges offered by the home filter sheet. */
enum class NoteTimeFilter { ALL, TODAY, LAST_7_DAYS, LAST_30_DAYS }

/**
 * Lower bound (inclusive) of notes updated within the chosen range, or null when the filter is
 * inactive. Ranges are calendar based in the device time zone: TODAY starts at local midnight,
 * LAST_7_DAYS covers today plus the previous six days, LAST_30_DAYS today plus 29 days.
 */
fun NoteTimeFilter.sinceMillis(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
    val daysBack = when (this) {
        NoteTimeFilter.ALL -> return null
        NoteTimeFilter.TODAY -> 0L
        NoteTimeFilter.LAST_7_DAYS -> 6L
        NoteTimeFilter.LAST_30_DAYS -> 29L
    }
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return today.minusDays(daysBack).atStartOfDay(zone).toInstant().toEpochMilli()
}
