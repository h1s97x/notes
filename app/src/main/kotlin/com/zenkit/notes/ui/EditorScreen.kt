package com.zenkit.notes.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.notes.R
import com.zenkit.notes.data.ImageStore
import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.BlockIndent
import com.zenkit.notes.domain.BlockType
import com.zenkit.notes.domain.ExportColors
import com.zenkit.notes.domain.InlineFormat
import com.zenkit.notes.domain.InlineRange
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.NoteDraftPolicy
import com.zenkit.notes.domain.NoteExport
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.domain.SlashCommand
import com.zenkit.notes.domain.TableData
import com.zenkit.notes.domain.TagParser
import com.zenkit.notes.domain.TextUtil
import com.zenkit.notes.export.ExportFormat
import com.zenkit.notes.ui.components.AppIcon
import com.zenkit.notes.ui.components.AppIconKind
import com.zenkit.notes.ui.components.ConfirmDialog
import com.zenkit.notes.ui.components.DeleteNoteDialog
import com.zenkit.notes.ui.components.FilterPill
import com.zenkit.notes.ui.components.LibraryPickerDialog
import com.zenkit.notes.ui.components.NotesLoading
import com.zenkit.notes.ui.components.NotesSheet
import com.zenkit.notes.ui.components.NotesSnackbarHost
import com.zenkit.notes.ui.components.PopupMenuItem
import com.zenkit.notes.ui.components.PopupMenuSurface
import com.zenkit.notes.ui.components.RemovableTagChip
import com.zenkit.notes.ui.components.TextFieldValueSaver
import com.zenkit.notes.ui.components.noteTimeText
import com.zenkit.notes.ui.components.pressable
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesPalette
import com.zenkit.notes.ui.theme.NotesShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    state: EditorUiState,
    availableTags: List<String>,
    libraries: List<Library>,
    libraryCounts: Map<Long, Int>,
    gestureGuard: Boolean,
    autoSave: Boolean,
    imageStore: ImageStore,
    snackbarHostState: SnackbarHostState,
    viewModel: NotesViewModel,
) {
    val palette = LocalNotesPalette.current
    val zone = remember { ZoneId.systemDefault() }
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val tops = remember { mutableStateMapOf<Long, Float>() }
    val heights = remember { mutableStateMapOf<Long, Float>() }
    val focusers = remember { mutableStateMapOf<Long, FocusRequester>() }

    var showMenu by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    var showTagDialog by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    var showLibraryDialog by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    var showOutline by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    var showBlockTypeSheet by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    var confirmDeleteBlocks by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    // Saved across configuration changes (rotation, resizing) so the photo picker / SAF export
    // result that arrives after the Activity is recreated still targets the right block / format.
    var pickImageBlockId by rememberSaveable(state.sessionId) { mutableStateOf<Long?>(null) }
    var showExportSheet by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    var pendingExportFormat by rememberSaveable(state.sessionId) { mutableStateOf<ExportFormat?>(null) }
    val exporting by viewModel.exporting.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(9),
    ) { uris ->
        val target = pickImageBlockId
        pickImageBlockId = null
        if (target != null) viewModel.onPickImagesResult(target, uris)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val uri = result.data?.data
        val format = pendingExportFormat
        pendingExportFormat = null
        if (result.resultCode == Activity.RESULT_OK && uri != null && format != null) {
            viewModel.exportCurrentNote(format, uri)
        }
    }

    fun startExport(format: ExportFormat) {
        pendingExportFormat = format
        val title = NoteText.displayTitle(state.title, state.blocks, 40)
            .ifBlank { context.getString(R.string.note_untitled) }
        val fileName = NoteExport.exportFileName(
            prefix = context.getString(R.string.export_file_prefix),
            title = title,
            extension = format.ext,
            nowMillis = System.currentTimeMillis(),
            zone = zone,
        )
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = format.mime
            putExtra(Intent.EXTRA_TITLE, fileName)
        }
        runCatching { exportLauncher.launch(intent) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is NotesEvent.PickImages) {
                pickImageBlockId = event.blockId
                runCatching {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
        }
    }

    LaunchedEffect(state.isSelecting) {
        if (state.isSelecting) focusManager.clearFocus()
    }

    // Focus requests are one-shot: remember the last handled nonce so a configuration change
    // does not replay a stale request and pull focus / cursor back to an old block.
    var handledTitleFocusNonce by rememberSaveable(state.sessionId) { mutableStateOf(0L) }
    LaunchedEffect(state.focusRequest?.nonce) {
        val req = state.focusRequest ?: return@LaunchedEffect
        if (state.isLoading) return@LaunchedEffect
        if (req.blockId != TITLE_FOCUS_ID) return@LaunchedEffect
        if (req.nonce <= handledTitleFocusNonce) return@LaunchedEffect
        handledTitleFocusNonce = req.nonce
        delay(30)
        runCatching { focusers[TITLE_FOCUS_ID]?.requestFocus() }
    }

    val nowMillis by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }

    Scaffold(
        containerColor = palette.background,
        snackbarHost = { NotesSnackbarHost(hostState = snackbarHostState) },
        topBar = {
            EditorTopBar(
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                isClosing = state.isClosing,
                onBack = { viewModel.closeEditor() },
                onUndo = { viewModel.undo() },
                onRedo = { viewModel.redo() },
                onDone = { viewModel.closeEditor() },
                menuOpen = showMenu,
                onMenuToggle = { showMenu = !showMenu },
                onDismissMenu = { showMenu = false },
                menuContent = {
                    PopupMenuItem(
                        text = stringResource(if (state.pinned) R.string.editor_menu_unpin else R.string.editor_menu_pin),
                        icon = if (state.pinned) AppIconKind.PinFilled else AppIconKind.Pin,
                        tint = palette.text,
                        onClick = {
                            showMenu = false
                            viewModel.togglePinned()
                        },
                    )
                    PopupMenuItem(
                        text = stringResource(R.string.editor_menu_library),
                        icon = AppIconKind.Library,
                        tint = palette.text,
                        onClick = {
                            showMenu = false
                            showLibraryDialog = true
                        },
                    )
                    PopupMenuItem(
                        text = stringResource(R.string.editor_menu_export),
                        icon = AppIconKind.Export,
                        tint = palette.text,
                        onClick = {
                            showMenu = false
                            showExportSheet = true
                        },
                    )
                    PopupMenuItem(
                        text = stringResource(R.string.editor_menu_outline),
                        icon = AppIconKind.Outline,
                        tint = palette.text,
                        onClick = {
                            showMenu = false
                            showOutline = true
                        },
                    )
                    PopupMenuItem(
                        text = stringResource(R.string.editor_menu_delete),
                        icon = AppIconKind.Trash,
                        tint = palette.danger,
                        onClick = {
                            showMenu = false
                            showDeleteDialog = true
                        },
                    )
                },
            )
        },
    ) { inner ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentAlignment = Alignment.Center,
            ) {
                NotesLoading()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .consumeWindowInsets(inner)
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
            ) {
                EditorMetaRow(
                    state = state,
                    nowMillis = nowMillis,
                    zone = zone,
                    autoSave = autoSave,
                    palette = palette,
                    onOpenOutline = { showOutline = true },
                )
                Spacer(Modifier.height(8.dp))
                TitleField(
                    state = state,
                    palette = palette,
                    focusers = focusers,
                    onTitleChange = viewModel::onTitleChange,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EditorLibraryChip(
                        library = libraries.firstOrNull { it.id == state.libraryId },
                        palette = palette,
                        onClick = { showLibraryDialog = true },
                    )
                    state.tags.forEach { tag ->
                        RemovableTagChip(
                            text = tag,
                            onRemove = { viewModel.onRemoveTag(tag) },
                        )
                    }
                    AddTagChip(palette = palette, onClick = { showTagDialog = true })
                }
                Spacer(Modifier.height(6.dp))
            }

            Box(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 8.dp),
                ) {
                    state.blocks.forEachIndexed { index, block ->
                        key(block.id) {
                            BlockRow(
                                block = block,
                                numberedIndex = numberedIndex(state.blocks, index),
                                blocks = state.blocks,
                                palette = palette,
                                selecting = state.isSelecting,
                                selected = block.id in state.selectedBlockIds,
                                gestureGuard = gestureGuard,
                                focusRequest = state.focusRequest,
                                tableCursor = state.tableCursor,
                                focusers = focusers,
                                tops = tops,
                                heights = heights,
                                viewModel = viewModel,
                                imageStore = imageStore,
                                onRequestPickImage = { id ->
                                    pickImageBlockId = id
                                    runCatching {
                                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(140.dp))
                }
            }

            val slash = state.slash
            val rangeSelection = state.rangeSelection
            val panelMode = when {
                slash != null -> EditorBottomPanel.SLASH
                state.isSelecting -> EditorBottomPanel.SELECTING
                rangeSelection != null -> EditorBottomPanel.FORMAT
                else -> EditorBottomPanel.TOOLBAR
            }
            var lastSlash by remember { mutableStateOf<SlashState?>(null) }
            var lastRange by remember { mutableStateOf<BlockSelection?>(null) }
            LaunchedEffect(slash) {
                if (slash != null) lastSlash = slash
            }
            LaunchedEffect(rangeSelection) {
                if (rangeSelection != null) lastRange = rangeSelection
            }
            AnimatedContent(
                targetState = panelMode,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 })
                        .togetherWith(fadeOut(tween(120)) + slideOutVertically(tween(150)) { -it / 6 })
                },
                label = "editorBottomPanel",
            ) { mode ->
                when (mode) {
                    EditorBottomPanel.SLASH -> {
                        val current = slash ?: lastSlash
                        if (current != null) {
                            SlashPanel(
                                slash = current,
                                palette = palette,
                                onCommand = viewModel::onSlashCommand,
                                onDismiss = viewModel::onDismissSlash,
                            )
                        }
                    }

                    EditorBottomPanel.SELECTING -> BlockActionBar(
                        selectedCount = state.selectedBlockIds.size,
                        palette = palette,
                        onSelectAll = viewModel::onSelectAllBlocks,
                        onDone = viewModel::onClearBlockSelection,
                        onToggleTodo = viewModel::onBatchToggleTodo,
                        onFormat = { showBlockTypeSheet = true },
                        onCopy = viewModel::onBatchCopy,
                        onCut = viewModel::onBatchCut,
                        onDelete = { confirmDeleteBlocks = true },
                        onIndent = { viewModel.onShiftIndentSelected(1) },
                        onOutdent = { viewModel.onShiftIndentSelected(-1) },
                        onMoveUp = { viewModel.onMoveSelected(-1) },
                        onMoveDown = { viewModel.onMoveSelected(1) },
                    )

                    EditorBottomPanel.FORMAT -> {
                        val current = rangeSelection ?: lastRange
                        if (current != null) {
                            FormatPanel(
                                state = state,
                                selection = current,
                                palette = palette,
                                onFlag = viewModel::onFormatFlag,
                                onTextColor = viewModel::onTextColor,
                                onHighlightColor = viewModel::onHighlightColor,
                                onClose = viewModel::onDismissSelectionMenu,
                            )
                        }
                    }

                    EditorBottomPanel.TOOLBAR -> FloatingToolbar(
                        palette = palette,
                        onEdit = {
                            val sel = state.selection
                            val focused = state.focusedBlockId
                            val candidate = state.blocks.firstOrNull { it.id == sel?.blockId }
                                ?: state.blocks.firstOrNull { it.id == focused }
                                ?: state.blocks.lastOrNull { it.type.isText }
                            if (candidate != null) {
                                if (candidate.type.isText) {
                                    viewModel.requestFocusBlock(candidate.id)
                                } else {
                                    viewModel.onInsertBlockAfter(candidate.id)
                                }
                            } else {
                                viewModel.onInsertBlockAfter(null)
                            }
                        },
                        onInsert = { viewModel.onInsertMenuAtEnd() },
                    )
                }
            }
        }
    }

    if (showExportSheet) {
        NotesSheet(onDismissRequest = { showExportSheet = false }) {
            ExportSheetContent(
                palette = palette,
                exporting = exporting,
                onPick = { format ->
                    showExportSheet = false
                    startExport(format)
                },
            )
        }
    }

    if (showOutline) {
        NotesSheet(onDismissRequest = { showOutline = false }) {
            OutlineContent(
                items = state.outline,
                palette = palette,
                onJump = { blockId ->
                    showOutline = false
                    val targetPx = ((tops[blockId] ?: 0f) - 16f * density.density).toInt().coerceAtLeast(0)
                    scope.launch { scrollState.animateScrollTo(targetPx) }
                },
            )
        }
    }

    if (showBlockTypeSheet) {
        NotesSheet(onDismissRequest = { showBlockTypeSheet = false }) {
            BlockTypeSheetContent(
                palette = palette,
                onPick = { type ->
                    showBlockTypeSheet = false
                    viewModel.onBatchConvert(type)
                },
            )
        }
    }

    if (showTagDialog) {
        TagEditDialog(
            initial = state.tagsInput,
            suggestions = availableTags,
            palette = palette,
            onConfirm = { value ->
                showTagDialog = false
                viewModel.onTagsInputChange(value)
            },
            onDismiss = { showTagDialog = false },
        )
    }

    if (showLibraryDialog) {
        LibraryPickerDialog(
            title = stringResource(R.string.editor_library_dialog_title),
            currentId = state.libraryId,
            libraries = libraries,
            counts = libraryCounts,
            palette = palette,
            onSelect = { id ->
                showLibraryDialog = false
                viewModel.setEditorLibrary(id)
            },
            onCreate = { name ->
                showLibraryDialog = false
                viewModel.createLibraryForEditor(name)
            },
            onDismiss = { showLibraryDialog = false },
        )
    }

    if (showDeleteDialog) {
        DeleteNoteDialog(
            onConfirm = {
                showDeleteDialog = false
                viewModel.deleteCurrentNote()
            },
            onDismiss = { showDeleteDialog = false },
        )
    }

    if (confirmDeleteBlocks) {
        val count = state.selectedBlockIds.size
        ConfirmDialog(
            title = stringResource(R.string.block_action_delete_dialog_title, count),
            message = stringResource(R.string.block_action_delete_dialog_message),
            confirmLabel = stringResource(R.string.block_action_delete_confirm),
            onConfirm = {
                confirmDeleteBlocks = false
                viewModel.onBatchDelete()
            },
            onDismiss = { confirmDeleteBlocks = false },
        )
    }
}

