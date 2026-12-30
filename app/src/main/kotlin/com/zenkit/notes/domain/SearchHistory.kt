package com.zenkit.notes.domain

/**
 * Recent home search queries, newest first. Queries are normalized with [NoteSearch.limitQuery]
 * and compared case-insensitively so a repeated search moves to the front instead of duplicating.
 */
object SearchHistory {
    const val MAX_ITEMS = 8

    fun clean(query: String): String = NoteSearch.limitQuery(query).trim()

    fun record(existing: List<String>, query: String): List<String> {
        val clean = clean(query)
        if (clean.isEmpty()) return existing
        return (listOf(clean) + existing.filterNot { it.equals(clean, ignoreCase = true) }).take(MAX_ITEMS)
    }

    fun remove(existing: List<String>, query: String): List<String> {
        val clean = clean(query)
        if (clean.isEmpty()) return existing
        return existing.filterNot { it.equals(clean, ignoreCase = true) }
    }

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val parsed = MiniJson.parseOrNull(raw) as? List<*> ?: return emptyList()
        val result = ArrayList<String>()
        for (item in parsed) {
            if (item !is String) continue
            val clean = clean(item)
            if (clean.isEmpty() || result.any { it.equals(clean, ignoreCase = true) }) continue
            result += clean
            if (result.size >= MAX_ITEMS) break
        }
        return result
    }

    fun encode(items: List<String>): String = MiniJson.stringify(decode(MiniJson.stringify(items)))
}
