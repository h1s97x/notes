package com.zenkit.notes.domain

import java.util.Locale

object NoteSearch {
    /** Upper bound for the home search query, counted in Unicode code points. */
    const val MAX_QUERY_LENGTH = 100

    private val whitespace = Regex("[\\s\\u3000]+")

    /**
     * Single place that normalizes raw search input for both the text field and the view model:
     * newlines collapse to spaces and the query never exceeds [MAX_QUERY_LENGTH] code points so an
     * emoji on the boundary is never cut in half.
     */
    fun limitQuery(raw: String): String =
        TextUtil.takeCodePoints(raw.replace("\n", " "), MAX_QUERY_LENGTH)

    fun filter(
        notes: List<Note>,
        query: String,
        tag: String? = null,
        libraryId: Long? = null,
        onlyPinned: Boolean = false,
    ): List<Note> {
        val normalizedTag = tag?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val tokens = tokenize(query)
        return notes.filter { note ->
            note.deletedAt == null &&
                (!onlyPinned || note.pinned) &&
                (libraryId == null || note.libraryId == libraryId) &&
                matchesTag(note, normalizedTag) &&
                tokens.all { token -> contains(note, token) }
        }
    }

    fun tokenize(query: String): List<String> = query
        .trim()
        .split(whitespace)
        .map { it.trimStart('#') }
        .filter { it.isNotEmpty() }
        .distinct()

    private fun matchesTag(note: Note, normalizedTag: String?): Boolean {
        if (normalizedTag == null) return true
        return note.tags.any { it.lowercase(Locale.ROOT) == normalizedTag }
    }

    private fun contains(note: Note, token: String): Boolean {
        if (note.title.contains(token, ignoreCase = true)) return true
        if (Blocks.searchableText(note.blocks).contains(token, ignoreCase = true)) return true
        return note.tags.any { it.contains(token, ignoreCase = true) }
    }
}
