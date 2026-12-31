package com.zenkit.notes.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.notes.NotesApplication
import com.zenkit.notes.R
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.ui.SubScreenTopBar
import com.zenkit.notes.ui.components.FilterPill
import com.zenkit.notes.ui.components.SelectionCheck
import com.zenkit.notes.ui.components.noteTimeText
import com.zenkit.notes.ui.components.pressable
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesPalette
import com.zenkit.notes.ui.theme.NotesShapes
import com.zenkit.notes.ui.theme.NotesTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZoneId

class NoteWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }
        val initial = NoteWidgetStore(applicationContext).load(widgetId)
        enableEdgeToEdge()
        setContent {
            NotesTheme(darkTheme = isSystemInDarkTheme()) {
                NoteWidgetConfigScreen(
                    widgetId = widgetId,
                    initial = initial,
                    onCancel = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                    onSaved = {
                        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
private fun NoteWidgetConfigScreen(
    widgetId: Int,
    initial: NoteWidgetConfig,
    onCancel: () -> Unit,
    onSaved: () -> Unit,
) {
    val palette = LocalNotesPalette.current
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val now = remember { System.currentTimeMillis() }
    val scope = rememberCoroutineScope()
    var modeName by rememberSaveable { mutableStateOf(initial.mode.name) }
    var noteId by rememberSaveable { mutableLongStateOf(initial.noteId ?: NO_NOTE_ID) }
    var sortName by rememberSaveable { mutableStateOf(initial.sort.name) }
    var transparent by rememberSaveable { mutableStateOf(initial.transparent) }
    var fontSizeName by rememberSaveable { mutableStateOf(initial.fontSize.name) }
    var notes by remember { mutableStateOf<List<Note>?>(null) }
    var loadFailed by rememberSaveable { mutableStateOf(false) }
    var reloadToken by rememberSaveable { mutableStateOf(0) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val mode = NoteWidgetMode.valueOf(modeName)
    val sort = NoteWidgetSort.valueOf(sortName)
    val fontSize = NoteWidgetFontSize.valueOf(fontSizeName)
    val activeNotes = notes.orEmpty()
    val selectedNote = activeNotes.firstOrNull { it.id == noteId }
    val canSave = !saving && (mode == NoteWidgetMode.RECENT || selectedNote != null)

    LaunchedEffect(reloadToken) {
        loadFailed = false
        val result = runCatching {
            (context.applicationContext as NotesApplication).container.noteRepository.notes.first()
        }
        result.onSuccess { loaded -> notes = loaded }.onFailure { loadFailed = true }
    }

    LaunchedEffect(notes, modeName) {
        if (modeName == NoteWidgetMode.SINGLE.name && noteId <= 0L) {
            notes?.firstOrNull()?.let { noteId = it.id }
        }
    }

    fun selectMode(next: NoteWidgetMode) {
        modeName = next.name
        if (next == NoteWidgetMode.SINGLE && noteId <= 0L) {
            noteId = notes?.firstOrNull()?.id ?: NO_NOTE_ID
        }
    }

    fun save() {
        if (!canSave || saving) return
        saving = true
        val config = NoteWidgetConfig(
            mode = mode,
            noteId = if (mode == NoteWidgetMode.SINGLE) noteId.takeIf { it > 0L } else null,
            sort = sort,
            transparent = transparent,
            fontSize = fontSize,
        )
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                NoteWidgetStore(appContext).save(widgetId, config)
                NoteWidgetUpdater.update(appContext, intArrayOf(widgetId))
            }
            onSaved()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        topBar = {
            SubScreenTopBar(
                title = stringResource(R.string.widget_config_title),
                backLabel = stringResource(R.string.editor_back),
                palette = palette,
                onBack = onCancel,
            )
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 6.dp, bottom = 28.dp),
        ) {
            SectionLabel(stringResource(R.string.widget_config_section_content), palette)
            Panel(palette) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterPill(
                        text = stringResource(R.string.widget_config_mode_recent),
                        selected = mode == NoteWidgetMode.RECENT,
                        onClick = { selectMode(NoteWidgetMode.RECENT) },
                        modifier = Modifier.weight(1f),
                    )
                    FilterPill(
                        text = stringResource(R.string.widget_config_mode_single),
                        selected = mode == NoteWidgetMode.SINGLE,
                        onClick = { selectMode(NoteWidgetMode.SINGLE) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (mode == NoteWidgetMode.RECENT) {
                    HintText(stringResource(R.string.widget_config_recent_hint), palette)
                } else {
                    SingleNoteChooser(
                        notes = notes,
                        loadFailed = loadFailed,
                        selectedNote = selectedNote,
                        now = now,
                        zone = zone,
                        palette = palette,
                        onPick = { showPicker = true },
                        onRetry = {
                            loadFailed = false
                            reloadToken += 1
                        },
                    )
                }
            }

            if (mode == NoteWidgetMode.RECENT) {
                Spacer(Modifier.height(18.dp))
                SectionLabel(stringResource(R.string.widget_config_section_sort), palette)
                Panel(palette) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NoteWidgetSort.entries.forEach { option ->
                            FilterPill(
                                text = sortLabel(option),
                                selected = sort == option,
                                onClick = { sortName = option.name },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HintText(stringResource(R.string.widget_config_sort_hint), palette)
                }
            }

            Spacer(Modifier.height(18.dp))
            SectionLabel(stringResource(R.string.widget_config_section_appearance), palette)
            Panel(palette) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { transparent = !transparent }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.widget_config_transparent),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.text,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(R.string.widget_config_transparent_desc),
                            modifier = Modifier.padding(end = 10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                    }
                    Switch(
                        checked = transparent,
                        onCheckedChange = { transparent = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent,
                            checkedBorderColor = palette.accent,
                            uncheckedThumbColor = palette.muted,
                            uncheckedTrackColor = palette.surfaceAlt,
                            uncheckedBorderColor = palette.muted.copy(alpha = 0.5f),
                        ),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.widget_config_font_size),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
                Spacer(Modifier.height(9.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NoteWidgetFontSize.entries.forEach { option ->
                        FilterPill(
                            text = fontLabel(option),
                            selected = fontSize == option,
                            onClick = { fontSizeName = option.name },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { save() },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = NotesShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                    disabledContainerColor = palette.surfaceAlt,
                    disabledContentColor = palette.muted,
                ),
            ) {
                Text(
                    text = stringResource(R.string.widget_config_save),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.widget_config_cancel),
                    color = palette.body,
                )
            }
        }
    }

    if (showPicker) {
        NotePickerDialog(
            notes = activeNotes,
            selectedNoteId = noteId,
            now = now,
            zone = zone,
            palette = palette,
            onSelect = { picked ->
                noteId = picked
                showPicker = false
            },
            onDismiss = { showPicker = false },
        )
    }
}

@Composable
private fun SingleNoteChooser(
    notes: List<Note>?,
    loadFailed: Boolean,
    selectedNote: Note?,
    now: Long,
    zone: ZoneId,
    palette: NotesPalette,
    onPick: () -> Unit,
    onRetry: () -> Unit,
) {
    when {
        notes == null && loadFailed -> {
            HintText(stringResource(R.string.widget_config_load_failed), palette)
            TextButton(onClick = onRetry) {
                Text(
                    text = stringResource(R.string.widget_config_retry),
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        notes == null -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = palette.accent,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.widget_config_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        }
        notes.isEmpty() -> HintText(stringResource(R.string.widget_config_no_notes), palette)
        selectedNote != null -> {
            val untitled = stringResource(R.string.note_untitled)
            val title = NoteText.displayTitle(selectedNote.title, selectedNote.blocks).ifEmpty { untitled }
            val preview = NoteText.preview(selectedNote.title, selectedNote.blocks)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(scaleDown = 0.98f, onClick = onPick),
                shape = NotesShapes.Control,
                color = palette.surfaceAlt,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (preview.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.body,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = noteTimeText(selectedNote.updatedAt, now, zone),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    SelectionCheck(selected = true, palette = palette)
                }
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onPick) {
                Text(
                    text = stringResource(R.string.widget_config_change_note),
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        else -> {
            HintText(stringResource(R.string.widget_config_selected_missing), palette)
            TextButton(onClick = onPick) {
                Text(
                    text = stringResource(R.string.widget_config_pick_note),
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun NotePickerDialog(
    notes: List<Note>,
    selectedNoteId: Long,
    now: Long,
    zone: ZoneId,
    palette: NotesPalette,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.widget_config_pick_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            if (notes.isEmpty()) {
                Text(
                    text = stringResource(R.string.widget_config_no_notes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.body,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(notes, key = { it.id }) { note ->
                        val untitled = stringResource(R.string.note_untitled)
                        val title = NoteText.displayTitle(note.title, note.blocks).ifEmpty { untitled }
                        val preview = NoteText.preview(note.title, note.blocks)
                        val selected = note.id == selectedNoteId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressable(scaleDown = 0.97f, onClick = { onSelect(note.id) }),
                            shape = NotesShapes.Control,
                            color = if (selected) palette.accentSoft else palette.surfaceAlt,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (preview.isNotEmpty()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.body,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = noteTimeText(note.updatedAt, now, zone),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.muted,
                                    )
                                }
                                Spacer(Modifier.size(8.dp))
                                SelectionCheck(selected = selected, palette = palette)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.widget_config_pick_cancel),
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.body,
        shape = NotesShapes.Panel,
    )
}

@Composable
private fun Panel(palette: NotesPalette, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = NotesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp),
            content = content,
        )
    }
}

@Composable
private fun SectionLabel(text: String, palette: NotesPalette) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelMedium,
        color = palette.muted,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun HintText(text: String, palette: NotesPalette) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = palette.muted,
    )
}

@Composable
private fun sortLabel(option: NoteWidgetSort): String = stringResource(
    when (option) {
        NoteWidgetSort.UPDATED -> R.string.widget_config_sort_updated
        NoteWidgetSort.CREATED -> R.string.widget_config_sort_created
        NoteWidgetSort.TITLE -> R.string.widget_config_sort_title
    },
)

@Composable
private fun fontLabel(option: NoteWidgetFontSize): String = stringResource(
    when (option) {
        NoteWidgetFontSize.SMALL -> R.string.widget_config_font_small
        NoteWidgetFontSize.STANDARD -> R.string.widget_config_font_standard
        NoteWidgetFontSize.LARGE -> R.string.widget_config_font_large
    },
)

private const val NO_NOTE_ID = -1L
