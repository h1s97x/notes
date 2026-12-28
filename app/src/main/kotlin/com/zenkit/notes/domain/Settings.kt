package com.zenkit.notes.domain

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class FontSizeOption(val scale: Float) {
    SMALL(0.9f),
    STANDARD(1.0f),
    LARGE(1.15f),
    XLARGE(1.3f),
    ;

    companion object {
        fun fromName(raw: String?): FontSizeOption = entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

data class NotesSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontSize: FontSizeOption = FontSizeOption.STANDARD,
    val gestureGuard: Boolean = false,
    val autoSave: Boolean = true,
) {
    companion object {
        fun themeFromName(raw: String?): ThemeMode = ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }
}
