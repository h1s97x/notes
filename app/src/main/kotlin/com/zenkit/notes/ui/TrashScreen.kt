package com.zenkit.notes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.notes.R
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.ui.components.AppIcon
import com.zenkit.notes.ui.components.AppIconKind
import com.zenkit.notes.ui.components.ConfirmDialog
import com.zenkit.notes.ui.components.EmptyState
import com.zenkit.notes.ui.components.NotesSnackbarHost
import com.zenkit.notes.ui.components.noteTimeText
import com.zenkit.notes.ui.components.pressable
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesPalette
import com.zenkit.notes.ui.theme.NotesShapes
import kotlinx.coroutines.delay
import java.time.ZoneId

@Composable
fun TrashScreen(
    notes: List<Note>,
    loadFailed: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRestore: (Note) -> Unit,
    onPurge: (Note) -> Unit,
    onEmptyTrash: () -> Unit,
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
    // The purge confirmation tracks only the note id so it survives configuration changes and
    // resolves against the latest list; loading failures close both confirmations so a stale
    // dialog cannot pop back up once the list recovers.
    var pendingPurgeId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmEmpty by rememberSaveable { mutableStateOf(false) }
    val pendingPurge = pendingPurgeId?.let { id -> notes.firstOrNull { it.id == id } }
    LaunchedEffect(loadFailed) {
        if (loadFailed) {
            pendingPurgeId = null
            confirmEmpty = false
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        topBar = {
            SubScreenTopBar(
                title = stringResource(R.string.trash_title),
                backLabel = stringResource(R.string.editor_back),
                palette = palette,
                onBack = onBack,
                action = {
                    if (notes.isNotEmpty()) {
                        TextButton(onClick = { confirmEmpty = true }) {
                            Text(
                                text = stringResource(R.string.trash_empty_action),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.danger,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                },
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
                    title = stringResource(R.string.trash_load_failed_title),
                    description = stringResource(R.string.trash_load_failed_desc),
                    icon = AppIconKind.Trash,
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
                    title = stringResource(R.string.trash_empty_title),
                    description = stringResource(R.string.trash_empty_desc),
                    icon = AppIconKind.Trash,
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
                        text = stringResource(R.string.trash_subtitle),
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                items(items = notes, key = { it.id }) { note ->
                    TrashNoteCard(
                        modifier = Modifier.animateItem(),
                        note = note,
                        palette = palette,
                        nowMillis = nowMillis,
                        zone = zone,
                        onRestore = { onRestore(note) },
                        onPurge = { pendingPurgeId = note.id },
                    )
                }
            }
        }
    }

    pendingPurge?.let { note ->
        ConfirmDialog(
            title = stringResource(R.string.trash_purge_dialog_title),
            message = stringResource(R.string.trash_purge_dialog_message),
            confirmLabel = stringResource(R.string.trash_purge_confirm),
            onConfirm = {
                pendingPurgeId = null
                onPurge(note)
            },
            onDismiss = { pendingPurgeId = null },
        )
    }

    if (confirmEmpty && !loadFailed) {
        ConfirmDialog(
            title = stringResource(R.string.trash_empty_dialog_title),
            message = stringResource(R.string.trash_empty_dialog_message, notes.size),
            confirmLabel = stringResource(R.string.trash_empty_confirm),
            onConfirm = {
                confirmEmpty = false
                onEmptyTrash()
            },
            onDismiss = { confirmEmpty = false },
        )
    }
}

@Composable
private fun TrashNoteCard(
    modifier: Modifier = Modifier,
    note: Note,
    palette: NotesPalette,
    nowMillis: Long,
    zone: ZoneId,
    onRestore: () -> Unit,
    onPurge: () -> Unit,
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
            val deletedAt = note.deletedAt
            Text(
                text = if (deletedAt != null) {
                    stringResource(R.string.trash_deleted_at, noteTimeText(deletedAt, nowMillis, zone))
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
                TextButton(onClick = onRestore) {
                    Text(
                        text = stringResource(R.string.trash_restore),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                TextButton(onClick = onPurge) {
                    Text(
                        text = stringResource(R.string.trash_purge),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.danger,
                    )
                }
            }
        }
    }
}

@Composable
fun SubScreenTopBar(
    title: String,
    backLabel: String,
    palette: NotesPalette,
    onBack: () -> Unit,
    action: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding()
            .height(54.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .pressable(scaleDown = 0.88f, onClick = onBack)
                .semantics { contentDescription = backLabel },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = AppIconKind.Back,
                contentDescription = null,
                modifier = Modifier.size(21.dp),
                tint = palette.text,
                strokeWidth = 1.9.dp,
            )
        }
        Spacer(Modifier.width(2.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        action()
        Spacer(Modifier.width(6.dp))
    }
}
