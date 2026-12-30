package com.zenkit.notes.ui

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
