package com.zenkit.notes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.zenkit.common.designsystem.ZenKitShapes
import com.zenkit.notes.R
import com.zenkit.notes.data.ImageStore
import com.zenkit.notes.domain.Blocks
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.LibraryRules
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteHighlighter
import com.zenkit.notes.domain.NoteSearch
import com.zenkit.notes.domain.NoteSelection
import com.zenkit.notes.domain.NoteSort
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.domain.NoteTimeFilter
import com.zenkit.notes.domain.TagParser
import com.zenkit.notes.domain.TextUtil
import com.zenkit.notes.ui.components.AppIcon
import com.zenkit.notes.ui.components.AppIconKind
import com.zenkit.notes.ui.components.ConfirmDialog
import com.zenkit.notes.ui.components.DeleteNoteDialog
import com.zenkit.notes.ui.components.EmptyState
import com.zenkit.notes.ui.components.FilterPill
import com.zenkit.notes.ui.components.LibraryNameDialog
import com.zenkit.notes.ui.components.LibraryPickerDialog
import com.zenkit.notes.ui.components.NotesLoading
import com.zenkit.notes.ui.components.NotesSheet
import com.zenkit.notes.ui.components.NotesSnackbarHost
import com.zenkit.notes.ui.components.PopupMenuItem
import com.zenkit.notes.ui.components.PopupMenuSurface
import com.zenkit.notes.ui.components.SelectionAction
import com.zenkit.notes.ui.components.SelectionBottomBar
import com.zenkit.notes.ui.components.SelectionCheck
import com.zenkit.notes.ui.components.SelectionTopBar
import com.zenkit.notes.ui.components.TagPill
import com.zenkit.notes.ui.components.TextFieldValueSaver
import com.zenkit.notes.ui.components.noteTimeText
import com.zenkit.notes.ui.components.pressable
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesPalette
import com.zenkit.notes.ui.theme.NotesShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.ZoneId