private const val TITLE_FOCUS_ID = -1L
private const val MAX_BLOCK_TEXT = 20_000

// ---- Top bar ----

@Composable
private fun EditorTopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    isClosing: Boolean,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onDone: () -> Unit,
    menuOpen: Boolean,
    onMenuToggle: () -> Unit,
    onDismissMenu: () -> Unit,
    menuContent: @Composable () -> Unit,
) {
    val palette = LocalNotesPalette.current
    val density = LocalDensity.current
    val menuOffsetY = with(density) { 44.dp.roundToPx() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding()
            .height(54.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopBarIconButton(
            icon = AppIconKind.Back,
            description = stringResource(R.string.editor_back),
            tint = palette.text,
            onClick = onBack,
        )
        Box {
            TopBarIconButton(
                icon = AppIconKind.More,
                description = stringResource(R.string.editor_menu),
                tint = palette.text,
                onClick = onMenuToggle,
            )
            if (menuOpen) {
                Popup(
                    // The menu button sits on the start side of the top bar; align the menu to it
                    // instead of clamping against the screen edge.
                    alignment = Alignment.TopStart,
                    offset = androidx.compose.ui.unit.IntOffset(0, menuOffsetY),
                    onDismissRequest = onDismissMenu,
                    properties = PopupProperties(focusable = true),
                ) {
                    PopupMenuSurface(modifier = Modifier.width(200.dp)) {
                        menuContent()
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        TopBarIconButton(
            icon = AppIconKind.Undo,
            description = stringResource(R.string.editor_undo),
            tint = if (canUndo) palette.text else palette.muted.copy(alpha = 0.35f),
            enabled = canUndo,
            onClick = onUndo,
        )
        TopBarIconButton(
            icon = AppIconKind.Redo,
            description = stringResource(R.string.editor_redo),
            tint = if (canRedo) palette.text else palette.muted.copy(alpha = 0.35f),
            enabled = canRedo,
            onClick = onRedo,
        )
        Spacer(Modifier.width(4.dp))
        Surface(
            shape = NotesShapes.Pill,
            color = if (isClosing) palette.accent.copy(alpha = 0.6f) else palette.accent,
            contentColor = palette.onAccent,
            modifier = Modifier
                .clip(NotesShapes.Pill)
                .pressable(enabled = !isClosing, scaleDown = 0.93f, onClick = onDone),
        ) {
            Text(
                text = stringResource(R.string.editor_done),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.width(6.dp))
    }
}

@Composable
private fun TopBarIconButton(
    icon: AppIconKind,
    description: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .pressable(enabled = enabled, scaleDown = 0.88f, onClick = onClick)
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
    }
}

// ---- Header ----

@Composable
private fun EditorMetaRow(
    state: EditorUiState,
    nowMillis: Long,
    zone: ZoneId,
    autoSave: Boolean,
    palette: NotesPalette,
    onOpenOutline: () -> Unit,
) {
    val updated = state.updatedAt ?: state.savedAt
    val wordText = stringResource(R.string.editor_word_count, state.stats.wordCount)
    val timeText = if (updated != null && updated > 0) {
        stringResource(R.string.editor_updated_at, noteTimeText(updated, nowMillis, zone))
    } else {
        null
    }
    val statusText = when {
        state.saveFailed -> stringResource(R.string.editor_save_failed)
        state.isSaving -> stringResource(R.string.editor_saving)
        state.hasUnsavedChanges && !autoSave -> stringResource(R.string.editor_unsaved_manual)
        else -> null
    }
    val meta = listOfNotNull(timeText, wordText, statusText).joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(if (state.isNew) R.string.editor_new_title else R.string.editor_edit_title),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = meta,
                style = MaterialTheme.typography.labelMedium,
                color = if (state.saveFailed) palette.danger else palette.muted,
            )
        }
        if (state.outline.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .clip(NotesShapes.Pill)
                    .pressable(scaleDown = 0.94f, onClick = onOpenOutline)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    kind = AppIconKind.Outline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = palette.accent,
                    strokeWidth = 1.9.dp,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.editor_outline),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                )
            }
        }
    }
}

