package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsTest {
    @Test
    fun `font size names fall back to standard for unknown or missing values`() {
        assertEquals(FontSizeOption.LARGE, FontSizeOption.fromName("LARGE"))
        assertEquals(FontSizeOption.STANDARD, FontSizeOption.fromName("large"))
        assertEquals(FontSizeOption.STANDARD, FontSizeOption.fromName("HUGE"))
        assertEquals(FontSizeOption.STANDARD, FontSizeOption.fromName(null))
        assertTrue(FontSizeOption.SMALL.scale < FontSizeOption.XLARGE.scale)
    }

    @Test
    fun `theme names fall back to system and defaults stay offline friendly`() {
        assertEquals(ThemeMode.DARK, NotesSettings.themeFromName("DARK"))
        assertEquals(ThemeMode.SYSTEM, NotesSettings.themeFromName("dark"))
        assertEquals(ThemeMode.SYSTEM, NotesSettings.themeFromName(null))

        val defaults = NotesSettings()
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertEquals(FontSizeOption.STANDARD, defaults.fontSize)
        assertEquals(false, defaults.gestureGuard)
        assertEquals(true, defaults.autoSave)
    }
}
