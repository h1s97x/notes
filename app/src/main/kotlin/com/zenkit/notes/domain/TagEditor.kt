package com.zenkit.notes.domain

import java.util.Locale

/** Whole-library tag maintenance: renaming and deleting a tag across every note. */
object TagEditor {
    /** Cleans one tag typed by the user, or null when nothing remains. */
    fun cleanTag(input: String): String? = TagParser.parse(input).firstOrNull()

    /**
     * Replaces every case-insensitive occurrence of [from] with [to]. When a note already carries
     * the target tag the duplicate is merged so a note never holds two case variants of one tag.
     * Returns null when the note does not carry [from] or [to] is blank.
     */
    fun rename(tags: List<String>, from: String, to: String): List<String>? {
        val source = cleanTag(from) ?: return null
        val target = cleanTag(to) ?: return null
        val sourceKey = source.lowercase(Locale.ROOT)
        if (tags.none { it.lowercase(Locale.ROOT) == sourceKey }) return null
        val targetKey = target.lowercase(Locale.ROOT)
        val result = ArrayList<String>(tags.size)
        for (tag in tags) {
            val candidate = if (tag.lowercase(Locale.ROOT) == sourceKey) target else tag
            val key = candidate.lowercase(Locale.ROOT)
            val existing = result.indexOfFirst { it.lowercase(Locale.ROOT) == key }
            when {
                existing < 0 -> result.add(candidate)
                // The renamed casing wins so one global rename yields one consistent spelling.
                key == targetKey && result[existing] != target -> result[existing] = target
            }
        }
        return result.take(TagParser.MAX_TAGS)
    }

    /** Removes every case-insensitive occurrence of [tag], or returns null when it is absent. */
    fun remove(tags: List<String>, tag: String): List<String>? {
        val source = cleanTag(tag) ?: return null
        val key = source.lowercase(Locale.ROOT)
        if (tags.none { it.lowercase(Locale.ROOT) == key }) return null
        return tags.filterNot { it.lowercase(Locale.ROOT) == key }
    }
}
