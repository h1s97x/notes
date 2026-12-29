package com.zenkit.notes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.notes.R
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.LibraryRules
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesPalette
import com.zenkit.notes.ui.theme.NotesShapes

/**
 * Shared "choose a note library" dialog used from the home card menu and from the editor.
 * Shows note counts per library and lets the user create a new library inline.
 */
@Composable
fun LibraryPickerDialog(
    title: String,
    currentId: Long?,
    libraries: List<Library>,
    counts: Map<Long, Int>,
    palette: NotesPalette,
    onSelect: (Long?) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Saved with cursor / selection so typing survives rotation and resizing.
    var newName by rememberSaveable(stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue("", selection = TextRange(0)))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = NotesShapes.Panel,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                LibraryPickRow(
                    label = stringResource(R.string.editor_library_none),
                    count = null,
                    selected = currentId == null,
                    palette = palette,
                    onClick = { onSelect(null) },
                )
                libraries.forEach { library ->
                    LibraryPickRow(
                        label = library.name,
                        count = counts[library.id] ?: 0,
                        selected = currentId == library.id,
                        palette = palette,
                        onClick = { onSelect(library.id) },
                    )
                }
                Spacer(Modifier.height(8.dp))
                val style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = newName,
                        onValueChange = { raw ->
                            val limited = LibraryRules.limitInput(raw.text)
                            newName = if (limited != raw.text) {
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
                            .weight(1f)
                            .clip(NotesShapes.Control)
                            .background(palette.surfaceAlt)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        textStyle = style,
                        singleLine = true,
                        cursorBrush = SolidColor(palette.accent),
                        decorationBox = { inner ->
                            Box {
                                if (newName.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.library_name_placeholder),
                                        style = style.copy(color = palette.muted.copy(alpha = 0.7f)),
                                        maxLines = 1,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Spacer(Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            val clean = LibraryRules.clean(newName.text)
                            if (clean.isNotEmpty()) onCreate(clean)
                        },
                        enabled = newName.text.isNotBlank(),
                    ) {
                        Text(
                            text = stringResource(R.string.library_create),
                            color = if (newName.text.isNotBlank()) palette.accent else palette.muted.copy(alpha = 0.5f),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.filter_done),
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}

@Composable
private fun LibraryPickRow(
    label: String,
    count: Int?,
    selected: Boolean,
    palette: NotesPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(NotesShapes.Block)
            .pressable(scaleDown = 0.97f, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) palette.accent else palette.text,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null) {
                Text(
                    text = stringResource(R.string.library_note_count, count),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    maxLines = 1,
                )
            }
        }
        if (selected) {
            AppIcon(
                kind = AppIconKind.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = palette.accent,
                strokeWidth = 2.2.dp,
            )
        }
    }
}

/** Single-field dialog used to rename a note library. */
@Composable
fun LibraryNameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    palette: NotesPalette,
    isDuplicate: (String) -> Boolean = { false },
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable(initial, stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val clean = LibraryRules.clean(value.text)
    val duplicate = clean.isNotEmpty() && isDuplicate(clean)
    val style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = NotesShapes.Panel,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
        },
        text = {
            Column {
                Surface(
                    shape = NotesShapes.Control,
                    color = palette.surfaceAlt,
                ) {
                    BasicTextField(
                        value = value,
                        onValueChange = { raw ->
                            val limited = LibraryRules.limitInput(raw.text)
                            value = if (limited != raw.text) {
                                raw.copy(text = limited, selection = TextRange(limited.length))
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
                                        text = stringResource(R.string.library_name_hint),
                                        style = style.copy(color = palette.muted.copy(alpha = 0.7f)),
                                        maxLines = 1,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
                if (duplicate) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.library_exists, clean),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.danger,
                    )
                }
            }
        },
        confirmButton = {
            val canConfirm = clean.isNotEmpty() && !duplicate
            TextButton(
                onClick = { if (canConfirm) onConfirm(clean) },
                enabled = canConfirm,
            ) {
                Text(
                    text = confirmLabel,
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
