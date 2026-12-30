package com.zenkit.notes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.notes.R
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.ui.components.AppIconKind
import com.zenkit.notes.ui.components.EmptyState
import com.zenkit.notes.ui.components.NotesSnackbarHost
import com.zenkit.notes.ui.components.noteTimeText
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
    notes: List<Note>,
    loadFailed: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onUnarchive: (Note) -> Unit,
    onMoveToTrash: (Note) -> Unit,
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

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        topBar = {
            SubScreenTopBar(
                title = stringResource(R.string.archive_title),
                backLabel = stringResource(R.string.editor_back),
                palette = palette,
                onBack = onBack,
            )
        },
        snackbarHost = { NotesSnackbarHost(hostState = snackbarHostState) },
    ) { inner ->
        if (loadFailed) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyState(
                    title = stringResource(R.string.archive_load_failed_title),
                    description = stringResource(R.string.archive_load_failed_desc),
                    icon = AppIconKind.Archive,
                    actionLabel = stringResource(R.string.load_failed_retry),
                    onAction = onRetry,
                )
            }
        } else if (notes.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyState(
                    title = stringResource(R.string.archive_empty_title),
                    description = stringResource(R.string.archive_empty_desc),
                    icon = AppIconKind.Archive,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 30.dp),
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
                items(items = notes, key = { it.id }) { note ->
                    ArchiveNoteCard(
                        modifier = Modifier.animateItem(),
                        note = note,
                        palette = palette,
                        nowMillis = nowMillis,
                        zone = zone,
                        onUnarchive = { onUnarchive(note) },
                        onMoveToTrash = { onMoveToTrash(note) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchiveNoteCard(
    modifier: Modifier = Modifier,
    note: Note,
    palette: NotesPalette,
    nowMillis: Long,
    zone: ZoneId,
    onUnarchive: () -> Unit,
    onMoveToTrash: () -> Unit,
) {
    val title = NoteText.displayTitle(note.title, note.blocks).ifBlank { stringResource(R.string.note_untitled) }
    val preview = NoteText.preview(note.title, note.blocks)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = NotesShapes.Panel,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 15.dp, end = 10.dp, top = 12.dp, bottom = 6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
