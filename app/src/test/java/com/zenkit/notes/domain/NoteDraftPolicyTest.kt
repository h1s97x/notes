package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NoteDraftPolicyTest {
    @Test
    fun `draft is blank only when no user content exists`() {
        val emptyBlocks = listOf(Block(id = 1))
        assertTrue(NoteDraftPolicy.isBlankDraft("  ", emptyBlocks, emptyList()))
        assertFalse(NoteDraftPolicy.isBlankDraft("标题", emptyBlocks, emptyList()))
        assertFalse(NoteDraftPolicy.isBlankDraft("", listOf(Block(id = 1, text = "正文")), emptyList()))
        assertFalse(NoteDraftPolicy.isBlankDraft("", emptyBlocks, listOf("标签")))
    }

    @Test
    fun `non text blocks and checked todos count as content`() {
        assertFalse(NoteDraftPolicy.isBlankDraft("", listOf(Block(id = 1, type = BlockType.DIVIDER)), emptyList()))
        assertFalse(NoteDraftPolicy.isBlankDraft("", listOf(Block(id = 1, type = BlockType.IMAGE, images = listOf("a.jpg"))), emptyList()))
        assertFalse(NoteDraftPolicy.isBlankDraft("", listOf(Block(id = 1, type = BlockType.TODO, checked = true)), emptyList()))
        assertTrue(NoteDraftPolicy.isBlankDraft("", listOf(Block(id = 1, type = BlockType.TABLE, table = TableData())), emptyList()))
        // Removing the last image leaves an empty placeholder block; it is not content on its own.
        assertTrue(NoteDraftPolicy.isBlankDraft("", listOf(Block(id = 1, type = BlockType.IMAGE)), emptyList()))
    }

    @Test
    fun `stale checked flags on non todo blocks do not make a draft non blank`() {
        val stale = listOf(
            Block(id = 1, type = BlockType.HEADING1, checked = true),
            Block(id = 2, type = BlockType.PARAGRAPH, checked = true),
        )
        assertTrue(NoteDraftPolicy.isBlankDraft("", stale, emptyList()))
        assertFalse(NoteDraftPolicy.isBlankDraft("", stale + Block(id = 3, type = BlockType.TODO, checked = true), emptyList()))
    }

    @Test
    fun `title is trimmed for storage and length is capped`() {
        assertEquals("标题", NoteDraftPolicy.titleForSave("  标题 "))
        assertEquals(120, NoteDraftPolicy.limitTitle("字".repeat(200)).length)
    }

    @Test
    fun `content length is capped by code points`() {
        val limited = NoteDraftPolicy.limitContent("😀".repeat(NoteDraftPolicy.MAX_CONTENT_LENGTH + 5))

        assertEquals(NoteDraftPolicy.MAX_CONTENT_LENGTH, limited.codePointCount(0, limited.length))
    }

    @Test
    fun `empty block lists and blank table cells count as blank`() {
        assertTrue(NoteDraftPolicy.isBlankDraft("   ", emptyList(), emptyList()))
        val emptyTable = listOf(
            Block(
                id = 1,
                type = BlockType.TABLE,
                table = TableData(listOf(listOf(" ", "\u3000"), listOf("", ""))),
            ),
        )
        assertTrue(NoteDraftPolicy.isBlankDraft("", emptyTable, emptyList()))
        val filledTable = listOf(
            Block(
                id = 1,
                type = BlockType.TABLE,
                table = TableData(listOf(listOf(" ", ""), listOf("", "内容"))),
            ),
        )
        assertFalse(NoteDraftPolicy.isBlankDraft("", filledTable, emptyList()))
    }

    @Test
    fun `limits leave boundary text untouched and never split surrogate pairs`() {
        val titleAtLimit = "标".repeat(NoteDraftPolicy.MAX_TITLE_LENGTH)
        assertEquals(titleAtLimit, NoteDraftPolicy.limitTitle(titleAtLimit))
        assertEquals(titleAtLimit, NoteDraftPolicy.limitTitle(titleAtLimit + "超出"))

        val titleEmoji = NoteDraftPolicy.limitTitle("😀".repeat(NoteDraftPolicy.MAX_TITLE_LENGTH + 3))
        assertEquals(NoteDraftPolicy.MAX_TITLE_LENGTH, titleEmoji.codePointCount(0, titleEmoji.length))
        assertEquals(titleEmoji.length, titleEmoji.codePointCount(0, titleEmoji.length) * 2)

        val contentAtLimit = "a".repeat(NoteDraftPolicy.MAX_CONTENT_LENGTH)
        assertEquals(contentAtLimit, NoteDraftPolicy.limitContent(contentAtLimit))
        assertEquals(contentAtLimit, NoteDraftPolicy.limitContent(contentAtLimit + "b"))
    }

    @Test
    fun `titleForSave trims full width whitespace around the title`() {
        assertEquals("标题", NoteDraftPolicy.titleForSave("\u3000标题\t "))
        assertEquals("Title", NoteDraftPolicy.titleForSave("  Title  "))
        assertTrue(NoteDraftPolicy.isBlankDraft("\u3000\t", listOf(Block(id = 1, text = "\u3000")), emptyList()))
    }
}
