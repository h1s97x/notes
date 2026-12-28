package com.zenkit.notes.domain

import java.time.Instant
import java.time.ZoneId

enum class NoteTimeKind {
    TODAY,
    YESTERDAY,
    THIS_YEAR,
    EARLIER,
}

data class NoteTimeLabel(
    val kind: NoteTimeKind,
    val year: Int,
    val month: Int,
    val day: Int,
    val time: String,
)

object NoteTime {
    fun label(timestampMillis: Long, nowMillis: Long, zone: ZoneId): NoteTimeLabel {
        val timestamp = Instant.ofEpochMilli(timestampMillis).atZone(zone)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val date = timestamp.toLocalDate()
        val kind = when {
            date == today -> NoteTimeKind.TODAY
            date == today.minusDays(1) -> NoteTimeKind.YESTERDAY
            date.year == today.year -> NoteTimeKind.THIS_YEAR
            else -> NoteTimeKind.EARLIER
        }
        return NoteTimeLabel(
            kind = kind,
            year = date.year,
            month = date.monthValue,
            day = date.dayOfMonth,
            time = clock(timestampMillis, zone),
        )
    }

    fun clock(timestampMillis: Long, zone: ZoneId): String {
        val time = Instant.ofEpochMilli(timestampMillis).atZone(zone).toLocalTime()
        return "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
    }
}
