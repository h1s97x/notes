package com.zenkit.notes.ui

import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.NoteTimeFilter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeUiStateTest {
    private val state = HomeUiState(
        libraries = listOf(
            Library(id = 3, name = "工作"),
            Library(id = 9, name = "生活"),
        ),
    )

    @Test
    fun `default state is not filtering and has no filter count`() {
        assertFalse(state.isFiltering)
        assertEquals(0, state.filterCount)
        assertNull(state.selectedLibrary)
    }

    @Test
    fun `whitespace only query does not count as filtering`() {
        assertFalse(state.copy(query = "   ").isFiltering)
        assertTrue(state.copy(query = "  周报 ").isFiltering)
    }

    @Test
    fun `each filter triggers filtering while filter count only counts tag and pinned`() {
        val byTag = state.copy(selectedTag = "工作")
        assertTrue(byTag.isFiltering)
        assertEquals(1, byTag.filterCount)

        val byPinned = state.copy(onlyPinned = true)
        assertTrue(byPinned.isFiltering)
        assertEquals(1, byPinned.filterCount)

        val byLibrary = state.copy(selectedLibraryId = 3)
        assertTrue(byLibrary.isFiltering)
        assertEquals(0, byLibrary.filterCount)

        val byQuery = state.copy(query = "牛奶")
        assertTrue(byQuery.isFiltering)
        assertEquals(0, byQuery.filterCount)

        val combined = state.copy(selectedTag = "工作", onlyPinned = true, selectedLibraryId = 3, query = "牛奶")
        assertTrue(combined.isFiltering)
        assertEquals(2, combined.filterCount)

        val byTime = state.copy(timeFilter = NoteTimeFilter.LAST_7_DAYS)
        assertTrue(byTime.isFiltering)
        assertEquals(1, byTime.filterCount)

        val allThree = state.copy(selectedTag = "工作", onlyPinned = true, timeFilter = NoteTimeFilter.TODAY)
        assertTrue(allThree.isFiltering)
        assertEquals(3, allThree.filterCount)

        assertFalse(state.copy(timeFilter = NoteTimeFilter.ALL).isFiltering)
    }

    @Test
    fun `selected library resolves by id and unknown id yields null`() {
        assertEquals("工作", state.copy(selectedLibraryId = 3).selectedLibrary?.name)
        assertEquals("生活", state.copy(selectedLibraryId = 9).selectedLibrary?.name)
        assertNull(state.copy(selectedLibraryId = 100).selectedLibrary)
    }

    @Test
    fun `block selection is a range only when end exceeds start`() {
        assertTrue(BlockSelection(1, 0, 3).isRange)
        assertFalse(BlockSelection(1, 0, 0).isRange)
        assertFalse(BlockSelection(1, 2, 2).isRange)
        assertFalse(BlockSelection(1, 3, 1).isRange)
    }

    @Test
    fun `load failure is tracked separately from loading and filters`() {
        val failed = HomeUiState(isLoading = false, loadFailed = true)

        assertTrue(failed.loadFailed)
        assertFalse(failed.isLoading)
        assertFalse(failed.isFiltering)
        assertFalse(HomeUiState().loadFailed)
    }
}
