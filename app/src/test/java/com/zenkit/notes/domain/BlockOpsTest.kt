package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlockOpsTest {
    private fun p(id: Long, text: String, type: BlockType = BlockType.PARAGRAPH) =
        Block(id = id, type = type, text = text)

    @Test
    fun `enter splits block and continues list type`() {
        val blocks = listOf(p(1, "第一条", BlockType.TODO), p(2, "第二条"))
        val result = BlockOps.splitOnNewlines(blocks, 1, "第一条\n", 4)

        assertEquals(3, result.blocks.size)
        assertEquals("第一条", result.blocks[0].text)
        assertEquals(BlockType.TODO, result.blocks[1].type)
        assertEquals("", result.blocks[1].text)
        assertEquals("第二条", result.blocks[2].text)
        assertEquals(result.blocks[1].id, result.focusBlockId)
        assertEquals(0, result.cursor)
    }

    @Test
    fun `enter in heading continues as paragraph and multline paste creates multiple blocks`() {
        val blocks = listOf(p(1, "标题", BlockType.HEADING1))
        val result = BlockOps.splitOnNewlines(blocks, 1, "标题\n甲\n乙", 6)

        assertEquals(3, result.blocks.size)
        assertEquals(BlockType.HEADING1, result.blocks[0].type)
        assertEquals(BlockType.PARAGRAPH, result.blocks[1].type)
        assertEquals("乙", result.blocks[2].text)
        assertEquals(result.blocks[2].id, result.focusBlockId)
        assertEquals(1, result.cursor)
    }

    @Test
    fun `convert initializes table and image types`() {
        val blocks = listOf(p(1, "abc"))
        val table = BlockOps.convert(blocks, 1, BlockType.TABLE)
        assertEquals(BlockType.TABLE, table[0].type)
        assertEquals(TableData(listOf(listOf("", ""), listOf("", ""))), table[0].table)

        val image = BlockOps.convert(table, 1, BlockType.IMAGE)
        assertEquals(BlockType.IMAGE, image[0].type)
        assertEquals(null, image[0].table)
        assertEquals("", image[0].text)
    }

    @Test
    fun `move and remove keep block order and never leave empty list`() {
        val blocks = listOf(p(1, "a"), p(2, "b"), p(3, "c"))
        assertEquals(listOf(2L, 3L, 1L), BlockOps.moveBlock(blocks, 0, 2).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), BlockOps.moveBlock(blocks, 2, 0).map { it.id })

        val removed = BlockOps.removeBlocks(blocks, setOf(1L, 2L, 3L))
        assertEquals(1, removed.size)
        assertEquals("", removed[0].text)
    }

    @Test
    fun `batch todo toggle converts text blocks and reverts toggled ones`() {
        val blocks = listOf(p(1, "a"), p(2, "b", BlockType.TODO), p(3, "", BlockType.DIVIDER))
        val converted = BlockOps.toggleTodoForSelection(blocks, setOf(1L, 2L, 3L))

        assertEquals(BlockType.TODO, converted[0].type)
        assertEquals(BlockType.PARAGRAPH, converted[1].type)
        assertEquals(BlockType.DIVIDER, converted[2].type)
    }

    @Test
    fun `table rows and columns edit with bounds`() {
        val table = TableData(listOf(listOf("a", "b"), listOf("c", "d")))
        val withCell = table.withCell(1, 0, "C")
        assertEquals("C", withCell.cell(1, 0))
        assertEquals(table, table.withCell(9, 9, "x"))

        assertEquals(3, table.addRow().rowCount)
        assertEquals(3, table.addColumn().columnCount)
        assertEquals(1, table.deleteRow(0).rowCount)
        assertEquals(1, table.deleteColumn(1).columnCount)
        assertEquals(TableData(listOf(listOf("only"))), TableData(listOf(listOf("only"))).deleteRow(0))
    }

    @Test
    fun `table delete target follows focused cell and falls back to last`() {
        val table = TableData(listOf(listOf("a", "b", "c"), listOf("d", "e", "f"), listOf("g", "h", "i")))
        // No focused cell: keep the historical behaviour of removing the last row / column.
        assertEquals(2, BlockOps.tableRowIndex(table, null))
        assertEquals(2, BlockOps.tableColumnIndex(table, null))
        // Focused cell wins, so any row or column can be removed.
        assertEquals(0, BlockOps.tableRowIndex(table, 0))
        assertEquals(1, BlockOps.tableColumnIndex(table, 1))
        // Stale indices from outside the table never crash.
        assertEquals(2, BlockOps.tableRowIndex(table, 99))
        assertEquals(0, BlockOps.tableColumnIndex(table, -3))
        // Deleting a middle row / column removes exactly that one.
        val withoutMiddleRow = table.deleteRow(1)
        assertEquals(listOf(listOf("a", "b", "c"), listOf("g", "h", "i")), withoutMiddleRow.rows)
        val withoutMiddleColumn = table.deleteColumn(1)
        assertEquals(listOf(listOf("a", "c"), listOf("d", "f"), listOf("g", "i")), withoutMiddleColumn.rows)
    }

    @Test
    fun `backspace at block start merges into previous text block and shifts ranges`() {
        val blocks = listOf(
            Block(
                id = 1,
                type = BlockType.PARAGRAPH,
                text = "前半",
                ranges = listOf(InlineRange(0, 2, bold = true)),
            ),
            Block(
                id = 2,
                type = BlockType.TODO,
                text = "后半",
                checked = true,
                ranges = listOf(InlineRange(0, 2, italic = true, color = 2)),
            ),
            p(3, "尾巴"),
        )

        val result = BlockOps.mergeWithPrevious(blocks, 2)!!
        assertEquals(listOf(1L, 3L), result.blocks.map { it.id })
        val merged = result.blocks[0]
        assertEquals(BlockType.PARAGRAPH, merged.type)
        assertEquals("前半后半", merged.text)
        assertEquals(1, result.focusBlockId)
        assertEquals(2, result.cursor)
        // Previous styling stays on "前半"; the appended run keeps its style shifted by 2.
        assertEquals(
            listOf(
                InlineRange(0, 2, bold = true),
                InlineRange(2, 4, italic = true, color = 2),
            ),
            merged.ranges,
        )
    }

    @Test
    fun `backspace merge removes empty block and refuses non text neighbours`() {
        val emptyAfterText = listOf(p(1, "前文"), p(2, ""))
        val merged = BlockOps.mergeWithPrevious(emptyAfterText, 2)!!
        assertEquals(listOf(1L), merged.blocks.map { it.id })
        assertEquals("前文", merged.blocks[0].text)
        assertEquals(2, merged.cursor)

        // First block has nothing before it.
        assertEquals(null, BlockOps.mergeWithPrevious(emptyAfterText, 1))

        // Divider / image / table are not editable text, so backspace leaves them alone.
        val blocks = listOf(
            p(1, "前文"),
            Block(id = 2, type = BlockType.DIVIDER),
            p(3, "后文"),
            Block(id = 4, type = BlockType.TABLE, table = TableData(listOf(listOf("a")))),
            p(5, "末尾"),
        )
        assertEquals(null, BlockOps.mergeWithPrevious(blocks, 3))
        assertEquals(null, BlockOps.mergeWithPrevious(blocks, 5))
    }

    @Test
    fun `backspace merge into code block drops inline ranges`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.CODE, text = "val a = 1"),
            Block(id = 2, type = BlockType.PARAGRAPH, text = "// 注释", ranges = listOf(InlineRange(0, 2, bold = true))),
            Block(id = 3, type = BlockType.CODE, text = "val b = 2"),
        )
        val intoCode = BlockOps.mergeWithPrevious(blocks, 2)!!
        assertEquals("val a = 1// 注释", intoCode.blocks[0].text)
        assertEquals(emptyList(), intoCode.blocks[0].ranges)
        assertEquals(BlockType.CODE, intoCode.blocks[0].type)

        // Merging a code block into the paragraph above keeps the paragraph and its styling.
        val fromCode = BlockOps.mergeWithPrevious(blocks, 3)!!
        assertEquals(listOf(1L, 2L), fromCode.blocks.map { it.id })
        assertEquals(BlockType.CODE, fromCode.blocks[0].type)
        val para = fromCode.blocks[1]
        assertEquals(BlockType.PARAGRAPH, para.type)
        assertEquals("// 注释val b = 2", para.text)
        assertEquals(listOf(InlineRange(0, 2, bold = true)), para.ranges)
    }

    @Test
    fun `delete table turns the block into an empty paragraph`() {
        val blocks = listOf(
            p(1, "前"),
            Block(id = 2, type = BlockType.TABLE, table = TableData(listOf(listOf("a", "b"), listOf("c", "d")))),
            p(3, "后"),
        )
        val updated = BlockOps.removeTable(blocks, 2)
        assertEquals(3, updated.size)
        assertEquals(BlockType.PARAGRAPH, updated[1].type)
        assertEquals("", updated[1].text)
        assertEquals(null, updated[1].table)
        assertEquals(emptyList(), updated[1].ranges)
        assertEquals(blocks, BlockOps.removeTable(blocks, 99))
        assertEquals(blocks, BlockOps.removeTable(blocks, 1))
    }

    @Test
    fun `outline lists headings with indentation levels`() {
        val blocks = listOf(
            p(1, "大标题", BlockType.HEADING1),
            p(2, "正文"),
            p(3, "副标题", BlockType.SUBTITLE),
            p(4, "小节", BlockType.HEADING3),
            p(5, "  ", BlockType.HEADING2),
        )
        val outline = Blocks.outline(blocks)

        assertEquals(listOf(1L, 3L, 4L, 5L), outline.map { it.blockId })
        assertEquals(listOf(1, 2, 3, 2), outline.map { it.level })
        assertEquals(listOf(0, 2, 3, 4), outline.map { it.blockIndex })
        assertEquals("标题", outline[3].title)
    }

    @Test
    fun `stats count characters ignoring whitespace and divider`() {
        val blocks = listOf(p(1, "你好 世界"), p(2, "", BlockType.DIVIDER), Block(id = 3, type = BlockType.IMAGE, images = listOf("a.jpg")))
        val stats = Blocks.stats("标题", blocks)

        assertEquals(6, stats.wordCount)
        assertEquals(3, stats.blockCount)
    }

    @Test
    fun `copy text formats list blocks`() {
        val blocks = listOf(
            p(1, "任务", BlockType.TODO).copy(checked = true),
            p(2, "条目", BlockType.BULLET),
            p(3, "正文"),
        )
        assertEquals("[x] 任务\n• 条目\n正文", BlockOps.copyText(blocks, setOf(1L, 2L, 3L)))
    }

    @Test
    fun `copy text numbers consecutive ordered items and resets on other blocks`() {
        val blocks = listOf(
            p(1, "第一步", BlockType.NUMBERED),
            p(2, "第二步", BlockType.NUMBERED),
            p(3, "过渡"),
            p(4, "重新开始", BlockType.NUMBERED),
            p(5, "第三项", BlockType.NUMBERED),
        )
        assertEquals(
            "1. 第一步\n2. 第二步\n过渡\n1. 重新开始\n2. 第三项",
            BlockOps.copyText(blocks, blocks.mapTo(HashSet()) { it.id }),
        )
        // Copying a subset keeps document order and skips unselected blocks.
        assertEquals("1. 第二步", BlockOps.copyText(blocks, setOf(2L)))
    }

    @Test
    fun `images can be appended and referenced`() {
        val blocks = listOf(p(1, ""))
        val withImages = BlockOps.appendImagesToBlock(blocks, 1, listOf("a.jpg", "b.jpg", "a.jpg"))

        assertEquals(BlockType.IMAGE, withImages[0].type)
        assertEquals(listOf("a.jpg", "b.jpg"), withImages[0].images)
        assertEquals(setOf("a.jpg", "b.jpg"), BlockOps.referencedImages(withImages))
        assertFalse(BlockOps.referencedImages(blocks).isNotEmpty())

        // Removing the last image leaves an empty image block that is treated as blank.
        val emptied = BlockOps.removeImage(withImages, 1, "a.jpg").single()
        assertEquals(listOf("b.jpg"), emptied.images)
        assertFalse(emptied.isBlank)
        val lastRemoved = BlockOps.removeImage(listOf(emptied), 1, "b.jpg").single()
        assertTrue(lastRemoved.images.isEmpty())
        assertTrue(lastRemoved.isBlank)
    }

    @Test
    fun `converting blocks clears stale checked flags`() {
        val checkedTodo = Block(id = 1, type = BlockType.TODO, text = "", checked = true)
        assertFalse(BlockOps.convert(listOf(checkedTodo), 1, BlockType.PARAGRAPH)[0].checked)
        assertFalse(BlockOps.convert(listOf(checkedTodo), 1, BlockType.HEADING1)[0].checked)
        assertFalse(BlockOps.convert(listOf(checkedTodo), 1, BlockType.BULLET)[0].checked)

        val table = BlockOps.convert(listOf(checkedTodo), 1, BlockType.TABLE)[0]
        assertEquals(BlockType.TABLE, table.type)
        assertFalse(table.checked)
        // A todo target keeps an existing checked flag; the other text types never carry it.
        assertTrue(BlockOps.convert(listOf(checkedTodo), 1, BlockType.TODO)[0].checked)
        assertFalse(BlockOps.convert(listOf(table), 1, BlockType.TODO)[0].checked)

        // Only an existing todo keeps its checked state; a stale flag on other types is dropped.
        val stray = Block(id = 2, type = BlockType.PARAGRAPH, text = "x", checked = true)
        assertFalse(BlockOps.convert(listOf(stray), 2, BlockType.TODO)[0].checked)
        assertFalse(BlockOps.convert(listOf(stray), 2, BlockType.PARAGRAPH)[0].checked)
    }

    @Test
    fun `converting away from image drops stale references`() {
        val image = listOf(Block(id = 1, type = BlockType.IMAGE, images = listOf("a.jpg")))
        val paragraph = BlockOps.convert(image, 1, BlockType.PARAGRAPH)
        assertEquals(BlockType.PARAGRAPH, paragraph[0].type)
        assertTrue(paragraph[0].images.isEmpty())
        assertTrue(BlockOps.referencedImages(paragraph).isEmpty())

        // Converting the paragraph back to an image must not resurrect a deleted file name.
        val back = BlockOps.convert(paragraph, 1, BlockType.IMAGE)
        assertTrue(back[0].images.isEmpty())
        assertEquals(null, back[0].table)

        val table = listOf(
            Block(
                id = 2,
                type = BlockType.TABLE,
                images = listOf("stale.jpg"),
                table = TableData(listOf(listOf("a"))),
                checked = true,
            ),
        )
        val code = BlockOps.convert(table, 2, BlockType.CODE)
        assertTrue(code[0].images.isEmpty())
        assertEquals(null, code[0].table)
        assertFalse(code[0].checked)
        assertTrue(code[0].ranges.isEmpty())
    }

    @Test
    fun `appending images clears text ranges table and checked state`() {
        val source = Block(
            id = 1,
            type = BlockType.PARAGRAPH,
            text = "旧文字",
            ranges = listOf(InlineRange(0, 1, bold = true)),
            checked = true,
        )
        val updated = BlockOps.appendImagesToBlock(listOf(source), 1, listOf("a.jpg")).single()

        assertEquals(BlockType.IMAGE, updated.type)
        assertEquals(listOf("a.jpg"), updated.images)
        assertEquals("", updated.text)
        assertTrue(updated.ranges.isEmpty())
        assertFalse(updated.checked)
        assertEquals(null, updated.table)
    }

    @Test
    fun `remove table also clears stray image references`() {
        val table = Block(
            id = 2,
            type = BlockType.TABLE,
            images = listOf("stale.jpg"),
            table = TableData(listOf(listOf("a", "b"))),
        )
        val updated = BlockOps.removeTable(listOf(table), 2).single()
        assertEquals(BlockType.PARAGRAPH, updated.type)
        assertTrue(updated.images.isEmpty())
        assertEquals(null, updated.table)
        assertTrue(BlockOps.referencedImages(listOf(updated)).isEmpty())
    }

    @Test
    fun `splitOnNewlines wraps allocated ids before overflowing`() {
        val max = Long.MAX_VALUE
        val blocks = listOf(p(max - 1, "头"))
        val result = BlockOps.splitOnNewlines(blocks, max - 1, "头\n甲\n乙", 7)

        assertEquals(listOf(max - 1, max, 1L), result.blocks.map { it.id })
        assertEquals(listOf("头", "甲", "乙"), result.blocks.map { it.text })
        assertEquals(1L, result.focusBlockId)
    }

    @Test
    fun `toggle checked only affects todo blocks`() {
        val blocks = listOf(
            p(1, "任务", BlockType.TODO),
            p(2, "标题", BlockType.HEADING1),
            Block(id = 3, type = BlockType.DIVIDER),
            p(4, "已勾选", BlockType.TODO).copy(checked = true),
        )

        val toggled = BlockOps.toggleChecked(blocks, 1)
        assertTrue(toggled[0].checked)
        // Non todo blocks never pick up a hidden checked flag that would resurface after conversion.
        assertFalse(BlockOps.toggleChecked(blocks, 2)[1].checked)
        assertFalse(BlockOps.toggleChecked(blocks, 3)[2].checked)
        assertFalse(BlockOps.toggleChecked(blocks, 4)[3].checked)
        assertEquals(blocks, BlockOps.toggleChecked(blocks, 99))
    }

    @Test
    fun `batch checked only applies to todo blocks and ignores unknown ids`() {
        val blocks = listOf(
            p(1, "任务", BlockType.TODO),
            p(2, "正文"),
            Block(id = 3, type = BlockType.IMAGE, images = listOf("a.jpg")),
        )
        val updated = BlockOps.setChecked(blocks, setOf(1L, 2L, 3L, 99L), true)

        assertTrue(updated[0].checked)
        assertFalse(updated[1].checked)
        assertFalse(updated[2].checked)
        assertEquals(blocks, BlockOps.setChecked(blocks, emptySet(), true))
    }

    @Test
    fun `insert after clamps out of range positions`() {
        val blocks = listOf(p(1, "a"), p(2, "b"))
        val inserted = Block(id = 9, text = "新")

        assertEquals(listOf(9L, 1L, 2L), BlockOps.insertAfter(blocks, -5, listOf(inserted)).map { it.id })
        assertEquals(listOf(1L, 2L, 9L), BlockOps.insertAfter(blocks, 99, listOf(inserted)).map { it.id })
        val doubled = BlockOps.insertAfter(blocks, 0, listOf(Block(id = 8), Block(id = 9)))
        assertEquals(listOf(1L, 8L, 9L, 2L), doubled.map { it.id })
        assertEquals(blocks, BlockOps.insertAfter(blocks, 0, emptyList()))
    }

    @Test
    fun `remove blocks keeps untouched ids and ignores unknown ids`() {
        val blocks = listOf(p(1, "a"), p(2, "b"), p(3, "c"))

        assertEquals(listOf(1L, 3L), BlockOps.removeBlocks(blocks, setOf(2L, 99L)).map { it.id })
        assertEquals(blocks, BlockOps.removeBlocks(blocks, emptySet()))
        val removedAll = BlockOps.removeBlocks(blocks, setOf(1L, 2L, 3L))
        assertEquals(1, removedAll.size)
        assertEquals(4L, removedAll[0].id)
        assertTrue(removedAll[0].isBlank)
    }

    @Test
    fun `move block handles invalid or unchanged indices`() {
        val blocks = listOf(p(1, "a"), p(2, "b"), p(3, "c"))

        assertEquals(blocks, BlockOps.moveBlock(blocks, -1, 2))
        assertEquals(blocks, BlockOps.moveBlock(blocks, 3, 0))
        assertEquals(blocks, BlockOps.moveBlock(blocks, 1, 1))
        // Out of range targets clamp to the ends instead of throwing.
        assertEquals(listOf(2L, 3L, 1L), BlockOps.moveBlock(blocks, 0, 99).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), BlockOps.moveBlock(blocks, 2, -4).map { it.id })
    }

    @Test
    fun `table operations are no-ops for missing or non table blocks`() {
        val paragraph = listOf(p(1, "正文"))
        val table = listOf(
            Block(id = 2, type = BlockType.TABLE, table = TableData(listOf(listOf("a", "b")))),
        )

        assertEquals(paragraph, BlockOps.setTableCell(paragraph, 1, 0, 0, "x"))
        assertEquals(paragraph, BlockOps.tableAddRow(paragraph, 1))
        assertEquals(paragraph, BlockOps.tableAddColumn(paragraph, 1))
        assertEquals(paragraph, BlockOps.tableDeleteRow(paragraph, 1, 0))
        assertEquals(paragraph, BlockOps.tableDeleteColumn(paragraph, 1, 0))
        assertEquals(paragraph, BlockOps.setTableCell(paragraph, 99, 0, 0, "x"))

        // Out of range cells leave the table untouched; valid cells edit in place.
        assertEquals(table, BlockOps.setTableCell(table, 2, 5, 0, "x"))
        assertEquals(table, BlockOps.setTableCell(table, 2, 0, 5, "x"))
        assertEquals("x", BlockOps.setTableCell(table, 2, 0, 1, "x").single().table?.cell(0, 1))
        assertEquals(table, BlockOps.tableDeleteRow(table, 99, 0))
        assertEquals(table, BlockOps.tableDeleteColumn(table, 2, 99))
        assertEquals(table, BlockOps.tableDeleteRow(table, 2, 99))
        assertEquals(2, BlockOps.tableAddRow(table, 2).single().table?.columnCount)
        assertEquals(2, BlockOps.tableAddRow(table, 2).single().table?.rowCount)
        assertEquals(1, BlockOps.tableAddColumn(table, 2).single().table?.rowCount)
        assertEquals(3, BlockOps.tableAddColumn(table, 2).single().table?.columnCount)
    }

    @Test
    fun `merge with previous clamps cursor inside current block`() {
        val blocks = listOf(p(1, "前文"), p(2, "后文"))

        val atEnd = BlockOps.mergeWithPrevious(blocks, 2, cursorInBlock = 99)!!
        assertEquals(4, atEnd.cursor)
        val negative = BlockOps.mergeWithPrevious(blocks, 2, cursorInBlock = -3)!!
        assertEquals(2, negative.cursor)
    }

    @Test
    fun `split on newlines continues list types and resets other types`() {
        val bullets = BlockOps.splitOnNewlines(listOf(p(1, "甲", BlockType.BULLET)), 1, "甲\n乙", 3)
        assertEquals(listOf(BlockType.BULLET, BlockType.BULLET), bullets.blocks.map { it.type })
        assertEquals(1, bullets.cursor)

        val numbered = BlockOps.splitOnNewlines(listOf(p(1, "甲", BlockType.NUMBERED)), 1, "甲\n乙", 4)
        assertEquals(listOf(BlockType.NUMBERED, BlockType.NUMBERED), numbered.blocks.map { it.type })
        assertEquals(1, numbered.cursor)

        val code = BlockOps.splitOnNewlines(listOf(p(1, "val a", BlockType.CODE)), 1, "val a\nval b", 8)
        assertEquals(listOf(BlockType.CODE, BlockType.CODE), code.blocks.map { it.type })

        val quote = BlockOps.splitOnNewlines(listOf(p(1, "引文", BlockType.QUOTE)), 1, "引文\n续", 3)
        assertEquals(listOf(BlockType.QUOTE, BlockType.PARAGRAPH), quote.blocks.map { it.type })

        // Unknown block id leaves the list untouched.
        val plain = listOf(p(1, "前文"))
        assertEquals(plain, BlockOps.splitOnNewlines(plain, 99, "a\nb", 2).blocks)
        // Text without a newline is not a split.
        assertEquals(plain, BlockOps.splitOnNewlines(plain, 1, "前文", 2).blocks)
    }

    @Test
    fun `copy text formats quote divider and table blocks`() {
        val blocks = listOf(
            p(1, "引用", BlockType.QUOTE),
            Block(id = 2, type = BlockType.TABLE, table = TableData(listOf(listOf("a", "b"), listOf("c", "d")))),
            Block(id = 3, type = BlockType.DIVIDER),
            Block(id = 4, type = BlockType.IMAGE, images = listOf("x.jpg")),
        )
        val all = blocks.mapTo(HashSet()) { it.id }

        assertEquals("> 引用\na\tb\nc\td\n———\n[图片]", BlockOps.copyText(blocks, all))
        assertEquals("———", BlockOps.copyText(blocks, setOf(3L)))
    }

    @Test
    fun `copy text skips empty image and table blocks without leaving blank lines`() {
        val blocks = listOf(
            p(1, "前"),
            Block(id = 2, type = BlockType.IMAGE),
            Block(id = 3, type = BlockType.TABLE, table = null),
            Block(id = 4, type = BlockType.TABLE, table = TableData(emptyList())),
            p(5, "后"),
            Block(id = 6, type = BlockType.IMAGE, images = listOf("a.jpg")),
        )
        val all = blocks.mapTo(HashSet()) { it.id }

        assertEquals("前\n后\n[图片]", BlockOps.copyText(blocks, all))
        assertTrue(BlockOps.copyText(blocks, setOf(2L, 3L, 4L)).isEmpty())
    }

    @Test
    fun `split on newlines keeps head styling and does not leak ranges into new blocks`() {
        val blocks = listOf(
            Block(
                id = 1,
                text = "加粗尾巴",
                ranges = listOf(InlineRange(0, 2, bold = true), InlineRange(2, 4, italic = true)),
            ),
        )
        val result = BlockOps.splitOnNewlines(blocks, 1, "加粗\n尾巴", 3)

        assertEquals("加粗", result.blocks[0].text)
        assertEquals(listOf(InlineRange(0, 2, bold = true)), result.blocks[0].ranges)
        assertEquals("尾巴", result.blocks[1].text)
        assertTrue(result.blocks[1].ranges.isEmpty())
    }

    @Test
    fun `converting to table or divider clears hidden text and ranges so reverting stays empty`() {
        val source = Block(
            id = 1,
            text = "旧段落",
            ranges = listOf(InlineRange(0, 2, bold = true)),
        )
        val table = BlockOps.convert(listOf(source), 1, BlockType.TABLE).single()
        assertEquals(BlockType.TABLE, table.type)
        assertEquals("", table.text)
        assertTrue(table.ranges.isEmpty())
        val backFromTable = BlockOps.convert(listOf(table), 1, BlockType.PARAGRAPH).single()
        assertEquals("", backFromTable.text)
        assertTrue(backFromTable.ranges.isEmpty())

        val divider = BlockOps.convert(listOf(source), 1, BlockType.DIVIDER).single()
        assertEquals(BlockType.DIVIDER, divider.type)
        assertEquals("", divider.text)
        assertTrue(divider.ranges.isEmpty())
        assertEquals("", BlockOps.convert(listOf(divider), 1, BlockType.PARAGRAPH).single().text)
    }

    @Test
    fun `converting non text blocks back to text drops hidden text and ranges`() {
        val style = listOf(InlineRange(0, 2, bold = true))
        val hidden = listOf(
            Block(id = 1, type = BlockType.DIVIDER, text = "隐藏", ranges = style),
            Block(id = 2, type = BlockType.IMAGE, text = "隐藏", ranges = style, images = listOf("a.jpg")),
            Block(id = 3, type = BlockType.TABLE, text = "隐藏", ranges = style, table = TableData(listOf(listOf("a")))),
        )

        for (source in hidden) {
            for (target in listOf(BlockType.PARAGRAPH, BlockType.HEADING1, BlockType.CODE, BlockType.TODO)) {
                val converted = BlockOps.convert(listOf(source), source.id, target).single()
                assertEquals(target, converted.type)
                assertEquals("", converted.text)
                assertTrue(converted.ranges.isEmpty())
                assertTrue(converted.images.isEmpty())
                assertNull(converted.table)
            }
        }

        // Converting a malformed block to its own type keeps its payload but still hides stray text.
        val image = BlockOps.convert(listOf(hidden[1]), 2, BlockType.IMAGE).single()
        assertEquals(listOf("a.jpg"), image.images)
        assertEquals("", image.text)
        val table = BlockOps.convert(listOf(hidden[2]), 3, BlockType.TABLE).single()
        assertEquals(TableData(listOf(listOf("a"))), table.table)
        assertEquals("", table.text)
        assertTrue(table.ranges.isEmpty())
    }

    @Test
    fun `converting to table keeps an existing table and clears stale images`() {
        val existing = TableData(listOf(listOf("a", "b")))
        val blocks = listOf(
            Block(
                id = 1,
                type = BlockType.TABLE,
                table = existing,
                images = listOf("stale.jpg"),
            ),
        )
        val converted = BlockOps.convert(blocks, 1, BlockType.TABLE).single()
        assertEquals(BlockType.TABLE, converted.type)
        assertEquals(existing, converted.table)
        assertTrue(converted.images.isEmpty())
    }

    @Test
    fun `setRanges keeps code blocks free of inline styles`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.CODE, text = "val x = 1"),
            Block(id = 2, type = BlockType.PARAGRAPH, text = "正文"),
        )
        val ranges = listOf(InlineRange(0, 3, bold = true))

        val updated = BlockOps.setRanges(blocks, 1, ranges)
        assertTrue(updated[0].ranges.isEmpty())
        assertEquals(blocks[1], updated[1])

        val paragraph = BlockOps.setRanges(blocks, 2, ranges)
        assertEquals(listOf(InlineRange(0, 2, bold = true)), paragraph[1].ranges)
    }

    @Test
    fun `split on newlines skips ids already taken by following blocks`() {
        val blocks = listOf(p(1, "头"), p(2, "中"), p(3, "尾"))
        val result = BlockOps.splitOnNewlines(blocks, 1, "头\n甲\n乙", 5)

        assertEquals(listOf(1L, 4L, 5L, 2L, 3L), result.blocks.map { it.id })
        assertEquals(listOf("头", "甲", "乙", "中", "尾"), result.blocks.map { it.text })
        assertEquals(5L, result.focusBlockId)
        assertEquals(1, result.cursor)
    }

    @Test
    fun `merge with previous rejects missing ids and non text current blocks`() {
        val blocks = listOf(
            p(1, "前"),
            Block(id = 2, type = BlockType.IMAGE, images = listOf("a.jpg")),
            p(3, "后"),
        )
        assertNull(BlockOps.mergeWithPrevious(blocks, 99))
        assertNull(BlockOps.mergeWithPrevious(blocks, 0))
        assertNull(BlockOps.mergeWithPrevious(blocks, 2))
    }

    @Test
    fun `todo toggle ignores empty sets and non text blocks and clears checked on revert`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.TODO, text = "已完成", checked = true),
            Block(id = 2, type = BlockType.DIVIDER),
            Block(id = 3, type = BlockType.IMAGE, images = listOf("a.jpg")),
            p(4, "正文"),
        )
        assertEquals(blocks, BlockOps.toggleTodoForSelection(blocks, emptySet()))
        assertEquals(blocks, BlockOps.toggleTodoForSelection(blocks, setOf(2L, 3L)))

        val reverted = BlockOps.toggleTodoForSelection(blocks, setOf(1L, 4L))
        assertEquals(BlockType.PARAGRAPH, reverted[0].type)
        assertFalse(reverted[0].checked)
        assertEquals(BlockType.TODO, reverted[3].type)
        assertFalse(reverted[3].checked)
    }

    @Test
    fun `split on newlines ignores missing blocks and text without a line break`() {
        val blocks = listOf(p(1, "abc"))

        val missing = BlockOps.splitOnNewlines(blocks, 99L, "a\nb", 3)
        assertEquals(blocks, missing.blocks)
        assertNull(missing.focusBlockId)

        val noBreak = BlockOps.splitOnNewlines(blocks, 1L, "abc", 3)
        assertEquals(blocks, noBreak.blocks)
        assertNull(noBreak.focusBlockId)
    }

    @Test
    fun `split on newlines creates empty middle blocks and puts the cursor in the last line`() {
        val blocks = listOf(p(1, "x"))
        val result = BlockOps.splitOnNewlines(blocks, 1L, "a\n\nb", 4)

        assertEquals(listOf("a", "", "b"), result.blocks.map { it.text })
        assertEquals(listOf(1L, 2L, 3L), result.blocks.map { it.id })
        assertTrue(result.blocks.all { it.type == BlockType.PARAGRAPH })
        assertEquals(3L, result.focusBlockId)
        assertEquals(1, result.cursor)
    }

    @Test
    fun `merge into a code current block keeps the previous text and ranges`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.PARAGRAPH, text = "ab", ranges = listOf(InlineRange(0, 2, bold = true))),
            Block(id = 2, type = BlockType.CODE, text = "code"),
        )

        val result = BlockOps.mergeWithPrevious(blocks, 2L, cursorInBlock = 2)!!
        val merged = result.blocks.single()
        assertEquals("abcode", merged.text)
        assertEquals(BlockType.PARAGRAPH, merged.type)
        assertEquals(listOf(InlineRange(0, 2, bold = true)), merged.ranges)
        assertEquals(1L, result.focusBlockId)
        assertEquals(4, result.cursor)
    }

    @Test
    fun `remove blocks with empty ids keeps blocks and removing everything yields a fresh id`() {
        val blocks = listOf(p(1, "一"), p(2, "二"))
        assertEquals(blocks, BlockOps.removeBlocks(blocks, emptySet()))
        assertEquals(listOf(3L), BlockOps.removeBlocks(blocks, setOf(1L, 2L)).map { it.id })
    }

    @Test
    fun `indent and outdent only move list items inside supported levels`() {
        val blocks = listOf(
            p(1, "一级", BlockType.TODO),
            p(2, "正文"),
            p(3, "最深", BlockType.BULLET).copy(indent = BlockIndent.MAX),
        )

        assertEquals(1, BlockOps.indent(blocks, 1)[0].indent)
        assertEquals(0, BlockOps.indent(blocks, 2)[1].indent)
        assertEquals(BlockIndent.MAX, BlockOps.indent(blocks, 3)[2].indent)
        assertEquals(0, BlockOps.outdent(blocks, 1)[0].indent)
        assertEquals(BlockIndent.MAX - 1, BlockOps.outdent(blocks, 3)[2].indent)
        assertEquals(blocks, BlockOps.outdent(blocks, 2))
        assertEquals(blocks, BlockOps.indent(blocks, 99))
    }

    @Test
    fun `shift indent applies to every selected list item at once`() {
        val blocks = listOf(
            p(1, "一", BlockType.TODO),
            p(2, "二", BlockType.BULLET).copy(indent = 2),
            p(3, "三"),
            p(4, "四", BlockType.NUMBERED),
        )

        val indented = BlockOps.shiftIndent(blocks, setOf(1L, 2L, 3L, 4L), 1)
        assertEquals(listOf(1, BlockIndent.MAX, 0, 1), indented.map { it.indent })
        assertEquals(listOf(0, 1, 0, 0), BlockOps.shiftIndent(blocks, setOf(1L, 2L, 3L, 4L), -1).map { it.indent })
        assertEquals(blocks, BlockOps.shiftIndent(blocks, emptySet(), 1))
        assertEquals(blocks, BlockOps.shiftIndent(blocks, setOf(1L), 0))
    }

    @Test
    fun `move blocks by shifts a selection past one unselected block`() {
        val blocks = listOf(p(1, "一"), p(2, "二"), p(3, "三"), p(4, "四"), p(5, "五"))

        assertEquals(listOf(2L, 1L, 3L, 4L, 5L), BlockOps.moveBlocksBy(blocks, setOf(2L), -1).map { it.id })
        assertEquals(listOf(2L, 3L, 1L, 4L, 5L), BlockOps.moveBlocksBy(blocks, setOf(2L, 3L), -1).map { it.id })
        assertEquals(listOf(1L, 2L, 4L, 3L, 5L), BlockOps.moveBlocksBy(blocks, setOf(4L), -1).map { it.id })
        assertEquals(listOf(1L, 3L, 2L, 4L, 5L), BlockOps.moveBlocksBy(blocks, setOf(2L), 1).map { it.id })
        assertEquals(listOf(1L, 2L, 5L, 3L, 4L), BlockOps.moveBlocksBy(blocks, setOf(3L, 4L), 1).map { it.id })
        // Edges and no-op inputs keep the list untouched.
        assertEquals(blocks, BlockOps.moveBlocksBy(blocks, setOf(1L), -1))
        assertEquals(blocks, BlockOps.moveBlocksBy(blocks, setOf(5L), 1))
        assertEquals(blocks, BlockOps.moveBlocksBy(blocks, setOf(1L, 2L, 3L, 4L, 5L), 1))
        assertEquals(blocks, BlockOps.moveBlocksBy(blocks, emptySet(), 1))
        assertEquals(blocks, BlockOps.moveBlocksBy(blocks, setOf(1L), 0))
        val single = listOf(p(1, "一"))
        assertEquals(single, BlockOps.moveBlocksBy(single, setOf(1L), 1))
    }

    @Test
    fun `split and convert keep indent only for list types`() {
        val list = listOf(p(1, "任务", BlockType.TODO).copy(indent = 2))

        val split = BlockOps.splitOnNewlines(list, 1, "任务\n子任务", 7)
        assertEquals(BlockType.TODO, split.blocks[1].type)
        assertEquals(listOf(2, 2), split.blocks.map { it.indent })

        assertEquals(0, BlockOps.convert(list, 1, BlockType.PARAGRAPH)[0].indent)
        assertEquals(0, BlockOps.convert(list, 1, BlockType.CODE)[0].indent)
        assertEquals(2, BlockOps.convert(list, 1, BlockType.BULLET)[0].indent)
        assertEquals(0, BlockOps.appendImagesToBlock(list, 1, listOf("a.jpg"))[0].indent)
        assertEquals(0, BlockOps.toggleTodoForSelection(list, setOf(1L))[0].indent)
        assertEquals(2, BlockOps.toggleTodoForSelection(listOf(p(2, "条目", BlockType.BULLET).copy(indent = 2)), setOf(2L))[0].indent)
    }

    @Test
    fun `copy text indents list items and restarts numbering per level`() {
        val blocks = listOf(
            p(1, "一级一", BlockType.NUMBERED),
            p(2, "二级一", BlockType.NUMBERED).copy(indent = 1),
            p(3, "二级二", BlockType.NUMBERED).copy(indent = 1),
            p(4, "一级二", BlockType.NUMBERED),
            p(5, "子任务", BlockType.TODO).copy(indent = 2),
        )

        assertEquals(
            "1. 一级一\n  1. 二级一\n  2. 二级二\n1. 一级二\n    [ ] 子任务",
            BlockOps.copyText(blocks, blocks.mapTo(HashSet()) { it.id }),
        )
    }
}
