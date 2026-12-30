package com.zenkit.notes.ui

import android.net.TestUri
import com.zenkit.notes.domain.FontSizeOption
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteSort
import com.zenkit.notes.domain.NoteTimeFilter
import com.zenkit.notes.domain.ThemeMode
import com.zenkit.notes.export.ExportFormat
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class NotesViewModelHomeTest : NotesViewModelTestSupport() {

    @Test
    fun homeAggregatesNotesTagsLibrariesAndFilters() = runTest(dispatcher) {
        store.seedLibrary(library(1, "工作"))
        store.seedLibrary(library(2, "生活"))
        store.seedNote(
            note(
                id = 1,
                title = "Alpha",
                pinned = true,
                libraryId = 1,
                updatedAt = 300,
                blocks = listOf(block(11, "Alpha body")),
            ).copy(tags = listOf("work", "Study")),
        )
        store.seedNote(
            note(id = 2, title = "Beta", libraryId = 2, updatedAt = 200, blocks = listOf(block(21, "Beta body")))
                .copy(tags = listOf("home")),
        )
        store.seedNote(note(id = 3, title = "Old", updatedAt = 100, deletedAt = 50))
        val vm = createVm()
        val observer = observeHome(vm)

        val initial = observer.home!!
        assertFalse(initial.isLoading)
        assertFalse(initial.loadFailed)
        assertEquals(listOf(1L, 2L), initial.visibleNotes.map { it.id })
        assertEquals(listOf("home", "Study", "work"), initial.allTags)
        assertEquals(mapOf(1L to 1, 2L to 1), initial.libraryCounts)
        assertEquals(1, initial.trashCount)
        assertEquals(1, observer.trash?.size)
        assertEquals(false, observer.trashFailed)
        assertFalse(initial.isFiltering)
        assertEquals(0, initial.filterCount)
        assertNull(initial.selectedLibrary)

        vm.onTogglePinnedFilter()
        advanceUntilIdle()
        assertTrue(observer.home!!.onlyPinned)
        assertEquals(listOf(1L), observer.home!!.visibleNotes.map { it.id })
        assertTrue(observer.home!!.isFiltering)
        assertEquals(1, observer.home!!.filterCount)

        vm.onTagSelected("study")
        advanceUntilIdle()
        assertEquals("study", observer.home!!.selectedTag)
        assertEquals(listOf(1L), observer.home!!.visibleNotes.map { it.id })
        assertEquals(2, observer.home!!.filterCount)
        vm.onTagSelected("STUDY")
        advanceUntilIdle()
        assertNull(observer.home!!.selectedTag)
        vm.onTagSelected(null)
        advanceUntilIdle()
        assertNull(observer.home!!.selectedTag)
        vm.onTogglePinnedFilter()
        advanceUntilIdle()
        assertFalse(observer.home!!.onlyPinned)

        vm.onLibrarySelected(2L)
        advanceUntilIdle()
        assertEquals(2L, observer.home!!.selectedLibraryId)
        assertEquals("生活", observer.home!!.selectedLibrary?.name)
        assertEquals(listOf(2L), observer.home!!.visibleNotes.map { it.id })
        vm.onLibrarySelected(2L)
        advanceUntilIdle()
        assertNull(observer.home!!.selectedLibraryId)
        vm.selectLibrary(1L)
        advanceUntilIdle()
        assertEquals(1L, observer.home!!.selectedLibraryId)
        vm.selectLibrary(99L)
        advanceUntilIdle()
        assertNull(observer.home!!.selectedLibraryId)

        vm.onSortSelected(NoteSort.TITLE)
        advanceUntilIdle()
        assertEquals(NoteSort.TITLE, observer.home!!.sort)
        vm.onLayoutToggle()
        advanceUntilIdle()
        assertEquals(HomeLayout.GRID, observer.home!!.layout)
        vm.onLayoutToggle()
        advanceUntilIdle()
        assertEquals(HomeLayout.LIST, observer.home!!.layout)

        vm.onQueryChange("alp")
        advanceUntilIdle()
        assertEquals("alp", observer.home!!.query)
        assertEquals(listOf(1L), observer.home!!.visibleNotes.map { it.id })
        vm.onQueryChange("alp")
        advanceUntilIdle()
        assertEquals("alp", observer.home!!.query)
        vm.onQueryChange("")
        advanceUntilIdle()
        assertEquals("", observer.home!!.query)
        assertEquals(2, observer.home!!.visibleNotes.size)

        vm.onQueryChange("beta")
        advanceTimeBy(100)
        advanceUntilIdle()
        assertEquals(listOf(2L), observer.home!!.visibleNotes.map { it.id })

        vm.onTogglePinnedFilter()
        vm.onTagSelected("home")
        vm.selectLibrary(1L)
        advanceUntilIdle()
        assertTrue(observer.home!!.isFiltering)
        vm.onClearFilters()
        advanceUntilIdle()
        assertFalse(observer.home!!.isFiltering)
        assertNull(observer.home!!.selectedTag)
        assertNull(observer.home!!.selectedLibraryId)
        assertFalse(observer.home!!.onlyPinned)
        assertEquals("", observer.home!!.query)
        assertEquals(2, observer.home!!.visibleNotes.size)
    }

    @Test
    fun loadFailuresSurfaceFlagsAndRetryRecovers() = runTest(dispatcher) {
        store.failNotesFlow = true
        store.failTrashFlow = true
        val vm = createVm()
        val observer = observeHome(vm)

        assertEquals(true, observer.home!!.loadFailed)
        assertEquals(true, observer.trashFailed)
        assertFalse(observer.home!!.isLoading)

        store.failNotesFlow = false
        store.failTrashFlow = false
        store.seedNote(note(id = 1, title = "Recovered"))
        vm.retryHomeLoad()
        advanceUntilIdle()

        assertEquals(false, observer.home!!.loadFailed)
        assertEquals(false, observer.trashFailed)
        assertEquals(listOf(1L), observer.home!!.visibleNotes.map { it.id })
    }

    @Test
    fun navigationAndSettingsDelegateToStore() {
        val vm = createVm()
        assertEquals(AppScreen.HOME, vm.screen.value)
        vm.openTrash()
        assertEquals(AppScreen.TRASH, vm.screen.value)
        vm.openSettings()
        assertEquals(AppScreen.SETTINGS, vm.screen.value)
        vm.openHome()
        assertEquals(AppScreen.HOME, vm.screen.value)

        vm.setThemeMode(ThemeMode.DARK)
        vm.setFontSize(FontSizeOption.LARGE)
        vm.setGestureGuard(true)
        vm.setAutoSave(true)

        assertEquals(ThemeMode.DARK, vm.settings.value.themeMode)
        assertEquals(FontSizeOption.LARGE, vm.settings.value.fontSize)
        assertTrue(vm.settings.value.gestureGuard)
        assertTrue(vm.settings.value.autoSave)
        assertEquals(settingsStore.settings.value, vm.settings.value)
        assertEquals(settingsStore.recentSlash.value, vm.recentSlash.value)
    }

    @Test
    fun noteActionsPersistAndEmitEvents() = runTest(dispatcher) {
        val active = store.seedNote(note(id = 1, title = "A"))
        store.seedNote(note(id = 2, title = "Trashed", deletedAt = 5))
        val vm = createVm()
        val events = collectEvents(vm)
        now = 999L

        vm.toggleNotePinned(active)
        advanceUntilIdle()
        assertTrue(store.notesState.value.first { it.id == 1L }.pinned)
        assertEquals(999L, store.notesState.value.first { it.id == 1L }.updatedAt)
        assertTrue(events.isEmpty())

        vm.toggleNotePinned(active)
        advanceUntilIdle()
        assertFalse(store.notesState.value.first { it.id == 1L }.pinned)

        vm.moveNoteToTrash(active)
        advanceUntilIdle()
        assertEquals(listOf(1L to 999L), store.trashed)
        assertEquals(listOf(NotesEvent.NoteTrashed), events.toList())
        events.clear()

        vm.restoreNote(active)
        advanceUntilIdle()
        assertEquals(listOf(1L), store.restoredIds)
        assertEquals(listOf(NotesEvent.NoteRestored), events.toList())
        events.clear()

        vm.purgeNote(active)
        advanceUntilIdle()
        assertEquals(listOf(1L), store.deletedIds)
        assertEquals(listOf(NotesEvent.NotePurged), events.toList())
        events.clear()

        vm.emptyTrash()
        advanceUntilIdle()
        assertEquals(1, store.emptyTrashCalls)
        assertEquals(listOf(NotesEvent.TrashEmptied), events.toList())
    }

    @Test
    fun noteActionFailuresAndEdgeCasesEmitActionFailed() = runTest(dispatcher) {
        val active = store.seedNote(note(id = 1, title = "A"))
        val trashed = store.seedNote(note(id = 2, title = "T", deletedAt = 5))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.toggleNotePinned(Note(id = 404, title = "missing"))
        advanceUntilIdle()
        assertTrue(events.isEmpty())

        vm.toggleNotePinned(trashed)
        advanceUntilIdle()
        assertTrue(events.isEmpty())

        store.failFind = true
        vm.toggleNotePinned(active)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failFind = false
        events.clear()

        store.failSave = true
        vm.toggleNotePinned(active)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failSave = false
        events.clear()

        store.failMoveToTrash = true
        vm.moveNoteToTrash(active)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failMoveToTrash = false
        events.clear()

        store.failRestore = true
        vm.restoreNote(active)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failRestore = false
        events.clear()

        store.failDelete = true
        vm.purgeNote(active)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failDelete = false
        events.clear()

        store.failAllNotes = true
        vm.emptyTrash()
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        assertEquals(0, store.emptyTrashCalls)
        store.failAllNotes = false
        events.clear()

        store.failEmptyTrash = true
        vm.emptyTrash()
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failEmptyTrash = false
    }

    @Test
    fun libraryCreateRenameDeleteAndErrors() = runTest(dispatcher) {
        store.seedLibrary(library(1, "工作"))
        store.seedLibrary(library(2, "生活"))
        val vm = createVm()
        val events = collectEvents(vm)
        observeHome(vm)

        vm.createLibrary("   ")
        advanceUntilIdle()
        assertTrue(store.savedLibraries.isEmpty())
        assertTrue(events.isEmpty())

        vm.createLibrary(" 新库 ")
        advanceUntilIdle()
        assertEquals(listOf("新库"), store.savedLibraries)
        assertEquals(listOf(NotesEvent.LibrarySaved), events.toList())
        events.clear()

        vm.createLibrary("新库")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.LibraryExists("新库")), events.toList())
        events.clear()

        store.failAllLibraries = true
        vm.createLibrary("别的")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failAllLibraries = false
        events.clear()

        store.failSaveLibrary = true
        vm.createLibrary("失败库")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failSaveLibrary = false
        events.clear()

        vm.renameLibrary(1, "  ")
        advanceUntilIdle()
        assertTrue(store.renamedLibraries.isEmpty())
        vm.renameLibrary(1, "工作")
        advanceUntilIdle()
        assertTrue(store.renamedLibraries.isEmpty())
        vm.renameLibrary(404, "不存在")
        advanceUntilIdle()
        assertTrue(store.renamedLibraries.isEmpty())

        vm.renameLibrary(1, "职场")
        advanceUntilIdle()
        assertEquals(listOf(1L to "职场"), store.renamedLibraries)
        assertEquals(listOf(NotesEvent.LibraryRenamed("职场")), events.toList())
        events.clear()

        vm.renameLibrary(1, "生活")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.LibraryExists("生活")), events.toList())
        events.clear()

        store.renameLibraryResult = false
        vm.renameLibrary(1, "教育")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.renameLibraryResult = true
        events.clear()

        store.failAllLibraries = true
        vm.renameLibrary(1, "教育")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failAllLibraries = false
        events.clear()

        store.failRenameLibrary = true
        vm.renameLibrary(1, "教育")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failRenameLibrary = false
        events.clear()

        vm.selectLibrary(1L)
        advanceUntilIdle()
        vm.deleteLibrary(1)
        advanceUntilIdle()
        assertEquals(listOf(1L), store.deletedLibraries)
        assertEquals(listOf(NotesEvent.LibraryDeleted), events.toList())
        events.clear()

        store.failDeleteLibrary = true
        vm.deleteLibrary(2)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failDeleteLibrary = false
    }

    @Test
    fun moveNoteToLibraryAndNewLibrary() = runTest(dispatcher) {
        store.seedLibrary(library(2, "生活"))
        store.seedLibrary(library(3, "灵感"))
        val active = store.seedNote(note(id = 1, title = "A"))
        store.seedNote(note(id = 2, title = "Trashed", deletedAt = 9))
        val vm = createVm()
        val events = collectEvents(vm)

        vm.moveNoteToLibrary(active, null)
        advanceUntilIdle()
        assertTrue(store.savedNotes.isEmpty())
        assertTrue(events.isEmpty())

        store.failFind = true
        vm.moveNoteToLibrary(active, 2L)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failFind = false
        events.clear()

        vm.moveNoteToLibrary(Note(id = 404), 2L)
        advanceUntilIdle()
        assertTrue(events.isEmpty())
        vm.moveNoteToLibrary(Note(id = 2), 2L)
        advanceUntilIdle()
        assertTrue(events.isEmpty())

        vm.moveNoteToLibrary(active, 99L)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        events.clear()

        store.failAllLibraries = true
        vm.moveNoteToLibrary(active, 2L)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failAllLibraries = false
        events.clear()

        vm.moveNoteToLibrary(active, 2L)
        advanceUntilIdle()
        assertEquals(2L, store.notesState.value.first { it.id == 1L }.libraryId)
        assertEquals(listOf(NotesEvent.NoteLibraryChanged("生活")), events.toList())
        events.clear()

        vm.moveNoteToLibrary(active.copy(libraryId = 2L), null)
        advanceUntilIdle()
        assertNull(store.notesState.value.first { it.id == 1L }.libraryId)
        assertEquals(listOf(NotesEvent.NoteLibraryChanged(null)), events.toList())
        events.clear()

        store.failSave = true
        vm.moveNoteToLibrary(active, 2L)
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failSave = false
        events.clear()

        vm.moveNoteToNewLibrary(active, "  ")
        advanceUntilIdle()
        assertTrue(events.isEmpty())

        store.failFind = true
        vm.moveNoteToNewLibrary(active, "新")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failFind = false
        events.clear()

        vm.moveNoteToNewLibrary(Note(id = 404), "新")
        advanceUntilIdle()
        assertTrue(events.isEmpty())
        vm.moveNoteToNewLibrary(Note(id = 2), "新")
        advanceUntilIdle()
        assertTrue(events.isEmpty())

        store.failAllLibraries = true
        vm.moveNoteToNewLibrary(active, "新")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failAllLibraries = false
        events.clear()

        vm.moveNoteToNewLibrary(active, "生活")
        advanceUntilIdle()
        assertEquals(2L, store.notesState.value.first { it.id == 1L }.libraryId)
        assertEquals(listOf(NotesEvent.NoteLibraryChanged("生活")), events.toList())
        events.clear()

        vm.moveNoteToNewLibrary(active, "新库")
        advanceUntilIdle()
        assertEquals(listOf("新库"), store.savedLibraries)
        assertEquals(listOf(NotesEvent.NoteLibraryChanged("新库")), events.toList())
        events.clear()

        store.failSaveLibrary = true
        vm.moveNoteToNewLibrary(active, "无法创建")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failSaveLibrary = false
        events.clear()

        store.failSave = true
        vm.moveNoteToNewLibrary(active, "生活")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failSave = false
    }

    @Test
    fun exportAndBackupFailurePathsEmitEvents() = runTest(dispatcher) {
        val vm = createVm()
        val events = collectEvents(vm)
        val uri = TestUri()

        vm.exportCurrentNote(ExportFormat.TXT, uri)
        advanceUntilIdle()
        assertTrue(events.isEmpty())

        vm.openNewNote()
        vm.exportCurrentNote(ExportFormat.MARKDOWN, uri)
        awaitTrue { events.contains(NotesEvent.ExportFailed) }
        assertFalse(vm.exporting.value)

        now = 777L
        store.seedNote(note(id = 1, title = "A"))
        store.seedLibrary(library(1, "工作"))
        vm.exportBackup(uri)
        awaitTrue { events.count { it == NotesEvent.ExportFailed } == 2 }
        assertFalse(vm.exporting.value)

        vm.importBackup(uri)
        awaitTrue { events.contains(NotesEvent.BackupImportFailed) }
        assertFalse(vm.exporting.value)

        events.clear()
        store.failAllNotes = true
        vm.exportBackup(uri)
        awaitTrue { events.contains(NotesEvent.ExportFailed) }
        store.failAllNotes = false
        assertFalse(vm.exporting.value)
    }

    @Test
    fun timeFilterNarrowsResultsAndResetsOnClearOrRetry() = runTest(dispatcher) {
        val zone = ZoneId.systemDefault()
        fun dayStart(daysAgo: Long): Long = LocalDate.of(2026, 6, 15)
            .minusDays(daysAgo)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        now = dayStart(0) + 12 * 3_600_000L
        store.seedNote(note(id = 1, title = "Today", updatedAt = dayStart(0) + 3_600_000L))
        store.seedNote(note(id = 2, title = "TwoDaysAgo", updatedAt = dayStart(2) + 3_600_000L))
        store.seedNote(note(id = 3, title = "NineDaysAgo", updatedAt = dayStart(9) + 3_600_000L))
        store.seedNote(note(id = 4, title = "FortyDaysAgo", updatedAt = dayStart(39) + 3_600_000L))
        val vm = createVm()
        val observer = observeHome(vm)
        assertEquals(setOf(1L, 2L, 3L, 4L), observer.home!!.visibleNotes.map { it.id }.toSet())
        assertEquals(4, observer.home!!.activeCount)

        vm.onTimeFilterSelected(NoteTimeFilter.TODAY)
        advanceUntilIdle()
        assertEquals(NoteTimeFilter.TODAY, observer.home!!.timeFilter)
        assertEquals(listOf(1L), observer.home!!.visibleNotes.map { it.id })
        assertEquals(1, observer.home!!.totalCount)
        assertTrue(observer.home!!.isFiltering)
        assertEquals(1, observer.home!!.filterCount)

        vm.onTimeFilterSelected(NoteTimeFilter.LAST_7_DAYS)
        advanceUntilIdle()
        assertEquals(listOf(1L, 2L), observer.home!!.visibleNotes.map { it.id }.sorted())

        vm.onTimeFilterSelected(NoteTimeFilter.LAST_30_DAYS)
        advanceUntilIdle()
        assertEquals(setOf(1L, 2L, 3L), observer.home!!.visibleNotes.map { it.id }.toSet())

        // Tapping the selected range again clears the time filter.
        vm.onTimeFilterSelected(NoteTimeFilter.LAST_30_DAYS)
        advanceUntilIdle()
        assertEquals(NoteTimeFilter.ALL, observer.home!!.timeFilter)
        assertEquals(4, observer.home!!.visibleNotes.size)

        vm.onTimeFilterSelected(NoteTimeFilter.TODAY)
        vm.onTogglePinnedFilter()
        advanceUntilIdle()
        assertEquals(2, observer.home!!.filterCount)
        vm.onClearFilters()
        advanceUntilIdle()
        assertEquals(NoteTimeFilter.ALL, observer.home!!.timeFilter)
        assertFalse(observer.home!!.isFiltering)
        assertEquals(4, observer.home!!.visibleNotes.size)

        // Time filter pages and resets like the other filters.
        vm.onTimeFilterSelected(NoteTimeFilter.LAST_7_DAYS)
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(2, observer.home!!.visibleNotes.size)
        vm.retryHomeLoad()
        advanceUntilIdle()
        assertEquals(2, observer.home!!.visibleNotes.size)
        assertEquals(NoteTimeFilter.LAST_7_DAYS, observer.home!!.timeFilter)
    }

    @Test
    fun homePaginatesLargeNoteListsAndResetsOnFilterChanges() = runTest(dispatcher) {
        store.seedLibrary(library(1, "工作"))
        for (i in 1..150) {
            store.seedNote(
                note(
                    id = i.toLong(),
                    title = if (i % 2 == 0) "Even $i" else "Odd $i",
                    pinned = i > 140,
                    libraryId = if (i <= 70) 1L else null,
                    updatedAt = i.toLong(),
                ),
            )
        }
        val vm = createVm()
        val observer = observeHome(vm)

        var home = observer.home!!
        assertEquals(60, home.visibleNotes.size)
        assertEquals(150, home.totalCount)
        assertEquals(10, home.pinnedCount)
        assertTrue(home.hasMore)
        assertEquals(150L, home.visibleNotes.first().id)
        assertEquals(91L, home.visibleNotes.last().id)

        vm.loadMore()
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(120, home.visibleNotes.size)
        assertEquals(150, home.totalCount)
        assertTrue(home.hasMore)
        assertEquals(31L, home.visibleNotes.last().id)

        vm.loadMore()
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(150, home.visibleNotes.size)
        assertEquals(150, home.totalCount)
        assertFalse(home.hasMore)
        assertEquals(1L, home.visibleNotes.last().id)

        // Calling loadMore on the last page is a no-op.
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(150, observer.home!!.visibleNotes.size)

        // Sorting resets to the first page.
        vm.onSortSelected(NoteSort.TITLE)
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(60, home.visibleNotes.size)
        assertEquals(150, home.totalCount)
        assertTrue(home.hasMore)
        assertEquals(NoteSort.TITLE, home.sort)

        // Library filter resets paging and pages within the filtered result.
        vm.selectLibrary(1L)
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(60, home.visibleNotes.size)
        assertEquals(70, home.totalCount)
        assertTrue(home.hasMore)
        vm.loadMore()
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(70, home.visibleNotes.size)
        assertEquals(70, home.totalCount)
        assertFalse(home.hasMore)
        vm.selectLibrary(null)
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(60, home.visibleNotes.size)
        assertEquals(150, home.totalCount)
        assertTrue(home.hasMore)

        // Applying a search resets paging; clearing it resets immediately.
        vm.onQueryChange("Even")
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(60, home.visibleNotes.size)
        assertEquals(75, home.totalCount)
        assertTrue(home.hasMore)
        vm.loadMore()
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(75, home.visibleNotes.size)
        assertFalse(home.hasMore)
        vm.onQueryChange("")
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(60, home.visibleNotes.size)
        assertEquals(150, home.totalCount)
        assertTrue(home.hasMore)

        // Pinned filter narrows the total and paging resets when it is lifted.
        vm.onTogglePinnedFilter()
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(10, home.visibleNotes.size)
        assertEquals(10, home.totalCount)
        assertEquals(10, home.pinnedCount)
        assertFalse(home.hasMore)
        vm.onTogglePinnedFilter()
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(60, home.visibleNotes.size)
        assertEquals(150, home.totalCount)

        // Clearing filters and retrying the load both return to the first page.
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(120, observer.home!!.visibleNotes.size)
        vm.onClearFilters()
        advanceUntilIdle()
        assertEquals(60, observer.home!!.visibleNotes.size)
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(120, observer.home!!.visibleNotes.size)
        vm.retryHomeLoad()
        advanceUntilIdle()
        home = observer.home!!
        assertEquals(60, home.visibleNotes.size)
        assertEquals(150, home.totalCount)
        assertTrue(home.hasMore)
    }

    @Test
    fun tagRenameAndDeleteUpdateNotesFiltersAndEmitEvents() = runTest(dispatcher) {
        store.seedNote(note(id = 1, title = "A", updatedAt = 5).copy(tags = listOf("Work", "学习")))
        store.seedNote(note(id = 2, title = "B", updatedAt = 6).copy(tags = listOf("work")))
        val vm = createVm()
        val events = collectEvents(vm)
        val observer = observeHome(vm)

        // Invalid or unchanged inputs are ignored without touching the store.
        vm.renameTag("  ", "新名")
        vm.renameTag("Work", " ## ")
        vm.renameTag("Work", "Work")
        vm.deleteTag("   ")
        advanceUntilIdle()
        assertTrue(store.renamedTags.isEmpty())
        assertTrue(store.deletedTags.isEmpty())
        assertTrue(events.isEmpty())

        vm.onTagSelected("Work")
        advanceUntilIdle()
        assertEquals("Work", observer.home!!.selectedTag)

        // Renaming the active filter tag makes the filter follow the new name.
        vm.renameTag("Work", " 职场 ")
        advanceUntilIdle()
        assertEquals(listOf("Work" to "职场"), store.renamedTags)
        assertEquals(listOf(NotesEvent.TagRenamed("职场")), events.toList())
        events.clear()
        var home = observer.home!!
        assertEquals("职场", home.selectedTag)
        assertTrue("职场" in home.allTags)
        assertFalse("Work" in home.allTags)
        assertEquals(listOf("职场", "学习"), store.notesState.value.first { it.id == 1L }.tags)
        assertEquals(listOf("职场"), store.notesState.value.first { it.id == 2L }.tags)

        // Renaming another tag keeps the selection unchanged.
        vm.renameTag("学习", "读书")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.TagRenamed("读书")), events.toList())
        events.clear()
        assertEquals("职场", observer.home!!.selectedTag)

        store.failRenameTag = true
        vm.renameTag("职场", "工作")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        events.clear()
        store.failRenameTag = false
        assertEquals("职场", observer.home!!.selectedTag)
        assertEquals(listOf("职场", "读书"), store.notesState.value.first { it.id == 1L }.tags)

        // Deleting an inactive tag leaves the selection alone.
        vm.deleteTag("读书")
        advanceUntilIdle()
        assertEquals(listOf("读书"), store.deletedTags)
        assertEquals(listOf(NotesEvent.TagDeleted("读书")), events.toList())
        events.clear()
        assertEquals("职场", observer.home!!.selectedTag)
        assertEquals(listOf("职场"), store.notesState.value.first { it.id == 1L }.tags)

        // Deleting the active tag clears the selection.
        vm.deleteTag("职场")
        advanceUntilIdle()
        assertEquals(listOf("读书", "职场"), store.deletedTags)
        assertEquals(listOf(NotesEvent.TagDeleted("职场")), events.toList())
        events.clear()
        home = observer.home!!
        assertNull(home.selectedTag)
        assertTrue(home.allTags.isEmpty())
        assertEquals(emptyList<String>(), store.notesState.value.first { it.id == 1L }.tags)

        store.failDeleteTag = true
        vm.deleteTag("职场")
        advanceUntilIdle()
        assertEquals(listOf(NotesEvent.ActionFailed), events.toList())
        store.failDeleteTag = false
    }

    @Test
    fun searchHistoryRecordsSubmittedAndOpenedSearches() = runTest(dispatcher) {
        store.seedNote(note(id = 1, title = "Kotlin 指南", updatedAt = 5))
        val vm = createVm()
        val observer = observeHome(vm)
        assertTrue(vm.recentSearches.value.isEmpty())

        // Blank submissions are ignored.
        vm.onSearchSubmitted("   ")
        advanceUntilIdle()
        assertTrue(vm.recentSearches.value.isEmpty())

        // Submitting applies the query immediately and records it.
        vm.onSearchSubmitted("  Kotlin ")
        advanceUntilIdle()
        assertEquals(listOf("Kotlin"), vm.recentSearches.value)
        assertEquals("Kotlin", observer.home!!.query)
        assertEquals(listOf(1L), observer.home!!.visibleNotes.map { it.id })
        assertEquals("[\"Kotlin\"]", prefs.values["recent_searches"])

        vm.onQueryChange("")
        advanceUntilIdle()
        assertEquals(listOf(1L), observer.home!!.visibleNotes.map { it.id })

        // Replaying a recent search applies it at once and moves it to the front.
        vm.onRecentSearchSelected("kotlin")
        advanceUntilIdle()
        assertEquals(listOf("kotlin"), vm.recentSearches.value)
        assertEquals("kotlin", observer.home!!.query)
        assertEquals(listOf(1L), observer.home!!.visibleNotes.map { it.id })

        // Typing alone does not record; opening a result remembers the applied query.
        vm.onQueryChange("Kot")
        advanceUntilIdle()
        assertEquals("Kot", observer.home!!.query)
        assertEquals(listOf("kotlin"), vm.recentSearches.value)
        vm.openNote(1)
        advanceUntilIdle()
        assertEquals(listOf("Kot", "kotlin"), vm.recentSearches.value)
        vm.closeEditor()
        advanceUntilIdle()

        // Opening a note without a query changes nothing.
        vm.onQueryChange("")
        advanceUntilIdle()
        vm.openNote(1)
        advanceUntilIdle()
        assertEquals(listOf("Kot", "kotlin"), vm.recentSearches.value)
        vm.closeEditor()
        advanceUntilIdle()

        vm.onRemoveRecentSearch("kotlin")
        advanceUntilIdle()
        assertEquals(listOf("Kot"), vm.recentSearches.value)
        vm.onRemoveRecentSearch("不存在")
        advanceUntilIdle()
        assertEquals(listOf("Kot"), vm.recentSearches.value)

        vm.onClearSearchHistory()
        advanceUntilIdle()
        assertTrue(vm.recentSearches.value.isEmpty())
        assertFalse(prefs.contains("recent_searches"))
    }
}
