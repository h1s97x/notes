package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InlineFormatTest {
    @Test
    fun `toggle bold splits and merges ranges`() {
        val text = "abcdef"
        val bolded = InlineFormat.toggleFlag(
            text, emptyList(), 1, 4,
            predicate = { it.bold },
            update = { r, on -> r.copy(bold = on) },
        )

        assertEquals(listOf(InlineRange(1, 4, bold = true)), bolded)

        val extended = InlineFormat.toggleFlag(
            text, bolded, 4, 6,
            predicate = { it.bold },
            update = { r, on -> r.copy(bold = on) },
        )
        assertEquals(listOf(InlineRange(1, 6, bold = true)), extended)

        val removed = InlineFormat.toggleFlag(
            text, extended, 2, 5,
            predicate = { it.bold },
            update = { r, on -> r.copy(bold = on) },
        )
        assertEquals(
            listOf(InlineRange(1, 2, bold = true), InlineRange(5, 6, bold = true)),
            removed,
        )
    }

    @Test
    fun `color and highlight toggle off when applied twice`() {
        val text = "hello world"
        val colored = InlineFormat.setColor(text, emptyList(), 0, 5, color = 2)
        assertEquals(listOf(InlineRange(0, 5, color = 2)), colored)

        val cleared = InlineFormat.setColor(text, colored, 0, 5, color = 2)
        assertTrue(cleared.isEmpty())

        val highlighted = InlineFormat.setHighlight(text, emptyList(), 6, 11, highlight = 1)
        assertEquals(listOf(InlineRange(6, 11, highlight = 1)), highlighted)
    }

    @Test
    fun `segments cover the whole text without gaps`() {
        val text = "abcdef"
        val ranges = listOf(InlineRange(1, 3, bold = true), InlineRange(3, 5, italic = true, color = 1))

        val segments = InlineFormat.segments(text, ranges)

        assertEquals("abcdef", segments.joinToString("") { text.substring(it.start, it.end) })
        assertEquals(0, segments.first().start)
        assertEquals(text.length, segments.last().end)
        segments.forEach { assertFalse(it.end <= it.start) }
    }

    @Test
    fun `sanitize clips ranges and drops empty ones`() {
        val text = "abc"
        val cleaned = InlineFormat.sanitize(
            text,
            listOf(
                InlineRange(-2, 2, bold = true),
                InlineRange(2, 2, italic = true),
                InlineRange(0, 3),
                InlineRange(1, 40, underline = true, bold = true),
            ),
        )

        assertEquals(listOf(InlineRange(0, 1, bold = true), InlineRange(1, 3, bold = true, underline = true)), cleaned)
    }

    @Test
    fun `typing inside a styled range keeps the inserted text styled`() {
        val old = "abcd"
        val ranges = listOf(InlineRange(1, 3, bold = true))
        val next = InlineFormat.adjustForEdit(old, "abxcd", ranges)

        assertEquals(listOf(InlineRange(1, 4, bold = true)), next)
    }

    @Test
    fun `editing before a range shifts it and deleting covered text drops it`() {
        val ranges = listOf(InlineRange(3, 5, italic = true))
        val shifted = InlineFormat.adjustForEdit("abcdef", "xxabcdef", ranges)
        assertEquals(listOf(InlineRange(5, 7, italic = true)), shifted)

        val removed = InlineFormat.adjustForEdit("abcdef", "abef", ranges)
        assertTrue(removed.isEmpty())

        val afterDelete = InlineFormat.adjustForEdit("abcdef", "abc", ranges)
        assertTrue(afterDelete.isEmpty())
    }

    @Test
    fun `selectionAll requires every overlapped segment to have the style`() {
        val text = "abcdef"
        val ranges = listOf(InlineRange(0, 3, bold = true))

        assertTrue(InlineFormat.selectionAll(text, ranges, 0, 3) { it.bold })
        assertFalse(InlineFormat.selectionAll(text, ranges, 0, 4) { it.bold })
        assertTrue(InlineFormat.selectionAll(text, ranges, 1, 2) { it.bold })
    }
}
