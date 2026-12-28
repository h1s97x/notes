package com.zenkit.notes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.notes.R
import com.zenkit.notes.data.ImageStore

@Composable
fun NotesApp(viewModel: NotesViewModel, imageStore: ImageStore) {
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val trashState by viewModel.trashState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message: String? = when (event) {
                NotesEvent.NoteTrashed -> context.getString(R.string.deleted_snackbar)
                NotesEvent.NoteRestored -> context.getString(R.string.restored_snackbar)
                NotesEvent.NotePurged -> context.getString(R.string.purged_snackbar)
                NotesEvent.TrashEmptied -> context.getString(R.string.trash_emptied_snackbar)
                is NotesEvent.Clipboard -> {
                    runCatching { clipboard.setText(AnnotatedString(event.text)) }
                    context.getString(R.string.clipboard_copied)
                }
                NotesEvent.ImageAddFailed -> context.getString(R.string.image_pick_failed)
                NotesEvent.LibrarySaved -> context.getString(R.string.library_saved)
                NotesEvent.LibraryDeleted -> context.getString(R.string.library_deleted)
                NotesEvent.ExportFailed -> context.getString(R.string.export_failed)
                NotesEvent.ExportDone -> context.getString(R.string.export_success)
                NotesEvent.BackupImportFailed -> context.getString(R.string.import_failed)
                is NotesEvent.BackupExported ->
                    context.getString(R.string.backup_exported, event.noteCount)
                is NotesEvent.BackupImported ->
                    if (event.skipped > 0) {
                        context.getString(R.string.import_success_skipped, event.notes, event.libraries, event.skipped)
                    } else {
                        context.getString(R.string.import_success, event.notes, event.libraries)
                    }
                is NotesEvent.PickImages -> null
            }
            if (message != null) {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    val editor = editorState
    BackHandler(enabled = editor != null) {
        viewModel.closeEditor()
    }
    BackHandler(enabled = editor == null && screen != AppScreen.HOME) {
        viewModel.openHome()
    }

    if (editor != null) {
        EditorScreen(
            state = editor,
            availableTags = homeState.allTags,
            libraries = homeState.libraries,
            gestureGuard = settings.gestureGuard,
            autoSave = settings.autoSave,
            imageStore = imageStore,
            viewModel = viewModel,
        )
    } else {
        when (screen) {
            AppScreen.HOME -> HomeScreen(
                state = homeState,
                snackbarHostState = snackbarHostState,
                imageStore = imageStore,
                onQueryChange = viewModel::onQueryChange,
                onTagSelected = viewModel::onTagSelected,
                onLibrarySelected = viewModel::onLibrarySelected,
                onTogglePinnedFilter = viewModel::onTogglePinnedFilter,
                onClearFilters = viewModel::onClearFilters,
                onLayoutToggle = viewModel::onLayoutToggle,
                onOpenNote = viewModel::openNote,
                onNewNote = viewModel::openNewNote,
                onTogglePin = viewModel::toggleNotePinned,
                onMoveToTrash = viewModel::moveNoteToTrash,
                onOpenTrash = viewModel::openTrash,
                onOpenSettings = viewModel::openSettings,
                onExportBackup = {},
                onImportBackup = {},
                onCreateLibrary = viewModel::createLibrary,
                onDeleteLibrary = viewModel::deleteLibrary,
            )
            AppScreen.TRASH -> TrashScreen(
                notes = trashState,
                snackbarHostState = snackbarHostState,
                onBack = viewModel::openHome,
                onRestore = viewModel::restoreNote,
                onPurge = viewModel::purgeNote,
                onEmptyTrash = viewModel::emptyTrash,
            )
            AppScreen.SETTINGS -> SettingsScreen(
                settings = settings,
                onBack = viewModel::openHome,
                onThemeMode = viewModel::setThemeMode,
                onFontSize = viewModel::setFontSize,
                onGestureGuard = viewModel::setGestureGuard,
                onAutoSave = viewModel::setAutoSave,
            )
        }
    }
}
