package com.zenkit.notes.domain

object NoteSorter {
    val comparator: Comparator<Note> = compareByDescending<Note> { it.pinned }
        .thenByDescending { it.updatedAt }
        .thenByDescending { it.id }

    fun sorted(notes: List<Note>): List<Note> = notes.sortedWith(comparator)
}
