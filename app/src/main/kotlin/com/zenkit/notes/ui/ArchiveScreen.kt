package com.zenkit.notes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.common.designsystem.ZenKitShapes
import com.zenkit.notes.R
import com.zenkit.notes.domain.ArchiveSort
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteSearch
import com.zenkit.notes.domain.NoteSelection
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.domain.NoteTimeFilter
import com.zenkit.notes.ui.components.AppIcon
import com.zenkit.notes.ui.components.AppIconKind
import com.zenkit.notes.ui.components.ConfirmDialog
import com.zenkit.notes.ui.components.EmptyState
import com.zenkit.notes.ui.components.FilterPill
import com.zenkit.notes.ui.components.LongSetSaver
import com.zenkit.notes.ui.components.NotesSnackbarHost
import com.zenkit.notes.ui.components.SelectionAction
import com.zenkit.notes.ui.components.SelectionBottomBar
import com.zenkit.notes.ui.components.SelectionCheck
import com.zenkit.notes.ui.components.SelectionTopBar
import com.zenkit.notes.ui.components.TextFieldValueSaver
import com.zenkit.notes.ui.components.noteTimeText
import com.zenkit.notes.ui.components.pressable
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesPalette
import com.zenkit.notes.ui.theme.NotesShapes
import kotlinx.coroutines.delay
import java.time.ZoneId

/**
 * Archive list: notes hidden from the home list. Every action is reversible from here
 * (unarchive) or from the trash (restore), so no confirmation dialog is needed.
 */
