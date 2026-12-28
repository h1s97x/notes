package com.zenkit.notes.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitColors
import com.zenkit.common.designsystem.ZenKitTheme

data class NotesPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val danger: Color,
    val hairline: Color,
    val codeBackground: Color,
    val highlightSoft: Color,
    val tableHeader: Color,
    val scrim: Color,
) {
    val body: Color get() = if (isDark) text.copy(alpha = 0.78f) else text.copy(alpha = 0.72f)
}

fun lightNotesPalette(): NotesPalette = NotesPalette(
    isDark = false,
    background = ZenKitColors.LightBackground,
    surface = ZenKitColors.LightSurface,
    surfaceAlt = Color(0xFFF5F5F6),
    text = ZenKitColors.LightText,
    muted = ZenKitColors.LightMuted,
    accent = ZenKitColors.Accent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFFFFF0E2),
    onAccentSoft = Color(0xFFA54E00),
    danger = Color(0xFFD9483F),
    hairline = Color(0x14000000),
    codeBackground = Color(0xFFF2F3F5),
    highlightSoft = Color(0xFFFFF6D6),
    tableHeader = Color(0xFFF7F7F8),
    scrim = Color(0x66000000),
)

fun darkNotesPalette(): NotesPalette = NotesPalette(
    isDark = true,
    background = ZenKitColors.DarkBackground,
    surface = ZenKitColors.DarkSurface,
    surfaceAlt = Color(0xFF343438),
    text = ZenKitColors.DarkText,
    muted = ZenKitColors.DarkMuted,
    accent = ZenKitColors.DarkAccent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFF3D2A1B),
    onAccentSoft = Color(0xFFFFB26B),
    danger = Color(0xFFFF6B61),
    hairline = Color(0x1AFFFFFF),
    codeBackground = Color(0xFF2A2A2E),
    highlightSoft = Color(0xFF3E3820),
    tableHeader = Color(0xFF303034),
    scrim = Color(0x99000000),
)

val LocalNotesPalette = staticCompositionLocalOf { lightNotesPalette() }

val LocalAppFontScale = compositionLocalOf { 1f }

object NotesShapes {
    val Pill = RoundedCornerShape(50)
    val Panel = RoundedCornerShape(22.dp)
    val Control = RoundedCornerShape(14.dp)
    val Menu = RoundedCornerShape(16.dp)
    val Block = RoundedCornerShape(12.dp)
}

private val NotesTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
    ),
)

@Composable
fun NotesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    ZenKitTheme(darkTheme = darkTheme) {
        val palette = if (darkTheme) darkNotesPalette() else lightNotesPalette()
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            typography = NotesTypography,
        ) {
            CompositionLocalProvider(
                LocalNotesPalette provides palette,
                LocalAppFontScale provides fontScale,
                LocalDensity provides Density(density = density.density, fontScale = density.fontScale * fontScale),
                content = content,
            )
        }
    }
}
