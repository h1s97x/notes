package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NoteSelectionTest {
    @Test
    fun toggleAddsAndRemovesIds() {
        var selected = NoteSelection.toggle(emptySet(), 1L)
        assertEquals(setOf(1L), selected)
        selected = NoteSelection.toggle(selected, 2L)
        assertEquals(setOf(1L, 2L), selected)
        selected = NoteSelection.toggle(selected, 1L)
        assertEquals(setOf(2L), selected)
    }

    @Test
    fun toggleAllSelectsVisibleThenClearsOnlyVisible() {
        val selected = setOf(1L, 2L)
        val added = NoteSelection.toggleAll(selected, listOf(2L, 3L))
        assertEquals(setOf(1L, 2L, 3L), added)
        val cleared = NoteSelection.toggleAll(added, listOf(2L, 3L))
        assertEquals(setOf(1L), cleared)
    }

    @Test
    fun toggleAllWithEmptyVisibleListKeepsSelection() {
        val selected = setOf(1L)
        assertEquals(selected, NoteSelection.toggleAll(selected, emptyList()))
    }

    @Test
    fun pruneDropsMissingIdsAndKeepsOrder() {
        assertEquals(setOf(2L, 4L), NoteSelection.prune(setOf(1L, 2L, 4L), listOf(4L, 2L, 3L)))
        assertEquals(emptySet(), NoteSelection.prune(setOf(1L), emptyList()))
        assertEquals(emptySet(), NoteSelection.prune(emptySet(), listOf(1L)))
    }

    @Test
    fun allSelectedRequiresNonEmptyVisibleIds() {
        assertFalse(NoteSelection.allSelected(emptySet(), emptyList()))
        assertFalse(NoteSelection.allSelected(setOf(1L, 2L), listOf(1L, 2L, 3L)))
        assertTrue(NoteSelection.allSelected(setOf(1L, 2L), listOf(2L, 1L)))
        assertTrue(NoteSelection.allSelected(setOf(1L, 2L, 3L), listOf(1L, 2L)))
    }
}
