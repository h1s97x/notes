package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlockModelTest {
    @Test
    fun `isBlank respects block type and content`() {
        assertTrue(Block(id = 1, text = "  \n").isBlank)
        assertTrue(Block(id = 1, type = BlockType.CODE, text = "").isBlank)
        assertFalse(Block(id = 1, text = "字").isBlank)
        assertFalse(Block(id = 1, type = BlockType.TODO, checked = true).isBlank)
        assertFalse(Block(id = 1, type = BlockType.CODE, text = "x").isBlank)
        assertFalse(Block(id = 1, type = BlockType.DIVIDER).isBlank)
        assertFalse(Block(id = 1, type = BlockType.IMAGE, images = listOf("a.jpg")).isBlank)
        assertTrue(Block(id = 1, type = BlockType.TABLE, table = TableData(listOf(listOf(" ", "")))).isBlank)
        assertFalse(Block(id = 1, type = BlockType.TABLE, table = TableData(listOf(listOf(" ", "x")))).isBlank)
        // A table block without data is treated as blank rather than crashing.
        assertTrue(Block(id = 1, type = BlockType.TABLE, table = null).isBlank)
        // An image block with no images left is blank; a stale checked flag on other types is ignored.
        assertTrue(Block(id = 1, type = BlockType.IMAGE).isBlank)
        assertTrue(Block(id = 1, type = BlockType.IMAGE, images = emptyList()).isBlank)
        assertTrue(Block(id = 1, type = BlockType.HEADING1, checked = true).isBlank)
    }

    @Test
    fun `empty image blocks are skipped in document stats`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.IMAGE, images = emptyList()),
            Block(id = 2, type = BlockType.IMAGE, images = listOf("a.jpg")),
        )

        val stats = Blocks.stats("", blocks)
        assertEquals(1, stats.blockCount)
        assertEquals(0, stats.wordCount)
    }

    @Test
    fun `plain and searchable text flatten tables and skip media`() {
        val table = Block(
            id = 3,
            type = BlockType.TABLE,
            table = TableData(listOf(listOf("项目", "金额"), listOf("午餐", "25"))),
        )
        val blocks = listOf(
            Block(id = 1, text = "标题"),
            Block(id = 2, type = BlockType.IMAGE, images = listOf("a.jpg")),
            table,
            Block(id = 4, type = BlockType.DIVIDER),
            Block(id = 5, text = "结尾"),
        )

        assertEquals("标题\n\n项目 金额\n午餐 25\n\n结尾", Blocks.plainText(blocks))
        assertEquals("标题\n\n项目 金额 午餐 25\n\n结尾", Blocks.searchableText(blocks))
        assertEquals("", Blocks.plainText(Block(id = 1, type = BlockType.IMAGE, images = listOf("a.jpg"))))
        val images = listOf(
            Block(id = 1, type = BlockType.IMAGE, images = emptyList()),
            Block(id = 2, type = BlockType.IMAGE, images = listOf("a.jpg")),
            Block(id = 3, type = BlockType.IMAGE, images = listOf("b.jpg")),
        )
        assertEquals("a.jpg", Blocks.firstImage(images))
        assertNull(Blocks.firstImage(listOf(Block(id = 1, text = "没有图片"))))
    }

    @Test
    fun `nextId and paragraph factory handle empty lists and table defaults`() {
        assertEquals(1L, Blocks.nextId(emptyList()))
        assertEquals(11L, Blocks.nextId(listOf(Block(id = 3), Block(id = 10))))

        val paragraph = Blocks.paragraph(5)
        assertEquals(Block(id = 5, type = BlockType.PARAGRAPH), paragraph)
        val table = Blocks.paragraph(6, BlockType.TABLE)
        assertEquals(BlockType.TABLE, table.type)
        assertEquals(2, table.table?.rowCount)
        assertEquals(2, table.table?.columnCount)
        assertEquals("", table.table?.cell(1, 1))
    }

    @Test
    fun `nextId avoids overflow and non positive ids`() {
        assertEquals(1L, Blocks.nextId(listOf(Block(id = Long.MAX_VALUE))))
        assertEquals(1L, Blocks.nextId(listOf(Block(id = -5L), Block(id = -1L))))
        assertEquals(
            3L,
            Blocks.nextId(listOf(Block(id = Long.MAX_VALUE), Block(id = 1L), Block(id = 2L))),
        )
    }

    @Test
    fun `stats count non BMP emoji as single characters`() {
        val stats = Blocks.stats("😀", listOf(Block(id = 1, text = "😀a")))

        assertEquals(3, stats.wordCount)
        assertEquals(2, stats.blockCount)
    }

    @Test
    fun `allocateId skips used ids and wraps at the max value`() {
        val used = mutableSetOf(1L, Long.MAX_VALUE)

        assertEquals(2L, Blocks.allocateId(used, Long.MAX_VALUE))
        assertEquals(3L, Blocks.allocateId(used, 3L))
        assertEquals(setOf(1L, 2L, 3L, Long.MAX_VALUE), used)
    }

    @Test
    fun `stats ignore control characters and count only visible blocks`() {
        val blocks = listOf(
            Block(id = 1, text = "a\u0001 b"),
            Block(id = 2, type = BlockType.DIVIDER),
            Block(id = 3, type = BlockType.IMAGE, images = listOf("a.jpg")),
            Block(id = 4, type = BlockType.TABLE, table = TableData(listOf(listOf("列", "值")))),
            Block(id = 5, type = BlockType.PARAGRAPH, text = " \n "),
            Block(id = 6, text = "末"),
        )

        val stats = Blocks.stats("  ", blocks)
        assertEquals(5, stats.wordCount)
        // Paragraph "a b" + image + table + last paragraph; divider and blank paragraph are skipped.
        assertEquals(4, stats.blockCount)

        val titled = Blocks.stats("标题", listOf(Block(id = 1, text = "正文")))
        assertTrue(titled.wordCount == 4)
        assertEquals(2, titled.blockCount)
    }

    @Test
    fun `stats count checked empty todos as visible blocks`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.TODO),
            Block(id = 2, type = BlockType.TODO, checked = true),
            Block(id = 3, type = BlockType.TODO, text = "  "),
            Block(id = 4, type = BlockType.TODO, checked = true, text = "任务"),
        )

        val stats = Blocks.stats("", blocks)

        assertEquals(2, stats.blockCount)
        assertEquals(2, stats.wordCount)
    }
}
