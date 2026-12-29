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

    @Test
    fun `reversed or empty selections are no-ops`() {
        val text = "abcdef"
        val ranges = listOf(InlineRange(1, 3, bold = true))

        assertFalse(InlineFormat.selectionAll(text, ranges, 3, 1) { it.bold })
        assertFalse(InlineFormat.selectionAll(text, ranges, 2, 2) { it.bold })
        assertEquals(
            ranges,
            InlineFormat.toggleFlag(text, ranges, 4, 2, { it.bold }) { r, on -> r.copy(bold = on) },
        )
        assertTrue(InlineFormat.toggleFlag(text, emptyList(), -5, 0, { it.bold }) { r, on -> r.copy(bold = on) }.isEmpty())
        assertEquals(ranges, InlineFormat.setColor(text, ranges, 3, 3, 2))
        assertTrue(InlineFormat.segments("", ranges).isEmpty())
    }

    @Test
    fun `adjustForEdit shifts ranges for insertions before and inside them`() {
        val ranges = listOf(InlineRange(1, 3, bold = true))

        // Inserting before the range shifts it right, keeping its length.
        assertEquals(
            listOf(InlineRange(2, 4, bold = true)),
            InlineFormat.adjustForEdit("abcd", "Xabcd", ranges),
        )
        // Inserting inside the range expands it to cover the inserted text.
        assertEquals(
            listOf(InlineRange(1, 4, bold = true)),
            InlineFormat.adjustForEdit("abcd", "abXcd", ranges),
        )
        // Inserting after the range leaves it untouched.
        assertEquals(ranges, InlineFormat.adjustForEdit("abcd", "abcdX", ranges))
        // Identical text still sanitizes stale ranges and empty ranges stay empty.
        assertEquals(
            listOf(InlineRange(0, 3, bold = true)),
            InlineFormat.adjustForEdit("abc", "abc", listOf(InlineRange(0, 10, bold = true))),
        )
        assertTrue(InlineFormat.adjustForEdit("abc", "abc", listOf(InlineRange(5, 8, bold = true))).isEmpty())
        assertTrue(InlineFormat.adjustForEdit("abc", "ab", emptyList()).isEmpty())
    }

    @Test
    fun `deleting or replacing text right before a styled range shifts it intact`() {
        // Deleting a leading character shifts the bold run instead of collapsing its start.
        assertEquals(
            listOf(InlineRange(0, 4, bold = true)),
            InlineFormat.adjustForEdit("xabcd", "abcd", listOf(InlineRange(1, 5, bold = true))),
        )
        // Deleting a span strictly before the range keeps the whole styled text.
        assertEquals(
            listOf(InlineRange(1, 3, italic = true)),
            InlineFormat.adjustForEdit("abcdef", "adef", listOf(InlineRange(3, 5, italic = true))),
        )
        // Replacing text right before the range moves it behind the inserted replacement.
        assertEquals(
            listOf(InlineRange(3, 5, underline = true)),
            InlineFormat.adjustForEdit("xab", "YYYab", listOf(InlineRange(1, 3, underline = true))),
        )
        // A range ending at the replaced span still covers its own characters only.
        assertEquals(
            listOf(InlineRange(0, 2, bold = true)),
            InlineFormat.adjustForEdit("abx", "abYYY", listOf(InlineRange(0, 2, bold = true))),
        )
    }

    @Test
    fun `sanitize merges adjacent identical styles and resolves overlaps deterministically`() {
        val merged = InlineFormat.sanitize(
            "abcd",
            listOf(InlineRange(0, 2, bold = true), InlineRange(2, 4, bold = true)),
        )
        assertEquals(listOf(InlineRange(0, 4, bold = true)), merged)

        val overlap = InlineFormat.sanitize(
            "abcd",
            listOf(InlineRange(0, 3, bold = true), InlineRange(2, 4, italic = true)),
        )
        assertEquals(
            listOf(InlineRange(0, 2, bold = true), InlineRange(2, 4, italic = true)),
            overlap,
        )
    }

    @Test
    fun `highlight toggles off and mixed selections apply instead of clearing`() {
        val text = "hello world"
        val highlighted = InlineFormat.setHighlight(text, emptyList(), 0, 5, highlight = 2)
        assertEquals(listOf(InlineRange(0, 5, highlight = 2)), highlighted)
        assertTrue(InlineFormat.setHighlight(text, highlighted, 0, 5, highlight = 2).isEmpty())

        val whole = InlineFormat.setHighlight(text, highlighted, 0, 11, highlight = 2)
        assertEquals(listOf(InlineRange(0, 11, highlight = 2)), whole)
        // Applying highlight 0 to unstyled text produces no style-less ranges.
        assertTrue(InlineFormat.setHighlight(text, emptyList(), 0, 5, highlight = 0).isEmpty())
    }

    @Test
    fun `toggle flag on a partially styled selection applies the style instead of removing`() {
        val text = "abcdef"
        val partial = listOf(InlineRange(0, 2, bold = true))

        val boldAll = InlineFormat.toggleFlag(text, partial, 0, 4, { it.bold }) { r, on -> r.copy(bold = on) }
        assertEquals(listOf(InlineRange(0, 4, bold = true)), boldAll)
        assertTrue(
            InlineFormat.toggleFlag(text, boldAll, 0, 4, { it.bold }) { r, on -> r.copy(bold = on) }.isEmpty(),
        )
    }

    @Test
    fun `applyRange clips out of bounds selections and keeps invalid spans as no-op`() {
        val text = "abc"
        assertEquals(
            listOf(InlineRange(0, 3, bold = true)),
            InlineFormat.applyRange(text, emptyList(), -5, 99) { it.copy(bold = true) },
        )
        assertTrue(InlineFormat.applyRange(text, emptyList(), 2, 1) { it.copy(bold = true) }.isEmpty())
        assertTrue(InlineFormat.applyRange("", emptyList(), 0, 1) { it.copy(bold = true) }.isEmpty())

        val styled = listOf(InlineRange(1, 2, italic = true))
        // Styling a prefix keeps the untouched style after the applied range.
        assertEquals(
            listOf(InlineRange(0, 1, bold = true), InlineRange(1, 2, italic = true)),
            InlineFormat.applyRange(text, styled, 0, 1) { it.copy(bold = true) },
        )
    }

    @Test
    fun `selectionAll requires full coverage of overlapping styled segments`() {
        val text = "abcdef"
        val ranges = listOf(InlineRange(2, 4, bold = true))

        assertTrue(InlineFormat.selectionAll(text, ranges, 2, 4) { it.bold })
        assertTrue(InlineFormat.selectionAll(text, ranges, 3, 4) { it.bold })
        assertFalse(InlineFormat.selectionAll(text, ranges, 1, 3) { it.bold })
        assertFalse(InlineFormat.selectionAll(text, ranges, 4, 6) { it.bold })
    }

    @Test
    fun `adjustForEdit drops styles when text is cleared and keeps them on full replacement`() {
        val ranges = listOf(InlineRange(0, 4, bold = true))
        assertTrue(InlineFormat.adjustForEdit("abcd", "", ranges).isEmpty())
        assertEquals(ranges, InlineFormat.adjustForEdit("abcd", "WXYZ", ranges))
        // Truncating text right after a styled range keeps the range intact.
        assertEquals(
            listOf(InlineRange(0, 2, bold = true)),
            InlineFormat.adjustForEdit("abcd", "ab", listOf(InlineRange(0, 2, bold = true))),
        )
        // Deleting part of a styled range drops it instead of drifting partially.
        assertTrue(InlineFormat.adjustForEdit("abcd", "ab", listOf(InlineRange(1, 3, bold = true))).isEmpty())
    }
}
