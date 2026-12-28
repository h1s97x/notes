package com.zenkit.notes.domain

import java.util.Locale

object NoteSearch {
    private val whitespace = Regex("[\\s\\u3000]+")

    fun filter(notes: List<Note>, query: String, tag: String?): List<Note> {
        val normalizedTag = tag?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val tokens = tokenize(query)
        return notes.filter { note ->
            matchesTag(note, normalizedTag) && tokens.all { token -> contains(note, token) }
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
        if (note.content.contains(token, ignoreCase = true)) return true
        return note.tags.any { it.contains(token, ignoreCase = true) }
    }
}
