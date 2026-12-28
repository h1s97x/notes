package com.zenkit.notes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.zenkit.common.designsystem.ZenKitShapes
import com.zenkit.notes.R
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.domain.WeekCalendar
import com.zenkit.notes.domain.WeekDay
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
import com.zenkit.notes.ui.components.weekdayLabel
import com.zenkit.notes.ui.components.weekdayShortLabel
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesShapes
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HomeScreen(
    state: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onQueryChange: (String) -> Unit,
    onTagSelected: (String?) -> Unit,
    onOpenNote: (Long) -> Unit,
    onNewNote: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit,
) {
    val palette = LocalNotesPalette.current
    val zone = remember { ZoneId.systemDefault() }
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }
    val today = remember(nowMillis, zone) {
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    }
    var pendingDelete by remember { mutableStateOf<Note?>(null) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        topBar = {
            HomeHeader(
                totalCount = state.notes.size,
                query = state.query,
                allTags = state.allTags,
                selectedTag = state.selectedTag,
                today = today,
                onQueryChange = onQueryChange,
                onTagSelected = onTagSelected,
            )
        },
        floatingActionButton = {
            NewNoteFab(onClick = onNewNote)
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Surface(
                    shape = ZenKitShapes.Pill,
                    color = palette.text,
                    contentColor = palette.surface,
                    shadowElevation = 8.dp,
                ) {
                    Text(
                        text = data.visuals.message,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "week-strip") {
                WeekStrip(
                    days = remember(today) { WeekCalendar.currentWeek(today) },
                )
            }

            when {
                state.isLoading -> {
                    item(key = "loading") {
                        NotesLoading()
                    }
                }

                state.visibleNotes.isEmpty() -> {
                    item(key = "empty") {
                        EmptyState(
                            title = stringResource(
                                if (state.isFiltering) R.string.empty_search_title else R.string.empty_title,
                            ),
                            description = stringResource(
                                if (state.isFiltering) R.string.empty_search_desc else R.string.empty_desc,
                            ),
                        )
                    }
                }

                else -> {
                    item(key = "section") {
                        SectionHeader(state = state)
                    }
                    items(state.visibleNotes, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            nowMillis = nowMillis,
                            zone = zone,
                            onClick = { onOpenNote(note.id) },
                            onTogglePin = { onTogglePin(note) },
                            onRequestDelete = { pendingDelete = note },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { note ->
        DeleteNoteDialog(
            onConfirm = {
                pendingDelete = null
                onDeleteNote(note)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun HomeHeader(
    totalCount: Int,
    query: String,
    allTags: List<String>,
    selectedTag: String?,
    today: LocalDate,
    onQueryChange: (String) -> Unit,
    onTagSelected: (String?) -> Unit,
) {
    val palette = LocalNotesPalette.current
    val dateText = stringResource(
        R.string.date_with_weekday,
        today.monthValue,
        today.dayOfMonth,
        weekdayLabel(today.dayOfWeek),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(palette.accent, CircleShape),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = stringResource(R.string.home_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.text,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            }
            if (totalCount > 0) {
                Surface(
                    shape = ZenKitShapes.Pill,
                    color = palette.accentSoft,
                    contentColor = palette.onAccentSoft,
                ) {
                    Text(
                        text = stringResource(R.string.home_note_count, totalCount),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        SearchField(query = query, onQueryChange = onQueryChange)
        if (allTags.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterPill(
                    text = stringResource(R.string.tag_all),
                    selected = selectedTag == null,
                    onClick = { onTagSelected(null) },
                )
                allTags.forEach { tag ->
                    FilterPill(
                        text = tag,
                        selected = tag.equals(selectedTag, ignoreCase = true),
                        onClick = { onTagSelected(tag) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val palette = LocalNotesPalette.current
    val focusManager = LocalFocusManager.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ZenKitShapes.Pill,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = AppIconKind.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = palette.muted,
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                val textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = palette.text,
                    fontSize = 15.sp,
                )
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_placeholder),
                        style = textStyle,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(palette.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                )
            }
            if (query.isNotEmpty()) {
                val clearLabel = stringResource(R.string.search_clear)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = { onQueryChange("") })
                        .semantics { contentDescription = clearLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.Close,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = palette.muted,
                        strokeWidth = 1.9.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(days: List<WeekDay>) {
    val palette = LocalNotesPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = NotesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
        ) {
            days.forEach { day ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = weekdayShortLabel(day.date.dayOfWeek),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day.isToday) palette.onAccentSoft else palette.muted,
                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (day.isToday) palette.accent else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = day.date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (day.isToday) palette.onAccent else palette.text,
                            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(state: HomeUiState) {
    val palette = LocalNotesPalette.current
    val title = when {
        state.query.isNotBlank() -> stringResource(R.string.section_search_results)
        state.selectedTag != null -> stringResource(R.string.section_tag_notes, state.selectedTag)
        else -> stringResource(R.string.section_all_notes)
    }
    val pinnedVisible = state.visibleNotes.count { it.pinned }
    val countText = if (pinnedVisible > 0) {
        stringResource(R.string.section_count_pinned, state.visibleNotes.size, pinnedVisible)
    } else {
        stringResource(R.string.section_count, state.visibleNotes.size)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
        )
        Text(
            text = countText,
            style = MaterialTheme.typography.labelMedium,
            color = palette.muted,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteCard(
    note: Note,
    nowMillis: Long,
    zone: ZoneId,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val palette = LocalNotesPalette.current
    val density = LocalDensity.current
    val title = NoteText.displayTitle(note.title, note.content)
        .ifEmpty { stringResource(R.string.note_untitled) }
    val preview = NoteText.preview(note.title, note.content)
    val openLabel = stringResource(R.string.note_open, title)
    val moreLabel = stringResource(R.string.note_more)
    var menuOpen by remember(note.id) { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = ZenKitShapes.Card,
        color = palette.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (note.pinned) palette.accent.copy(alpha = 0.4f) else palette.hairline,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(ZenKitShapes.Card)
                .clickable(onClickLabel = openLabel, onClick = onClick),
        ) {
            if (note.pinned) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(palette.accent),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = if (note.pinned) 14.dp else 16.dp,
                        top = 14.dp,
                        bottom = 14.dp,
                    ),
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
                    if (note.pinned) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = ZenKitShapes.Pill,
                            color = palette.accentSoft,
                            contentColor = palette.onAccentSoft,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(
                                    kind = AppIconKind.PinFilled,
                                    contentDescription = null,
                                    modifier = Modifier.size(11.dp),
                                    tint = palette.onAccentSoft,
                                    strokeWidth = 1.6.dp,
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.note_pinned_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
                if (preview.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.body,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (note.tags.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        note.tags.forEach { tag ->
                            TagPill(text = tag)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = noteTimeText(note.updatedAt, nowMillis, zone),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
            }
            Box(modifier = Modifier.padding(top = 6.dp, end = 4.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { menuOpen = true }
                        .semantics { contentDescription = moreLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.More,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = palette.muted,
                    )
                }
                if (menuOpen) {
                    val offsetY = with(density) { 42.dp.roundToPx() }
                    Popup(
                        alignment = Alignment.TopEnd,
                        offset = IntOffset(0, offsetY),
                        onDismissRequest = { menuOpen = false },
                        properties = PopupProperties(focusable = true),
                    ) {
                        PopupMenuSurface(modifier = Modifier.width(148.dp)) {
                            PopupMenuItem(
                                text = stringResource(
                                    if (note.pinned) R.string.note_unpin else R.string.note_pin,
                                ),
                                icon = AppIconKind.Pin,
                                tint = palette.text,
                                onClick = {
                                    menuOpen = false
                                    onTogglePin()
                                },
                            )
                            PopupMenuItem(
                                text = stringResource(R.string.note_delete),
                                icon = AppIconKind.Trash,
                                tint = palette.danger,
                                onClick = {
                                    menuOpen = false
                                    onRequestDelete()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewNoteFab(onClick: () -> Unit) {
    val palette = LocalNotesPalette.current
    ExtendedFloatingActionButton(
        onClick = onClick,
        shape = ZenKitShapes.Pill,
        containerColor = palette.accent,
        contentColor = palette.onAccent,
    ) {
        AppIcon(
            kind = AppIconKind.Plus,
            contentDescription = null,
            modifier = Modifier.size(19.dp),
            tint = palette.onAccent,
            strokeWidth = 2.2.dp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.new_note),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