private val LongSetSaver = listSaver<Set<Long>, Long>(
    save = { it.toList() },
    restore = { it.toSet() },
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    snackbarHostState: SnackbarHostState,
    imageStore: ImageStore,
    onQueryChange: (String) -> Unit,
    recentSearches: List<String>,
    onSearchSubmitted: (String) -> Unit,
    onRecentSearchSelected: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onTagSelected: (String?) -> Unit,
    onLibrarySelected: (Long?) -> Unit,
    onSelectLibrary: (Long?) -> Unit,
    onSortSelected: (NoteSort) -> Unit,
    onTogglePinnedFilter: () -> Unit,
    onTimeFilterSelected: (NoteTimeFilter) -> Unit,
    onClearFilters: () -> Unit,
    onLayoutToggle: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onNewNote: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onMoveToTrash: (Note) -> Unit,
    onArchiveNote: (Note) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenSettings: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCreateLibrary: (String) -> Unit,
    onRenameLibrary: (Long, String) -> Unit,
    onDeleteLibrary: (Long) -> Unit,
    onMoveNoteToLibrary: (Note, Long?) -> Unit,
    onMoveNoteToNewLibrary: (Note, String) -> Unit,
    onBatchArchive: (List<Long>) -> Unit,
    onBatchMoveToTrash: (List<Long>) -> Unit,
    onBatchMoveToLibrary: (List<Long>, Long?) -> Unit,
    onBatchMoveToNewLibrary: (List<Long>, String) -> Unit,
    onRenameTag: (String, String) -> Unit,
    onDeleteTag: (String) -> Unit,
    onRetryLoad: () -> Unit,
    onLoadMore: () -> Unit,
) {
    val palette = LocalNotesPalette.current
    val zone = remember { ZoneId.systemDefault() }
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }
    var showMenu by rememberSaveable { mutableStateOf(false) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showLibrarySheet by rememberSaveable { mutableStateOf(false) }
    var showTagSheet by rememberSaveable { mutableStateOf(false) }
    // Only IDs are saved across configuration changes; the dialogs resolve the latest objects
    // from [state] so an open picker / confirmation survives rotation or resizing.
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingDeleteLibraryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingRenameLibraryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingRenameTag by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteTag by rememberSaveable { mutableStateOf<String?>(null) }
    var movingNoteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedIds by rememberSaveable(stateSaver = LongSetSaver) { mutableStateOf(emptySet<Long>()) }
    var showBatchTrashDialog by rememberSaveable { mutableStateOf(false) }
    var showBatchLibraryDialog by rememberSaveable { mutableStateOf(false) }
    val selectionMode = selectedIds.isNotEmpty()
    val visibleIds = remember(state.visibleNotes) { state.visibleNotes.map { it.id } }
    LaunchedEffect(visibleIds) {
        selectedIds = NoteSelection.prune(selectedIds, visibleIds)
    }
    BackHandler(enabled = selectionMode) { selectedIds = emptySet() }
    val librariesById = remember(state.libraries) { state.libraries.associateBy { it.id } }
    val notesById = remember(state.visibleNotes) { state.visibleNotes.associateBy { it.id } }
    val pendingDelete = pendingDeleteId?.let { notesById[it] }
    val pendingDeleteLibrary = pendingDeleteLibraryId?.let { librariesById[it] }
    val pendingRenameLibrary = pendingRenameLibraryId?.let { librariesById[it] }
    val movingNote = movingNoteId?.let { notesById[it] }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        topBar = {
            if (selectionMode) {
                SelectionTopBar(
                    count = selectedIds.size,
                    allSelected = NoteSelection.allSelected(selectedIds, visibleIds),
                    palette = palette,
                    onClose = { selectedIds = emptySet() },
                    onToggleAll = { selectedIds = NoteSelection.toggleAll(selectedIds, visibleIds) },
                )
            } else {
                HomeHeader(
                    state = state,
                    palette = palette,
                    onQueryChange = onQueryChange,
                    recentSearches = recentSearches,
                    onSearchSubmitted = onSearchSubmitted,
                    onRecentSearchSelected = onRecentSearchSelected,
                    onRemoveRecentSearch = onRemoveRecentSearch,
                    onClearSearchHistory = onClearSearchHistory,
                    onFilterClick = { showFilterSheet = true },
                    onLayoutToggle = onLayoutToggle,
                    onTimeFilterSelected = onTimeFilterSelected,
                    menuOpen = showMenu,
                    onMenuToggle = { showMenu = !showMenu },
                    onDismissMenu = { showMenu = false },
                    menuContent = {
                        PopupMenuItem(
                            text = stringResource(R.string.menu_trash) + if (state.trashCount > 0) " (${state.trashCount})" else "",
                            icon = AppIconKind.Trash,
                            tint = palette.text,
                            onClick = {
                                showMenu = false
                                onOpenTrash()
                            },
                        )
                        PopupMenuItem(
                            text = stringResource(R.string.menu_archive) + if (state.archiveCount > 0) " (${state.archiveCount})" else "",
                            icon = AppIconKind.Archive,
                            tint = palette.text,
                            onClick = {
                                showMenu = false
                                onOpenArchive()
                            },
                        )
                        PopupMenuItem(
                            text = stringResource(R.string.menu_manage_library),
                            icon = AppIconKind.Library,
                            tint = palette.text,
                            onClick = {
                                showMenu = false
                                showLibrarySheet = true
                            },
                        )
                        PopupMenuItem(
                            text = stringResource(R.string.menu_export_backup),
                            icon = AppIconKind.Copy,
                            tint = palette.text,
                            onClick = {
                                showMenu = false
                                onExportBackup()
                            },
                        )
                        PopupMenuItem(
                            text = stringResource(R.string.menu_import_backup),
                            icon = AppIconKind.Restore,
                            tint = palette.text,
                            onClick = {
                                showMenu = false
                                onImportBackup()
                            },
                        )
                        PopupMenuItem(
                            text = stringResource(R.string.menu_settings),
                            icon = AppIconKind.Settings,
                            tint = palette.text,
                            onClick = {
                                showMenu = false
                                onOpenSettings()
                            },
                        )
                    },
                    onTagSelected = onTagSelected,
                    onLibrarySelected = onLibrarySelected,
                    onManageLibraries = { showLibrarySheet = true },
                    onTogglePinnedFilter = onTogglePinnedFilter,
                    onClearFilters = onClearFilters,
                )
            }
        },
        snackbarHost = { NotesSnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (!selectionMode) {
                NewNoteFab(
                    label = stringResource(
                        if (state.selectedLibraryId != null) R.string.new_note_in_library else R.string.new_note,
                    ),
                    palette = palette,
                    onClick = onNewNote,
                )
            }
        },
        bottomBar = {
            if (selectionMode) {
                SelectionBottomBar(palette) {
                    SelectionAction(
                        icon = AppIconKind.Archive,
                        label = stringResource(R.string.selection_archive),
                        tint = palette.text,
                        onClick = {
                            val ids = selectedIds.toList()
                            selectedIds = emptySet()
                            onBatchArchive(ids)
                        },
                    )
                    SelectionAction(
                        icon = AppIconKind.Library,
                        label = stringResource(R.string.selection_move_library),
                        tint = palette.text,
                        onClick = { showBatchLibraryDialog = true },
                    )
                    SelectionAction(
                        icon = AppIconKind.Trash,
                        label = stringResource(R.string.selection_move_trash),
                        tint = palette.danger,
                        onClick = { showBatchTrashDialog = true },
                    )
                }
            }
        },
    ) { inner ->
        when {
            state.isLoading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentAlignment = Alignment.Center,
            ) {
                NotesLoading()
            }

            state.loadFailed -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = stringResource(R.string.home_load_failed_title),
                    description = stringResource(R.string.home_load_failed_desc),
                    actionLabel = stringResource(R.string.load_failed_retry),
                    onAction = onRetryLoad,
                )
            }

            state.visibleNotes.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentAlignment = Alignment.Center,
            ) {
                val library = state.selectedLibrary
                val libraryOnly = state.query.isBlank() &&
                    state.selectedTag == null &&
                    !state.onlyPinned &&
                    state.timeFilter == NoteTimeFilter.ALL
                when {
                    state.activeCount == 0 && !state.isFiltering -> EmptyState(
                        title = stringResource(R.string.empty_title),
                        description = stringResource(R.string.empty_desc),
                    )

                    library != null && libraryOnly -> EmptyState(
                        title = stringResource(R.string.library_empty_title, library.name),
                        description = stringResource(R.string.library_empty_desc),
                        icon = AppIconKind.Library,
                        actionLabel = stringResource(R.string.library_empty_action),
                        onAction = onNewNote,
                    )

                    else -> EmptyState(
                        title = stringResource(R.string.empty_search_title),
                        description = stringResource(R.string.empty_search_desc),
                        icon = AppIconKind.Search,
                    )
                }
            }

            else -> {
                val gridLayout = state.layout == HomeLayout.GRID
                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(if (gridLayout) 2 else 1),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionHeader(state = state, palette = palette, onSortSelected = onSortSelected)
                    }
                    items(items = state.visibleNotes, key = { it.id }) { note ->
                        val libraryName = note.libraryId?.let { librariesById[it]?.name }
                        if (gridLayout) {
                            GridNoteCard(
                                modifier = Modifier.animateItem(),
                                note = note,
                                libraryName = libraryName,
                                palette = palette,
                                nowMillis = nowMillis,
                                zone = zone,
                                imageStore = imageStore,
                                query = state.query,
                                selectionMode = selectionMode,
                                selected = note.id in selectedIds,
                                onOpen = {
                                    if (selectionMode) {
                                        selectedIds = NoteSelection.toggle(selectedIds, note.id)
                                    } else {
                                        onOpenNote(note.id)
                                    }
                                },
                                onLongPress = {
                                    if (!selectionMode) {
                                        selectedIds = selectedIds + note.id
                                    }
                                },
                                onTogglePin = { onTogglePin(note) },
                                onMoveToLibrary = { movingNoteId = note.id },
                                onRemoveFromLibrary = { onMoveNoteToLibrary(note, null) },
                                onMoveToTrash = { pendingDeleteId = note.id },
                                onArchive = { onArchiveNote(note) },
                            )
                        } else {
                            ListNoteCard(
                                modifier = Modifier.animateItem(),
                                note = note,
                                libraryName = libraryName,
                                palette = palette,
                                nowMillis = nowMillis,
                                zone = zone,
                                query = state.query,
                                selectionMode = selectionMode,
                                selected = note.id in selectedIds,
                                onOpen = {
                                    if (selectionMode) {
                                        selectedIds = NoteSelection.toggle(selectedIds, note.id)
                                    } else {
                                        onOpenNote(note.id)
                                    }
                                },
                                onLongPress = {
                                    if (!selectionMode) {
                                        selectedIds = selectedIds + note.id
                                    }
                                },
                                onTogglePin = { onTogglePin(note) },
                                onMoveToLibrary = { movingNoteId = note.id },
                                onRemoveFromLibrary = { onMoveNoteToLibrary(note, null) },
                                onMoveToTrash = { pendingDeleteId = note.id },
                                onArchive = { onArchiveNote(note) },
                            )
                        }
                    }
                    if (state.hasMore) {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "load-more") {
                            // Composing this footer means the grid scrolled close to the end of the
                            // loaded pages; request the next page once. The key keeps the effect from
                            // restarting for the same footer while a new page renders.
                            LaunchedEffect(Unit) { onLoadMore() }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.home_loading_more),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterSheet(
            state = state,
            palette = palette,
            onSelectLibrary = onSelectLibrary,
            onManageLibraries = {
                showFilterSheet = false
                showLibrarySheet = true
            },
            onManageTags = {
                showFilterSheet = false
                showTagSheet = true
            },
            onTagSelected = onTagSelected,
            onTogglePinnedFilter = onTogglePinnedFilter,
            onTimeFilterSelected = onTimeFilterSelected,
            onClearFilters = onClearFilters,
            onDismiss = { showFilterSheet = false },
        )
    }

    if (showLibrarySheet) {
        LibrarySheet(
            libraries = state.libraries,
            counts = state.libraryCounts,
            selectedLibraryId = state.selectedLibraryId,
            palette = palette,
            onCreate = onCreateLibrary,
            onSelect = { id ->
                showLibrarySheet = false
                onSelectLibrary(id)
            },
            // Close the sheet before opening a dialog so the result snackbar is visible afterwards.
            onRename = {
                showLibrarySheet = false
                pendingRenameLibraryId = it.id
            },
            onRequestDelete = {
                showLibrarySheet = false
                pendingDeleteLibraryId = it.id
            },
            onDismiss = { showLibrarySheet = false },
        )
    }

    if (showTagSheet) {
        TagSheet(
            tags = state.allTags,
            palette = palette,
            onRename = {
                showTagSheet = false
                pendingRenameTag = it
            },
            onRequestDelete = {
                showTagSheet = false
                pendingDeleteTag = it
            },
            onDismiss = { showTagSheet = false },
        )
    }

    pendingRenameTag?.let { tag ->
        TagNameDialog(
            initial = tag,
            palette = palette,
            onConfirm = { newName ->
                pendingRenameTag = null
                onRenameTag(tag, newName)
            },
            onDismiss = { pendingRenameTag = null },
        )
    }

    pendingDeleteTag?.let { tag ->
        ConfirmDialog(
            title = stringResource(R.string.tag_delete_title),
            message = stringResource(R.string.tag_delete_confirm, tag),
            confirmLabel = stringResource(R.string.tag_delete),
            onConfirm = {
                pendingDeleteTag = null
                onDeleteTag(tag)
            },
            onDismiss = { pendingDeleteTag = null },
        )
    }

    movingNote?.let { note ->
        LibraryPickerDialog(
            title = stringResource(R.string.note_move_library),
            currentId = note.libraryId,
            libraries = state.libraries,
            counts = state.libraryCounts,
            palette = palette,
            onSelect = { id ->
                movingNoteId = null
                onMoveNoteToLibrary(note, id)
            },
            onCreate = { name ->
                movingNoteId = null
                onMoveNoteToNewLibrary(note, name)
            },
            onDismiss = { movingNoteId = null },
        )
    }

    pendingRenameLibrary?.let { library ->
        LibraryNameDialog(
            title = stringResource(R.string.library_rename_title),
            initial = library.name,
            confirmLabel = stringResource(R.string.library_rename_confirm),
            palette = palette,
            isDuplicate = { candidate ->
                LibraryRules.isDuplicate(candidate, state.libraries, excludeId = library.id)
            },
            onConfirm = { newName ->
                pendingRenameLibraryId = null
                onRenameLibrary(library.id, newName)
            },
            onDismiss = { pendingRenameLibraryId = null },
        )
    }

    pendingDelete?.let { note ->
        DeleteNoteDialog(
            onConfirm = {
                pendingDeleteId = null
                onMoveToTrash(note)
            },
            onDismiss = { pendingDeleteId = null },
        )
    }

    pendingDeleteLibrary?.let { library ->
        ConfirmDialog(
            title = stringResource(R.string.library_delete_title),
            message = stringResource(
                R.string.library_delete_confirm,
                library.name,
                state.libraryCounts[library.id] ?: 0,
            ),
            confirmLabel = stringResource(R.string.library_delete),
            onConfirm = {
                pendingDeleteLibraryId = null
                onDeleteLibrary(library.id)
            },
            onDismiss = { pendingDeleteLibraryId = null },
        )
    }

    if (showBatchTrashDialog) {
        ConfirmDialog(
            title = stringResource(R.string.selection_trash_dialog_title, selectedIds.size),
            message = stringResource(R.string.delete_dialog_message),
            confirmLabel = stringResource(R.string.delete_dialog_confirm),
            onConfirm = {
                val ids = selectedIds.toList()
                showBatchTrashDialog = false
                selectedIds = emptySet()
                onBatchMoveToTrash(ids)
            },
            onDismiss = { showBatchTrashDialog = false },
        )
    }

    if (showBatchLibraryDialog) {
        LibraryPickerDialog(
            title = stringResource(R.string.selection_move_library_title, selectedIds.size),
            currentId = -1L,
            libraries = state.libraries,
            counts = state.libraryCounts,
            palette = palette,
            onSelect = { id ->
                val ids = selectedIds.toList()
                showBatchLibraryDialog = false
                selectedIds = emptySet()
                onBatchMoveToLibrary(ids, id)
            },
            onCreate = { name ->
                val ids = selectedIds.toList()
                showBatchLibraryDialog = false
                selectedIds = emptySet()
                onBatchMoveToNewLibrary(ids, name)
            },
            onDismiss = { showBatchLibraryDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeHeader(
    state: HomeUiState,
    palette: NotesPalette,
    onQueryChange: (String) -> Unit,
    recentSearches: List<String>,
    onSearchSubmitted: (String) -> Unit,
    onRecentSearchSelected: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onFilterClick: () -> Unit,
    onLayoutToggle: () -> Unit,
    menuOpen: Boolean,
    onMenuToggle: () -> Unit,
    onDismissMenu: () -> Unit,
    menuContent: @Composable () -> Unit,
    onTagSelected: (String?) -> Unit,
    onLibrarySelected: (Long?) -> Unit,
    onManageLibraries: () -> Unit,
    onTogglePinnedFilter: () -> Unit,
    onTimeFilterSelected: (NoteTimeFilter) -> Unit,
    onClearFilters: () -> Unit,
) {
    val density = LocalDensity.current
    val menuOffsetY = with(density) { 44.dp.roundToPx() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.headlineLarge,
                color = palette.text,
            )
            Spacer(Modifier.weight(1f))
            HeaderIconButton(
                icon = AppIconKind.Filter,
                description = stringResource(R.string.filter),
                tint = if (state.filterCount > 0) palette.accent else palette.text,
                badge = state.filterCount,
                palette = palette,
                onClick = onFilterClick,
            )
            HeaderIconButton(
                icon = if (state.layout == HomeLayout.LIST) AppIconKind.Grid else AppIconKind.ListView,
                description = stringResource(
                    if (state.layout == HomeLayout.LIST) R.string.view_toggle_grid else R.string.view_toggle_list,
                ),
                tint = palette.text,
                palette = palette,
                onClick = onLayoutToggle,
            )
            Box {
                HeaderIconButton(
                    icon = AppIconKind.More,
                    description = stringResource(R.string.home_menu),
                    tint = palette.text,
                    palette = palette,
                    onClick = onMenuToggle,
                )
                if (menuOpen) {
                    Popup(
                        alignment = Alignment.TopEnd,
                        offset = IntOffset(0, menuOffsetY),
                        onDismissRequest = onDismissMenu,
                        properties = PopupProperties(focusable = true),
                    ) {
                        PopupMenuSurface(modifier = Modifier.width(206.dp)) {
                            menuContent()
                        }
                    }
                }
            }
        }

        SearchField(
            query = state.query,
            recentSearches = recentSearches,
            palette = palette,
            onQueryChange = onQueryChange,
            onSearchSubmitted = onSearchSubmitted,
            onRecentSearchSelected = onRecentSearchSelected,
            onRemoveRecentSearch = onRemoveRecentSearch,
            onClearSearchHistory = onClearSearchHistory,
        )

        LibraryStrip(
            state = state,
            palette = palette,
            onLibrarySelected = onLibrarySelected,
            onManageLibraries = onManageLibraries,
        )

        if (state.filterCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.selectedTag?.let { tag ->
                    FilterPill(
                        text = tag,
                        selected = true,
                        onClick = { onTagSelected(null) },
                    )
                }
                if (state.onlyPinned) {
                    FilterPill(
                        text = stringResource(R.string.filter_pinned_only),
                        selected = true,
                        onClick = onTogglePinnedFilter,
                    )
                }
                if (state.timeFilter != NoteTimeFilter.ALL) {
                    FilterPill(
                        text = stringResource(timeFilterLabel(state.timeFilter)),
                        selected = true,
                        onClick = { onTimeFilterSelected(NoteTimeFilter.ALL) },
                    )
                }
                FilterPill(
                    text = stringResource(R.string.filter_reset),
                    selected = false,
                    onClick = onClearFilters,
                )
            }
        }
    }
}

