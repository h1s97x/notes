package com.zenkit.notes.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelBatchTest : NotesViewModelTestSupport() {

    @Test
    fun archiveNotesArchivesEverySelectedNoteOnce() = runTest(dispatcher) {
        store.seedNote(note(id = 1))
        store.seedNote(note(id = 2))
        store.seedNote(note(id = 3))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.archiveNotes(listOf(1L, 2L, 1L))
        advanceUntilIdle()

        assertEquals(setOf(1L, 2L), store.archivedState.value.map { it.id }.toSet())
        assertEquals(listOf(3L), store.notesState.value.map { it.id })
        assertEquals(listOf(1L, 2L), store.archiveCalls.map { it.first })
        assertEquals(listOf(NotesEvent.NoteArchived), events)
    }

    @Test
    fun archiveNotesFailureReportsActionFailed() = runTest(dispatcher) {
        store.seedNote(note(id = 1))
        val vm = createVm()
        val events = collectEvents(vm)

        store.failArchive = true
        vm.archiveNotes(listOf(1L))
        advanceUntilIdle()

        assertEquals(listOf(1L), store.notesState.value.map { it.id })
        assertEquals(listOf(NotesEvent.ActionFailed), events)
    }

    @Test
    fun archiveNotesIgnoresEmptyInput() = runTest(dispatcher) {
        val vm = createVm()
        val events = collectEvents(vm)

        vm.archiveNotes(emptyList())
        advanceUntilIdle()

        assertTrue(store.archiveCalls.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun moveNotesToTrashTrashesEverySelectedNoteOnce() = runTest(dispatcher) {
        store.seedNote(note(id = 1))
        store.seedNote(note(id = 2))
        store.seedNote(note(id = 3))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.moveNotesToTrash(listOf(1L, 3L, 3L))
        advanceUntilIdle()

        assertEquals(setOf(1L, 3L), store.trashState.value.map { it.id }.toSet())
        assertEquals(listOf(2L), store.notesState.value.map { it.id })
        assertEquals(listOf(1L, 3L), store.trashed.map { it.first })
        assertEquals(listOf(NotesEvent.NoteTrashed), events)
    }

    @Test
    fun moveNotesToTrashFailureReportsActionFailed() = runTest(dispatcher) {
        store.seedNote(note(id = 1))
        val vm = createVm()
        val events = collectEvents(vm)

        store.failMoveToTrash = true
        vm.moveNotesToTrash(listOf(1L))
        advanceUntilIdle()

        assertEquals(listOf(1L), store.notesState.value.map { it.id })
        assertEquals(listOf(NotesEvent.ActionFailed), events)
    }

    @Test
    fun moveNotesToLibraryMovesSelectedNotesAndReportsLibraryName() = runTest(dispatcher) {
        val library = store.seedLibrary(library(id = 7, name = "工作"))
        store.seedNote(note(id = 1))
        store.seedNote(note(id = 2))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.moveNotesToLibrary(listOf(1L, 2L), library.id)
        advanceUntilIdle()

        assertEquals(listOf(7L, 7L), store.notesState.value.map { it.libraryId })
        assertEquals(listOf(1L, 2L), store.savedNotes.map { it.id })
        assertEquals(listOf(NotesEvent.NoteLibraryChanged("工作")), events)
    }

    @Test
    fun moveNotesToLibraryNullRemovesFromLibrary() = runTest(dispatcher) {
        val library = store.seedLibrary(library(id = 7, name = "工作"))
        store.seedNote(note(id = 1, libraryId = library.id))
        store.seedNote(note(id = 2, libraryId = library.id))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.moveNotesToLibrary(listOf(1L, 2L), null)
        advanceUntilIdle()

        assertEquals(listOf<Long?>(null, null), store.notesState.value.map { it.libraryId })
        assertEquals(listOf(NotesEvent.NoteLibraryChanged(null)), events)
    }

    @Test
    fun moveNotesToLibraryUnknownLibraryFailsWithoutSaving() = runTest(dispatcher) {
        store.seedNote(note(id = 1))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.moveNotesToLibrary(listOf(1L), 999L)
        advanceUntilIdle()

        assertNull(store.notesState.value.single().libraryId)
        assertTrue(store.savedNotes.isEmpty())
        assertEquals(listOf(NotesEvent.ActionFailed), events)
    }

    @Test
    fun moveNotesToLibrarySkipsTrashedAndUnchangedNotes() = runTest(dispatcher) {
        val library = store.seedLibrary(library(id = 7, name = "工作"))
        store.seedNote(note(id = 1, libraryId = library.id))
        store.seedNote(note(id = 2, deletedAt = 5L).copy(libraryId = null))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.moveNotesToLibrary(listOf(1L, 2L), library.id)
        advanceUntilIdle()

        assertTrue(store.savedNotes.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun moveNotesToNewLibraryCreatesLibraryThenMovesNotes() = runTest(dispatcher) {
        store.seedNote(note(id = 1))
        store.seedNote(note(id = 2))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.moveNotesToNewLibrary(listOf(1L, 2L), "  灵感  ")
        advanceUntilIdle()

        val created = store.librariesState.value.single()
        assertEquals("灵感", created.name)
        assertEquals(listOf(created.id, created.id), store.notesState.value.map { it.libraryId })
        assertEquals(listOf(NotesEvent.NoteLibraryChanged("灵感")), events)
    }

    @Test
    fun moveNotesToNewLibraryReusesExistingNameCaseInsensitively() = runTest(dispatcher) {
        val existing = store.seedLibrary(library(id = 7, name = "Work"))
        store.seedNote(note(id = 1))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.moveNotesToNewLibrary(listOf(1L), "work")
        advanceUntilIdle()

        assertTrue(store.savedLibraries.isEmpty())
        assertEquals(7L, store.notesState.value.single().libraryId)
        assertEquals(listOf(NotesEvent.NoteLibraryChanged("Work")), events)
    }

    @Test
    fun moveNotesToNewLibrarySaveFailureReportsActionFailed() = runTest(dispatcher) {
        store.seedNote(note(id = 1))
        val vm = createVm()
        val events = collectEvents(vm)

        store.failSaveLibrary = true
        vm.moveNotesToNewLibrary(listOf(1L), "新库")
        advanceUntilIdle()

        assertNull(store.notesState.value.single().libraryId)
        assertEquals(listOf(NotesEvent.ActionFailed), events)
    }

    @Test
    fun moveNotesToLibrarySavesFailureReportsActionFailed() = runTest(dispatcher) {
        val library = store.seedLibrary(library(id = 7, name = "工作"))
        store.seedNote(note(id = 1))
        val vm = createVm()
        val events = collectEvents(vm)

        store.failSave = true
        vm.moveNotesToLibrary(listOf(1L), library.id)
        advanceUntilIdle()

        assertNull(store.notesState.value.single().libraryId)
        assertEquals(listOf(NotesEvent.ActionFailed), events)
    }

    @Test
    fun unarchiveNotesUnarchivesEverySelectedNoteOnce() = runTest(dispatcher) {
        store.seedNote(note(id = 1).copy(archivedAt = 10L))
        store.seedNote(note(id = 2).copy(archivedAt = 11L))
        store.seedNote(note(id = 3).copy(archivedAt = 12L))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.unarchiveNotes(listOf(1L, 2L, 1L))
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), store.unarchivedIds)
        assertEquals(listOf(3L), store.archivedState.value.map { it.id })
        assertEquals(listOf(1L, 2L), store.notesState.value.map { it.id }.sorted())
        assertEquals(listOf(NotesEvent.NoteUnarchived), events)
    }

    @Test
    fun unarchiveNotesFailureReportsActionFailed() = runTest(dispatcher) {
        store.seedNote(note(id = 1).copy(archivedAt = 10L))
        val vm = createVm()
        val events = collectEvents(vm)

        store.failUnarchive = true
        vm.unarchiveNotes(listOf(1L))
        advanceUntilIdle()

        assertEquals(listOf(1L), store.archivedState.value.map { it.id })
        assertEquals(listOf(NotesEvent.ActionFailed), events)
    }

    @Test
    fun unarchiveNotesIgnoresEmptyInput() = runTest(dispatcher) {
        val vm = createVm()
        val events = collectEvents(vm)

        vm.unarchiveNotes(emptyList())
        advanceUntilIdle()

        assertTrue(store.unarchivedIds.isEmpty())
        assertTrue(events.isEmpty())
    }

    @Test
    fun restoreNotesRestoresEverySelectedNoteOnce() = runTest(dispatcher) {
        store.seedNote(note(id = 1, deletedAt = 10L))
        store.seedNote(note(id = 2, deletedAt = 11L))
        store.seedNote(note(id = 3, deletedAt = 12L))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.restoreNotes(listOf(1L, 2L, 2L))
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), store.restoredIds)
        assertEquals(listOf(3L), store.trashState.value.map { it.id })
        assertEquals(listOf(1L, 2L), store.notesState.value.map { it.id }.sorted())
        assertEquals(listOf(NotesEvent.NoteRestored), events)
    }

    @Test
    fun restoreNotesFailureReportsActionFailed() = runTest(dispatcher) {
        store.seedNote(note(id = 1, deletedAt = 10L))
        val vm = createVm()
        val events = collectEvents(vm)

        store.failRestore = true
        vm.restoreNotes(listOf(1L))
        advanceUntilIdle()

        assertEquals(listOf(1L), store.trashState.value.map { it.id })
        assertEquals(listOf(NotesEvent.ActionFailed), events)
    }

    @Test
    fun purgeNotesDeletesOnlyTrashedSelectedNotes() = runTest(dispatcher) {
        store.seedNote(note(id = 1, deletedAt = 10L))
        store.seedNote(note(id = 2, deletedAt = 11L))
        store.seedNote(note(id = 3, deletedAt = 12L))
        store.seedNote(note(id = 4))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.purgeNotes(listOf(1L, 2L, 4L, 99L))
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), store.deletedIds)
        assertEquals(listOf(3L), store.trashState.value.map { it.id })
        assertEquals(listOf(4L), store.notesState.value.map { it.id })
        assertEquals(listOf(NotesEvent.NotePurged), events)
    }

    @Test
    fun purgeNotesReportsActionFailedWhenDeleteFails() = runTest(dispatcher) {
        store.seedNote(note(id = 1, deletedAt = 10L))
        val vm = createVm()
        val events = collectEvents(vm)

        store.failDelete = true
        vm.purgeNotes(listOf(1L))
        advanceUntilIdle()

        assertEquals(listOf(1L), store.trashState.value.map { it.id })
        assertEquals(listOf(NotesEvent.ActionFailed), events)
    }

    @Test
    fun purgeNotesReportsActionFailedWhenLookupFails() = runTest(dispatcher) {
        store.seedNote(note(id = 1, deletedAt = 10L))
        val vm = createVm()
        val events = collectEvents(vm)

        store.failFind = true
        vm.purgeNotes(listOf(1L))
        advanceUntilIdle()

        assertTrue(store.deletedIds.isEmpty())
        assertEquals(listOf(NotesEvent.ActionFailed), events)
    }

    @Test
    fun restoreAndPurgeNotesIgnoreEmptyInput() = runTest(dispatcher) {
        val vm = createVm()
        val events = collectEvents(vm)

        vm.restoreNotes(emptyList())
        vm.purgeNotes(emptyList())
        advanceUntilIdle()

        assertTrue(store.restoredIds.isEmpty())
        assertTrue(store.deletedIds.isEmpty())
        assertTrue(events.isEmpty())
    }
}
