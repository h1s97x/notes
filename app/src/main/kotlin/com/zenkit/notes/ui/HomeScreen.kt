package com.zenkit.notes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.zenkit.notes.R
import com.zenkit.notes.data.ImageStore
import com.zenkit.notes.domain.Blocks
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.ui.components.AppIcon
import com.zenkit.notes.ui.components.AppIconKind
import com.zenkit.notes.ui.components.DeleteNoteDialog
import com.zenkit.notes.ui.components.EmptyState
import com.zenkit.notes.ui.components.FilterPill
import com.zenkit.notes.ui.components.NotesLoading
import com.zenkit.notes.ui.components.PopupMenuItem
import com.zenkit.notes.ui.components.PopupMenuSurface
import com.zenkit.notes.ui.components.TagPill
import com.zenkit.notes.ui.components.noteTimeText
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesPalette
import com.zenkit.notes.ui.theme.NotesShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    snackbarHostState: SnackbarHostState,
    imageStore: ImageStore,
    onQueryChange: (String) -> Unit,
    onTagSelected: (String?) -> Unit,
    onLibrarySelected: (Long?) -> Unit,
    onTogglePinnedFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onLayoutToggle: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onNewNote: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onMoveToTrash: (Note) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCreateLibrary: (String) -> Unit,
    onDeleteLibrary: (Long) -> Unit,
) {
    val palette = LocalNotesPalette.current
    val zone = remember { ZoneId.systemDefault() }
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }
    var showMenu by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showLibrarySheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Note?>(null) }
    var pendingDeleteLibrary by remember { mutableStateOf<Library?>(null) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        topBar = {
            HomeHeader(
                state = state,
                palette = palette,
                onQueryChange = onQueryChange,
                onFilterClick = { showFilterSheet = true },
                onLayoutToggle = onLayoutToggle,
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
                onTogglePinnedFilter = onTogglePinnedFilter,
                onClearFilters = onClearFilters,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            NewNoteFab(label = stringResource(R.string.new_note), palette = palette, onClick = onNewNote)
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

            state.visibleNotes.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentAlignment = Alignment.Center,
            ) {
                if (state.notes.isEmpty() && !state.isFiltering) {
                    EmptyState(
                        title = stringResource(R.string.empty_title),
                        description = stringResource(R.string.empty_desc),
                    )
                } else {
                    EmptyState(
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
                        SectionHeader(state = state, palette = palette)
                    }
                    items(items = state.visibleNotes, key = { it.id }) { note ->
                        if (gridLayout) {
                            GridNoteCard(
                                note = note,
                                palette = palette,
                                nowMillis = nowMillis,
                                zone = zone,
                                imageStore = imageStore,
                                onOpen = { onOpenNote(note.id) },
                                onTogglePin = { onTogglePin(note) },
                                onMoveToTrash = { pendingDelete = note },
                            )
                        } else {
                            ListNoteCard(
                                note = note,
                                palette = palette,
                                nowMillis = nowMillis,
                                zone = zone,
                                onOpen = { onOpenNote(note.id) },
                                onTogglePin = { onTogglePin(note) },
                                onMoveToTrash = { pendingDelete = note },
                            )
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
            onLibrarySelected = onLibrarySelected,
            onTagSelected = onTagSelected,
            onTogglePinnedFilter = onTogglePinnedFilter,
            onClearFilters = onClearFilters,
            onDismiss = { showFilterSheet = false },
        )
    }

    if (showLibrarySheet) {
        LibrarySheet(
            libraries = state.libraries,
            palette = palette,
            onCreate = onCreateLibrary,
            onRequestDelete = { pendingDeleteLibrary = it },
            onDismiss = { showLibrarySheet = false },
        )
    }

    pendingDelete?.let { note ->
        DeleteNoteDialog(
            onConfirm = {
                pendingDelete = null
                onMoveToTrash(note)
            },
            onDismiss = { pendingDelete = null },
        )
    }

    pendingDeleteLibrary?.let { library ->
        AlertDialog(
            onDismissRequest = { pendingDeleteLibrary = null },
            containerColor = palette.surface,
            shape = NotesShapes.Panel,
            title = {
                Text(
                    text = stringResource(R.string.library_delete),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.library_delete_confirm, library.name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.body,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteLibrary = null
                        onDeleteLibrary(library.id)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.library_delete),
                        color = palette.danger,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteLibrary = null }) {
                    Text(text = stringResource(R.string.delete_dialog_cancel), color = palette.body)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeHeader(
    state: HomeUiState,
    palette: NotesPalette,
    onQueryChange: (String) -> Unit,
    onFilterClick: () -> Unit,
    onLayoutToggle: () -> Unit,
    menuOpen: Boolean,
    onMenuToggle: () -> Unit,
    onDismissMenu: () -> Unit,
    menuContent: @Composable () -> Unit,
    onTagSelected: (String?) -> Unit,
    onLibrarySelected: (Long?) -> Unit,
    onTogglePinnedFilter: () -> Unit,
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
            palette = palette,
            onQueryChange = onQueryChange,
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
                state.selectedLibrary?.let { library ->
                    FilterPill(
                        text = library.name,
                        selected = true,
                        onClick = { onLibrarySelected(library.id) },
                    )
                }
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
            .clickable(onClick = onClick)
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

@Composable
private fun SearchField(
    query: String,
    palette: NotesPalette,
    onQueryChange: (String) -> Unit,
) {
    val clearLabel = stringResource(R.string.search_clear)
    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Surface(
            shape = NotesShapes.Pill,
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
                    value = query,
                    onValueChange = { onQueryChange(it.replace("\n", " ").take(60)) },
                    modifier = Modifier.weight(1f),
                    textStyle = style,
                    singleLine = true,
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
                            .clickable { onQueryChange("") }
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
}

@Composable
private fun SectionHeader(state: HomeUiState, palette: NotesPalette) {
    val library = state.selectedLibrary
    val title = when {
        state.query.isNotBlank() -> stringResource(R.string.section_search_results)
        state.selectedTag != null -> stringResource(R.string.section_tag_notes, state.selectedTag)
        library != null -> stringResource(R.string.section_library_notes, library.name)
        else -> stringResource(R.string.section_all_notes)
    }
    val pinnedCount = state.visibleNotes.count { it.pinned }
    val countText = if (pinnedCount > 0) {
        stringResource(R.string.section_count_pinned, state.visibleNotes.size, pinnedCount)
    } else {
        stringResource(R.string.section_count, state.visibleNotes.size)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.Bottom,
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
    }
}

@Composable
private fun NewNoteFab(label: String, palette: NotesPalette, onClick: () -> Unit) {
    Surface(
        shape = NotesShapes.Pill,
        color = palette.accent,
        contentColor = palette.onAccent,
        shadowElevation = 8.dp,
        modifier = Modifier
            .clip(NotesShapes.Pill)
            .clickable(onClick = onClick),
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
    onMoveToTrash: () -> Unit,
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
                PopupMenuSurface(modifier = Modifier.width(170.dp)) {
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
private fun ListNoteCard(
    note: Note,
    palette: NotesPalette,
    nowMillis: Long,
    zone: ZoneId,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToTrash: () -> Unit,
) {
    var menuOpen by remember(note.id) { mutableStateOf(false) }
    val title = NoteText.displayTitle(note.title, note.blocks).ifBlank { stringResource(R.string.note_untitled) }
    val preview = NoteText.preview(note.title, note.blocks)
    val openLabel = stringResource(R.string.note_open, title)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(NotesShapes.Panel)
            .clickable(onClick = onOpen)
            .semantics { contentDescription = openLabel },
        shape = NotesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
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
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (preview.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = noteTimeText(note.updatedAt, nowMillis, zone),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                    note.tags.take(2).forEach { tag ->
                        Spacer(Modifier.width(6.dp))
                        TagPill(text = tag)
                    }
                }
            }
            NoteCardMenu(
                note = note,
                palette = palette,
                menuOpen = menuOpen,
                onToggleMenu = { menuOpen = !menuOpen },
                onDismiss = { menuOpen = false },
                onTogglePin = onTogglePin,
                onMoveToTrash = onMoveToTrash,
            )
        }
    }
}

@Composable
private fun GridNoteCard(
    note: Note,
    palette: NotesPalette,
    nowMillis: Long,
    zone: ZoneId,
    imageStore: ImageStore,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveToTrash: () -> Unit,
) {
    var menuOpen by remember(note.id) { mutableStateOf(false) }
    val title = NoteText.displayTitle(note.title, note.blocks).ifBlank { stringResource(R.string.note_untitled) }
    val preview = NoteText.preview(note.title, note.blocks)
    val thumbName = remember(note.blocks) { Blocks.firstImage(note.blocks) }
    val openLabel = stringResource(R.string.note_open, title)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(NotesShapes.Panel)
            .clickable(onClick = onOpen)
            .semantics { contentDescription = openLabel },
        shape = NotesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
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
                        text = title,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 2.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    NoteCardMenu(
                        note = note,
                        palette = palette,
                        menuOpen = menuOpen,
                        onToggleMenu = { menuOpen = !menuOpen },
                        onDismiss = { menuOpen = false },
                        onTogglePin = onTogglePin,
                        onMoveToTrash = onMoveToTrash,
                    )
                }
                if (preview.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = preview,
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
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        note.tags.take(2).forEach { tag -> TagPill(text = tag) }
                    }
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    state: HomeUiState,
    palette: NotesPalette,
    onLibrarySelected: (Long?) -> Unit,
    onTagSelected: (String?) -> Unit,
    onTogglePinnedFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
            Text(
                text = stringResource(R.string.filter_library),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterPill(
                    text = stringResource(R.string.tag_all),
                    selected = state.selectedLibraryId == null,
                    onClick = { onLibrarySelected(null) },
                )
                state.libraries.forEach { library ->
                    FilterPill(
                        text = library.name,
                        selected = state.selectedLibraryId == library.id,
                        onClick = { onLibrarySelected(library.id) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.filter_tag),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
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
                    .clip(NotesShapes.Pill)
                    .clickable(onClick = onDismiss),
                shape = NotesShapes.Pill,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibrarySheet(
    libraries: List<Library>,
    palette: NotesPalette,
    onCreate: (String) -> Unit,
    onRequestDelete: (Library) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val libraryDeleteLabel = stringResource(R.string.library_delete_action, "%s")
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
    ) {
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
                    onValueChange = { name = it.replace("\n", "").take(24) },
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
                            if (name.isEmpty()) {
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
                        .clip(NotesShapes.Pill)
                        .clickable(enabled = name.isNotBlank()) {
                            val clean = name.trim()
                            if (clean.isNotEmpty()) {
                                onCreate(clean)
                                name = ""
                            }
                        },
                    shape = NotesShapes.Pill,
                    color = if (name.isNotBlank()) palette.accent else palette.surfaceAlt,
                    contentColor = if (name.isNotBlank()) palette.onAccent else palette.muted,
                ) {
                    Text(
                        text = stringResource(R.string.library_create),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            if (libraries.isEmpty()) {
                Text(
                    text = stringResource(R.string.library_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            } else {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    libraries.forEach { library ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(NotesShapes.Control)
                                .background(palette.surfaceAlt)
                                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(
                                kind = AppIconKind.Library,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                                tint = palette.accent,
                                strokeWidth = 1.9.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = library.name,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable { onRequestDelete(library) }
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
