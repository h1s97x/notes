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
    val snackbar: Color,
    val onSnackbar: Color,
) {
    val body: Color get() = if (isDark) text.copy(alpha = 0.80f) else text.copy(alpha = 0.74f)
}

fun lightNotesPalette(): NotesPalette = NotesPalette(
    isDark = false,
    background = Color(0xFFF3F3F5),
    surface = ZenKitColors.LightSurface,
    surfaceAlt = Color(0xFFF1F1F3),
    text = Color(0xFF1A1A1C),
    muted = Color(0xFF86868B),
    accent = ZenKitColors.Accent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFFFFF0E1),
    onAccentSoft = Color(0xFFB45200),
    danger = Color(0xFFE0453C),
    hairline = Color(0x12000000),
    codeBackground = Color(0xFFF4F5F7),
    highlightSoft = Color(0xFFFFF4CC),
    tableHeader = Color(0xFFF6F6F8),
    scrim = Color(0x59000000),
    snackbar = Color(0xFF2C2C30),
    onSnackbar = Color(0xFFFFFFFF),
)

fun darkNotesPalette(): NotesPalette = NotesPalette(
    isDark = true,
    background = Color(0xFF0F0F11),
    surface = Color(0xFF1B1B1E),
    surfaceAlt = Color(0xFF26262A),
    text = Color(0xFFF2F2F4),
    muted = Color(0xFF9A9AA0),
    accent = ZenKitColors.DarkAccent,
    onAccent = ZenKitColors.OnAccent,
    accentSoft = Color(0xFF3A2717),
    onAccentSoft = Color(0xFFFFB877),
    danger = Color(0xFFFF6B61),
    hairline = Color(0x1FFFFFFF),
    codeBackground = Color(0xFF232327),
    highlightSoft = Color(0xFF3A3418),
    tableHeader = Color(0xFF2A2A2E),
    scrim = Color(0x99000000),
    snackbar = Color(0xFFEDEDF0),
    onSnackbar = Color(0xFF1A1A1C),
)

val LocalNotesPalette = staticCompositionLocalOf { lightNotesPalette() }

val LocalAppFontScale = compositionLocalOf { 1f }

object NotesShapes {
    val Pill = RoundedCornerShape(50)
    val Panel = RoundedCornerShape(24.dp)
    val Control = RoundedCornerShape(16.dp)
    val Menu = RoundedCornerShape(18.dp)
    val Block = RoundedCornerShape(14.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}

private val NotesTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 23.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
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
        lineHeight = 27.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 18.sp,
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
