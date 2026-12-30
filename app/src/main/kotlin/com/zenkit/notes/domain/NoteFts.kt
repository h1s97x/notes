package com.zenkit.notes.domain

import java.util.Locale

/**
 * Token rules shared by the on-disk FTS index and the in-memory reference matcher.
 *
 * SQLite's FTS4 `simple` tokenizer only splits on ASCII punctuation/whitespace, so Chinese text
 * would stay one giant token. Documents are therefore pre-tokenized into an ASCII-token friendly
 * vocabulary:
 *
 * - ASCII letters/digits form lowercase whole words (`coffee`), queried as prefixes (`coffee*` so
 *   typing `cof` still finds `coffee`).
 * - CJK runs are indexed as unigrams plus overlapping bigrams; a multi-character query requires all
 *   of its bigrams (which keeps matches contiguous), while a single character uses its unigram.
 * - Whitespace is dropped; any other code point (punctuation, emoji) becomes an exact `u` + hex
 *   token so searching symbols still works and emoji never get split in half.
 * - Tags are indexed as normal text and additionally as an exact `tag` + hex token so a `#tag`
 *   query only matches notes carrying that whole tag.
 */
object NoteFts {
    private val whitespace = Regex("[\\s\\u3000]+")
    private val cjkScripts = setOf(
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA,
        Character.UnicodeScript.HANGUL,
    )

    /** Space separated token string stored in the FTS table for [note]. */
    fun indexTokens(note: Note): String =
        indexTokens(note.title, Blocks.searchableText(note.blocks), note.tags)

    fun indexTokens(title: String, body: String, tags: List<String>): String {
        val tokens = LinkedHashSet<String>()
        collectTextTokens(title, tokens)
        collectTextTokens(body, tokens)
        for (tag in tags) {
            collectTextTokens(tag, tokens)
            val clean = tag.trim().lowercase(Locale.ROOT)
            if (clean.isNotEmpty()) tokens.add(tagToken(clean))
        }
        return tokens.joinToString(" ")
    }

    /** FTS4 MATCH expression for [rawQuery], or null when the query has nothing to search for. */
    fun matchExpression(rawQuery: String): String? =
        queryAtoms(rawQuery).takeIf { it.isNotEmpty() }?.joinToString(" ")

    fun queryAtoms(rawQuery: String): List<String> {
        val atoms = LinkedHashSet<String>()
        for (piece in rawQuery.trim().split(whitespace)) {
            if (piece.isEmpty()) continue
            if (piece.startsWith('#')) {
                val clean = piece.trimStart('#').trim().lowercase(Locale.ROOT)
                if (clean.isNotEmpty()) atoms.add(tagToken(clean))
            } else {
                collectQueryAtoms(piece, atoms)
            }
        }
        return atoms.toList()
    }

    /** In-memory equivalent of an FTS `MATCH`, used by tests and the fake store. */
    fun matches(note: Note, rawQuery: String): Boolean =
        matches(note.title, Blocks.searchableText(note.blocks), note.tags, rawQuery)

    fun matches(title: String, body: String, tags: List<String>, rawQuery: String): Boolean {
        val atoms = queryAtoms(rawQuery)
        if (atoms.isEmpty()) return true
        val tokens = indexTokens(title, body, tags).split(' ').toSet()
        return matchesTokens(tokens, atoms)
    }

    fun matchesTokens(tokens: Set<String>, atoms: List<String>): Boolean = atoms.all { atom ->
        if (atom.endsWith('*')) {
            val stem = atom.dropLast(1)
            tokens.any { it.startsWith(stem) }
        } else {
            atom in tokens
        }
    }

    private fun collectTextTokens(text: String, out: MutableSet<String>) {
        val cps = text.codePoints().toArray()
        var i = 0
        while (i < cps.size) {
            val cp = cps[i]
            when {
                isAsciiWord(cp) -> {
                    val start = i
                    while (i < cps.size && isAsciiWord(cps[i])) i++
                    out.add(asciiWord(cps, start, i))
                }

                isCjk(cp) -> {
                    val start = i
                    while (i < cps.size && isCjk(cps[i])) i++
                    for (k in start until i) out.add(codePointsToString(cps, k, k + 1))
                    for (k in start until i - 1) out.add(codePointsToString(cps, k, k + 2))
                }

                else -> {
                    if (!Character.isWhitespace(cp)) out.add(unitToken(cp))
                    i++
                }
            }
        }
    }

    private fun collectQueryAtoms(token: String, out: MutableSet<String>) {
        val cps = token.codePoints().toArray()
        var i = 0
        while (i < cps.size) {
            val cp = cps[i]
            when {
                isAsciiWord(cp) -> {
                    val start = i
                    while (i < cps.size && isAsciiWord(cps[i])) i++
                    out.add(asciiWord(cps, start, i) + "*")
                }

                isCjk(cp) -> {
                    val start = i
                    while (i < cps.size && isCjk(cps[i])) i++
                    if (i - start == 1) {
                        out.add(codePointsToString(cps, start, start + 1))
                    } else {
                        for (k in start until i - 1) out.add(codePointsToString(cps, k, k + 2))
                    }
                }

                else -> {
                    if (!Character.isWhitespace(cp)) out.add(unitToken(cp))
                    i++
                }
            }
        }
    }

    private fun isAsciiWord(cp: Int): Boolean =
        cp in 'a'.code..'z'.code || cp in 'A'.code..'Z'.code || cp in '0'.code..'9'.code

    private fun isCjk(cp: Int): Boolean = Character.UnicodeScript.of(cp) in cjkScripts

    private fun asciiWord(cps: IntArray, start: Int, end: Int): String = buildString(end - start) {
        for (k in start until end) {
            val cp = cps[k]
            appendCodePoint(if (cp in 'A'.code..'Z'.code) cp + ('a' - 'A') else cp)
        }
    }

    private fun codePointsToString(cps: IntArray, start: Int, end: Int): String = buildString {
        for (k in start until end) appendCodePoint(cps[k])
    }

    private fun unitToken(cp: Int): String = "u" + cp.toString(16).padStart(6, '0')

    private fun tagToken(cleanTag: String): String = buildString {
        append("tag")
        cleanTag.codePoints().forEach { append(it.toString(16).padStart(6, '0')) }
    }
}