@Composable
fun ArchiveScreen(
    state: ArchiveUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onTimeFilterSelected: (NoteTimeFilter) -> Unit,
    onSortSelected: (ArchiveSort) -> Unit,
    onClearFilters: () -> Unit,
    onUnarchive: (Note) -> Unit,
    onMoveToTrash: (Note) -> Unit,
    onBatchUnarchive: (List<Long>) -> Unit,
    onBatchMoveToTrash: (List<Long>) -> Unit,
    onRetry: () -> Unit,
) {
    val palette = LocalNotesPalette.current
    val zone = remember { ZoneId.systemDefault() }
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selectedIds by rememberSaveable(stateSaver = LongSetSaver) { mutableStateOf(emptySet<Long>()) }
    var showBatchTrashDialog by rememberSaveable { mutableStateOf(false) }
    val selectionMode = selecting
    val visibleIds = remember(state.notes) { state.notes.map { it.id } }
    LaunchedEffect(visibleIds) {
        selectedIds = NoteSelection.prune(selectedIds, visibleIds)
        if (visibleIds.isEmpty() && selecting) {
            selecting = false
            selectedIds = emptySet()
        }
    }
    LaunchedEffect(state.loadFailed) {
        if (state.loadFailed) {
            selecting = false
            selectedIds = emptySet()
            showBatchTrashDialog = false
        }
    }
    BackHandler(enabled = selectionMode) {
        selecting = false
        selectedIds = emptySet()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        topBar = {
            if (selectionMode) {
                SelectionTopBar(
                    count = selectedIds.size,
                    allSelected = NoteSelection.allSelected(selectedIds, visibleIds),
                    palette = palette,
                    onClose = {
                        selecting = false
                        selectedIds = emptySet()
                    },
                    onToggleAll = {
                        selectedIds = NoteSelection.toggleAll(selectedIds, visibleIds)
                    },
                )
            } else {
                SubScreenTopBar(
                    title = stringResource(R.string.archive_title),
                    backLabel = stringResource(R.string.editor_back),
                    palette = palette,
                    onBack = onBack,
                    action = {
                        if (state.notes.isNotEmpty()) {
                            TextButton(onClick = { selecting = true }) {
                                Text(
                                    text = stringResource(R.string.note_select),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    },
                )
            }
        },
        snackbarHost = { NotesSnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (selectionMode) {
                SelectionBottomBar(palette) {
                    SelectionAction(
                        icon = AppIconKind.Restore,
                        label = stringResource(R.string.archive_unarchive),
                        tint = palette.text,
                        enabled = selectedIds.isNotEmpty(),
                        onClick = {
                            val ids = selectedIds.toList()
                            selecting = false
                            selectedIds = emptySet()
                            onBatchUnarchive(ids)
                        },
                    )
                    SelectionAction(
                        icon = AppIconKind.Trash,
                        label = stringResource(R.string.selection_move_trash),
                        tint = palette.danger,
                        enabled = selectedIds.isNotEmpty(),
                        onClick = { showBatchTrashDialog = true },
                    )
                }
            }
        },
    ) { inner ->
        when {
            state.loadFailed -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = stringResource(R.string.archive_load_failed_title),
                    description = stringResource(R.string.archive_load_failed_desc),
                    icon = AppIconKind.Archive,
                    actionLabel = stringResource(R.string.load_failed_retry),
                    onAction = onRetry,
                )
            }

            state.totalCount == 0 -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentAlignment = Alignment.Center,
            ) {
                EmptyState(
                    title = stringResource(R.string.archive_empty_title),
                    description = stringResource(R.string.archive_empty_desc),
                    icon = AppIconKind.Archive,
                )
            }

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
            ) {
                ArchiveSearchField(
                    query = state.query,
                    palette = palette,
                    onQueryChange = onQueryChange,
                )
                ArchiveFilterRows(
                    state = state,
                    palette = palette,
                    onTimeFilterSelected = onTimeFilterSelected,
                    onSortSelected = onSortSelected,
                    onClearFilters = onClearFilters,
                )
                if (state.notes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = stringResource(R.string.empty_search_title),
                            description = stringResource(R.string.empty_search_desc),
                            icon = AppIconKind.Search,
                            actionLabel = stringResource(R.string.filter_reset),
                            onAction = onClearFilters,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 30.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Text(
                                text = stringResource(R.string.archive_subtitle),
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                            )
                        }
                        items(items = state.notes, key = { it.id }) { note ->
                            ArchiveNoteCard(
                                modifier = Modifier.animateItem(),
                                note = note,
                                palette = palette,
                                nowMillis = nowMillis,
                                zone = zone,
                                selectionMode = selectionMode,
                                selected = note.id in selectedIds,
                                onToggleSelect = {
                                    selectedIds = NoteSelection.toggle(selectedIds, note.id)
                                },
                                onLongPress = {
                                    if (!selectionMode) {
                                        selecting = true
                                        selectedIds = selectedIds + note.id
                                    }
                                },
                                onUnarchive = { onUnarchive(note) },
                                onMoveToTrash = { onMoveToTrash(note) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBatchTrashDialog) {
        ConfirmDialog(
            title = stringResource(R.string.selection_trash_dialog_title, selectedIds.size),
            message = stringResource(R.string.delete_dialog_message),
            confirmLabel = stringResource(R.string.delete_dialog_confirm),
            onConfirm = {
                val ids = selectedIds.toList()
                showBatchTrashDialog = false
                selecting = false
                selectedIds = emptySet()
                onBatchMoveToTrash(ids)
            },
            onDismiss = { showBatchTrashDialog = false },
        )
    }
}

@Composable
private fun ArchiveSearchField(
    query: String,
    palette: NotesPalette,
    onQueryChange: (String) -> Unit,
) {
    val clearLabel = stringResource(R.string.search_clear)
    var value by rememberSaveable(stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue(query, selection = TextRange(query.length)))
    }
    LaunchedEffect(query) {
        if (value.text != query) {
            value = value.copy(text = query, selection = TextRange(query.length))
        }
    }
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
                            .pressable(scaleDown = 0.88f) {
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
}

@Composable
private fun ArchiveFilterRows(
    state: ArchiveUiState,
    palette: NotesPalette,
    onTimeFilterSelected: (NoteTimeFilter) -> Unit,
    onSortSelected: (ArchiveSort) -> Unit,
    onClearFilters: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NoteTimeFilter.entries.forEach { filter ->
                FilterPill(
                    text = stringResource(archiveTimeFilterLabel(filter)),
                    selected = state.timeFilter == filter,
                    onClick = { onTimeFilterSelected(filter) },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArchiveSort.entries.forEach { sort ->
                FilterPill(
                    text = stringResource(archiveSortLabel(sort)),
                    selected = state.sort == sort,
                    onClick = { onSortSelected(sort) },
                )
            }
            if (state.isFiltering) {
                FilterPill(
                    text = stringResource(R.string.filter_reset),
                    selected = false,
                    onClick = onClearFilters,
                )
            }
        }
    }
}

private fun archiveTimeFilterLabel(filter: NoteTimeFilter): Int = when (filter) {
    NoteTimeFilter.ALL -> R.string.time_filter_all
    NoteTimeFilter.TODAY -> R.string.time_filter_today
    NoteTimeFilter.LAST_7_DAYS -> R.string.time_filter_7d
    NoteTimeFilter.LAST_30_DAYS -> R.string.time_filter_30d
}

private fun archiveSortLabel(sort: ArchiveSort): Int = when (sort) {
    ArchiveSort.ARCHIVED -> R.string.archive_sort_archived
    ArchiveSort.UPDATED -> R.string.sort_updated
    ArchiveSort.TITLE -> R.string.sort_title
}

@Composable
private fun ArchiveNoteCard(
    modifier: Modifier = Modifier,
    note: Note,
    palette: NotesPalette,
    nowMillis: Long,
    zone: ZoneId,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onUnarchive: () -> Unit,
    onMoveToTrash: () -> Unit,
) {
    val title = NoteText.displayTitle(note.title, note.blocks).ifBlank { stringResource(R.string.note_untitled) }
    val preview = NoteText.preview(note.title, note.blocks)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(NotesShapes.Panel)
            .pressable(scaleDown = 0.98f, onLongClick = onLongPress) {
                if (selectionMode) onToggleSelect()
            },
        shape = NotesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) palette.accent else palette.hairline,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 15.dp, end = 10.dp, top = 12.dp, bottom = 6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selectionMode) {
                    Spacer(Modifier.width(8.dp))
                    SelectionCheck(selected = selected, palette = palette)
                }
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
            Spacer(Modifier.height(6.dp))
            val archivedAt = note.archivedAt
            Text(
                text = if (archivedAt != null) {
                    stringResource(R.string.archive_archived_at, noteTimeText(archivedAt, nowMillis, zone))
                } else {
                    noteTimeText(note.updatedAt, nowMillis, zone)
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            if (!selectionMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onUnarchive) {
                        Text(
                            text = stringResource(R.string.archive_unarchive),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    TextButton(onClick = onMoveToTrash) {
                        Text(
                            text = stringResource(R.string.archive_move_trash),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.danger,
                        )
                    }
                }
            }
        }
    }
}
