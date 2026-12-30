package com.zenkit.notes.ui

import android.net.TestUri
import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.BlockIndent
import com.zenkit.notes.domain.BlockType
import com.zenkit.notes.domain.NoteDraftPolicy
import com.zenkit.notes.domain.SlashCommand
import com.zenkit.notes.domain.TableData
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesViewModelEditorTest : NotesViewModelTestSupport() {

    private fun NotesViewModel.editor(): EditorUiState = editorState.value!!

    @Test
    fun openNewNoteCreatesDraftAndBlocksDuplicates() {
        val vm = createVm()
        vm.selectLibrary(5L)
        vm.openNewNote()

        val state = vm.editor()
        assertEquals(1L, state.sessionId)
        assertNull(state.noteId)
        assertTrue(state.isNew)
        assertEquals(listOf(Block(id = 1L)), state.blocks)
        assertEquals(5L, state.libraryId)
        assertFalse(state.isLoading)
        assertTrue(state.isBlankDraft)
        assertFalse(state.hasUnsavedChanges)

        vm.openNewNote()
        assertEquals(1L, vm.editor().sessionId)
    }

    @Test
    fun openNoteLoadsExistingNoteAndHandlesMissingAndFailure() = runTest(dispatcher) {
        val seeded = store.seedNote(
            note(id = 1, title = "T", pinned = true, libraryId = 2, updatedAt = 20)
                .copy(blocks = listOf(block(5, "body")), tags = listOf("a", "b"), createdAt = 10),
        )
        val vm = createVm()
        vm.openNote(seeded.id)

        val state = vm.editor()
        assertEquals(1L, state.noteId)
        assertEquals("T", state.title)
        assertEquals(listOf(block(5, "body")), state.blocks)
        assertEquals(listOf("a", "b"), state.tags)
        assertEquals("a b", state.tagsInput)
        assertTrue(state.pinned)
        assertEquals(2L, state.libraryId)
        assertEquals(10L, state.createdAt)
        assertEquals(20L, state.updatedAt)
        assertEquals(20L, state.savedAt)
        assertFalse(state.isLoading)

        val emptyVm = createVm()
        store.seedNote(note(id = 2, blocks = emptyList()))
        emptyVm.openNote(2)
        assertEquals(listOf(Block(id = 1L)), emptyVm.editor().blocks)

        val missingVm = createVm()
        val missingEvents = collectEvents(missingVm)
        missingVm.openNote(404)
        advanceUntilIdle()
        assertNull(missingVm.editorState.value)
        assertTrue(missingEvents.isEmpty())

        val failingVm = createVm()
        val failingEvents = collectEvents(failingVm)
        store.failFind = true
        failingVm.openNote(1)
        advanceUntilIdle()
        assertNull(failingVm.editorState.value)
        assertEquals(listOf(NotesEvent.NoteLoadFailed), failingEvents.toList())
        store.failFind = false
    }

    @Test
    fun editorMetadataEditsSaveAndUndoRedo() = runTest(dispatcher) {
        val vm = createVm()
        vm.openNewNote()
        now = 100L
        vm.onTitleChange(" Hello ")
        assertEquals(" Hello ", vm.editor().title)
        vm.onTagsInputChange("a b")
        vm.onAddTag("c")
        assertEquals(listOf("a", "b", "c"), vm.editor().tags)
        vm.onRemoveTag("a")
        assertEquals(listOf("b", "c"), vm.editor().tags)
        vm.togglePinned()
        assertTrue(vm.editor().pinned)
        vm.setEditorLibrary(7L)
        assertEquals(7L, vm.editor().libraryId)
        assertTrue(vm.editor().hasUnsavedChanges)
        assertTrue(vm.editor().canUndo)

        vm.saveNow()
        advanceUntilIdle()
        val saved = store.savedNotes.single()
        assertEquals("Hello", saved.title)
        assertEquals(listOf("b", "c"), saved.tags)
        assertTrue(saved.pinned)
        assertEquals(7L, saved.libraryId)
        assertEquals(100L, saved.updatedAt)
        assertEquals(saved.id, vm.editor().noteId)
        assertEquals(100L, vm.editor().savedAt)
        assertFalse(vm.editor().hasUnsavedChanges)
        assertFalse(vm.editor().isSaving)

        vm.undo()
        val undone = vm.editor()
        assertNull(undone.libraryId)
        assertTrue(undone.hasUnsavedChanges)
        assertTrue(undone.canRedo)
        assertFalse(undone.saveFailed)

        vm.redo()
        val redone = vm.editor()
        assertEquals(7L, redone.libraryId)
        assertFalse(redone.canRedo)
        vm.undo()
        assertNull(vm.editor().libraryId)
        assertTrue(vm.editor().canRedo)
    }

    @Test
    fun undoRedoNoOpsWithoutHistoryOrEditor() = runTest(dispatcher) {
        val vm = createVm()
        vm.undo()
        vm.redo()
        vm.saveNow()
        vm.closeEditor()
        assertNull(vm.editorState.value)

        vm.openNewNote()
        vm.undo()
        vm.redo()
        assertEquals(0, vm.editor().redoCount)
        assertEquals(1L, vm.editor().sessionId)
    }

    @Test
    fun autosaveDebouncesAndPersistsWhenEnabled() = runTest(dispatcher) {
        val vm = createVm(autoSave = true)
        vm.openNewNote()
        vm.onBlockTextChange(1L, "hi", 2, 2)
        assertTrue(vm.editor().hasUnsavedChanges)
        assertNull(vm.editor().noteId)

        advanceTimeBy(NoteDraftPolicy.AUTO_SAVE_DEBOUNCE_MS - 50L)
        assertNull(vm.editor().noteId)
        assertTrue(store.savedNotes.isEmpty())

        advanceUntilIdle()
        assertNotNull(vm.editor().noteId)
        assertFalse(vm.editor().hasUnsavedChanges)
        assertFalse(vm.editor().isSaving)
        assertEquals(1, store.savedNotes.size)
        assertEquals("hi", store.savedNotes.single().blocks.single().text)
    }

    @Test
    fun saveFailureKeepsDirtyFlagAndNextEditClearsError() = runTest(dispatcher) {
        val vm = createVm()
        vm.openNewNote()
        vm.onBlockTextChange(1L, "hi", 2, 2)
        store.failSave = true
        vm.saveNow()
        advanceUntilIdle()

        assertTrue(vm.editor().saveFailed)
        assertFalse(vm.editor().isSaving)
        assertTrue(vm.editor().hasUnsavedChanges)
        assertNull(vm.editor().noteId)
        assertTrue(store.savedNotes.isEmpty())

        store.failSave = false
        vm.onBlockTextChange(1L, "hi!", 3, 3)
        assertFalse(vm.editor().saveFailed)

        vm.saveNow()
        advanceUntilIdle()
        assertEquals("hi!", store.savedNotes.single().blocks.single().text)
        assertFalse(vm.editor().hasUnsavedChanges)
    }

    @Test
    fun closeEditorDiscardsCleanDraftSavesDirtyAndKeepsFailedSaveOpen() = runTest(dispatcher) {
        val cleanVm = createVm()
        cleanVm.openNewNote()
        cleanVm.closeEditor()
        assertNull(cleanVm.editorState.value)
        assertTrue(store.savedNotes.isEmpty())

        val dirtyVm = createVm()
        dirtyVm.openNewNote()
        dirtyVm.onBlockTextChange(1L, "text", 4, 4)
        dirtyVm.closeEditor()
        advanceUntilIdle()
        assertNull(dirtyVm.editorState.value)
        assertEquals(1, store.savedNotes.size)
        assertEquals("text", store.savedNotes.single().blocks.single().text)

        val failedVm = createVm()
        store.failSave = true
        failedVm.openNewNote()
        failedVm.onBlockTextChange(1L, "x", 1, 1)
        failedVm.saveNow()
        advanceUntilIdle()
        assertTrue(failedVm.editor().saveFailed)
        failedVm.closeEditor()
        assertNull(failedVm.editorState.value)

        val retryVm = createVm()
        retryVm.openNewNote()
        retryVm.onBlockTextChange(1L, "keep", 4, 4)
        retryVm.closeEditor()
        advanceUntilIdle()
        assertNotNull(retryVm.editorState.value)
        assertTrue(retryVm.editor().saveFailed)
        assertFalse(retryVm.editor().isClosing)
        assertTrue(retryVm.editor().hasUnsavedChanges)

        store.failSave = false
        retryVm.closeEditor()
        retryVm.closeEditor()
        advanceUntilIdle()
        assertNull(retryVm.editorState.value)
    }

    @Test
    fun deleteCurrentNoteHandlesDraftsSavedNotesAndFailures() = runTest(dispatcher) {
        val vm = createVm()
        vm.deleteCurrentNote()
        assertNull(vm.editorState.value)

        vm.openNewNote()
        vm.deleteCurrentNote()
        advanceUntilIdle()
        assertNull(vm.editorState.value)
        assertTrue(store.trashed.isEmpty())

        val events = collectEvents(vm)
        vm.openNewNote()
        vm.onBlockTextChange(1L, "draft", 5, 5)
        now = 555L
        vm.deleteCurrentNote()
        advanceUntilIdle()
        awaitTrue { events.contains(NotesEvent.NoteTrashed) }
        assertNull(vm.editorState.value)
        assertEquals(1, store.trashed.size)
        assertEquals(555L, store.trashed.single().second)

        val failSaveVm = createVm()
        store.failSave = true
        failSaveVm.openNewNote()
        failSaveVm.onBlockTextChange(1L, "x", 1, 1)
        failSaveVm.deleteCurrentNote()
        advanceUntilIdle()
        assertNotNull(failSaveVm.editorState.value)
        assertTrue(failSaveVm.editor().saveFailed)
        assertEquals(1, store.trashed.size)
        store.failSave = false

        val existing = store.seedNote(note(id = 50, title = "T"))
        val retryVm = createVm()
        val retryEvents = collectEvents(retryVm)
        retryVm.openNote(existing.id)
        now = 777L
        store.failMoveToTrash = true
        retryVm.deleteCurrentNote()
        advanceUntilIdle()
        assertNotNull(retryVm.editorState.value)
        assertTrue(retryVm.editor().saveFailed)
        assertFalse(retryVm.editor().isClosing)
        store.failMoveToTrash = false
        retryVm.deleteCurrentNote()
        advanceUntilIdle()
        awaitTrue { retryEvents.contains(NotesEvent.NoteTrashed) }
        assertNull(retryVm.editorState.value)
        assertTrue(store.trashed.any { it.first == 50L && it.second == 777L })
    }

    @Test
    fun inlineEditingSelectionNewlinesAndTypedSlash() = runTest(dispatcher) {
        val vm = createVm()
        vm.openNewNote()
        vm.onBlockSelectionChange(1L, 0, 3)
        assertEquals(BlockSelection(1L, 0, 3), vm.editor().selection)
        vm.onBlockSelectionChange(1L, 0, 3)
        assertEquals(BlockSelection(1L, 0, 3), vm.editor().selection)
        vm.onBlockSelectionChange(1L, -2, -1)
        assertEquals(BlockSelection(1L, 0, 0), vm.editor().selection)

        vm.onBlockTextChange(1L, "hello", 5, 5)
        assertEquals("hello", vm.editor().blocks.single().text)
        assertEquals(BlockSelection(1L, 5, 5), vm.editor().selection)
        assertEquals(1L, vm.editor().focusedBlockId)
        vm.onBlockTextChange(1L, "hello", 2, 2)
        assertEquals(BlockSelection(1L, 2, 2), vm.editor().selection)
        vm.onBlockTextChange(1L, "hello", 1, 4)
        assertEquals(BlockSelection(1L, 1, 4), vm.editor().selection)
        assertTrue(vm.editor().rangeSelection != null)

        vm.onBlockFocused(1L)
        vm.onInsertBlockAfter(1L, BlockType.PARAGRAPH)
        val secondId = vm.editor().blocks.last().id
        assertEquals(2L, secondId)
        vm.onBlockSelectionChange(secondId, 0, 0)
        vm.onBlockFocused(1L)
        assertEquals(1L, vm.editor().focusedBlockId)
        assertNull(vm.editor().selection)

        val slashVm = createVm()
        slashVm.openNewNote()
        slashVm.onBlockTextChange(1L, "/", 1, 1)
        val slash = slashVm.editor().slash
        assertNotNull(slash)
        assertEquals(1L, slash!!.blockId)
        assertEquals(0, slash.triggerIndex)
        slashVm.onBlockTextChange(1L, "/a", 2, 2)
        assertNotNull(slashVm.editor().slash)
        slashVm.onBlockTextChange(1L, "a", 1, 1)
        assertNull(slashVm.editor().slash)
        slashVm.onDismissSlash()

        val newlineVm = createVm()
        newlineVm.openNewNote()
        newlineVm.onBlockTextChange(1L, "ab", 2, 2)
        newlineVm.onBlockTextChange(1L, "ab\ncd", 4, 4)
        val splitState = newlineVm.editor()
        assertEquals(listOf("ab", "cd"), splitState.blocks.map { it.text })
        assertEquals(splitState.blocks.last().id, splitState.focusedBlockId)
        assertEquals(BlockSelection(splitState.blocks.last().id, 1, 1), splitState.selection)
        assertNotNull(splitState.focusRequest)
        assertNull(splitState.slash)

        val codeVm = createVm()
        codeVm.openNewNote()
        codeVm.onBlockTextChange(1L, "ab", 2, 2)
        codeVm.onConvertBlock(1L, BlockType.CODE)
        codeVm.onBlockTextChange(1L, "ab\ncd", 4, 4)
        assertEquals(1, codeVm.editor().blocks.size)
        assertEquals("ab\ncd", codeVm.editor().blocks.single().text)

        val backspaceVm = createVm()
        backspaceVm.openNewNote()
        backspaceVm.onBlockTextChange(1L, "a", 1, 1)
        backspaceVm.onInsertBlockAfter(1L, BlockType.PARAGRAPH)
        val tailId = backspaceVm.editor().blocks.last().id
        backspaceVm.onBlockTextChange(tailId, "b", 1, 1)
        backspaceVm.onBlockBackspaceAtStart(tailId)
        val merged = backspaceVm.editor()
        assertEquals(1, merged.blocks.size)
        assertEquals("ab", merged.blocks.single().text)
        assertEquals(1L, merged.focusedBlockId)
        assertEquals(BlockSelection(1L, 1, 1), merged.selection)
        assertNotNull(merged.focusRequest)
        backspaceVm.onBlockBackspaceAtStart(1L)
        assertEquals("ab", backspaceVm.editor().blocks.single().text)
    }

    @Test
    fun inlineFormattingColorsAndDismissGuards() = runTest(dispatcher) {
        val vm = createVm()
        vm.openNewNote()
        vm.onBlockTextChange(1L, "hello world", 11, 11)
        vm.onBlockSelectionChange(1L, 0, 5)

        vm.onFormatFlag(InlineFlag.BOLD)
        assertTrue(vm.editor().blocks.single().ranges.any { it.bold })
        vm.onFormatFlag(InlineFlag.ITALIC)
        vm.onFormatFlag(InlineFlag.UNDERLINE)
        vm.onFormatFlag(InlineFlag.STRIKE)
        val styled = vm.editor().blocks.single().ranges
        assertTrue(styled.all { it.bold && it.italic && it.underline && it.strike })
        vm.onFormatFlag(InlineFlag.BOLD)
        assertTrue(vm.editor().blocks.single().ranges.none { it.bold })

        vm.onTextColor(2)
        assertTrue(vm.editor().blocks.single().ranges.any { it.color == 2 })
        vm.onHighlightColor(3)
        assertTrue(vm.editor().blocks.single().ranges.any { it.highlight == 3 })
        vm.onDismissSelectionMenu()
        assertNull(vm.editor().selection)
        vm.onDismissSelectionMenu()
        vm.onDismissSlash()

        vm.onBlockSelectionChange(1L, 3, 3)
        vm.onFormatFlag(InlineFlag.BOLD)
        vm.onTextColor(1)
        vm.onHighlightColor(1)
        assertTrue(vm.editor().blocks.single().ranges.none { it.bold })

        vm.onBlockSelectionChange(999L, 0, 5)
        vm.onFormatFlag(InlineFlag.BOLD)
        vm.onTextColor(1)
        vm.onHighlightColor(1)

        vm.onBlockSelectionChange(1L, 0, 5)
        vm.onConvertBlock(1L, BlockType.CODE)
        vm.onBlockSelectionChange(1L, 0, 5)
        vm.onFormatFlag(InlineFlag.ITALIC)
        vm.onTextColor(1)
        vm.onHighlightColor(1)
        assertTrue(vm.editor().blocks.single().ranges.isEmpty())

        vm.onBlockSelectionChange(1L, 0, 2)
        vm.onSelectAllBlocks()
        vm.onBlockSelectionChange(1L, 0, 2)
        vm.onDismissSelectionMenu()
        assertNotNull(vm.editor().selection)
        vm.onClearBlockSelection()
        vm.onDismissSelectionMenu()
        assertNull(vm.editor().selection)

        val emptyVm = createVm()
        emptyVm.onFormatFlag(InlineFlag.BOLD)
        emptyVm.onTextColor(1)
        emptyVm.onHighlightColor(1)
        emptyVm.onDismissSelectionMenu()
        emptyVm.onDismissSlash()
        emptyVm.onBlockSelectionChange(1L, 0, 1)
        emptyVm.onBlockFocused(1L)
    }

    @Test
    fun slashCommandsConvertInsertAndTrackRecent() = runTest(dispatcher) {
        val vm = createVm()
        vm.openNewNote()
        vm.onBlockTextChange(1L, "/", 1, 1)
        vm.onSlashCommand(SlashCommand.HEADING1)
        val heading = vm.editor()
        assertEquals(BlockType.HEADING1, heading.blocks.single().type)
        assertNull(heading.slash)
        assertEquals(1L, heading.focusedBlockId)
        assertEquals(0, heading.selection?.start)
        assertNotNull(heading.focusRequest)
        assertEquals(listOf("HEADING1"), settingsStore.recentSlash.value)

        vm.onBlockTextChange(1L, "abc", 0, 0)
        vm.onBlockTextChange(1L, "abc/", 4, 4)
        vm.onSlashCommand(SlashCommand.TODO)
        val inserted = vm.editor()
        assertEquals(2, inserted.blocks.size)
        assertEquals("abc", inserted.blocks[0].text)
        assertEquals(BlockType.TODO, inserted.blocks[1].type)
        assertEquals(inserted.blocks[1].id, inserted.focusedBlockId)
        assertEquals(listOf("TODO", "HEADING1"), settingsStore.recentSlash.value)

        val dividerVm = createVm()
        dividerVm.openNewNote()
        dividerVm.onBlockTextChange(1L, "/", 1, 1)
        dividerVm.onSlashCommand(SlashCommand.DIVIDER)
        val divider = dividerVm.editor()
        assertEquals(2, divider.blocks.size)
        assertEquals(BlockType.DIVIDER, divider.blocks[0].type)
        assertEquals(BlockType.PARAGRAPH, divider.blocks[1].type)
        assertEquals(divider.blocks[1].id, divider.focusedBlockId)

        val nonBlankDividerVm = createVm()
        nonBlankDividerVm.openNewNote()
        nonBlankDividerVm.onBlockTextChange(1L, "x", 1, 1)
        nonBlankDividerVm.onBlockTextChange(1L, "x/", 2, 2)
        nonBlankDividerVm.onSlashCommand(SlashCommand.DIVIDER)
        val trailing = nonBlankDividerVm.editor()
        assertEquals(3, trailing.blocks.size)
        assertEquals("x", trailing.blocks[0].text)
        assertEquals(BlockType.DIVIDER, trailing.blocks[1].type)
        assertEquals(BlockType.PARAGRAPH, trailing.blocks[2].type)
        assertEquals(trailing.blocks[2].id, trailing.focusedBlockId)

        val tableVm = createVm()
        tableVm.openNewNote()
        tableVm.onBlockTextChange(1L, "/", 1, 1)
        tableVm.onSlashCommand(SlashCommand.TABLE)
        val table = tableVm.editor()
        assertEquals(BlockType.TABLE, table.blocks.single().type)
        assertNotNull(table.blocks.single().table)
        assertNull(table.focusedBlockId)
        assertNull(table.selection)

        val nullSlashVm = createVm()
        nullSlashVm.openNewNote()
        nullSlashVm.onSlashCommand(SlashCommand.HEADING1)
        val unchanged = nullSlashVm.editor()
        assertEquals(BlockType.PARAGRAPH, unchanged.blocks.single().type)
        assertEquals("", unchanged.blocks.single().text)
        assertNull(unchanged.slash)

        nullSlashVm.onBlockTextChange(1L, "/", 1, 1)
        nullSlashVm.onClearBlockSelection()
        nullSlashVm.onSlashCommand(SlashCommand.QUOTE)
        assertEquals(BlockType.QUOTE, nullSlashVm.editor().blocks.single().type)
    }

    @Test
    fun imageSlashAndPickerRevertPaths() = runTest(dispatcher) {
        val vm = createVm()
        val events = collectEvents(vm)
        vm.openNewNote()
        vm.onBlockTextChange(1L, "/", 1, 1)
        vm.onSlashCommand(SlashCommand.IMAGE)
        assertEquals(BlockType.IMAGE, vm.editor().blocks.single().type)
        assertEquals(1L, vm.editor().focusedBlockId)
        assertEquals(listOf(NotesEvent.PickImages(1L)), events.toList())

        vm.onPickImagesResult(1L, emptyList())
        val restored = vm.editor()
        assertEquals(BlockType.PARAGRAPH, restored.blocks.single().type)
        assertEquals(1L, restored.focusedBlockId)
        assertNotNull(restored.selection)
        assertNotNull(restored.focusRequest)

        val nonBlankVm = createVm()
        val nonBlankEvents = collectEvents(nonBlankVm)
        nonBlankVm.openNewNote()
        nonBlankVm.onBlockTextChange(1L, "x", 1, 1)
        nonBlankVm.onBlockTextChange(1L, "x/", 2, 2)
        nonBlankVm.onSlashCommand(SlashCommand.IMAGE)
        val withImage = nonBlankVm.editor()
        assertEquals(2, withImage.blocks.size)
        val imageId = withImage.blocks.last().id
        assertEquals(BlockType.IMAGE, withImage.blocks.last().type)
        assertEquals(listOf(NotesEvent.PickImages(imageId)), nonBlankEvents.toList())

        nonBlankVm.onPickImagesResult(imageId, emptyList())
        val reverted = nonBlankVm.editor()
        assertEquals(1, reverted.blocks.size)
        assertEquals("x", reverted.blocks.single().text)
        assertEquals(BlockType.PARAGRAPH, reverted.blocks.single().type)
        assertEquals(1L, reverted.focusedBlockId)

        val failedVm = createVm()
        val failedEvents = collectEvents(failedVm)
        failedVm.openNewNote()
        failedVm.onBlockTextChange(1L, "/", 1, 1)
        failedVm.onSlashCommand(SlashCommand.IMAGE)
        failedVm.onPickImagesResult(1L, listOf(TestUri()))
        awaitTrue { failedEvents.contains(NotesEvent.ImageAddFailed) && failedVm.editor().blocks.single().type == BlockType.PARAGRAPH }
        failedVm.onPickImagesResult(1L, emptyList())

        val otherVm = createVm()
        otherVm.openNewNote()
        otherVm.onPickImagesResult(1L, emptyList())
        assertEquals(BlockType.PARAGRAPH, otherVm.editor().blocks.single().type)
    }

    @Test
    fun convertTodoRemoveImageAndInsertTools() = runTest(dispatcher) {
        val vm = createVm()
        vm.openNewNote()
        vm.onBlockTextChange(1L, "abc", 3, 3)
        vm.requestFocusBlock(1L)
        assertEquals(3, vm.editor().selection?.start)
        assertNotNull(vm.editor().focusRequest)

        vm.onConvertBlock(1L, BlockType.TODO)
        val todo = vm.editor()
        assertEquals(BlockType.TODO, todo.blocks.single().type)
        assertEquals(BlockSelection(1L, 3, 3), todo.selection)
        assertNotNull(todo.focusRequest)
        vm.onConvertBlock(1L, BlockType.TODO)
        assertEquals(BlockType.TODO, vm.editor().blocks.single().type)
        vm.onConvertBlock(404L, BlockType.HEADING1)
        vm.onToggleTodo(1L)
        assertTrue(vm.editor().blocks.single().checked)
        vm.onToggleTodo(999L)

        vm.onRemoveImage(1L, "missing.png")
        vm.onRemoveImage(404L, "missing.png")
        vm.openNewNote()
        assertEquals(1L, vm.editor().sessionId)

        val convertVm = createVm()
        val events = collectEvents(convertVm)
        convertVm.openNewNote()
        convertVm.onBlockTextChange(1L, "abc", 3, 3)
        convertVm.onConvertBlock(1L, BlockType.IMAGE)
        assertEquals(BlockType.IMAGE, convertVm.editor().blocks.single().type)
        assertEquals(listOf(NotesEvent.PickImages(1L)), events.toList())
        convertVm.onPickImagesResult(1L, emptyList())
        assertEquals(BlockType.PARAGRAPH, convertVm.editor().blocks.single().type)
        assertEquals("abc", convertVm.editor().blocks.single().text)

        val insertVm = createVm()
        insertVm.openNewNote()
        insertVm.onInsertBlockAfter(null, BlockType.DIVIDER)
        assertEquals(2, insertVm.editor().blocks.size)
        val newId = insertVm.editor().blocks.last().id
        assertEquals(BlockType.DIVIDER, insertVm.editor().blocks.last().type)
        assertEquals(newId, insertVm.editor().focusedBlockId)
        insertVm.onInsertBlockAfter(404L)
        assertEquals(3, insertVm.editor().blocks.size)
        insertVm.requestFocusBlock(999L)
        insertVm.onRemoveImage(1L, "x")

        val menuVm = createVm()
        menuVm.openNewNote()
        menuVm.onInsertMenuAtEnd()
        val menu = menuVm.editor()
        assertEquals(1, menu.blocks.size)
        assertNotNull(menu.slash)
        assertEquals(-1, menu.slash!!.triggerIndex)
        assertEquals(1L, menu.focusedBlockId)
        assertNotNull(menu.focusRequest)
        menuVm.onSelectAllBlocks()
        menuVm.onToggleBlockSelected(1L)
        assertTrue(menuVm.editor().selectedBlockIds.isEmpty())

        menuVm.onBlockTextChange(1L, "text", 4, 4)
        menuVm.onInsertMenuAtEnd()
        assertEquals(2, menuVm.editor().blocks.size)
        assertEquals(BlockType.PARAGRAPH, menuVm.editor().blocks.last().type)
        menuVm.onInsertBlockAfter(menuVm.editor().blocks.last().id, BlockType.DIVIDER)
        menuVm.onInsertMenuAtEnd()
        assertEquals(4, menuVm.editor().blocks.size)
        assertEquals(BlockType.PARAGRAPH, menuVm.editor().blocks.last().type)
        menuVm.onDismissSlash()
        assertNull(menuVm.editor().slash)
    }

    @Test
    fun multiSelectBatchAndMove() = runTest(dispatcher) {
        val vm = createVm()
        val events = collectEvents(vm)
        vm.openNewNote()
        vm.onBlockTextChange(1L, "one", 3, 3)
        vm.onInsertBlockAfter(1L)
        val second = vm.editor().blocks.last().id
        vm.onBlockTextChange(second, "two", 3, 3)
        vm.onInsertBlockAfter(second)
        val third = vm.editor().blocks.last().id
        vm.onConvertBlock(third, BlockType.DIVIDER)

        vm.onToggleBlockSelected(1L)
        assertEquals(setOf(1L), vm.editor().selectedBlockIds)
        assertNull(vm.editor().selection)
        assertNull(vm.editor().focusedBlockId)
        assertTrue(vm.editor().isSelecting)
        vm.onToggleBlockSelected(1L)
        assertTrue(vm.editor().selectedBlockIds.isEmpty())

        vm.onBatchToggleTodo()
        vm.onBatchConvert(BlockType.HEADING2)
        vm.onBatchCopy()
        vm.onBatchCut()
        vm.onBatchDelete()
        assertTrue(events.isEmpty())

        vm.onSelectAllBlocks()
        assertEquals(setOf(1L, second, third), vm.editor().selectedBlockIds)
        vm.onClearBlockSelection()
        vm.onClearBlockSelection()
        assertTrue(vm.editor().selectedBlockIds.isEmpty())

        vm.onSelectAllBlocks()
        vm.onBatchToggleTodo()
        assertTrue(vm.editor().selectedBlockIds.isEmpty())
        assertEquals(BlockType.TODO, vm.editor().blocks.first { it.id == 1L }.type)

        vm.onSelectAllBlocks()
        vm.onBatchConvert(BlockType.HEADING2)
        assertTrue(vm.editor().selectedBlockIds.isEmpty())
        assertEquals(BlockType.HEADING2, vm.editor().blocks.first { it.id == 1L }.type)
        assertEquals(BlockType.DIVIDER, vm.editor().blocks.first { it.id == third }.type)

        vm.onSelectAllBlocks()
        vm.onBatchCopy()
        awaitTrue { events.any { it is NotesEvent.Clipboard } }
        assertTrue((events.last() as NotesEvent.Clipboard).text.contains("one"))

        vm.onBatchCut()
        awaitTrue { events.count { it is NotesEvent.Clipboard } >= 2 }
        assertTrue(vm.editor().selectedBlockIds.isEmpty())
        assertEquals(1, vm.editor().blocks.size)
        assertTrue(vm.editor().blocks.single().text.isEmpty())
        vm.onSelectAllBlocks()
        vm.onBatchDelete()
        assertEquals(1, vm.editor().blocks.size)
        assertTrue(vm.editor().blocks.single().text.isEmpty())

        val moveVm = createVm()
        moveVm.openNewNote()
        moveVm.onBlockTextChange(1L, "a", 1, 1)
        moveVm.onInsertBlockAfter(1L)
        val moved = moveVm.editor().blocks.last().id
        moveVm.onBlockTextChange(moved, "b", 1, 1)
        moveVm.onMoveBlock(1L, 1)
        assertEquals(listOf("b", "a"), moveVm.editor().blocks.map { it.text })
        moveVm.onMoveBlock(1L, 1)
        moveVm.onMoveBlock(1L, 1)
        moveVm.onMoveBlock(404L, 0)
        assertEquals(listOf("b", "a"), moveVm.editor().blocks.map { it.text })

        val emptyVm = createVm()
        emptyVm.onBatchToggleTodo()
        emptyVm.onBatchConvert(BlockType.HEADING1)
        emptyVm.onBatchCopy()
        emptyVm.onBatchCut()
        emptyVm.onBatchDelete()
        emptyVm.onMoveBlock(1L, 0)
        emptyVm.onSelectAllBlocks()
        emptyVm.onClearBlockSelection()
    }

    @Test
    fun tableEditingFocusCellsRowsColumnsAndDelete() = runTest(dispatcher) {
        val vm = createVm()
        vm.openNewNote()
        vm.onBlockTextChange(1L, "/", 1, 1)
        vm.onSlashCommand(SlashCommand.TABLE)
        val tableId = 1L
        assertEquals(2, vm.editor().blocks.single().table?.rowCount)

        vm.onTableCellFocused(tableId, 0, 1)
        assertEquals(TableCursor(tableId, 0, 1), vm.editor().tableCursor)
        vm.onTableCellFocused(tableId, 0, 1)
        vm.onTableCellFocused(404L, 0, 0)

        vm.onTableCellChange(tableId, 0, 0, "A")
        assertEquals("A", vm.editor().blocks.single().table?.cell(0, 0))
        assertEquals(TableCursor(tableId, 0, 0), vm.editor().tableCursor)
        assertTrue(vm.editor().hasUnsavedChanges)
        vm.onTableCellChange(tableId, 0, 0, "A")
        vm.onTableCellChange(404L, 0, 0, "ignored")

        vm.onTableAddRow(tableId)
        assertEquals(3, vm.editor().blocks.single().table?.rowCount)
        vm.onTableAddColumn(tableId)
        assertEquals(3, vm.editor().blocks.single().table?.columnCount)
        vm.onTableAddRow(404L)
        vm.onTableAddColumn(404L)

        vm.onTableCellFocused(tableId, 2, 2)
        vm.onTableDeleteRow(tableId)
        assertEquals(2, vm.editor().blocks.single().table?.rowCount)
        assertEquals(1, vm.editor().tableCursor?.row)
        vm.onTableDeleteColumn(tableId)
        assertEquals(2, vm.editor().blocks.single().table?.columnCount)
        assertEquals(1, vm.editor().tableCursor?.column)

        vm.onTableDeleteRow(404L)
        vm.onTableDeleteColumn(404L)
        vm.onTableDelete(404L)
        vm.onTableDelete(tableId)
        val afterDelete = vm.editor()
        assertEquals(BlockType.PARAGRAPH, afterDelete.blocks.single().type)
        assertNull(afterDelete.tableCursor)
        assertEquals(BlockSelection(tableId, 0, 0), afterDelete.selection)
        assertNotNull(afterDelete.focusRequest)

        val clamped = TableCursor(tableId, 5, 5).clampedTo(TableData())
        assertEquals(TableCursor(tableId, 0, 1), clamped)
    }

    @Test
    fun uiStateHelpersCoverEdgeCases() {
        val emptyHome = HomeUiState()
        assertFalse(emptyHome.isFiltering)
        assertEquals(0, emptyHome.filterCount)
        assertNull(emptyHome.selectedLibrary)
        val filteredHome = HomeUiState(
            query = "q",
            selectedTag = "t",
            selectedLibraryId = 1L,
            onlyPinned = true,
            libraries = listOf(library(1, "L")),
        )
        assertTrue(filteredHome.isFiltering)
        assertEquals(2, filteredHome.filterCount)
        assertEquals("L", filteredHome.selectedLibrary?.name)

        assertFalse(BlockSelection(1L, 2, 2).isRange)
        assertTrue(BlockSelection(1L, 1, 2).isRange)

        val state = EditorUiState(
            blocks = listOf(block(1, "hello", BlockType.HEADING1), block(2, "x")),
            tagsInput = "a b",
            selection = BlockSelection(1L, 0, 2),
            selectedBlockIds = emptySet(),
            undoCount = 1,
        )
        assertEquals(listOf("a", "b"), state.tags)
        assertTrue(state.isNew)
        assertFalse(state.isBlankDraft)
        assertEquals(2, state.stats.blockCount)
        assertEquals(1, state.outline.size)
        assertFalse(state.isSelecting)
        assertTrue(state.canUndo)
        assertFalse(state.canRedo)
        assertNotNull(state.rangeSelection)
        assertEquals(1L, state.selectedTextBlock?.id)
        assertFalse(state.copy(selectedBlockIds = setOf(1L)).rangeSelection != null)
    }

    @Test
    fun indentAndMoveSelectedBlocksUpdateEditorState() = runTest(dispatcher) {
        val seeded = store.seedNote(
            note(
                id = 1,
                blocks = listOf(
                    block(1, "一", BlockType.TODO),
                    block(2, "二", BlockType.TODO),
                    block(3, "三"),
                ),
            ),
        )
        val vm = createVm()
        vm.openNote(seeded.id)

        vm.onIndentBlock(1L)
        assertEquals(1, vm.editor().blocks[0].indent)
        vm.onIndentBlock(1L)
        vm.onIndentBlock(1L)
        vm.onIndentBlock(1L)
        assertEquals(BlockIndent.MAX, vm.editor().blocks[0].indent)
        vm.onIndentBlock(1L, outdent = true)
        assertEquals(BlockIndent.MAX - 1, vm.editor().blocks[0].indent)

        // Blocks that are not list items never gain an indent, and a no-op leaves the state untouched.
        val before = vm.editor()
        vm.onIndentBlock(3L)
        assertEquals(before, vm.editor())

        vm.onToggleBlockSelected(1L)
        vm.onToggleBlockSelected(2L)
        vm.onShiftIndentSelected(1)
        assertEquals(listOf(BlockIndent.MAX, 1, 0), vm.editor().blocks.map { it.indent })
        assertEquals(setOf(1L, 2L), vm.editor().selectedBlockIds)
        vm.onShiftIndentSelected(-1)
        assertEquals(listOf(BlockIndent.MAX - 1, 0, 0), vm.editor().blocks.map { it.indent })

        vm.onMoveSelected(1)
        assertEquals(listOf(3L, 1L, 2L), vm.editor().blocks.map { it.id })
        vm.onMoveSelected(-1)
        assertEquals(listOf(1L, 2L, 3L), vm.editor().blocks.map { it.id })
        // Already at the top edge: the selection stays put.
        vm.onMoveSelected(-1)
        assertEquals(listOf(1L, 2L, 3L), vm.editor().blocks.map { it.id })
        // Nothing selected: no change.
        vm.onClearBlockSelection()
        val unchanged = vm.editor()
        vm.onMoveSelected(1)
        vm.onShiftIndentSelected(1)
        assertEquals(unchanged, vm.editor())
    }
}
