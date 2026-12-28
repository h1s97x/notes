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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitShapes
import com.zenkit.notes.R
import com.zenkit.notes.domain.NoteTime
import com.zenkit.notes.ui.components.AppIcon
import com.zenkit.notes.ui.components.AppIconKind
import com.zenkit.notes.ui.components.DeleteNoteDialog
import com.zenkit.notes.ui.components.RemovableTagChip
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesShapes
import kotlinx.coroutines.delay
import java.time.ZoneId

@Composable
fun EditorScreen(
    state: EditorUiState,
    availableTags: List<String>,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onTagsInputChange: (String) -> Unit,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onTogglePin: () -> Unit,
    onDeleteConfirmed: () -> Unit,
) {
    val palette = LocalNotesPalette.current
    val zone = remember { ZoneId.systemDefault() }
    val titleFocus = remember { FocusRequester() }
    val contentFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var showDeleteDialog by remember(state.sessionId) { mutableStateOf(false) }

    LaunchedEffect(state.sessionId, state.isLoading) {
        if (!state.isLoading && state.isNew) {
            delay(120)
            runCatching { titleFocus.requestFocus() }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.surface,
        topBar = {
            EditorTopBar(
                state = state,
                zone = zone,
                onBack = onBack,
                onTogglePin = onTogglePin,
                onDelete = { showDeleteDialog = true },
            )
        },
    ) { innerPadding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = palette.accent,
                    strokeWidth = 3.dp,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                ) {
                    Spacer(Modifier.height(14.dp))
                    val titleStyle = TextStyle(
                        fontSize = 24.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.text,
                    )
                    BasicTextField(
                        value = state.title,
                        onValueChange = onTitleChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(titleFocus),
                        singleLine = true,
                        textStyle = titleStyle,
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { contentFocus.requestFocus() }),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (state.title.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.editor_title_placeholder),
                                        style = titleStyle.copy(color = palette.muted.copy(alpha = 0.62f)),
                                        maxLines = 1,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.hairline),
                    )
                    Spacer(Modifier.height(14.dp))
                    val contentStyle = TextStyle(
                        fontSize = 16.sp,
                        lineHeight = 27.sp,
                        color = palette.text,
                    )
                    BasicTextField(
                        value = state.content,
                        onValueChange = onContentChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .focusRequester(contentFocus),
                        textStyle = contentStyle,
                        cursorBrush = SolidColor(palette.accent),
                        decorationBox = { inner ->
                            Box {
                                if (state.content.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.editor_content_placeholder),
                                        style = contentStyle.copy(color = palette.muted.copy(alpha = 0.78f)),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                }

                TagEditorPanel(
                    state = state,
                    availableTags = availableTags,
                    onTagsInputChange = onTagsInputChange,
                    onAddTag = onAddTag,
                    onRemoveTag = onRemoveTag,
                    onDone = { focusManager.clearFocus() },
                )
            }
        }
    }

    if (showDeleteDialog) {
        DeleteNoteDialog(
            onConfirm = {
                showDeleteDialog = false
                onDeleteConfirmed()
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@Composable
private fun EditorTopBar(
    state: EditorUiState,
    zone: ZoneId,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalNotesPalette.current
    val backLabel = stringResource(R.string.editor_back)
    val pinLabel = stringResource(if (state.pinned) R.string.editor_unpin else R.string.editor_pin)
    val deleteLabel = stringResource(R.string.editor_delete)
    val savedColor = if (palette.isDark) Color(0xFF6FD39A) else Color(0xFF2E9E62)
    val statusText = when {
        state.isLoading -> ""
        state.isSaving || state.hasUnsavedChanges -> stringResource(
            if (state.isSaving) R.string.editor_saving else R.string.editor_unsaved,
        )
        state.savedAt != null -> stringResource(
            R.string.editor_saved_at,
            NoteTime.clock(state.savedAt, zone),
        )
        else -> stringResource(R.string.editor_autosave_hint)
    }
    val statusColor = when {
        state.isLoading -> palette.muted
        state.isSaving || state.hasUnsavedChanges -> palette.accent
        state.savedAt != null -> savedColor
        else -> palette.muted
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopBarAction(
                icon = AppIconKind.Back,
                contentDescription = backLabel,
                tint = palette.text,
                onClick = onBack,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = stringResource(
                        if (state.isNew) R.string.editor_new_title else R.string.editor_edit_title,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(statusColor, CircleShape),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TopBarAction(
                icon = if (state.pinned) AppIconKind.PinFilled else AppIconKind.Pin,
                contentDescription = pinLabel,
                tint = if (state.pinned) palette.onAccentSoft else palette.text,
                onClick = onTogglePin,
                background = if (state.pinned) palette.accentSoft else Color.Transparent,
            )
            if (!state.isNew) {
                TopBarAction(
                    icon = AppIconKind.Trash,
                    contentDescription = deleteLabel,
                    tint = palette.danger,
                    onClick = onDelete,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.hairline),
        )
    }
}

@Composable
private fun TopBarAction(
    icon: AppIconKind,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Color.Transparent,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = icon,
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = tint,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagEditorPanel(
    state: EditorUiState,
    availableTags: List<String>,
    onTagsInputChange: (String) -> Unit,
    onAddTag: (String) -> Unit,
    onRemoveTag: (String) -> Unit,
    onDone: () -> Unit,
) {
    val palette = LocalNotesPalette.current
    val tags = state.tags
    val suggestions = availableTags.filter { candidate ->
        tags.none { it.equals(candidate, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceAlt),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.hairline),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        ) {
            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tags.forEach { tag ->
                        RemovableTagChip(
                            text = tag,
                            onRemove = { onRemoveTag(tag) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Surface(
                shape = NotesShapes.Control,
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(
                        kind = AppIconKind.Tag,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = if (tags.isNotEmpty()) palette.accent else palette.muted,
                        strokeWidth = 1.9.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        val tagStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = palette.text,
                            fontSize = 14.sp,
                        )
                        if (state.tagsInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.editor_tag_placeholder),
                                style = tagStyle,
                                color = palette.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = state.tagsInput,
                            onValueChange = onTagsInputChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            textStyle = tagStyle,
                            cursorBrush = SolidColor(palette.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onDone() }),
                        )
                    }
                    if (state.tagsInput.isNotEmpty()) {
                        val clearLabel = stringResource(R.string.editor_clear_tags)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onTagsInputChange("") }
                                .semantics { contentDescription = clearLabel },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                kind = AppIconKind.Close,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = palette.muted,
                                strokeWidth = 1.9.dp,
                            )
                        }
                    }
                }
            }

            if (suggestions.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.editor_existing_tags),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.muted,
                    )
                    suggestions.forEach { tag ->
                        val addLabel = stringResource(R.string.editor_add_tag, tag)
                        Surface(
                            modifier = Modifier
                                .clip(ZenKitShapes.Pill)
                                .clickable(onClickLabel = addLabel) { onAddTag(tag) },
                            shape = ZenKitShapes.Pill,
                            color = palette.surface,
                            contentColor = palette.body,
                            border = BorderStroke(1.dp, palette.hairline),
                        ) {
                            Text(
                                text = "+ $tag",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}