@Composable
private fun TitleField(
    state: EditorUiState,
    palette: NotesPalette,
    focusers: SnapshotStateMap<Long, FocusRequester>,
    onTitleChange: (String) -> Unit,
) {
    val titleFocus = remember(state.sessionId) { FocusRequester() }
    DisposableEffect(state.sessionId) {
        focusers[TITLE_FOCUS_ID] = titleFocus
        onDispose {
            if (focusers[TITLE_FOCUS_ID] === titleFocus) focusers.remove(TITLE_FOCUS_ID)
        }
    }
    var value by rememberSaveable(state.sessionId, stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue(state.title))
    }
    LaunchedEffect(state.title) {
        if (value.text != state.title) {
            value = value.copy(text = state.title, selection = TextRange(state.title.length))
        }
    }
    var titleFocusRequested by rememberSaveable(state.sessionId) { mutableStateOf(false) }
    LaunchedEffect(state.sessionId, state.isLoading) {
        // Only pull focus to the title once per session; a configuration change must not steal
        // focus back from the body block the user is editing.
        if (!state.isLoading && state.isNew && !titleFocusRequested) {
            titleFocusRequested = true
            delay(140)
            runCatching { titleFocus.requestFocus() }
        }
    }
    val titleStyle = MaterialTheme.typography.titleLarge.copy(color = palette.text, lineHeight = 30.sp)
    BasicTextField(
        value = value,
        onValueChange = { raw ->
            val filtered = raw.text.replace("\n", "")
            val limited = NoteDraftPolicy.limitTitle(filtered)
            val next = if (limited != raw.text) {
                raw.copy(text = limited, selection = TextRange(limited.length))
            } else {
                raw
            }
            value = next
            if (next.text != state.title) onTitleChange(next.text)
        },
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(titleFocus),
        textStyle = titleStyle,
        cursorBrush = SolidColor(palette.accent),
        decorationBox = { inner ->
            Box {
                if (value.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.editor_title_placeholder),
                        style = titleStyle.copy(color = palette.muted.copy(alpha = 0.6f)),
                    )
                }
                inner()
            }
        },
    )
}

