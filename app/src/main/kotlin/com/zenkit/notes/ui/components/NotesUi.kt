package com.zenkit.notes.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitShapes
import com.zenkit.notes.R
import com.zenkit.notes.domain.NoteTime
import com.zenkit.notes.domain.NoteTimeKind
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesShapes
import java.time.DayOfWeek
import java.time.ZoneId

/**
 * Clickable with a springy press-down scale so buttons and cards feel responsive.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressable(
    enabled: Boolean = true,
    scaleDown: Float = 0.96f,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) scaleDown else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "pressableScale",
    )
    val withScale = this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    return if (onLongClick == null) {
        withScale.clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick,
        )
    } else {
        withScale.combinedClickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            onLongClick = onLongClick,
            onClick = onClick,
        )
    }
}

/** Rounded floating snackbar matching the app look instead of the squared Material default. */
@Composable
fun NotesSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalNotesPalette.current
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .widthIn(max = 420.dp),
            shape = NotesShapes.Control,
            color = palette.snackbar,
            contentColor = palette.onSnackbar,
            shadowElevation = 8.dp,
        ) {
            Text(
                text = data.visuals.message,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSnackbar,
            )
        }
    }
}

/** Shared bottom sheet wrapper: large corner radius, surface color, opens fully. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesSheet(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalNotesPalette.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = state,
        shape = NotesShapes.Sheet,
        containerColor = palette.surface,
        contentColor = palette.text,
        content = content,
    )
}

@Composable
fun noteTimeText(
    timestampMillis: Long,
    nowMillis: Long,
    zone: ZoneId,
): String {
    val label = remember(timestampMillis, nowMillis, zone) {
        NoteTime.label(timestampMillis, nowMillis, zone)
    }
    return when (label.kind) {
        NoteTimeKind.TODAY -> stringResource(R.string.time_today, label.time)
        NoteTimeKind.YESTERDAY -> stringResource(R.string.time_yesterday, label.time)
        NoteTimeKind.THIS_YEAR -> stringResource(R.string.time_this_year, label.month, label.day, label.time)
        NoteTimeKind.EARLIER -> stringResource(
            R.string.time_earlier,
            label.year,
            label.month,
            label.day,
            label.time,
        )
    }
}

@Composable
fun weekdayLabel(dayOfWeek: DayOfWeek): String = stringResource(
    when (dayOfWeek) {
        DayOfWeek.MONDAY -> R.string.weekday_mon
        DayOfWeek.TUESDAY -> R.string.weekday_tue
        DayOfWeek.WEDNESDAY -> R.string.weekday_wed
        DayOfWeek.THURSDAY -> R.string.weekday_thu
        DayOfWeek.FRIDAY -> R.string.weekday_fri
        DayOfWeek.SATURDAY -> R.string.weekday_sat
        DayOfWeek.SUNDAY -> R.string.weekday_sun
    },
)

@Composable
fun TagPill(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val palette = LocalNotesPalette.current
    Surface(
        modifier = modifier,
        shape = ZenKitShapes.Pill,
        color = if (highlighted) palette.accent else palette.accentSoft,
        contentColor = if (highlighted) palette.onAccent else palette.onAccentSoft,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalNotesPalette.current
    Surface(
        modifier = modifier.pressable(scaleDown = 0.95f, onClick = onClick),
        shape = ZenKitShapes.Pill,
        color = if (selected) palette.accent else palette.surface,
        contentColor = if (selected) palette.onAccent else palette.body,
        border = if (selected) null else BorderStroke(1.dp, palette.hairline),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun RemovableTagChip(
    text: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalNotesPalette.current
    val removeLabel = stringResource(R.string.editor_remove_tag, text)
    Surface(
        modifier = modifier,
        shape = ZenKitShapes.Pill,
        color = palette.accentSoft,
        contentColor = palette.onAccentSoft,
    ) {
        Row(
            modifier = Modifier.padding(start = 11.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
            Spacer(Modifier.size(2.dp))
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onRemove)
                    .semantics { contentDescription = removeLabel },
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.Close,
                    contentDescription = null,
                    modifier = Modifier.size(11.dp),
                    tint = palette.onAccentSoft,
                    strokeWidth = 1.8.dp,
                )
            }
        }
    }
}

@Composable
fun NotesLoading(modifier: Modifier = Modifier) {
    val palette = LocalNotesPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = palette.accent,
                strokeWidth = 3.dp,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.loading),
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted,
            )
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: AppIconKind = AppIconKind.Note,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = LocalNotesPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .background(palette.accentSoft.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .background(palette.accentSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = icon,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = palette.onAccentSoft,
                    strokeWidth = 1.8.dp,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Surface(
                modifier = Modifier.pressable(scaleDown = 0.95f, onClick = onAction),
                shape = ZenKitShapes.Pill,
                color = palette.accent,
                contentColor = palette.onAccent,
            ) {
                Text(
                    text = actionLabel,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = true,
    dismissLabel: String = stringResource(R.string.delete_dialog_cancel),
) {
    val palette = LocalNotesPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (danger) palette.danger else palette.accent,
                ),
            ) {
                Text(
                    text = confirmLabel,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.body),
            ) {
                Text(text = dismissLabel)
            }
        },
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.body,
        shape = NotesShapes.Panel,
    )
}

@Composable
fun DeleteNoteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(R.string.delete_dialog_title),
        message = stringResource(R.string.delete_dialog_message),
        confirmLabel = stringResource(R.string.delete_dialog_confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
fun PopupMenuSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalNotesPalette.current
    Surface(
        modifier = modifier,
        shape = NotesShapes.Menu,
        color = palette.surface,
        contentColor = palette.text,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            content()
        }
    }
}

@Composable
fun PopupMenuItem(
    text: String,
    icon: AppIconKind?,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            AppIcon(
                kind = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = tint,
                strokeWidth = 1.9.dp,
            )
            Spacer(Modifier.size(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
            fontSize = 14.sp,
        )
    }
}
