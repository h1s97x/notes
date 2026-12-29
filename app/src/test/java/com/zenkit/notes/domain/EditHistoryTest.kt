package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class EditHistoryTest {
    @Test
    fun `undo and redo move snapshots between stacks`() {
        val history = EditHistory<String>(maxDepth = 10, coalesceWindowMs = 1_000L)
        history.record("A", now = 0L)
        history.record("B", now = 2_000L)
        assertEquals(2, history.undoCount)
        assertEquals(0, history.redoCount)

        assertEquals("B", history.undo("C"))
        assertEquals(1, history.undoCount)
        assertEquals(1, history.redoCount)

        assertEquals("A", history.undo("B"))
        assertEquals(0, history.undoCount)
        assertEquals(2, history.redoCount)
        assertNull(history.undo("A"))

        assertEquals("B", history.redo("A"))
        assertEquals("C", history.redo("B"))
        assertEquals(2, history.undoCount)
        assertEquals(0, history.redoCount)
        assertNull(history.redo("C"))
    }

    @Test
    fun `new edit after undo clears redo stack`() {
        val history = EditHistory<String>(maxDepth = 10, coalesceWindowMs = 1_000L)
        history.record("A", now = 0L)
        history.record("B", now = 2_000L)
        assertEquals("B", history.undo("C"))
        assertEquals(1, history.redoCount)

        history.record("C", now = 3_000L)
        assertEquals(0, history.redoCount)
        assertNull(history.redo("C"))
        assertEquals(listOf("C", "A"), listOf(history.undo("C"), history.undo("B")))
    }

    @Test
    fun `coalescing merges same key inside window and splits otherwise`() {
        val history = EditHistory<String>(maxDepth = 10, coalesceWindowMs = 1_000L)
        history.record("A", coalesce = true, coalesceKey = "title", now = 0L)
        // Same key within the window keeps the original snapshot.
        history.record("A1", coalesce = true, coalesceKey = "title", now = 500L)
        assertEquals(1, history.undoCount)

        // A different key starts a new step.
        history.record("B", coalesce = true, coalesceKey = "block-1", now = 600L)
        assertEquals(2, history.undoCount)

        // Exactly at the window edge still counts as a new step.
        history.record("B1", coalesce = true, coalesceKey = "block-1", now = 1_600L)
        assertEquals(3, history.undoCount)

        // Inside the window of the new step merges again.
        history.record("B2", coalesce = true, coalesceKey = "block-1", now = 2_000L)
        assertEquals(3, history.undoCount)
    }

    @Test
    fun `non coalescing record and breakCoalescing start new steps`() {
        val history = EditHistory<String>(maxDepth = 10, coalesceWindowMs = 1_000L)
        history.record("A", coalesce = true, coalesceKey = "title", now = 0L)
        history.record("B", coalesce = false, now = 100L)
        assertEquals(2, history.undoCount)
        // A non-coalescing edit forgets the previous key.
        history.record("C", coalesce = true, coalesceKey = "title", now = 200L)
        assertEquals(3, history.undoCount)

        history.breakCoalescing()
        history.record("D", coalesce = true, coalesceKey = "title", now = 300L)
        assertEquals(4, history.undoCount)
    }

    @Test
    fun `coalescing requires a key and clock moving backwards starts new step`() {
        val history = EditHistory<String>(maxDepth = 10, coalesceWindowMs = 1_000L)
        history.record("A", coalesce = true, coalesceKey = null, now = 0L)
        history.record("B", coalesce = true, coalesceKey = null, now = 100L)
        assertEquals(2, history.undoCount)

        history.record("C", coalesce = true, coalesceKey = "title", now = 500L)
        history.record("D", coalesce = true, coalesceKey = "title", now = 400L)
        assertEquals(4, history.undoCount)
    }

    @Test
    fun `oldest snapshot is dropped beyond max depth`() {
        val history = EditHistory<Int>(maxDepth = 3, coalesceWindowMs = 1_000L)
        for (value in 1..5) history.record(value, now = value * 2_000L)
        assertEquals(3, history.undoCount)
        assertEquals(5, history.undo(6))
        assertEquals(4, history.undo(5))
        assertEquals(3, history.undo(4))
        assertNull(history.undo(3))
    }

    @Test
    fun `invalid capacity and coalesce window are rejected`() {
        assertFailsWith<IllegalArgumentException> {
            EditHistory<String>(maxDepth = 0)
        }
        assertFailsWith<IllegalArgumentException> {
            EditHistory<String>(maxDepth = 5, coalesceWindowMs = -1L)
        }
        // A zero window is allowed and disables merging unless the clock does not advance.
        val zeroWindow = EditHistory<String>(maxDepth = 5, coalesceWindowMs = 0L)
        zeroWindow.record("A", coalesce = true, coalesceKey = "k", now = 10L)
        zeroWindow.record("B", coalesce = true, coalesceKey = "k", now = 10L)
        assertEquals(2, zeroWindow.undoCount)
    }

    @Test
    fun `clear resets both stacks and coalescing`() {
        val history = EditHistory<String>(maxDepth = 10, coalesceWindowMs = 1_000L)
        history.record("A", coalesce = true, coalesceKey = "title", now = 0L)
        history.undo("B")
        history.clear()
        assertEquals(0, history.undoCount)
        assertEquals(0, history.redoCount)
        assertNull(history.undo("C"))
        assertNull(history.redo("C"))
        history.record("D", coalesce = true, coalesceKey = "title", now = 100L)
        assertEquals(1, history.undoCount)
    }

    @Test
    fun `continuous typing keeps extending the coalescing window`() {
        val history = EditHistory<String>(maxDepth = 10, coalesceWindowMs = 1_000L)
        history.record("A", coalesce = true, coalesceKey = "title", now = 0L)
        history.record("A1", coalesce = true, coalesceKey = "title", now = 500L)
        history.record("A2", coalesce = true, coalesceKey = "title", now = 999L)
        history.record("A3", coalesce = true, coalesceKey = "title", now = 1_400L)

        assertEquals(1, history.undoCount)
        assertEquals("A", history.undo("A4"))
    }

    @Test
    fun `undo and redo clear the coalescing key so the next edit starts a new step`() {
        val history = EditHistory<String>(maxDepth = 10, coalesceWindowMs = 1_000L)
        history.record("A", coalesce = true, coalesceKey = "title", now = 0L)
        history.record("B", now = 2_000L)
        assertEquals("B", history.undo("C"))

        history.record("D", coalesce = true, coalesceKey = "title", now = 2_100L)
        assertEquals(2, history.undoCount)
        assertEquals(0, history.redoCount)
    }
}