@Composable
private fun AddTagChip(palette: NotesPalette, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(NotesShapes.Pill)
            .pressable(scaleDown = 0.94f, onClick = onClick),
        shape = NotesShapes.Pill,
        color = Color.Transparent,
        border = BorderStroke(1.dp, palette.hairline),
        contentColor = palette.muted,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = AppIconKind.Tag,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = palette.muted,
                strokeWidth = 1.8.dp,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.editor_tag_add),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun EditorLibraryChip(library: Library?, palette: NotesPalette, onClick: () -> Unit) {
    val hasLibrary = library != null
    val addLabel = stringResource(R.string.editor_library_add)
    val label = library?.name ?: addLabel
    val chipLabel = stringResource(R.string.editor_library_chip)
    val description = if (library != null) "$chipLabel：${library.name}" else addLabel
    val fg = if (hasLibrary) palette.onAccentSoft else palette.muted
    Surface(
        modifier = Modifier
            .clip(NotesShapes.Pill)
            .pressable(scaleDown = 0.94f, onClick = onClick)
            .semantics { contentDescription = description },
        shape = NotesShapes.Pill,
        color = if (hasLibrary) palette.accentSoft else Color.Transparent,
        border = if (hasLibrary) null else BorderStroke(1.dp, palette.hairline),
        contentColor = fg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = AppIconKind.Library,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = fg,
                strokeWidth = 1.8.dp,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---- Blocks ----

@Composable
private fun BlockRow(
    block: Block,
    numberedIndex: Int,
    blocks: List<Block>,
    palette: NotesPalette,
    selecting: Boolean,
    selected: Boolean,
    gestureGuard: Boolean,
    focusRequest: FocusRequest?,
    tableCursor: TableCursor?,
    focusers: SnapshotStateMap<Long, FocusRequester>,
    tops: SnapshotStateMap<Long, Float>,
    heights: SnapshotStateMap<Long, Float>,
    viewModel: NotesViewModel,
    imageStore: ImageStore,
    onRequestPickImage: (Long) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val focusRequester = remember(block.id) { FocusRequester() }
    var dragOffset by remember(block.id) { mutableFloatStateOf(0f) }
    var dragging by remember(block.id) { mutableStateOf(false) }
    val swipeSelect by rememberUpdatedState(newValue = { viewModel.onToggleBlockSelected(block.id) })
    val handleLabel = stringResource(R.string.block_handle)

    DisposableEffect(block.id) {
        focusers[block.id] = focusRequester
        onDispose {
            if (focusers[block.id] === focusRequester) focusers.remove(block.id)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (!dragging) {
                    tops[block.id] = coords.positionInParent().y
                    heights[block.id] = coords.size.height.toFloat()
                }
            }
            .graphicsLayer {
                translationY = dragOffset
                alpha = if (dragging) 0.88f else 1f
                shadowElevation = if (dragging) 10.dp.toPx() else 0f
            }
            // Lift the dragged block above its neighbours while it travels over them.
            .zIndex(if (dragging) 1f else 0f)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(44.dp)
                .clip(CircleShape)
                .pointerInput(block.id) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            dragging = true
                            dragOffset = 0f
                            focusManager.clearFocus()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            dragOffset += amount.y
                        },
                        onDragEnd = {
                            val myTop = tops[block.id]
                            if (myTop != null) {
                                val myCenter = myTop + (heights[block.id] ?: 0f) / 2f + dragOffset
                                var target = blocks.indexOfFirst { it.id == block.id }.coerceAtLeast(0)
                                var best = Float.MAX_VALUE
                                blocks.forEachIndexed { i, b ->
                                    val top = tops[b.id] ?: return@forEachIndexed
                                    val center = top + (heights[b.id] ?: 0f) / 2f
                                    val dist = kotlin.math.abs(center - myCenter)
                                    if (dist < best) {
                                        best = dist
                                        target = i
                                    }
                                }
                                viewModel.onMoveBlock(block.id, target)
                            }
                            dragOffset = 0f
                            dragging = false
                        },
                        onDragCancel = {
                            dragOffset = 0f
                            dragging = false
                        },
                    )
                }
                .clickable { viewModel.onToggleBlockSelected(block.id) }
                .semantics {
                    contentDescription = handleLabel
                    this.selected = selected
                },
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(palette.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.Check,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = palette.onAccent,
                        strokeWidth = 2.4.dp,
                    )
                }
            } else {
                AppIcon(
                    kind = AppIconKind.Drag,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = palette.muted.copy(alpha = if (selecting) 0.4f else 0.7f),
                    strokeWidth = 1.8.dp,
                )
            }
        }

        val swipeModifier = if (gestureGuard || selecting) {
            Modifier
        } else {
            Modifier.pointerInput(block.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val threshold = viewConfiguration.touchSlop * 4f
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dx = change.position.x - down.position.x
                        val dy = change.position.y - down.position.y
                        if (dx > threshold && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.5f) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            swipeSelect()
                            break
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .clip(NotesShapes.Block)
                .background(if (selected) palette.accentSoft.copy(alpha = 0.55f) else Color.Transparent)
                .then(swipeModifier)
                // List items shift right by one step per nesting level.
                .padding(start = 6.dp + (BlockIndent.normalize(block.type, block.indent) * 20).dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
        ) {
            BlockContent(
                block = block,
                numberedIndex = numberedIndex,
                palette = palette,
                focusRequester = focusRequester,
                focusRequest = focusRequest,
                tableCursor = tableCursor,
                viewModel = viewModel,
                imageStore = imageStore,
                onRequestPickImage = onRequestPickImage,
            )
        }
    }
}

private fun numberedIndex(blocks: List<Block>, index: Int): Int {
    // Only the numbered items of the same nesting level form a run, so each level restarts at 1.
    val level = blocks[index].indent
    var n = 1
    var i = index - 1
    while (i >= 0 && blocks[i].type == BlockType.NUMBERED && blocks[i].indent == level) {
        n++
        i--
    }
    return n
}

@Composable
private fun BlockContent(
    block: Block,
    numberedIndex: Int,
    palette: NotesPalette,
    focusRequester: FocusRequester,
    focusRequest: FocusRequest?,
    tableCursor: TableCursor?,
    viewModel: NotesViewModel,
    imageStore: ImageStore,
    onRequestPickImage: (Long) -> Unit,
) {
    val style = blockStyle(block, palette)
    when (block.type) {
        BlockType.DIVIDER -> DividerBlock(palette)
        BlockType.IMAGE -> ImageBlock(
            block = block,
            palette = palette,
            imageStore = imageStore,
            onAdd = { onRequestPickImage(block.id) },
            onRemove = { name -> viewModel.onRemoveImage(block.id, name) },
        )
        BlockType.TABLE -> TableBlock(
            block = block,
            palette = palette,
            tableCursor = tableCursor?.takeIf { it.blockId == block.id },
            viewModel = viewModel,
        )
        BlockType.QUOTE -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.accent.copy(alpha = 0.55f)),
            )
            Spacer(Modifier.width(10.dp))
            BlockTextField(
                block = block,
                placeholder = stringResource(R.string.editor_quote_placeholder),
                textStyle = style,
                palette = palette,
                focusRequester = focusRequester,
                focusRequest = focusRequest,
                viewModel = viewModel,
                modifier = Modifier.weight(1f),
            )
        }
        BlockType.HIGHLIGHT -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(NotesShapes.Block)
                .background(palette.highlightSoft)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            BlockTextField(
                block = block,
                placeholder = stringResource(R.string.editor_highlight_placeholder),
                textStyle = style,
                palette = palette,
                focusRequester = focusRequester,
                focusRequest = focusRequest,
                viewModel = viewModel,
            )
        }
        BlockType.CODE -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(NotesShapes.Block)
                .background(palette.codeBackground)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            BlockTextField(
                block = block,
                placeholder = stringResource(R.string.editor_code_placeholder),
                textStyle = style,
                palette = palette,
                focusRequester = focusRequester,
                focusRequest = focusRequest,
                viewModel = viewModel,
            )
        }
        BlockType.TODO -> Row(modifier = Modifier.fillMaxWidth()) {
            TodoCheckbox(
                checked = block.checked,
                palette = palette,
                onClick = { viewModel.onToggleTodo(block.id) },
            )
            Spacer(Modifier.width(8.dp))
            BlockTextField(
                block = block,
                placeholder = stringResource(R.string.editor_todo_placeholder),
                textStyle = style,
                palette = palette,
                focusRequester = focusRequester,
                focusRequest = focusRequest,
                viewModel = viewModel,
                modifier = Modifier.weight(1f),
            )
        }
        BlockType.BULLET -> Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "•",
                modifier = Modifier
                    .width(20.dp)
                    .padding(top = 1.dp),
                style = style,
                color = palette.text,
            )
            BlockTextField(
                block = block,
                placeholder = stringResource(R.string.editor_bullet_placeholder),
                textStyle = style,
                palette = palette,
                focusRequester = focusRequester,
                focusRequest = focusRequest,
                viewModel = viewModel,
                modifier = Modifier.weight(1f),
            )
        }
        BlockType.NUMBERED -> Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "$numberedIndex.",
                modifier = Modifier
                    .width(26.dp)
                    .padding(top = 1.dp),
                style = style,
                color = palette.text,
            )
            BlockTextField(
                block = block,
                placeholder = stringResource(R.string.editor_bullet_placeholder),
                textStyle = style,
                palette = palette,
                focusRequester = focusRequester,
                focusRequest = focusRequest,
                viewModel = viewModel,
                modifier = Modifier.weight(1f),
            )
        }
        else -> BlockTextField(
            block = block,
            placeholder = placeholderFor(block.type),
            textStyle = style,
            palette = palette,
            focusRequester = focusRequester,
            focusRequest = focusRequest,
            viewModel = viewModel,
        )
    }
}

