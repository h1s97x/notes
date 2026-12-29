package com.zenkit.notes.ui

import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.BlockType
import com.zenkit.notes.domain.TableData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditorUiStateTest {
    private val blocks = listOf(
        Block(id = 1, type = BlockType.PARAGRAPH, text = "正文"),
        Block(id = 2, type = BlockType.TABLE, table = TableData(listOf(listOf("a", "b"), listOf("c", "d")))),
    )

    @Test
    fun `range selection requires expanded selection without slash or block selection`() {
        val base = EditorUiState(blocks = blocks, selection = BlockSelection(1, 0, 2))
        assertEquals(BlockSelection(1, 0, 2), base.rangeSelection)
        assertEquals("正文", base.selectedTextBlock?.text)

        assertNull(base.copy(selection = BlockSelection(1, 1, 1)).rangeSelection)
        assertNull(base.copy(slash = SlashState(1, 0, emptyList(), emptyList())).rangeSelection)
        assertNull(base.copy(selectedBlockIds = setOf(1L)).rangeSelection)
        // A stale selection pointing at another block yields no text block.
        assertNull(base.copy(selection = BlockSelection(99, 0, 2)).selectedTextBlock)
    }

    @Test
    fun `undo redo and selecting flags follow their counters and selection`() {
        val base = EditorUiState(blocks = blocks)
        assertFalse(base.canUndo)
        assertFalse(base.canRedo)
        assertFalse(base.isSelecting)

        val changed = base.copy(undoCount = 2, redoCount = 1, selectedBlockIds = setOf(1L))
        assertTrue(changed.canUndo)
        assertTrue(changed.canRedo)
        assertTrue(changed.isSelecting)
        assertEquals(BlockSelection(1, 0, 2), base.copy(selection = BlockSelection(1, 0, 2)).rangeSelection)
    }

    @Test
    fun `table cursor clamps to table bounds`() {
        val oneByOne = TableData(listOf(listOf("only")))
        assertEquals(TableCursor(2, 0, 0), TableCursor(2, 4, 3).clampedTo(oneByOne))

        val twoByTwo = TableData(listOf(listOf("a", "b"), listOf("c", "d")))
        assertEquals(TableCursor(2, 1, 1), TableCursor(2, 1, 1).clampedTo(twoByTwo))
        assertEquals(TableCursor(2, 0, 1), TableCursor(2, 1, 1).clampedTo(TableData(listOf(listOf("a", "b")))))
    }
}
