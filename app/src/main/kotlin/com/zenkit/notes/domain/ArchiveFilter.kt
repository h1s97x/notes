package com.zenkit.notes.domain

import java.util.Locale

/** Sort orders offered on the archive screen. */
enum class ArchiveSort { ARCHIVED, UPDATED, TITLE }

/** In-memory search, time filter and ordering for archived notes. */
object ArchiveFilter {
    fun filter(
        notes: List<Note>,
        query: String = "",
        sinceMillis: Long? = null,
        sort: ArchiveSort = ArchiveSort.ARCHIVED,
    ): List<Note> {
        val matched = notes.filter { note ->
            (sinceMillis == null || note.updatedAt >= sinceMillis) &&
                NoteFts.matches(note, query)
        }
        return matched.sortedWith(comparatorFor(sort))
    }

    fun comparatorFor(sort: ArchiveSort): Comparator<Note> = when (sort) {
        ArchiveSort.ARCHIVED -> compareByDescending<Note> { it.archivedAt ?: Long.MIN_VALUE }
            .thenByDescending { it.id }

        ArchiveSort.UPDATED -> compareByDescending<Note> { it.updatedAt }
            .thenByDescending { it.id }

        ArchiveSort.TITLE -> compareBy<Note> { note ->
            if (NoteText.displayTitle(note.title, note.blocks).isBlank()) 1 else 0
        }.thenBy { note ->
            NoteText.displayTitle(note.title, note.blocks).lowercase(Locale.ROOT)
        }.thenByDescending { it.updatedAt }
            .thenByDescending { it.id }
    }
}
