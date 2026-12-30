package com.zenkit.notes.domain

import java.util.Locale

/** Highlight ranges over the displayed title / content snippet plus the tags that were matched. */
data class NoteHighlight(
    /** Matched UTF-16 ranges inside [NoteText.displayTitle]. */
    val titleRanges: List<IntRange> = emptyList(),
    /** Content excerpt centred on the first body match, or null when the body itself has no hit. */
    val snippet: String? = null,
    /** Matched ranges inside [snippet]. */
    val snippetRanges: List<IntRange> = emptyList(),
    /** Lowercased tags equal to one of the query tokens. */
    val matchedTags: Set<String> = emptySet(),
) {
    fun isTagMatched(tag: String): Boolean = tag.lowercase(Locale.ROOT) in matchedTags
}

object NoteHighlighter {
    private const val SNIPPET_MAX_CODE_POINTS = 80
    private const val SNIPPET_CONTEXT_BEFORE = 24

    fun highlight(note: Note, query: String): NoteHighlight {
        val tokens = NoteSearch.tokenize(query)
        if (tokens.isEmpty()) return NoteHighlight()
        val title = NoteText.displayTitle(note.title, note.blocks)
        val titleRanges = findRanges(title, tokens)
        val matchedTags = note.tags
            .filter { tag -> tokens.any { it.equals(tag, ignoreCase = true) } }
            .map { it.lowercase(Locale.ROOT) }
            .toSet()
        val body = TextUtil.collapseWhitespace(Blocks.searchableText(note.blocks))
        val firstHit = tokens.map { body.indexOf(it, ignoreCase = true) }.filter { it >= 0 }.minOrNull()
        if (firstHit == null) {
            return NoteHighlight(
                titleRanges = titleRanges,
                matchedTags = matchedTags,
            )
        }
        val totalCodePoints = body.codePointCount(0, body.length)
        val matchCodePoint = body.codePointCount(0, firstHit)
        val startCodePoint = (matchCodePoint - SNIPPET_CONTEXT_BEFORE).coerceAtLeast(0)
        val endCodePoint = minOf(totalCodePoints, startCodePoint + SNIPPET_MAX_CODE_POINTS)
        val startChar = body.offsetByCodePoints(0, startCodePoint)
        val endChar = body.offsetByCodePoints(0, endCodePoint)
        val snippet = buildString {
            if (startCodePoint > 0) append('…')
            append(body, startChar, endChar)
            if (endCodePoint < totalCodePoints) append('…')
        }
        return NoteHighlight(
            titleRanges = titleRanges,
            snippet = snippet,
            snippetRanges = findRanges(snippet, tokens),
            matchedTags = matchedTags,
        )
    }

    /** All case-insensitive occurrences of [tokens] in [text], merged into sorted ranges. */
    fun findRanges(text: String, tokens: List<String>): List<IntRange> {
        if (text.isEmpty()) return emptyList()
        val hits = ArrayList<IntRange>()
        for (token in tokens) {
            if (token.isEmpty()) continue
            var from = 0
            while (from <= text.length - token.length) {
                val index = text.indexOf(token, from, ignoreCase = true)
                if (index < 0) break
                hits.add(index..(index + token.length - 1))
                // Advance by one char so overlapping occurrences of different tokens are all found.
                from = index + 1
            }
        }
        if (hits.isEmpty()) return emptyList()
        hits.sortBy { it.first }
        val merged = ArrayList<IntRange>()
        var current = hits.first()
        for (i in 1 until hits.size) {
            val next = hits[i]
            current = if (next.first <= current.last + 1) {
                current.first..maxOf(current.last, next.last)
            } else {
                merged.add(current)
                next
            }
        }
        merged.add(current)
        return merged
    }
}
