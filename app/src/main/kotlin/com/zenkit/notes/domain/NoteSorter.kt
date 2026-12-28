package com.zenkit.notes.domain

import java.util.Locale

/** Sort orders offered on the home screen. Pinned notes always stay on top. */
enum class NoteSort { UPDATED, CREATED, TITLE }

object NoteSorter {
    val comparator: Comparator<Note> = comparatorFor(NoteSort.UPDATED)

    fun comparatorFor(sort: NoteSort): Comparator<Note> = when (sort) {
        NoteSort.UPDATED -> compareByDescending<Note> { it.pinned }
            .thenByDescending { it.updatedAt }
            .thenByDescending { it.id }

        NoteSort.CREATED -> compareByDescending<Note> { it.pinned }
            .thenByDescending { it.createdAt }
            .thenByDescending { it.id }

        NoteSort.TITLE -> compareByDescending<Note> { it.pinned }
            .thenBy { note -> if (NoteText.displayTitle(note.title, note.blocks).isBlank()) 1 else 0 }
            .thenBy { note -> NoteText.displayTitle(note.title, note.blocks).lowercase(Locale.ROOT) }
            .thenByDescending { it.updatedAt }
            .thenByDescending { it.id }
    }

    fun sorted(notes: List<Note>, sort: NoteSort = NoteSort.UPDATED): List<Note> =
        notes.sortedWith(comparatorFor(sort))
}
