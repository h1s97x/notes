package com.zenkit.notes.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.notes.R
import com.zenkit.notes.ui.theme.NotesPalette
import com.zenkit.notes.ui.theme.NotesShapes

val LongSetSaver = listSaver<Set<Long>, Long>(
    save = { it.toList() },
    restore = { it.toSet() },
)

@Composable
fun SelectionCheck(
    selected: Boolean,
    palette: NotesPalette,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(if (selected) R.string.selection_selected else R.string.selection_unselected)
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) palette.accent else palette.surface)
            .border(
                BorderStroke(1.5.dp, if (selected) palette.accent else palette.hairline),
                CircleShape,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            AppIcon(
                kind = AppIconKind.Check,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = palette.onAccent,
                strokeWidth = 2.2.dp,
            )
        }
    }
}

@Composable
fun SelectionTopBar(
    count: Int,
    allSelected: Boolean,
    palette: NotesPalette,
    onClose: () -> Unit,
    onToggleAll: () -> Unit,
) {
    val closeLabel = stringResource(R.string.selection_close)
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
                .pressable(scaleDown = 0.88f, onClick = onClose)
                .semantics { contentDescription = closeLabel },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = AppIconKind.Close,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = palette.text,
                strokeWidth = 2.dp,
            )
        }
        Spacer(Modifier.width(2.dp))
        Text(
            text = stringResource(R.string.selection_count, count),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = onToggleAll) {
            Text(
                text = stringResource(
                    if (allSelected) R.string.selection_clear_all else R.string.selection_select_all,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.width(4.dp))
    }
}

@Composable
fun SelectionBottomBar(
    palette: NotesPalette,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        color = palette.surface,
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
fun RowScope.SelectionAction(
    icon: AppIconKind,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .weight(1f)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(NotesShapes.Control)
            .pressable(enabled = enabled, scaleDown = 0.94f, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(
            kind = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = tint,
            strokeWidth = 1.9.dp,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
