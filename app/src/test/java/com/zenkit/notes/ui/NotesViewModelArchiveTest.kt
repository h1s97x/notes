package com.zenkit.notes.ui

import com.zenkit.notes.domain.ArchiveSort
import com.zenkit.notes.domain.NoteTimeFilter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelArchiveTest : NotesViewModelTestSupport() {

    @Test
    fun archivingHidesNoteFromHomeAndUnarchivingRestoresIt() = runTest(dispatcher) {
        val active = store.seedNote(note(id = 1, title = "A"))
        store.seedNote(note(id = 2, title = "B"))
        val vm = createVm()
        val events = collectEvents(vm)
        val observer = observeHome(vm)
        assertEquals(listOf(1L, 2L), observer.home!!.visibleNotes.map { it.id }.sorted())

        vm.archiveNote(active)
        awaitTrue { events.contains(NotesEvent.NoteArchived) }
        awaitTrue { observer.home!!.visibleNotes.map { it.id } == listOf(2L) }
        assertEquals(1, observer.home!!.archiveCount)
        assertEquals(listOf(1L), store.archivedState.value.map { it.id })

        vm.unarchiveNote(store.archivedState.value.single())
        awaitTrue { events.contains(NotesEvent.NoteUnarchived) }
        awaitTrue { observer.home!!.visibleNotes.map { it.id }.sorted() == listOf(1L, 2L) }
        assertEquals(0, observer.home!!.archiveCount)
        assertNull(store.notesState.value.first { it.id == 1L }.archivedAt)
    }

    @Test
    fun archiveAndUnarchiveFailuresReportActionFailed() = runTest(dispatcher) {
        val active = store.seedNote(note(id = 1, title = "A"))
        val archived = store.seedNote(note(id = 2, title = "B").copy(archivedAt = 10))
        val vm = createVm()
        val events = collectEvents(vm)
        val observer = observeHome(vm)

        store.failArchive = true
        vm.archiveNote(active)
        awaitTrue { events.contains(NotesEvent.ActionFailed) }
        assertEquals(listOf(1L), observer.home!!.visibleNotes.map { it.id })
        assertEquals(listOf(2L), store.archivedState.value.map { it.id })

        store.failUnarchive = true
        vm.unarchiveNote(archived)
        awaitTrue { events.count { it == NotesEvent.ActionFailed } == 2 }
        assertEquals(listOf(2L), store.archivedState.value.map { it.id })
    }

    @Test
    fun trashingAnArchivedNoteMovesItToTrashAndRestoreClearsTheMarker() = runTest(dispatcher) {
        val archived = store.seedNote(note(id = 3, title = "归档").copy(archivedAt = 40))
        val vm = createVm()
        val events = collectEvents(vm)
        val observer = observeHome(vm)

        vm.moveNoteToTrash(archived)
        awaitTrue { events.contains(NotesEvent.NoteTrashed) }
        awaitTrue { store.trashState.value.map { it.id } == listOf(3L) }
        assertTrue(store.archivedState.value.isEmpty())
        awaitTrue { observer.home!!.trashCount == 1 }

        vm.restoreNote(store.trashState.value.single())
        awaitTrue { events.contains(NotesEvent.NoteRestored) }
        awaitTrue { store.notesState.value.map { it.id } == listOf(3L) }
        assertNull(store.notesState.value.single().archivedAt)
    }

    @Test
    fun savingAnArchivedNoteKeepsItArchived() = runTest(dispatcher) {
        val archived = store.seedNote(note(id = 4, title = "归档").copy(archivedAt = 40))
        val vm = createVm()
        vm.openNote(archived.id)
        awaitTrue { vm.editorState.value?.isLoading == false }

        vm.onTitleChange("改过的标题")
        vm.saveNow()
        awaitTrue { store.savedNotes.isNotEmpty() }

        assertEquals(40L, store.savedNotes.last().archivedAt)
        assertEquals(listOf(4L), store.archivedState.value.map { it.id })
        assertTrue(store.notesState.value.isEmpty())
    }

    @Test
    fun archiveSupportsSearchTimeFilterSortAndClear() = runTest(dispatcher) {
        val dayStart = LocalDate.of(2026, 12, 31)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val hour = 3_600_000L
        now = dayStart + 12 * hour
        store.seedNote(
            note(
                id = 1,
                title = "Kotlin 指南",
                updatedAt = dayStart + 6 * hour,
                blocks = listOf(block(11, "协程与 Flow")),
            ).copy(tags = listOf("work"), archivedAt = 100),
        )
        store.seedNote(
            note(
                id = 2,
                title = "购物清单",
                updatedAt = dayStart - 10 * 24 * hour,
                blocks = listOf(block(21, "牛奶和面包")),
            ).copy(tags = listOf("home"), archivedAt = 300),
        )
        store.seedNote(
            note(
                id = 3,
                title = "Alpha",
                updatedAt = dayStart + 2 * hour,
                blocks = listOf(block(31, "kotlin notes")),
            ).copy(tags = listOf("Study"), archivedAt = 200),
        )
        val vm = createVm()
        val observer = observeArchive(vm)

        val initial = observer.state!!
        assertEquals(3, initial.totalCount)
        assertEquals(listOf(2L, 3L, 1L), initial.notes.map { it.id })
        assertFalse(initial.isFiltering)
        assertFalse(initial.loadFailed)

        vm.onArchiveQueryChange("kotlin")
        advanceUntilIdle()
        assertEquals(listOf(3L, 1L), observer.state!!.notes.map { it.id })
        assertTrue(observer.state!!.isFiltering)
        vm.onArchiveQueryChange("#work")
        advanceUntilIdle()
        assertEquals(listOf(1L), observer.state!!.notes.map { it.id })
        vm.onArchiveQueryChange("missing")
        advanceUntilIdle()
        assertTrue(observer.state!!.notes.isEmpty())
        assertEquals(3, observer.state!!.totalCount)
        vm.onArchiveQueryChange("")
        advanceUntilIdle()

        vm.onArchiveSortSelected(ArchiveSort.TITLE)
        advanceUntilIdle()
        assertEquals(listOf(3L, 1L, 2L), observer.state!!.notes.map { it.id })
        vm.onArchiveSortSelected(ArchiveSort.UPDATED)
        advanceUntilIdle()
        assertEquals(listOf(1L, 3L, 2L), observer.state!!.notes.map { it.id })

        vm.onArchiveTimeFilterSelected(NoteTimeFilter.TODAY)
        advanceUntilIdle()
        assertEquals(NoteTimeFilter.TODAY, observer.state!!.timeFilter)
        assertEquals(listOf(1L, 3L), observer.state!!.notes.map { it.id })
        vm.onArchiveTimeFilterSelected(NoteTimeFilter.LAST_7_DAYS)
        advanceUntilIdle()
        assertEquals(listOf(1L, 3L), observer.state!!.notes.map { it.id })
        vm.onArchiveTimeFilterSelected(NoteTimeFilter.LAST_7_DAYS)
        advanceUntilIdle()
        assertEquals(NoteTimeFilter.ALL, observer.state!!.timeFilter)

        vm.onArchiveQueryChange("alpha")
        advanceUntilIdle()
        assertEquals(listOf(3L), observer.state!!.notes.map { it.id })
        vm.onArchiveClearFilters()
        advanceUntilIdle()
        assertEquals("", observer.state!!.query)
        assertEquals(NoteTimeFilter.ALL, observer.state!!.timeFilter)
        assertFalse(observer.state!!.isFiltering)
        assertEquals(3, observer.state!!.notes.size)
    }

    @Test
    fun archiveLoadFailureRecoversAfterRetry() = runTest(dispatcher) {
        store.seedNote(note(id = 1, title = "归档").copy(archivedAt = 40))
        store.failArchiveFlow = true
        val vm = createVm()
        val observer = observeArchive(vm)
        assertTrue(observer.state!!.loadFailed)
        assertTrue(observer.state!!.notes.isEmpty())

        store.failArchiveFlow = false
        vm.retryHomeLoad()
        advanceUntilIdle()
        assertFalse(observer.state!!.loadFailed)
        assertEquals(listOf(1L), observer.state!!.notes.map { it.id })
    }
}
