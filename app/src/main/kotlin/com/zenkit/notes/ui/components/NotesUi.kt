package com.zenkit.notes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
) {
    val palette = LocalNotesPalette.current
    Surface(
        modifier = modifier,
        shape = ZenKitShapes.Pill,
        color = palette.accentSoft,
        contentColor = palette.onAccentSoft,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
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
        modifier = modifier
            .clip(ZenKitShapes.Pill)
            .clickable(onClick = onClick),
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
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            color = palette.accent,
            strokeWidth = 3.dp,
        )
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
                modifier = Modifier
                    .clip(ZenKitShapes.Pill)
                    .clickable(onClick = onAction),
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
