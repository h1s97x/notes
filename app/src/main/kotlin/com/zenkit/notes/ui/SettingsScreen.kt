package com.zenkit.notes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zenkit.notes.BuildConfig
import com.zenkit.notes.R
import com.zenkit.notes.domain.FontSizeOption
import com.zenkit.notes.domain.NotesSettings
import com.zenkit.notes.domain.ThemeMode
import com.zenkit.notes.ui.components.AppIcon
import com.zenkit.notes.ui.components.AppIconKind
import com.zenkit.notes.ui.components.FilterPill
import com.zenkit.notes.ui.theme.LocalNotesPalette
import com.zenkit.notes.ui.theme.NotesPalette
import com.zenkit.notes.ui.theme.NotesShapes

@Composable
fun SettingsScreen(
    settings: NotesSettings,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onFontSize: (FontSizeOption) -> Unit,
    onGestureGuard: (Boolean) -> Unit,
    onAutoSave: (Boolean) -> Unit,
) {
    val palette = LocalNotesPalette.current
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        topBar = {
            SubScreenTopBar(
                title = stringResource(R.string.settings_title),
                backLabel = stringResource(R.string.editor_back),
                palette = palette,
                onBack = onBack,
            )
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 6.dp, bottom = 36.dp),
        ) {
            SectionLabel(stringResource(R.string.settings_section_appearance), palette)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = NotesShapes.Panel,
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                    Text(
                        text = stringResource(R.string.settings_theme),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(9.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterPill(
                                text = themeLabel(mode),
                                selected = settings.themeMode == mode,
                                onClick = { onThemeMode(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = stringResource(R.string.settings_font_size),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(9.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FontSizeOption.entries.forEach { option ->
                            FilterPill(
                                text = fontSizeLabel(option),
                                selected = settings.fontSize == option,
                                onClick = { onFontSize(option) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = NotesShapes.Control,
                        color = palette.surfaceAlt,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_font_preview),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.text,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            SectionLabel(stringResource(R.string.settings_section_editing), palette)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = NotesShapes.Panel,
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 6.dp)) {
                    ToggleRow(
                        title = stringResource(R.string.settings_gesture_guard),
                        description = stringResource(R.string.settings_gesture_guard_desc),
                        checked = settings.gestureGuard,
                        palette = palette,
                        onCheckedChange = onGestureGuard,
                    )
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.hairline),
                    )
                    ToggleRow(
                        title = stringResource(R.string.settings_auto_save),
                        description = stringResource(R.string.settings_auto_save_desc),
                        checked = settings.autoSave,
                        palette = palette,
                        onCheckedChange = onAutoSave,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            SectionLabel(stringResource(R.string.settings_section_about), palette)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = NotesShapes.Panel,
                color = palette.surface,
                border = BorderStroke(1.dp, palette.hairline),
            ) {
                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.settings_about_app),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.muted,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_about_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.body,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(
                            kind = AppIconKind.Check,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = palette.accent,
                            strokeWidth = 2.2.dp,
                        )
                        Spacer(Modifier.height(0.dp))
                        Text(
                            text = stringResource(R.string.settings_privacy),
                            modifier = Modifier.padding(start = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.muted,
                        )
                    }
                }
            }
        }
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
private fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    palette: NotesPalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.text,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = description,
                modifier = Modifier.padding(end = 10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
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
}

@Composable
private fun themeLabel(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    },
)

@Composable
private fun fontSizeLabel(option: FontSizeOption): String = stringResource(
    when (option) {
        FontSizeOption.SMALL -> R.string.settings_font_small
        FontSizeOption.STANDARD -> R.string.settings_font_standard
        FontSizeOption.LARGE -> R.string.settings_font_large
        FontSizeOption.XLARGE -> R.string.settings_font_xlarge
    },
)
