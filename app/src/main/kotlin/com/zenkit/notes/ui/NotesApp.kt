package com.zenkit.notes.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.notes.R
import com.zenkit.notes.data.ImageStore
import com.zenkit.notes.domain.NoteExport
import java.time.ZoneId

private const val BACKUP_FILE_PREFIX = "zenkit-notes-backup"

@Composable
fun NotesApp(viewModel: NotesViewModel, imageStore: ImageStore) {
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val trashState by viewModel.trashState.collectAsStateWithLifecycle()
    val trashLoadFailed by viewModel.trashLoadFailed.collectAsStateWithLifecycle()
    val archiveState by viewModel.archiveUiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) viewModel.exportBackup(uri)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) viewModel.importBackup(uri)
    }
    val onExportBackup: () -> Unit = {
        val fileName = NoteExport.exportFileName(
            prefix = BACKUP_FILE_PREFIX,
            title = "",
            extension = "json",
            nowMillis = System.currentTimeMillis(),
            zone = zone,
        )
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, fileName)
        }
        runCatching { exportBackupLauncher.launch(intent) }
    }
    val onImportBackup: () -> Unit = {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/json", "text/plain", "application/octet-stream"))
        }
        runCatching { importBackupLauncher.launch(intent) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message: String? = when (event) {
                NotesEvent.NoteTrashed -> context.getString(R.string.deleted_snackbar)
                NotesEvent.NoteRestored -> context.getString(R.string.restored_snackbar)
                NotesEvent.NotePurged -> context.getString(R.string.purged_snackbar)
                NotesEvent.TrashEmptied -> context.getString(R.string.trash_emptied_snackbar)
                NotesEvent.NoteArchived -> context.getString(R.string.archived_snackbar)
                NotesEvent.NoteUnarchived -> context.getString(R.string.unarchived_snackbar)
                is NotesEvent.Clipboard -> {
                    runCatching { clipboard.setText(AnnotatedString(event.text)) }
                    context.getString(R.string.clipboard_copied)
                }
                NotesEvent.ImageAddFailed -> context.getString(R.string.image_pick_failed)
                NotesEvent.LibrarySaved -> context.getString(R.string.library_saved)
                NotesEvent.LibraryDeleted -> context.getString(R.string.library_deleted)
                is NotesEvent.LibraryExists -> context.getString(R.string.library_exists, event.name)
                is NotesEvent.LibraryRenamed -> context.getString(R.string.library_renamed)
                is NotesEvent.TagRenamed -> context.getString(R.string.tag_renamed, event.name)
                is NotesEvent.TagDeleted -> context.getString(R.string.tag_deleted, event.tag)
                is NotesEvent.NoteLibraryChanged ->
                    event.libraryName?.let { context.getString(R.string.library_moved_snackbar, it) }
                        ?: context.getString(R.string.library_removed_snackbar)
                NotesEvent.ExportFailed -> context.getString(R.string.export_failed)
                NotesEvent.NoteLoadFailed -> context.getString(R.string.note_load_failed)
                NotesEvent.ActionFailed -> context.getString(R.string.action_failed)
                is NotesEvent.ExportDone -> when {
                    !event.truncated -> context.getString(R.string.export_success)
                    event.format.ext == "png" -> context.getString(R.string.export_image_truncated)
                    else -> context.getString(R.string.export_pdf_truncated)
                }
                NotesEvent.BackupImportFailed -> context.getString(R.string.import_failed)
                is NotesEvent.BackupExported ->
                    context.getString(R.string.backup_exported, event.noteCount)
                is NotesEvent.BackupImported -> when {
                    event.skipped > 0 && event.duplicates > 0 ->
                        context.getString(R.string.import_success_skipped_duplicates, event.notes, event.libraries, event.skipped, event.duplicates)
                    event.skipped > 0 ->
                        context.getString(R.string.import_success_skipped, event.notes, event.libraries, event.skipped)
                    event.duplicates > 0 ->
                        context.getString(R.string.import_success_duplicates, event.notes, event.libraries, event.duplicates)
                    else -> context.getString(R.string.import_success, event.notes, event.libraries)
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

    var lastEditor by remember { mutableStateOf<EditorUiState?>(null) }
    // Track every editor state change so the exit transition fades out the final content instead of
    // the snapshot captured when the session first opened (for existing notes that was the loader).
    SideEffect {
        if (editor != null) lastEditor = editor
    }
    val target: Any = editor?.sessionId ?: screen
    AnimatedContent(
        targetState = target,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(tween(240), initialScale = 0.985f))
                .togetherWith(fadeOut(tween(150)))
        },
        label = "appScreen",
    ) { key ->
        val shownEditor = if (editor != null && editor.sessionId == key) {
            editor
        } else {
            lastEditor?.takeIf { it.sessionId == key }
        }
        if (shownEditor != null) {
            EditorScreen(
                state = shownEditor,
                availableTags = homeState.allTags,
                libraries = homeState.libraries,
                libraryCounts = homeState.libraryCounts,
                gestureGuard = settings.gestureGuard,
                autoSave = settings.autoSave,
                imageStore = imageStore,
                snackbarHostState = snackbarHostState,
                viewModel = viewModel,
            )
        } else {
            when (key as? AppScreen) {
                AppScreen.TRASH -> TrashScreen(
                    notes = trashState,
                    loadFailed = trashLoadFailed,
                    snackbarHostState = snackbarHostState,
                    onBack = viewModel::openHome,
                    onRestore = viewModel::restoreNote,
                    onPurge = viewModel::purgeNote,
                    onBatchRestore = viewModel::restoreNotes,
                    onBatchPurge = viewModel::purgeNotes,
                    onEmptyTrash = viewModel::emptyTrash,
                    onRetry = viewModel::retryHomeLoad,
                )
                AppScreen.ARCHIVE -> ArchiveScreen(
                    state = archiveState,
                    snackbarHostState = snackbarHostState,
                    onBack = viewModel::openHome,
                    onQueryChange = viewModel::onArchiveQueryChange,
                    onTimeFilterSelected = viewModel::onArchiveTimeFilterSelected,
                    onSortSelected = viewModel::onArchiveSortSelected,
                    onClearFilters = viewModel::onArchiveClearFilters,
                    onUnarchive = viewModel::unarchiveNote,
                    onMoveToTrash = viewModel::moveNoteToTrash,
                    onBatchUnarchive = viewModel::unarchiveNotes,
                    onBatchMoveToTrash = viewModel::moveNotesToTrash,
                    onRetry = viewModel::retryHomeLoad,
                )
                AppScreen.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onBack = viewModel::openHome,
                    onThemeMode = viewModel::setThemeMode,
                    onFontSize = viewModel::setFontSize,
                    onGestureGuard = viewModel::setGestureGuard,
                    onAutoSave = viewModel::setAutoSave,
                )
                else -> HomeScreen(
                    state = homeState,
                    snackbarHostState = snackbarHostState,
                    imageStore = imageStore,
                    onQueryChange = viewModel::onQueryChange,
                    recentSearches = recentSearches,
                    onSearchSubmitted = viewModel::onSearchSubmitted,
                    onRecentSearchSelected = viewModel::onRecentSearchSelected,
                    onRemoveRecentSearch = viewModel::onRemoveRecentSearch,
                    onClearSearchHistory = viewModel::onClearSearchHistory,
                    onTagSelected = viewModel::onTagSelected,
                    onLibrarySelected = viewModel::onLibrarySelected,
                    onSelectLibrary = viewModel::selectLibrary,
                    onSortSelected = viewModel::onSortSelected,
                    onTogglePinnedFilter = viewModel::onTogglePinnedFilter,
                    onTimeFilterSelected = viewModel::onTimeFilterSelected,
                    onClearFilters = viewModel::onClearFilters,
                    onLayoutToggle = viewModel::onLayoutToggle,
                    onOpenNote = viewModel::openNote,
                    onNewNote = viewModel::openNewNote,
                    onTogglePin = viewModel::toggleNotePinned,
                    onMoveToTrash = viewModel::moveNoteToTrash,
                    onArchiveNote = viewModel::archiveNote,
                    onOpenTrash = viewModel::openTrash,
                    onOpenArchive = viewModel::openArchive,
                    onOpenSettings = viewModel::openSettings,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onCreateLibrary = viewModel::createLibrary,
                    onRenameLibrary = viewModel::renameLibrary,
                    onDeleteLibrary = viewModel::deleteLibrary,
                    onMoveNoteToLibrary = viewModel::moveNoteToLibrary,
                    onMoveNoteToNewLibrary = viewModel::moveNoteToNewLibrary,
                    onBatchArchive = viewModel::archiveNotes,
                    onBatchMoveToTrash = viewModel::moveNotesToTrash,
                    onBatchMoveToLibrary = viewModel::moveNotesToLibrary,
                    onBatchMoveToNewLibrary = viewModel::moveNotesToNewLibrary,
                    onRenameTag = viewModel::renameTag,
                    onDeleteTag = viewModel::deleteTag,
                    onRetryLoad = viewModel::retryHomeLoad,
                    onLoadMore = viewModel::loadMore,
                )
            }
        }
    }
}
