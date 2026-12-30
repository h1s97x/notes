package com.zenkit.notes.domain

import java.util.Locale

/**
 * In-memory full-text index behind the home note list.
 *
 * The searchable text of every note (title, block text, table cells and tags) is folded to
 * lowercase once and reused while the note itself stays equal, so typing a query or an
 * unrelated write to the notes table only scans prebuilt strings instead of rebuilding
 * [Blocks.searchableText] for every note on every change.
 */
class NoteSearchIndex {
    private class Entry(
        val note: Note,
        val haystack: String,
        val lowerTags: Set<String>,
    ) {
        fun matches(token: String): Boolean = haystack.contains(token)
    }

    private var entries: Map<Long, Entry> = emptyMap()

    /** Notes that had to be (re)indexed during the last [filter] call; 0 when everything was cached. */
    internal var lastIndexed: Int = 0
        private set

    @Synchronized
    fun filter(
        notes: List<Note>,
        query: String,
        tag: String? = null,
        libraryId: Long? = null,
        onlyPinned: Boolean = false,
    ): List<Note> {
        sync(notes)
        val normalizedTag = tag?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val tokens = NoteSearch.tokenize(query).map { it.lowercase(Locale.ROOT) }.distinct()
        val result = ArrayList<Note>()
        for (entry in entries.values) {
            val note = entry.note
            if (note.deletedAt != null) continue
            if (onlyPinned && !note.pinned) continue
            if (libraryId != null && note.libraryId != libraryId) continue
            if (normalizedTag != null && normalizedTag !in entry.lowerTags) continue
            if (tokens.all { entry.matches(it) }) result.add(note)
        }
        return result
    }

    @Synchronized
    fun clear() {
        entries = emptyMap()
        lastIndexed = 0
    }

    private fun sync(notes: List<Note>) {
        var indexed = 0
        val next = LinkedHashMap<Long, Entry>(notes.size * 4 / 3 + 1)
        for (note in notes) {
            val cached = entries[note.id]
            if (cached != null && cached.note == note) {
                next[note.id] = cached
            } else {
                next[note.id] = index(note)
                indexed++
            }
        }
        entries = next
        lastIndexed = indexed
    }

    private fun index(note: Note): Entry {
        val lowerTags = note.tags.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
        // Separators keep tokens from matching across the title / body / tag boundaries; queries
        // are tokenized on whitespace, so a token can never contain the newline separator.
        val haystack = buildString {
            append(note.title)
            append('\n')
            append(Blocks.searchableText(note.blocks))
            for (tag in note.tags) {
                append('\n')
                append(tag)
            }
        }.lowercase(Locale.ROOT)
        return Entry(note = note, haystack = haystack, lowerTags = lowerTags)
    }
}