@Composable
private fun LibraryStrip(
    state: HomeUiState,
    palette: NotesPalette,
    onLibrarySelected: (Long?) -> Unit,
    onManageLibraries: () -> Unit,
) {
    val manageLabel = stringResource(
        if (state.libraries.isEmpty()) R.string.library_new_title else R.string.library_manage,
    )
    val manageDescription = stringResource(R.string.filter_manage_library)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterPill(
            text = stringResource(R.string.library_pill_all, state.activeCount),
            selected = state.selectedLibraryId == null,
            onClick = { onLibrarySelected(null) },
        )
        state.libraries.forEach { library ->
            FilterPill(
                text = stringResource(
                    R.string.library_pill_count,
                    library.name,
                    state.libraryCounts[library.id] ?: 0,
                ),
                selected = state.selectedLibraryId == library.id,
                onClick = { onLibrarySelected(library.id) },
            )
        }
        Surface(
            modifier = Modifier
                .clip(ZenKitShapes.Pill)
                .pressable(scaleDown = 0.94f, onClick = onManageLibraries)
                .semantics { contentDescription = manageDescription },
            shape = ZenKitShapes.Pill,
            color = Color.Transparent,
            border = BorderStroke(1.dp, palette.hairline),
            contentColor = palette.body,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    kind = AppIconKind.Library,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = palette.muted,
                    strokeWidth = 1.8.dp,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = manageLabel,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: AppIconKind,
    description: String,
    tint: Color,
    palette: NotesPalette,
    onClick: () -> Unit,
    badge: Int = 0,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .pressable(scaleDown = 0.88f, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = icon,
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = tint,
            strokeWidth = 1.9.dp,
        )
        if (badge > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 5.dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badge.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = palette.onAccent,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchField(
    query: String,
    recentSearches: List<String>,
    palette: NotesPalette,
    onQueryChange: (String) -> Unit,
    onSearchSubmitted: (String) -> Unit,
    onRecentSearchSelected: (String) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
) {
    val clearLabel = stringResource(R.string.search_clear)
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    // Keep the cursor / selection across configuration changes; the query itself lives in the
    // ViewModel, but a plain String field would reset the cursor to the end on restore.
    var value by rememberSaveable(stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue(query, selection = TextRange(query.length)))
    }
    LaunchedEffect(query) {
        if (value.text != query) {
            value = value.copy(text = query, selection = TextRange(query.length))
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Surface(
                shape = ZenKitShapes.Pill,
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(
                        kind = AppIconKind.Search,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = palette.muted,
                        strokeWidth = 1.9.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    val style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
                    BasicTextField(
                        value = value,
                        onValueChange = { raw ->
                            val limited = NoteSearch.limitQuery(raw.text)
                            val next = if (limited != raw.text) {
                                raw.copy(
                                    text = limited,
                                    selection = TextRange(
                                        raw.selection.start.coerceAtMost(limited.length),
                                        raw.selection.end.coerceAtMost(limited.length),
                                    ),
                                )
                            } else {
                                raw
                            }
                            value = next
                            onQueryChange(next.text)
                        },
                        modifier = Modifier.weight(1f),
                        textStyle = style,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                onSearchSubmitted(value.text)
                                focusManager.clearFocus()
                            },
                        ),
                        interactionSource = interactionSource,
                        cursorBrush = SolidColor(palette.accent),
                        decorationBox = { inner ->
                            Box {
                                if (query.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.search_placeholder),
                                        style = style.copy(color = palette.muted),
                                        maxLines = 1,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable {
                                    value = TextFieldValue("", selection = TextRange(0))
                                    onQueryChange("")
                                }
                                .semantics { contentDescription = clearLabel },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                kind = AppIconKind.Close,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = palette.muted,
                                strokeWidth = 1.8.dp,
                            )
                        }
                    }
                }
            }
        }
        if (focused && query.isEmpty() && recentSearches.isNotEmpty()) {
            RecentSearches(
                recentSearches = recentSearches,
                palette = palette,
                onSelect = onRecentSearchSelected,
                onRemove = onRemoveRecentSearch,
                onClear = onClearSearchHistory,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentSearches(
    recentSearches: List<String>,
    palette: NotesPalette,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    val removeLabel = stringResource(R.string.search_recent_remove, "%s")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.search_recent_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Text(
                text = stringResource(R.string.search_recent_clear),
                modifier = Modifier
                    .clip(ZenKitShapes.Pill)
                    .clickable(onClick = onClear)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
            )
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            recentSearches.forEach { item ->
                Surface(
                    shape = ZenKitShapes.Pill,
                    color = palette.surfaceAlt,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(ZenKitShapes.Pill)
                            .clickable { onSelect(item) }
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item,
                            modifier = Modifier.widthIn(max = 180.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .clickable { onRemove(item) }
                                .semantics { contentDescription = removeLabel.format(item) },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                kind = AppIconKind.Close,
                                contentDescription = null,
                                modifier = Modifier.size(10.dp),
                                tint = palette.muted,
                                strokeWidth = 1.8.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    state: HomeUiState,
    palette: NotesPalette,
    onSortSelected: (NoteSort) -> Unit,
) {
    val library = state.selectedLibrary
    val title = when {
        state.query.isNotBlank() -> stringResource(R.string.section_search_results)
        state.selectedTag != null -> stringResource(R.string.section_tag_notes, state.selectedTag)
        library != null -> stringResource(R.string.section_library_notes, library.name)
        else -> stringResource(R.string.section_all_notes)
    }
    val pinnedCount = state.pinnedCount
    val countText = if (pinnedCount > 0) {
        stringResource(R.string.section_count_pinned, state.totalCount, pinnedCount)
    } else {
        stringResource(R.string.section_count, state.totalCount)
    }
    val density = LocalDensity.current
    val offsetY = with(density) { 30.dp.roundToPx() }
    val sortLabel = stringResource(R.string.sort)
    var sortOpen by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, end = 0.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = countText,
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
        )
        Box {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable { sortOpen = !sortOpen }
                    .semantics { contentDescription = sortLabel },
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = if (state.sort == NoteSort.UPDATED) palette.muted else palette.accent,
                    strokeWidth = 1.8.dp,
                )
            }
            if (sortOpen) {
                Popup(
                    alignment = Alignment.TopEnd,
                    offset = IntOffset(0, offsetY),
                    onDismissRequest = { sortOpen = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    PopupMenuSurface(modifier = Modifier.width(160.dp)) {
                        SortMenuItem(
                            text = stringResource(R.string.sort_updated),
                            selected = state.sort == NoteSort.UPDATED,
                            palette = palette,
                            onClick = {
                                sortOpen = false
                                onSortSelected(NoteSort.UPDATED)
                            },
                        )
                        SortMenuItem(
                            text = stringResource(R.string.sort_created),
                            selected = state.sort == NoteSort.CREATED,
                            palette = palette,
                            onClick = {
                                sortOpen = false
                                onSortSelected(NoteSort.CREATED)
                            },
                        )
                        SortMenuItem(
                            text = stringResource(R.string.sort_title),
                            selected = state.sort == NoteSort.TITLE,
                            palette = palette,
                            onClick = {
                                sortOpen = false
                                onSortSelected(NoteSort.TITLE)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SortMenuItem(
    text: String,
    selected: Boolean,
    palette: NotesPalette,
    onClick: () -> Unit,
) {
    PopupMenuItem(
        text = text,
        icon = if (selected) AppIconKind.Check else null,
        tint = if (selected) palette.accent else palette.text,
        onClick = onClick,
    )
}

@Composable
private fun NewNoteFab(label: String, palette: NotesPalette, onClick: () -> Unit) {
    Surface(
        shape = ZenKitShapes.Pill,
        color = palette.accent,
        contentColor = palette.onAccent,
        shadowElevation = 8.dp,
        modifier = Modifier
            .clip(ZenKitShapes.Pill)
            .pressable(scaleDown = 0.95f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = AppIconKind.Plus,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = palette.onAccent,
                strokeWidth = 2.2.dp,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun NoteCardMenu(
    note: Note,
    palette: NotesPalette,
    menuOpen: Boolean,
    onToggleMenu: () -> Unit,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToLibrary: () -> Unit,
    onRemoveFromLibrary: () -> Unit,
    onArchive: () -> Unit,
    onMoveToTrash: () -> Unit,
    onSelect: () -> Unit,
) {
    val density = LocalDensity.current
    val offsetY = with(density) { 30.dp.roundToPx() }
    val moreLabel = stringResource(R.string.note_more)
    Box {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleMenu)
                .semantics { contentDescription = moreLabel },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = AppIconKind.More,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = palette.muted,
                strokeWidth = 1.9.dp,
            )
        }
        if (menuOpen) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, offsetY),
                onDismissRequest = onDismiss,
                properties = PopupProperties(focusable = true),
            ) {
                PopupMenuSurface(modifier = Modifier.width(178.dp)) {
                    PopupMenuItem(
                        text = stringResource(R.string.note_select),
                        icon = AppIconKind.Check,
                        tint = palette.text,
                        onClick = {
                            onDismiss()
                            onSelect()
                        },
                    )
                    PopupMenuItem(
                        text = stringResource(if (note.pinned) R.string.note_unpin else R.string.note_pin),
                        icon = if (note.pinned) AppIconKind.PinFilled else AppIconKind.Pin,
                        tint = palette.text,
                        onClick = {
                            onDismiss()
                            onTogglePin()
                        },
                    )
                    PopupMenuItem(
                        text = stringResource(R.string.note_move_library),
                        icon = AppIconKind.Library,
                        tint = palette.text,
                        onClick = {
                            onDismiss()
                            onMoveToLibrary()
                        },
                    )
                    if (note.libraryId != null) {
                        PopupMenuItem(
                            text = stringResource(R.string.note_remove_library),
                            icon = AppIconKind.Close,
                            tint = palette.text,
                            onClick = {
                                onDismiss()
                                onRemoveFromLibrary()
                            },
                        )
                    }
                    PopupMenuItem(
                        text = stringResource(R.string.note_archive),
                        icon = AppIconKind.Archive,
                        tint = palette.text,
                        onClick = {
                            onDismiss()
                            onArchive()
                        },
                    )
                    PopupMenuItem(
                        text = stringResource(R.string.note_move_trash),
                        icon = AppIconKind.Trash,
                        tint = palette.danger,
                        onClick = {
                            onDismiss()
                            onMoveToTrash()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryBadge(
    name: String,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 118.dp,
) {
    val palette = LocalNotesPalette.current
    Surface(
        modifier = modifier.widthIn(max = maxWidth),
        shape = ZenKitShapes.Pill,
        color = palette.surfaceAlt,
        contentColor = palette.body,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = AppIconKind.Library,
                contentDescription = null,
                modifier = Modifier.size(10.dp),
                tint = palette.muted,
                strokeWidth = 1.8.dp,
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListNoteCard(
    modifier: Modifier = Modifier,
    note: Note,
    libraryName: String?,
    palette: NotesPalette,
    nowMillis: Long,
    zone: ZoneId,
    query: String,
    selectionMode: Boolean,
    selected: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToLibrary: () -> Unit,
    onRemoveFromLibrary: () -> Unit,
    onArchive: () -> Unit,
    onMoveToTrash: () -> Unit,
) {
    var menuOpen by remember(note.id) { mutableStateOf(false) }
    val displayTitle = NoteText.displayTitle(note.title, note.blocks)
    val title = displayTitle.ifBlank { stringResource(R.string.note_untitled) }
    val highlight = remember(note, query) { NoteHighlighter.highlight(note, query) }
    val preview = highlight.snippet ?: NoteText.preview(note.title, note.blocks)
    val previewRanges = if (highlight.snippet != null) highlight.snippetRanges else emptyList()
    val openLabel = stringResource(R.string.note_open, title)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(NotesShapes.Panel)
            .pressable(scaleDown = 0.98f, onClick = onOpen, onLongClick = onLongPress)
            .semantics { contentDescription = openLabel },
        shape = NotesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) palette.accent else palette.hairline,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 15.dp, end = 6.dp, top = 11.dp, bottom = 12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.pinned) {
                        AppIcon(
                            kind = AppIconKind.PinFilled,
                            contentDescription = stringResource(R.string.note_pinned_desc),
                            modifier = Modifier.size(12.dp),
                            tint = palette.accent,
                            strokeWidth = 1.8.dp,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = highlightedText(title, highlight.titleRanges, palette.accent),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (preview.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = highlightedText(preview, previewRanges, palette.accent),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                // Wrap instead of clipping when a long library name and tags share the footer.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = noteTimeText(note.updatedAt, nowMillis, zone),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                    note.tags.take(2).forEach { tag ->
                        TagPill(text = tag, highlighted = highlight.isTagMatched(tag))
                    }
                    if (libraryName != null) {
                        LibraryBadge(name = libraryName)
                    }
                }
            }
            if (selectionMode) {
                Box(
                    modifier = Modifier.size(30.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SelectionCheck(selected = selected, palette = palette)
                }
            } else {
                NoteCardMenu(
                    note = note,
                    palette = palette,
                    menuOpen = menuOpen,
                    onToggleMenu = { menuOpen = !menuOpen },
                    onDismiss = { menuOpen = false },
                    onTogglePin = onTogglePin,
                    onMoveToLibrary = onMoveToLibrary,
                    onRemoveFromLibrary = onRemoveFromLibrary,
                    onArchive = onArchive,
                    onMoveToTrash = onMoveToTrash,
                    onSelect = onLongPress,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GridNoteCard(
    modifier: Modifier = Modifier,
    note: Note,
    libraryName: String?,
    palette: NotesPalette,
    nowMillis: Long,
    zone: ZoneId,
    imageStore: ImageStore,
    query: String,
    selectionMode: Boolean,
    selected: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToLibrary: () -> Unit,
    onRemoveFromLibrary: () -> Unit,
    onArchive: () -> Unit,
    onMoveToTrash: () -> Unit,
) {
    var menuOpen by remember(note.id) { mutableStateOf(false) }
    val displayTitle = NoteText.displayTitle(note.title, note.blocks)
    val title = displayTitle.ifBlank { stringResource(R.string.note_untitled) }
    val highlight = remember(note, query) { NoteHighlighter.highlight(note, query) }
    val preview = highlight.snippet ?: NoteText.preview(note.title, note.blocks)
    val previewRanges = if (highlight.snippet != null) highlight.snippetRanges else emptyList()
    val thumbName = remember(note.blocks) { Blocks.firstImage(note.blocks) }
    val openLabel = stringResource(R.string.note_open, title)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(NotesShapes.Panel)
            .pressable(scaleDown = 0.98f, onClick = onOpen, onLongClick = onLongPress)
            .semantics { contentDescription = openLabel },
        shape = NotesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) palette.accent else palette.hairline,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (thumbName != null) {
                NoteThumbnail(name = thumbName, imageStore = imageStore, palette = palette)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 11.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = highlightedText(title, highlight.titleRanges, palette.accent),
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 2.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selectionMode) {
                        Box(
                            modifier = Modifier.size(30.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SelectionCheck(selected = selected, palette = palette)
                        }
                    } else {
                        NoteCardMenu(
                            note = note,
                            palette = palette,
                            menuOpen = menuOpen,
                            onToggleMenu = { menuOpen = !menuOpen },
                            onDismiss = { menuOpen = false },
                            onTogglePin = onTogglePin,
                            onMoveToLibrary = onMoveToLibrary,
                            onRemoveFromLibrary = onRemoveFromLibrary,
                            onArchive = onArchive,
                            onMoveToTrash = onMoveToTrash,
                            onSelect = onLongPress,
                        )
                    }
                }
                if (preview.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = highlightedText(preview, previewRanges, palette.accent),
                        modifier = Modifier.padding(end = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (note.pinned) {
                        AppIcon(
                            kind = AppIconKind.PinFilled,
                            contentDescription = stringResource(R.string.note_pinned_desc),
                            modifier = Modifier.size(11.dp),
                            tint = palette.accent,
                            strokeWidth = 1.8.dp,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = noteTimeText(note.updatedAt, nowMillis, zone),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        maxLines = 1,
                    )
                }
                if (note.tags.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    // Two-column cards are narrow: let tags wrap and ellipsize instead of overflowing.
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        note.tags.take(2).forEach { tag ->
                            TagPill(text = tag, highlighted = highlight.isTagMatched(tag))
                        }
                    }
                }
                if (libraryName != null) {
                    Spacer(Modifier.height(6.dp))
                    LibraryBadge(name = libraryName, modifier = Modifier.padding(end = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun NoteThumbnail(name: String, imageStore: ImageStore, palette: NotesPalette) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, name) {
        value = withContext(Dispatchers.IO) {
            runCatching { imageStore.loadBitmap(name, maxSide = 400)?.asImageBitmap() }.getOrNull()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .background(palette.surfaceAlt),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            AppIcon(
                kind = AppIconKind.Image,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = palette.muted.copy(alpha = 0.6f),
                strokeWidth = 1.8.dp,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(
    state: HomeUiState,
    palette: NotesPalette,
    onSelectLibrary: (Long?) -> Unit,
    onManageLibraries: () -> Unit,
    onManageTags: () -> Unit,
    onTagSelected: (String?) -> Unit,
    onTogglePinnedFilter: () -> Unit,
    onTimeFilterSelected: (NoteTimeFilter) -> Unit,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit,
) {
    NotesSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.filter_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClearFilters) {
                    Text(
                        text = stringResource(R.string.filter_reset),
                        color = palette.muted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.filter_library),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
                TextButton(onClick = onManageLibraries) {
                    Text(
                        text = stringResource(R.string.filter_manage_library),
                        color = palette.accent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterPill(
                    text = stringResource(R.string.library_pill_all, state.activeCount),
                    selected = state.selectedLibraryId == null,
                    onClick = { onSelectLibrary(null) },
                )
                state.libraries.forEach { library ->
                    FilterPill(
                        text = stringResource(
                            R.string.library_pill_count,
                            library.name,
                            state.libraryCounts[library.id] ?: 0,
                        ),
                        selected = state.selectedLibraryId == library.id,
                        onClick = { onSelectLibrary(library.id) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.filter_tag),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
                if (state.allTags.isNotEmpty()) {
                    TextButton(onClick = onManageTags) {
                        Text(
                            text = stringResource(R.string.filter_manage_tag),
                            color = palette.accent,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (state.allTags.isEmpty()) {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterPill(
                        text = stringResource(R.string.tag_all),
                        selected = state.selectedTag == null,
                        onClick = { onTagSelected(null) },
                    )
                    state.allTags.forEach { tag ->
                        FilterPill(
                            text = tag,
                            selected = state.selectedTag == tag,
                            onClick = { onTagSelected(tag) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.filter_time),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NoteTimeFilter.entries.forEach { filter ->
                    FilterPill(
                        text = stringResource(timeFilterLabel(filter)),
                        selected = state.timeFilter == filter,
                        onClick = { onTimeFilterSelected(filter) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.filter_pinned_only),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                    modifier = Modifier.weight(1f),
                )
                FilterPill(
                    text = stringResource(if (state.onlyPinned) R.string.filter_enabled else R.string.filter_disabled),
                    selected = state.onlyPinned,
                    onClick = onTogglePinnedFilter,
                )
            }
            Spacer(Modifier.height(16.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(scaleDown = 0.97f, onClick = onDismiss),
                shape = ZenKitShapes.Pill,
                color = palette.accent,
                contentColor = palette.onAccent,
            ) {
                Text(
                    text = stringResource(R.string.filter_done),
                    modifier = Modifier.padding(vertical = 12.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun timeFilterLabel(filter: NoteTimeFilter): Int = when (filter) {
    NoteTimeFilter.ALL -> R.string.time_filter_all
    NoteTimeFilter.TODAY -> R.string.time_filter_today
    NoteTimeFilter.LAST_7_DAYS -> R.string.time_filter_7d
    NoteTimeFilter.LAST_30_DAYS -> R.string.time_filter_30d
}

/** Paints the matched ranges of a search result in the accent color, keeping the text unchanged. */
private fun highlightedText(text: String, ranges: List<IntRange>, accent: Color): AnnotatedString {
    if (ranges.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        ranges.forEach { range ->
            val start = range.first.coerceIn(0, text.length)
            val end = (range.last + 1).coerceIn(start, text.length)
            if (end > start) {
                addStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold), start, end)
            }
        }
    }
}

@Composable
private fun LibrarySheet(
    libraries: List<Library>,
    counts: Map<Long, Int>,
    selectedLibraryId: Long?,
    palette: NotesPalette,
    onCreate: (String) -> Unit,
    onSelect: (Long) -> Unit,
    onRename: (Library) -> Unit,
    onRequestDelete: (Library) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue("", selection = TextRange(0)))
    }
    var createError by rememberSaveable { mutableStateOf("") }
    val renameLabel = stringResource(R.string.library_rename_action, "%s")
    val libraryDeleteLabel = stringResource(R.string.library_delete_action, "%s")
    val enterLabel = stringResource(R.string.library_enter, "%s")
    NotesSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Text(
                text = stringResource(R.string.menu_manage_library),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
                BasicTextField(
                    value = name,
                    onValueChange = { raw ->
                        val limited = LibraryRules.limitInput(raw.text)
                        name = if (limited != raw.text) {
                            raw.copy(
                                text = limited,
                                selection = TextRange(
                                    raw.selection.start.coerceAtMost(limited.length),
                                    raw.selection.end.coerceAtMost(limited.length),
                                ),
                            )
                        } else {
                            raw
                        }
                        createError = ""
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clip(NotesShapes.Control)
                        .background(palette.surfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    textStyle = style,
                    singleLine = true,
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        Box {
                            if (name.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.library_name_hint),
                                    style = style.copy(color = palette.muted.copy(alpha = 0.7f)),
                                    maxLines = 1,
                                )
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .clip(ZenKitShapes.Pill)
                        .pressable(enabled = name.text.isNotBlank()) {
                            val clean = LibraryRules.clean(name.text)
                            if (clean.isNotEmpty()) {
                                if (LibraryRules.isDuplicate(clean, libraries)) {
                                    createError = clean
                                } else {
                                    onCreate(clean)
                                    name = TextFieldValue("", selection = TextRange(0))
                                    createError = ""
                                }
                            }
                        },
                    shape = ZenKitShapes.Pill,
                    color = if (name.text.isNotBlank()) palette.accent else palette.surfaceAlt,
                    contentColor = if (name.text.isNotBlank()) palette.onAccent else palette.muted,
                ) {
                    Text(
                        text = stringResource(R.string.library_create),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            if (createError.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.library_exists, createError),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.danger,
                )
            }
            Spacer(Modifier.height(14.dp))
            if (libraries.isEmpty()) {
                Text(
                    text = stringResource(R.string.library_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    libraries.forEach { library ->
                        val selected = library.id == selectedLibraryId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(NotesShapes.Control)
                                .pressable(scaleDown = 0.98f) { onSelect(library.id) }
                                .semantics { contentDescription = enterLabel.format(library.name) },
                            shape = NotesShapes.Control,
                            color = if (selected) palette.accentSoft else palette.surfaceAlt,
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(
                                    kind = AppIconKind.Library,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (selected) palette.onAccentSoft else palette.accent,
                                    strokeWidth = 1.9.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = library.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (selected) palette.onAccentSoft else palette.text,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(R.string.library_note_count, counts[library.id] ?: 0),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) palette.onAccentSoft else palette.muted,
                                        maxLines = 1,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .pressable(scaleDown = 0.88f) { onRename(library) }
                                        .semantics {
                                            contentDescription = renameLabel.format(library.name)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppIcon(
                                        kind = AppIconKind.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = if (selected) palette.onAccentSoft else palette.body,
                                        strokeWidth = 1.9.dp,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .pressable(scaleDown = 0.88f) { onRequestDelete(library) }
                                        .semantics {
                                            contentDescription = libraryDeleteLabel.format(library.name)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppIcon(
                                        kind = AppIconKind.Trash,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = palette.danger,
                                        strokeWidth = 1.9.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagSheet(
    tags: List<String>,
    palette: NotesPalette,
    onRename: (String) -> Unit,
    onRequestDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val renameLabel = stringResource(R.string.tag_rename_action, "%s")
    val deleteLabel = stringResource(R.string.tag_delete_action, "%s")
    NotesSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Text(
                text = stringResource(R.string.tag_manage),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.tag_manage_desc),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(12.dp))
            if (tags.isEmpty()) {
                Text(
                    text = stringResource(R.string.tag_manage_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    tags.forEach { tag ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = NotesShapes.Control,
                            color = palette.surfaceAlt,
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(
                                    kind = AppIconKind.Tag,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = palette.accent,
                                    strokeWidth = 1.9.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = tag,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.text,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .pressable(scaleDown = 0.88f) { onRename(tag) }
                                        .semantics { contentDescription = renameLabel.format(tag) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppIcon(
                                        kind = AppIconKind.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = palette.body,
                                        strokeWidth = 1.9.dp,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .pressable(scaleDown = 0.88f) { onRequestDelete(tag) }
                                        .semantics { contentDescription = deleteLabel.format(tag) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppIcon(
                                        kind = AppIconKind.Trash,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = palette.danger,
                                        strokeWidth = 1.9.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagNameDialog(
    initial: String,
    palette: NotesPalette,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable(initial, stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
    val clean = TagParser.parse(value.text).firstOrNull()
    val canConfirm = clean != null && clean != initial
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = NotesShapes.Panel,
        title = {
            Text(
                text = stringResource(R.string.tag_rename_title),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
        },
        text = {
            Surface(
                shape = NotesShapes.Control,
                color = palette.surfaceAlt,
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = { raw ->
                        val limited = TextUtil.takeCodePoints(
                            raw.text.replace("\n", " "),
                            TagParser.MAX_TAG_LENGTH + 1,
                        )
                        value = if (limited != raw.text) {
                            raw.copy(
                                text = limited,
                                selection = TextRange(
                                    raw.selection.start.coerceAtMost(limited.length),
                                    raw.selection.end.coerceAtMost(limited.length),
                                ),
                            )
                        } else {
                            raw
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    textStyle = style,
                    singleLine = true,
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        Box {
                            if (value.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.tag_name_hint),
                                    style = style.copy(color = palette.muted.copy(alpha = 0.7f)),
                                    maxLines = 1,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (canConfirm) clean?.let(onConfirm) },
                enabled = canConfirm,
            ) {
                Text(
                    text = stringResource(R.string.tag_rename_confirm),
                    color = if (canConfirm) palette.accent else palette.muted.copy(alpha = 0.5f),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.delete_dialog_cancel),
                    color = palette.body,
                )
            }
        },
    )
}
