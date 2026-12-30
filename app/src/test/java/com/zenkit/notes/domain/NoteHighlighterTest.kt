package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NoteHighlighterTest {
    private fun note(title: String, body: String = "", tags: List<String> = emptyList()) = Note(
        id = 1L,
        title = title,
        blocks = listOf(Block(id = 10L, text = body)),
        tags = tags,
    )

    @Test
    fun `empty query produces no highlight and no snippet`() {
        val result = NoteHighlighter.highlight(note("Title", "Body"), "  ")
        assertTrue(result.titleRanges.isEmpty())
        assertTrue(result.snippetRanges.isEmpty())
        assertNull(result.snippet)
        assertTrue(result.matchedTags.isEmpty())
        assertFalse(result.isTagMatched("work"))
    }

    @Test
    fun `title matches are case insensitive`() {
        val result = NoteHighlighter.highlight(note("Kotlin Guide"), "kotlin")
        assertEquals(listOf(0..5), result.titleRanges)
        assertNull(result.snippet)
        assertEquals("Kotlin", "Kotlin Guide".substring(0, 6))
    }

    @Test
    fun `body match creates a snippet centred on the first hit`() {
        val body = "a".repeat(100) + "needle" + "b".repeat(100)
        val result = NoteHighlighter.highlight(note("Title", body), "needle")
        val snippet = result.snippet!!
        assertTrue(snippet.startsWith("…"))
        assertTrue(snippet.endsWith("…"))
        assertTrue("needle" in snippet)
        val range = result.snippetRanges.single()
        assertEquals("needle", snippet.substring(range.first, range.last + 1))
        // 1 leading ellipsis + up to 80 code points + 1 trailing ellipsis.
        assertEquals(82, snippet.codePointCount(0, snippet.length))
    }

    @Test
    fun `snippet starts at the beginning when the match is close to it`() {
        val body = "needle" + "x".repeat(200)
        val result = NoteHighlighter.highlight(note("Title", body), "needle")
        val snippet = result.snippet!!
        assertFalse(snippet.startsWith("…"))
        assertTrue(snippet.endsWith("…"))
        assertEquals(81, snippet.codePointCount(0, snippet.length))
        assertEquals(listOf(0..5), result.snippetRanges)
    }

    @Test
    fun `snippet omits the trailing ellipsis when the end of the body is reached`() {
        val body = "x".repeat(20) + "needle"
        val result = NoteHighlighter.highlight(note("Title", body), "needle")
        val snippet = result.snippet!!
        assertFalse(snippet.endsWith("…"))
        assertTrue(snippet.endsWith("needle"))
    }

    @Test
    fun `snippet never splits surrogate pairs`() {
        val body = "😀".repeat(60) + "目标词" + "y".repeat(60)
        val result = NoteHighlighter.highlight(note("Title", body), "目标")
        val snippet = result.snippet!!
        assertTrue("目标" in snippet)
        snippet.codePoints().forEach { cp ->
            assertFalse(cp in 0xD800..0xDFFF, "lone surrogate in snippet: $snippet")
        }
        assertTrue(result.snippetRanges.isNotEmpty())
        for (range in result.snippetRanges) {
            assertFalse(snippet.substring(range.first, range.last + 1).any { it.isSurrogate() && it.code in 0xD800..0xDBFF }, "range must not cut a pair")
        }
    }

    @Test
    fun `matched tags are case insensitive and queried with or without hash`() {
        val sample = note("Plan", "body", tags = listOf("Study", "工作"))
        val withHash = NoteHighlighter.highlight(sample, "#study")
        assertTrue(withHash.isTagMatched("Study"))
        assertTrue(withHash.isTagMatched("STUDY"))
        assertFalse(withHash.isTagMatched("工作"))
        assertEquals(setOf("study"), withHash.matchedTags)
        assertTrue(withHash.titleRanges.isEmpty())
        assertNull(withHash.snippet)

        val cjk = NoteHighlighter.highlight(sample, "工作")
        assertTrue(cjk.isTagMatched("工作"))
        assertEquals(setOf("工作"), cjk.matchedTags)
    }

    @Test
    fun `largest matching body token determines the snippet window`() {
        val body = "x".repeat(50) + "alpha" + "y".repeat(10) + "beta"
        val result = NoteHighlighter.highlight(note("Title", body), "beta alpha")
        val snippet = result.snippet!!
        val firstRange = result.snippetRanges.first()
        // alpha appears earlier than beta in the body, so the window is anchored there.
        assertEquals("alpha", snippet.substring(firstRange.first, firstRange.last + 1))
        assertTrue(result.snippetRanges.size == 2)
    }

    @Test
    fun `findRanges merges overlapping and adjacent hits`() {
        assertEquals(listOf(0..3), NoteHighlighter.findRanges("aaaa", listOf("aa")))
        assertEquals(listOf(0..2, 4..6, 8..10), NoteHighlighter.findRanges("foo bar foo", listOf("foo", "bar")))
        assertEquals(listOf(0..5), NoteHighlighter.findRanges("ababab", listOf("aba", "bab")))
        assertTrue(NoteHighlighter.findRanges("", listOf("a")).isEmpty())
        assertTrue(NoteHighlighter.findRanges("text", emptyList()).isEmpty())
    }

    @Test
    fun `display title falls back to first block text and highlights inside it`() {
        val sample = note("", "搜索目标在第一行\n第二行", tags = emptyList())
        val result = NoteHighlighter.highlight(sample, "目标")
        assertEquals(1, result.titleRanges.size)
        val range = result.titleRanges.single()
        assertEquals("目标", NoteText.displayTitle("", sample.blocks).substring(range.first, range.last + 1))
        assertTrue(result.snippet != null)
    }
}
