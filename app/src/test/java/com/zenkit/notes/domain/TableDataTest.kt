package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TableDataTest {
    @Test
    fun `cell reads out of range positions as empty`() {
        val table = TableData(listOf(listOf("a", "b"), listOf("c", "d")))

        assertEquals("a", table.cell(0, 0))
        assertEquals("", table.cell(-1, 0))
        assertEquals("", table.cell(0, 2))
        assertEquals("", table.cell(5, 5))
        assertEquals(2, table.rowCount)
        assertEquals(2, table.columnCount)
    }

    @Test
    fun `withCell edits valid cells and ignores out of range ones`() {
        val table = TableData(listOf(listOf("a", "b"), listOf("c", "d")))

        assertEquals("C", table.withCell(1, 0, "C").cell(1, 0))
        assertSame(table, table.withCell(-1, 0, "x"))
        assertSame(table, table.withCell(2, 0, "x"))
        assertSame(table, table.withCell(0, -1, "x"))
        assertSame(table, table.withCell(0, 2, "x"))
    }

    @Test
    fun `withCell pads a shorter row so every visible column can be edited`() {
        val ragged = TableData(listOf(listOf("a", "b", "c"), listOf("d")))

        val updated = ragged.withCell(1, 2, "z")

        assertEquals(3, updated.columnCount)
        assertEquals(listOf("d", "", "z"), updated.rows[1])
        assertEquals("c", updated.cell(0, 2), "other rows stay untouched")
    }

    @Test
    fun `add and delete keep rectangular shape and minimum size`() {
        val table = TableData(listOf(listOf("a", "b"), listOf("c", "d")))

        assertEquals(TableData(listOf(listOf("a", "b"), listOf("c", "d"), listOf("", ""))), table.addRow())
        assertEquals(TableData(listOf(listOf("a", "b", ""), listOf("c", "d", ""))), table.addColumn())
        assertEquals(TableData(listOf(listOf("a", "b"))), table.deleteRow(1))
        assertEquals(TableData(listOf(listOf("b"), listOf("d"))), table.deleteColumn(0))
        // Out-of-range deletes are no-ops.
        assertSame(table, table.deleteRow(3))
        assertSame(table, table.deleteColumn(5))

        val single = TableData(listOf(listOf("only")))
        assertSame(single, single.deleteRow(0))
        assertSame(single, single.deleteColumn(0))
        val oneColumn = TableData(listOf(listOf("a"), listOf("b")))
        assertEquals(1, oneColumn.deleteColumn(0).columnCount)
    }

    @Test
    fun `ragged tables keep every remaining column editable`() {
        val ragged = TableData(listOf(listOf("a", "b", "c"), listOf("d")))

        val deletedMiddle = ragged.deleteColumn(1)
        assertEquals(listOf(listOf("a", "c"), listOf("d")), deletedMiddle.rows)
        assertEquals(2, deletedMiddle.columnCount)
        val deletedLast = ragged.deleteColumn(2)
        assertEquals(listOf(listOf("a", "b"), listOf("d")), deletedLast.rows)
        assertEquals(2, deletedLast.columnCount)
        // Deleting a column missing from the short row leaves that row untouched.
        assertEquals(listOf(listOf("a", "b"), listOf("d")), ragged.deleteColumn(2).rows)

        val grown = ragged.addColumn()
        assertEquals(listOf(listOf("a", "b", "c", ""), listOf("d", "")), grown.rows)
        assertEquals(4, grown.columnCount)
        // Editing a column not yet present in a shorter row pads the gap first.
        assertEquals(listOf("d", "", "", "z"), grown.withCell(1, 3, "z").rows[1])
        assertEquals("d", grown.cell(1, 0))
        assertEquals("", ragged.cell(1, 2))
    }

    @Test
    fun `empty table defaults are safe`() {
        val empty = TableData(rows = emptyList())

        assertEquals(0, empty.rowCount)
        assertEquals(0, empty.columnCount)
        assertEquals("", empty.cell(0, 0))
        assertSame(empty, empty.withCell(0, 0, "x"))
        assertSame(empty, empty.deleteRow(0))
        assertSame(empty, empty.deleteColumn(0))

        val addedRow = empty.addRow()
        assertEquals(1, addedRow.rowCount)
        assertEquals(1, addedRow.columnCount)
        assertTrue(addedRow.cell(0, 0).isEmpty())
        assertTrue(addedRow.addColumn().columnCount == 2)
    }
}
