package com.zenkit.notes.data

import com.zenkit.notes.domain.FontSizeOption
import com.zenkit.notes.domain.SlashCommand
import com.zenkit.notes.domain.ThemeMode
import com.zenkit.notes.testutil.FakeContext
import com.zenkit.notes.testutil.FakeSharedPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class SettingsStoreTest {

    private fun context(prefs: FakeSharedPreferences): FakeContext =
        FakeContext(prefs, Files.createTempDirectory("notes-settings-test").toFile())

    @Test
    fun defaultsWhenPrefsAreEmpty() {
        val store = SettingsStore(context(FakeSharedPreferences()))

        val settings = store.settings.value
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(FontSizeOption.STANDARD, settings.fontSize)
        assertFalse(settings.gestureGuard)
        assertTrue(settings.autoSave)
        assertTrue(store.recentSlash.value.isEmpty())
        assertTrue(store.recentSearches.value.isEmpty())
    }

    @Test
    fun searchHistoryPersistsRemovesAndClears() = runBlocking {
        val prefs = FakeSharedPreferences()
        val store = SettingsStore(context(prefs))

        store.recordSearch("  Kotlin ")
        store.recordSearch("笔记")
        store.recordSearch("kotlin")
        assertEquals(listOf("kotlin", "笔记"), store.recentSearches.value)
        assertEquals("[\"kotlin\",\"笔记\"]", prefs.values["recent_searches"])
        assertEquals(listOf("kotlin", "笔记"), SettingsStore(context(prefs)).recentSearches.value)

        val editsBeforeNoop = prefs.editCount
        store.recordSearch("   ")
        store.removeSearch("   ")
        assertEquals(editsBeforeNoop, prefs.editCount)

        store.removeSearch("KOTLIN")
        assertEquals(listOf("笔记"), store.recentSearches.value)
        assertEquals("[\"笔记\"]", prefs.values["recent_searches"])

        store.clearSearches()
        assertTrue(store.recentSearches.value.isEmpty())
        assertFalse(prefs.contains("recent_searches"))
        val editsAfterClear = prefs.editCount
        store.clearSearches()
        assertEquals(editsAfterClear, prefs.editCount)
    }

    @Test
    fun malformedSearchHistoryFallsBackToEmpty() {
        val prefs = FakeSharedPreferences()
        prefs.values["recent_searches"] = "{not json"

        val store = SettingsStore(context(prefs))

        assertTrue(store.recentSearches.value.isEmpty())
        store.recordSearch("ok")
        assertEquals(listOf("ok"), store.recentSearches.value)
        assertEquals("[\"ok\"]", prefs.values["recent_searches"])
    }

    @Test
    fun readsPersistedValuesAndSanitizesRecentCommands() {
        val prefs = FakeSharedPreferences()
        prefs.values["theme_mode"] = "DARK"
        prefs.values["font_size"] = "XLARGE"
        prefs.values["gesture_guard"] = true
        prefs.values["auto_save"] = false
        prefs.values["recent_slash"] = " UNKNOWN, TODO ,HEADING1,TODO,IMAGE,TABLE,QUOTE,CODE"

        val store = SettingsStore(context(prefs))

        val settings = store.settings.value
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertEquals(FontSizeOption.XLARGE, settings.fontSize)
        assertTrue(settings.gestureGuard)
        assertFalse(settings.autoSave)
        assertEquals(listOf("TODO", "HEADING1", "IMAGE", "TABLE"), store.recentSlash.value)
    }

    @Test
    fun invalidPersistedNamesFallBackToDefaults() {
        val prefs = FakeSharedPreferences()
        prefs.values["theme_mode"] = "NEON"
        prefs.values["font_size"] = "GIANT"
        prefs.values["recent_slash"] = "BAD1,BAD2"

        val store = SettingsStore(context(prefs))

        assertEquals(ThemeMode.SYSTEM, store.settings.value.themeMode)
        assertEquals(FontSizeOption.STANDARD, store.settings.value.fontSize)
        assertTrue(store.recentSlash.value.isEmpty())
    }

    @Test
    fun settersUpdateFlowAndPersistAcrossInstances() {
        val prefs = FakeSharedPreferences()
        val store = SettingsStore(context(prefs))

        store.setThemeMode(ThemeMode.LIGHT)
        store.setFontSize(FontSizeOption.LARGE)
        store.setGestureGuard(true)
        store.setAutoSave(false)

        assertEquals(ThemeMode.LIGHT, store.settings.value.themeMode)
        assertEquals(FontSizeOption.LARGE, store.settings.value.fontSize)
        assertTrue(store.settings.value.gestureGuard)
        assertFalse(store.settings.value.autoSave)
        assertEquals("LIGHT", prefs.values["theme_mode"])
        assertEquals("LARGE", prefs.values["font_size"])
        assertEquals(true, prefs.values["gesture_guard"])
        assertEquals(false, prefs.values["auto_save"])

        val reloaded = SettingsStore(context(prefs)).settings.value
        assertEquals(store.settings.value, reloaded)
    }

    @Test
    fun settingSameValueDoesNotWritePrefs() {
        val prefs = FakeSharedPreferences()
        val store = SettingsStore(context(prefs))

        store.setThemeMode(ThemeMode.SYSTEM)
        store.setFontSize(FontSizeOption.STANDARD)
        store.setGestureGuard(false)
        store.setAutoSave(true)

        assertEquals(0, prefs.editCount)
        assertEquals(0, prefs.values.size)
    }

    @Test
    fun recordSlashPersistsRecentOrderDedupAndLimit() = runBlocking {
        val prefs = FakeSharedPreferences()
        val store = SettingsStore(context(prefs))

        store.recordSlash(SlashCommand.TODO)
        store.recordSlash(SlashCommand.IMAGE)
        store.recordSlash(SlashCommand.TABLE)
        store.recordSlash(SlashCommand.CODE)
        assertEquals(listOf("CODE", "TABLE", "IMAGE", "TODO"), store.recentSlash.value)
        assertEquals("CODE,TABLE,IMAGE,TODO", prefs.values["recent_slash"])

        store.recordSlash(SlashCommand.IMAGE)
        assertEquals(listOf("IMAGE", "CODE", "TABLE", "TODO"), store.recentSlash.value)
        store.recordSlash(SlashCommand.QUOTE)
        assertEquals(listOf("QUOTE", "IMAGE", "CODE", "TABLE"), store.recentSlash.first())

        val reloaded = SettingsStore(context(prefs))
        assertEquals(listOf("QUOTE", "IMAGE", "CODE", "TABLE"), reloaded.recentSlash.value)
    }
}