private fun blockStyle(block: Block, palette: NotesPalette): TextStyle {
    val base = when (block.type) {
        BlockType.HEADING1 -> TextStyle(fontSize = 24.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
        BlockType.HEADING2 -> TextStyle(fontSize = 20.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
        BlockType.HEADING3 -> TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold)
        BlockType.SUBTITLE -> TextStyle(fontSize = 15.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)
        BlockType.QUOTE -> TextStyle(fontSize = 15.sp, lineHeight = 25.sp)
        BlockType.CODE -> TextStyle(fontSize = 14.sp, lineHeight = 22.sp, fontFamily = FontFamily.Monospace)
        else -> TextStyle(fontSize = 16.sp, lineHeight = 26.sp)
    }
    return base.copy(color = palette.text)
}

@Composable
private fun placeholderFor(type: BlockType): String = when (type) {
    BlockType.HEADING1 -> stringResource(R.string.editor_heading1_placeholder)
    BlockType.HEADING2 -> stringResource(R.string.editor_heading2_placeholder)
    BlockType.HEADING3 -> stringResource(R.string.editor_heading3_placeholder)
    BlockType.SUBTITLE -> stringResource(R.string.editor_subtitle_placeholder)
    else -> stringResource(R.string.editor_block_placeholder)
}

@Composable
private fun BlockTextField(
    block: Block,
    placeholder: String,
    textStyle: TextStyle,
    palette: NotesPalette,
    focusRequester: FocusRequester,
    focusRequest: FocusRequest?,
    viewModel: NotesViewModel,
    modifier: Modifier = Modifier,
) {
    var value by rememberSaveable(block.id, stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue(block.text, selection = TextRange(block.text.length)))
    }

    LaunchedEffect(block.text) {
        if (value.text != block.text) {
            val sel = value.selection
            val start = sel.start.coerceIn(0, block.text.length)
            val end = sel.end.coerceIn(0, block.text.length)
            value = if (sel.collapsed) {
                TextFieldValue(block.text, selection = TextRange(start))
            } else {
                TextFieldValue(block.text, selection = TextRange(start, end))
            }
        }
    }

    var handledFocusNonce by rememberSaveable(block.id) { mutableStateOf(0L) }
    LaunchedEffect(focusRequest?.nonce, block.id) {
        val req = focusRequest
        if (req == null || req.blockId != block.id) return@LaunchedEffect
        if (req.nonce <= handledFocusNonce) return@LaunchedEffect
        handledFocusNonce = req.nonce
        val cursor = req.cursor.coerceIn(0, value.text.length)
        value = value.copy(selection = TextRange(cursor))
        delay(60)
        runCatching { focusRequester.requestFocus() }
    }

    val transformation = remember(block.ranges, palette.isDark) {
        VisualTransformation { input ->
            TransformedText(buildInlineAnnotated(input.text, block.ranges, palette), OffsetMapping.Identity)
        }
    }

    val effectiveStyle = if (block.type == BlockType.TODO && block.checked) {
        textStyle.copy(color = palette.muted, textDecoration = TextDecoration.LineThrough)
    } else {
        textStyle
    }

    BasicTextField(
        value = value,
        onValueChange = { raw ->
            val limited = if (raw.text.length > MAX_BLOCK_TEXT) {
                val text = TextUtil.takeCodePoints(raw.text, MAX_BLOCK_TEXT)
                raw.copy(
                    text = text,
                    selection = TextRange(
                        raw.selection.start.coerceAtMost(text.length),
                        raw.selection.end.coerceAtMost(text.length),
                    ),
                )
            } else {
                raw
            }
            value = limited
            viewModel.onBlockTextChange(block.id, limited.text, limited.selection.min, limited.selection.max)
        },
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { state ->
                if (state.isFocused) viewModel.onBlockFocused(block.id)
            }
            .onPreviewKeyEvent { event ->
                val atStart = value.selection.collapsed && value.selection.start == 0
                when {
                    // Tab / Shift+Tab change the nesting level of list items instead of moving focus.
                    event.type == KeyEventType.KeyDown && event.key == Key.Tab && block.type.isList -> {
                        viewModel.onIndentBlock(block.id, event.isShiftPressed)
                        true
                    }
                    event.type == KeyEventType.KeyDown && event.key == Key.Backspace && atStart -> {
                        viewModel.onBlockBackspaceAtStart(block.id)
                        true
                    }
                    else -> false
                }
            },
        textStyle = effectiveStyle,
        cursorBrush = SolidColor(palette.accent),
        visualTransformation = transformation,
        decorationBox = { inner ->
            Box(modifier = Modifier.fillMaxWidth()) {
                if (value.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = effectiveStyle.copy(color = palette.muted.copy(alpha = 0.65f)),
                    )
                }
                inner()
            }
        },
    )
}

private fun buildInlineAnnotated(
    text: String,
    ranges: List<InlineRange>,
    palette: NotesPalette,
): AnnotatedString {
    if (text.isEmpty() || ranges.isEmpty()) return AnnotatedString(text)
    val segments = InlineFormat.segments(text, ranges)
    return buildAnnotatedString {
        for (seg in segments) {
            val start = length
            append(text, seg.start, seg.end)
            if (seg.hasStyle) {
                addStyle(spanStyleOf(seg), start, length)
            }
        }
    }
}

private fun spanStyleOf(seg: InlineRange): SpanStyle {
    val decorations = ArrayList<TextDecoration>(2)
    if (seg.underline) decorations.add(TextDecoration.Underline)
    if (seg.strike) decorations.add(TextDecoration.LineThrough)
    val hasHighlight = seg.highlight in 1..6
    val hasColor = seg.color in 1..6
    val background = if (hasHighlight) parseHex(ExportColors.highlightColors[seg.highlight]) else Color.Unspecified
    val color = when {
        hasColor -> parseHex(ExportColors.textColors[seg.color])
        hasHighlight -> Color(0xFF1F1F1F)
        else -> Color.Unspecified
    }
    return SpanStyle(
        color = color,
        background = background,
        fontWeight = if (seg.bold) FontWeight.Bold else null,
        fontStyle = if (seg.italic) FontStyle.Italic else null,
        textDecoration = if (decorations.isEmpty()) null else TextDecoration.combine(decorations),
    )
}

private fun parseHex(hex: String): Color = Color(android.graphics.Color.parseColor(hex))

