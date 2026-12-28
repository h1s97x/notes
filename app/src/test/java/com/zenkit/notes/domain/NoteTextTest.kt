package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class NoteTextTest {
    private fun blocks(text: String): List<Block> = BlockCodec.fromLegacyContent(text)

    @Test
    fun `explicit title wins and collapses whitespace`() {
        assertEquals(
            "周末 采购清单",
            NoteText.displayTitle("  周末   采购清单 ", blocks("正文第一行")),
        )
    }

    @Test
    fun `title falls back to first non blank block`() {
        val content = blocks("\n  \n  记录   一个想法  \n第二行内容")

        assertEquals("记录 一个想法", NoteText.displayTitle("", content))
    }

    @Test
    fun `derived title is truncated at code point boundary`() {
        val content = blocks("一二三四五六七八九十".repeat(4))

        val title = NoteText.displayTitle("", content, maxCodePoints = 12)

        assertEquals("一二三四五六七八九十一二…", title)
        assertEquals(13, title.codePointCount(0, title.length))
        assertEquals(12, title.codePointCount(0, title.length - 1))
    }

    @Test
    fun `preview skips derived title line and collapses lines`() {
        val content = blocks("第一行标题\n\n第二行   内容\n第三行")

        assertEquals("第二行 内容 第三行", NoteText.preview("", content))
        assertEquals("第一行标题 第二行 内容 第三行", NoteText.preview("标题", content))
    }

    @Test
    fun `preview is empty when content only has title line`() {
        assertEquals("", NoteText.preview("", blocks("只有一行")))
    }

    @Test
    fun `preview truncates with ellipsis without breaking emoji`() {
        val preview = NoteText.preview("标题", blocks("😀".repeat(10)), maxCodePoints = 4)

        assertEquals("😀😀😀😀…", preview)
    }
}