@Composable
private fun TodoCheckbox(checked: Boolean, palette: NotesPalette, onClick: () -> Unit) {
    val desc = stringResource(if (checked) R.string.todo_checked else R.string.todo_unchecked)
    Box(
        modifier = Modifier
            .padding(top = 3.dp)
            .size(23.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (checked) palette.accent else Color.Transparent)
            .border(BorderStroke(1.6.dp, if (checked) palette.accent else palette.muted), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            AppIcon(
                kind = AppIconKind.Check,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = palette.onAccent,
                strokeWidth = 2.4.dp,
            )
        }
    }
}

@Composable
private fun DividerBlock(palette: NotesPalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.muted.copy(alpha = 0.4f)),
        )
    }
}

@Composable
private fun ImageBlock(
    block: Block,
    palette: NotesPalette,
    imageStore: ImageStore,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        val images = block.images
        if (images.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NotesShapes.Block)
                    .border(BorderStroke(1.dp, palette.hairline), NotesShapes.Block)
                    .clickable(onClick = onAdd)
                    .padding(vertical = 22.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    kind = AppIconKind.Image,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = palette.muted,
                    strokeWidth = 1.8.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.image_block_add),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                )
            }
        } else if (images.size == 1) {
            ImageCell(
                name = images[0],
                imageStore = imageStore,
                palette = palette,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.6f),
                onRemove = { onRemove(images[0]) },
            )
        } else if (images.size == 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                images.forEach { name ->
                    ImageCell(
                        name = name,
                        imageStore = imageStore,
                        palette = palette,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                        onRemove = { onRemove(name) },
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                images.chunked(3).forEach { rowImages ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        rowImages.forEach { name ->
                            ImageCell(
                                name = name,
                                imageStore = imageStore,
                                palette = palette,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                onRemove = { onRemove(name) },
                            )
                        }
                        repeat(3 - rowImages.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageCell(
    name: String,
    imageStore: ImageStore,
    palette: NotesPalette,
    modifier: Modifier = Modifier,
    onRemove: () -> Unit,
) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, name) {
        value = withContext(Dispatchers.IO) {
            runCatching { imageStore.loadBitmap(name)?.asImageBitmap() }.getOrNull()
        }
    }
    val removeDesc = stringResource(R.string.image_block_remove)
    Box(modifier = modifier.clip(NotesShapes.Block).background(palette.surfaceAlt)) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = stringResource(R.string.image_block_missing),
                modifier = Modifier.align(Alignment.Center),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(24.dp)
                .clip(CircleShape)
                .background(palette.scrim)
                .clickable(onClick = onRemove)
                .semantics { contentDescription = removeDesc },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = AppIconKind.Close,
                contentDescription = null,
                modifier = Modifier.size(11.dp),
                tint = Color.White,
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun TableBlock(block: Block, palette: NotesPalette, tableCursor: TableCursor?, viewModel: NotesViewModel) {
    val table = block.table ?: TableData()
    // A cursor left over from an earlier table shape is ignored until the user touches a cell again.
    val activeRow = tableCursor?.row?.takeIf { it in table.rows.indices }
    val activeColumn = tableCursor?.column?.takeIf { it in 0 until table.columnCount }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .border(BorderStroke(1.dp, palette.hairline), RoundedCornerShape(8.dp)),
        ) {
            table.rows.forEachIndexed { r, row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEachIndexed { c, cell ->
                        val isHeader = r == 0
                        val isActive = r == activeRow && c == activeColumn
                        val cellDesc = stringResource(R.string.table_row_column, r + 1, c + 1)
                        val hint = stringResource(R.string.table_cell_hint)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    when {
                                        isActive -> palette.accentSoft.copy(alpha = 0.55f)
                                        isHeader -> palette.tableHeader
                                        else -> Color.Transparent
                                    },
                                )
                                .border(BorderStroke(0.5.dp, palette.hairline))
                                .then(
                                    if (isActive) {
                                        Modifier.border(BorderStroke(1.5.dp, palette.accent))
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                        ) {
                            BasicTextField(
                                value = cell,
                                onValueChange = { raw ->
                                    viewModel.onTableCellChange(block.id, r, c, raw.replace("\n", " "))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { focus ->
                                        if (focus.isFocused) viewModel.onTableCellFocused(block.id, r, c)
                                    }
                                    .semantics { contentDescription = cellDesc },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = palette.text,
                                    fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                cursorBrush = SolidColor(palette.accent),
                                decorationBox = { inner ->
                                    Box {
                                        if (cell.isEmpty()) {
                                            Text(
                                                text = hint,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.muted.copy(alpha = 0.6f),
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TableActionButton(stringResource(R.string.table_add_row), palette, enabled = true) {
                viewModel.onTableAddRow(block.id)
            }
            TableActionButton(stringResource(R.string.table_add_column), palette, enabled = true) {
                viewModel.onTableAddColumn(block.id)
            }
            TableActionButton(stringResource(R.string.table_delete_row), palette, enabled = table.rowCount > 1) {
                viewModel.onTableDeleteRow(block.id)
            }
            TableActionButton(stringResource(R.string.table_delete_column), palette, enabled = table.columnCount > 1) {
                viewModel.onTableDeleteColumn(block.id)
            }
            TableActionButton(stringResource(R.string.table_delete_table), palette, enabled = true, danger = true) {
                viewModel.onTableDelete(block.id)
            }
        }
    }
}

@Composable
private fun TableActionButton(
    label: String,
    palette: NotesPalette,
    enabled: Boolean,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(NotesShapes.Pill)
            .pressable(enabled = enabled, scaleDown = 0.94f, onClick = onClick),
        shape = NotesShapes.Pill,
        color = palette.surfaceAlt,
        contentColor = when {
            !enabled -> palette.muted.copy(alpha = 0.4f)
            danger -> palette.danger
            else -> palette.body
        },
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

// ---- Bottom panels ----

private enum class EditorBottomPanel { SLASH, SELECTING, FORMAT, TOOLBAR }

@Composable
private fun SlashPanel(
    slash: SlashState,
    palette: NotesPalette,
    onCommand: (SlashCommand) -> Unit,
    onDismiss: () -> Unit,
) {
    val dismissLabel = stringResource(R.string.slash_dismiss)
    Surface(
        color = palette.surfaceAlt,
        shape = NotesShapes.Sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 286.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.slash_insert_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .pressable(scaleDown = 0.88f, onClick = onDismiss)
                        .semantics { contentDescription = dismissLabel },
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
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.slash_recent),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                slash.recent.forEach { command ->
                    SlashItem(command = command, palette = palette, onClick = { onCommand(command) })
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.slash_all),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(6.dp))
            slash.rest.chunked(4).forEach { rowCommands ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowCommands.forEach { command ->
                        SlashItem(
                            command = command,
                            palette = palette,
                            onClick = { onCommand(command) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(4 - rowCommands.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SlashItem(
    command: SlashCommand,
    palette: NotesPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(NotesShapes.Control)
            .pressable(scaleDown = 0.94f, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(NotesShapes.Block)
                .background(palette.surface)
                .border(BorderStroke(1.dp, palette.hairline), NotesShapes.Block),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = slashGlyph(command),
                style = MaterialTheme.typography.labelLarge,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = slashLabel(command),
            style = MaterialTheme.typography.labelSmall,
            color = palette.body,
            maxLines = 1,
        )
    }
}

private fun slashGlyph(command: SlashCommand): String = when (command) {
    SlashCommand.HEADING1 -> "H1"
    SlashCommand.HEADING2 -> "H2"
    SlashCommand.HEADING3 -> "H3"
    SlashCommand.TODO -> "☑"
    SlashCommand.IMAGE -> "图"
    SlashCommand.TABLE -> "表"
    SlashCommand.DIVIDER -> "—"
    SlashCommand.HIGHLIGHT -> "亮"
    SlashCommand.CODE -> "</>"
    SlashCommand.BULLET -> "•"
    SlashCommand.NUMBERED -> "1."
    SlashCommand.QUOTE -> "“"
    SlashCommand.PARAGRAPH -> "T"
}

@Composable
private fun slashLabel(command: SlashCommand): String = stringResource(
    when (command) {
        SlashCommand.HEADING1 -> R.string.slash_cmd_heading1
        SlashCommand.HEADING2 -> R.string.slash_cmd_heading2
        SlashCommand.HEADING3 -> R.string.slash_cmd_heading3
        SlashCommand.TODO -> R.string.slash_cmd_todo
        SlashCommand.IMAGE -> R.string.slash_cmd_image
        SlashCommand.TABLE -> R.string.slash_cmd_table
        SlashCommand.DIVIDER -> R.string.slash_cmd_divider
        SlashCommand.HIGHLIGHT -> R.string.slash_cmd_highlight
        SlashCommand.CODE -> R.string.slash_cmd_code
        SlashCommand.BULLET -> R.string.slash_cmd_bullet
        SlashCommand.NUMBERED -> R.string.slash_cmd_numbered
        SlashCommand.QUOTE -> R.string.slash_cmd_quote
        SlashCommand.PARAGRAPH -> R.string.slash_cmd_paragraph
    },
)

@Composable
private fun BlockActionBar(
    selectedCount: Int,
    palette: NotesPalette,
    onSelectAll: () -> Unit,
    onDone: () -> Unit,
    onToggleTodo: () -> Unit,
    onFormat: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onDelete: () -> Unit,
    onIndent: () -> Unit,
    onOutdent: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Surface(
        color = palette.surfaceAlt,
        shape = NotesShapes.Sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.block_selected_count, selectedCount),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.text,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onSelectAll) {
                    Text(
                        text = stringResource(R.string.block_select_all),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                    )
                }
                TextButton(onClick = onDone) {
                    Text(
                        text = stringResource(R.string.block_select_done),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BlockActionItem(AppIconKind.Check, stringResource(R.string.block_action_todo), palette.accent, onToggleTodo)
                BlockActionItem(AppIconKind.Edit, stringResource(R.string.block_action_format), palette.accent, onFormat)
                BlockActionItem(AppIconKind.Copy, stringResource(R.string.block_action_copy), palette.accent, onCopy)
                BlockActionItem(AppIconKind.Cut, stringResource(R.string.block_action_cut), palette.accent, onCut)
                BlockActionItem(AppIconKind.Trash, stringResource(R.string.block_action_delete), palette.danger, onDelete)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                BlockActionItem(AppIconKind.MoveUp, stringResource(R.string.block_action_move_up), palette.accent, onMoveUp)
                BlockActionItem(AppIconKind.MoveDown, stringResource(R.string.block_action_move_down), palette.accent, onMoveDown)
                BlockActionItem(AppIconKind.Indent, stringResource(R.string.block_action_indent), palette.accent, onIndent)
                BlockActionItem(AppIconKind.Outdent, stringResource(R.string.block_action_outdent), palette.accent, onOutdent)
            }
        }
    }
}

@Composable
private fun BlockActionItem(
    icon: AppIconKind,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(NotesShapes.Control)
            .pressable(scaleDown = 0.92f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(
            kind = icon,
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = tint,
            strokeWidth = 1.9.dp,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

@Composable
private fun FormatPanel(
    state: EditorUiState,
    selection: BlockSelection,
    palette: NotesPalette,
    onFlag: (InlineFlag) -> Unit,
    onTextColor: (Int) -> Unit,
    onHighlightColor: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val block = state.selectedTextBlock
    val text = block?.text.orEmpty()
    val ranges = block?.ranges.orEmpty()
    val start = selection.start.coerceIn(0, text.length)
    val end = selection.end.coerceIn(0, text.length)

    val boldAll = remember(text, ranges, start, end) {
        InlineFormat.selectionAll(text, ranges, start, end) { it.bold }
    }
    val italicAll = remember(text, ranges, start, end) {
        InlineFormat.selectionAll(text, ranges, start, end) { it.italic }
    }
    val underlineAll = remember(text, ranges, start, end) {
        InlineFormat.selectionAll(text, ranges, start, end) { it.underline }
    }
    val strikeAll = remember(text, ranges, start, end) {
        InlineFormat.selectionAll(text, ranges, start, end) { it.strike }
    }
    val activeColor = remember(text, ranges, start, end) {
        (0..6).firstOrNull { idx -> InlineFormat.selectionAll(text, ranges, start, end) { it.color == idx } }
    }
    val activeHighlight = remember(text, ranges, start, end) {
        (0..6).firstOrNull { idx -> InlineFormat.selectionAll(text, ranges, start, end) { it.highlight == idx } }
    }
    val closeLabel = stringResource(R.string.format_close)
    val colorNames = stringArrayResource(R.array.format_color_names)
    val highlightNames = stringArrayResource(R.array.format_highlight_names)
    val defaultColorName = stringResource(R.string.format_color_default)

    Surface(
        color = palette.surfaceAlt,
        shape = NotesShapes.Sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FormatFlagButton("B", boldAll, palette, FontWeight.Bold, FontStyle.Normal, TextDecoration.None, stringResource(R.string.format_bold)) {
                    onFlag(InlineFlag.BOLD)
                }
                Spacer(Modifier.width(8.dp))
                FormatFlagButton("I", italicAll, palette, FontWeight.Medium, FontStyle.Italic, TextDecoration.None, stringResource(R.string.format_italic)) {
                    onFlag(InlineFlag.ITALIC)
                }
                Spacer(Modifier.width(8.dp))
                FormatFlagButton("U", underlineAll, palette, FontWeight.Medium, FontStyle.Normal, TextDecoration.Underline, stringResource(R.string.format_underline)) {
                    onFlag(InlineFlag.UNDERLINE)
                }
                Spacer(Modifier.width(8.dp))
                FormatFlagButton("S", strikeAll, palette, FontWeight.Medium, FontStyle.Normal, TextDecoration.LineThrough, stringResource(R.string.format_strike)) {
                    onFlag(InlineFlag.STRIKE)
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .pressable(scaleDown = 0.88f, onClick = onClose)
                        .semantics { contentDescription = closeLabel },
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
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.format_text_color),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (0..6).forEach { idx ->
                    val dotColor = if (idx == 0) palette.text else parseHex(ExportColors.textColors[idx])
                    ColorDot(
                        color = dotColor,
                        selected = activeColor == idx,
                        ringColor = palette.accent,
                        palette = palette,
                        label = colorNames.getOrElse(idx) { defaultColorName },
                        isDefault = idx == 0,
                        onClick = { onTextColor(idx) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.format_highlight_color),
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (0..6).forEach { idx ->
                    ColorDot(
                        color = if (idx == 0) palette.surface else parseHex(ExportColors.highlightColors[idx]),
                        selected = activeHighlight == idx,
                        ringColor = palette.accent,
                        palette = palette,
                        label = highlightNames.getOrElse(idx) { defaultColorName },
                        isDefault = idx == 0,
                        onClick = { onHighlightColor(idx) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatFlagButton(
    letter: String,
    selected: Boolean,
    palette: NotesPalette,
    fontWeight: FontWeight,
    fontStyle: FontStyle,
    textDecoration: TextDecoration,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (selected) palette.accentSoft else palette.surface)
            .pressable(scaleDown = 0.9f, onClick = onClick)
            .semantics {
                contentDescription = description
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = TextStyle(
                fontSize = 16.sp,
                fontWeight = fontWeight,
                fontStyle = fontStyle,
                textDecoration = textDecoration,
            ),
            color = if (selected) palette.onAccentSoft else palette.text,
        )
    }
}

@Composable
private fun ColorDot(
    color: Color,
    selected: Boolean,
    ringColor: Color,
    palette: NotesPalette,
    label: String,
    isDefault: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .border(BorderStroke(if (selected) 2.dp else 0.dp, if (selected) ringColor else Color.Transparent), CircleShape)
            .pressable(scaleDown = 0.88f, onClick = onClick)
            .semantics {
                contentDescription = label
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(color)
                .border(BorderStroke(1.dp, if (isDefault) palette.muted.copy(alpha = 0.6f) else palette.hairline), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isDefault) {
                Text(
                    text = "A",
                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = if (palette.isDark) Color(0xFF1F1F1F) else palette.onAccent,
                )
            }
        }
    }
}

@Composable
private fun FloatingToolbar(
    palette: NotesPalette,
    onEdit: () -> Unit,
    onInsert: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = NotesShapes.Pill,
            color = palette.surface,
            border = BorderStroke(1.dp, palette.hairline),
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolbarAction(AppIconKind.Edit, stringResource(R.string.toolbar_edit), palette, onEdit)
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(palette.hairline),
                )
                ToolbarAction(AppIconKind.Plus, stringResource(R.string.toolbar_insert), palette, onInsert)
            }
        }
    }
}

@Composable
private fun ToolbarAction(
    icon: AppIconKind,
    label: String,
    palette: NotesPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(NotesShapes.Pill)
            .pressable(scaleDown = 0.93f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            kind = icon,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
            tint = palette.accent,
            strokeWidth = 2.dp,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = palette.accent,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

// ---- Sheets & dialogs ----

@Composable
private fun OutlineContent(
    items: List<com.zenkit.notes.domain.OutlineItem>,
    palette: NotesPalette,
    onJump: (Long) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
    ) {
        Text(
            text = stringResource(R.string.outline_title),
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
        )
        Spacer(Modifier.height(10.dp))
        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.outline_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        } else {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(NotesShapes.Block)
                            .clickable { onJump(item.blockId) }
                            .padding(start = ((item.level - 1) * 16).dp, top = 11.dp, bottom = 11.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.title,
                            style = when (item.level) {
                                1 -> MaterialTheme.typography.titleMedium
                                2 -> MaterialTheme.typography.titleSmall
                                else -> MaterialTheme.typography.bodyMedium
                            },
                            color = if (item.level == 1) palette.text else palette.body,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockTypeSheetContent(
    palette: NotesPalette,
    onPick: (BlockType) -> Unit,
) {
    val types = listOf(
        BlockType.PARAGRAPH,
        BlockType.HEADING1,
        BlockType.HEADING2,
        BlockType.HEADING3,
        BlockType.SUBTITLE,
        BlockType.TODO,
        BlockType.BULLET,
        BlockType.NUMBERED,
        BlockType.QUOTE,
        BlockType.HIGHLIGHT,
        BlockType.CODE,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
    ) {
        Text(
            text = stringResource(R.string.block_format_sheet_title),
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
        )
        Spacer(Modifier.height(12.dp))
        types.chunked(2).forEach { rowTypes ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowTypes.forEach { type ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(NotesShapes.Control)
                            .clickable { onPick(type) },
                        shape = NotesShapes.Control,
                        color = palette.surfaceAlt,
                    ) {
                        Text(
                            text = blockTypeLabel(type),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.text,
                        )
                    }
                }
                if (rowTypes.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun blockTypeLabel(type: BlockType): String = stringResource(
    when (type) {
        BlockType.PARAGRAPH -> R.string.block_type_paragraph
        BlockType.HEADING1 -> R.string.block_type_heading1
        BlockType.HEADING2 -> R.string.block_type_heading2
        BlockType.HEADING3 -> R.string.block_type_heading3
        BlockType.SUBTITLE -> R.string.block_type_subtitle
        BlockType.TODO -> R.string.block_type_todo
        BlockType.BULLET -> R.string.block_type_bullet
        BlockType.NUMBERED -> R.string.block_type_numbered
        BlockType.QUOTE -> R.string.block_type_quote
        BlockType.DIVIDER -> R.string.block_type_divider
        BlockType.HIGHLIGHT -> R.string.block_type_highlight
        BlockType.CODE -> R.string.block_type_code
        BlockType.IMAGE -> R.string.block_type_image
        BlockType.TABLE -> R.string.block_type_table
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagEditDialog(
    initial: String,
    suggestions: List<String>,
    palette: NotesPalette,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Saved across configuration changes so typed tags and the cursor survive rotation while
    // the dialog stays open.
    var text by rememberSaveable(stateSaver = TextFieldValueSaver) {
        mutableStateOf(TextFieldValue(initial, selection = TextRange(initial.length)))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        shape = NotesShapes.Panel,
        title = {
            Text(
                text = stringResource(R.string.editor_tag_add),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
        },
        text = {
            Column {
                val style = MaterialTheme.typography.bodyMedium.copy(color = palette.text)
                BasicTextField(
                    value = text,
                    onValueChange = { raw ->
                        val limited = TextUtil.takeCodePoints(raw.text.replace("\n", " "), 120)
                        text = if (limited != raw.text) {
                            raw.copy(text = limited, selection = TextRange(limited.length))
                        } else {
                            raw
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(NotesShapes.Control)
                        .background(palette.surfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    textStyle = style,
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        Box {
                            if (text.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.editor_tag_placeholder),
                                    style = style.copy(color = palette.muted.copy(alpha = 0.7f)),
                                )
                            }
                            inner()
                        }
                    },
                )
                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.editor_existing_tags),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        suggestions.forEach { tag ->
                            FilterPill(
                                text = tag,
                                selected = false,
                                onClick = {
                                    val limited = TextUtil.takeCodePoints(TagParser.append(text.text, tag), 120)
                                    text = text.copy(text = limited, selection = TextRange(limited.length))
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.text) }) {
                Text(
                    text = stringResource(R.string.editor_tag_confirm),
                    color = palette.accent,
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

@Composable
private fun ExportSheetContent(
    palette: NotesPalette,
    exporting: Boolean,
    onPick: (ExportFormat) -> Unit,
) {
    val options = listOf(
        ExportFormat.TXT to R.string.export_txt,
        ExportFormat.MARKDOWN to R.string.export_markdown,
        ExportFormat.HTML to R.string.export_html,
        ExportFormat.PDF to R.string.export_pdf,
        ExportFormat.IMAGE to R.string.export_image,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.export_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )
            if (exporting) {
                Text(
                    text = stringResource(R.string.export_busy),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        options.forEach { (format, labelRes) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NotesShapes.Block)
                    .clickable(enabled = !exporting) { onPick(format) }
                    .padding(horizontal = 6.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(labelRes),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (exporting) palette.muted else palette.text,
                )
                Text(
                    text = "." + format.ext,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
            }
        }
    }
}
