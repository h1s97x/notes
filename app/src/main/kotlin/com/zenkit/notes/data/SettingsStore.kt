package com.zenkit.notes.data

import android.content.Context
import android.content.SharedPreferences
import com.zenkit.notes.domain.FontSizeOption
import com.zenkit.notes.domain.NotesSettings
import com.zenkit.notes.domain.SearchHistory
import com.zenkit.notes.domain.SlashCommand
import com.zenkit.notes.domain.SlashCommands
import com.zenkit.notes.domain.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences("notes_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<NotesSettings> = _settings.asStateFlow()

    private val _recentSlash = MutableStateFlow(readRecent())
    val recentSlash: StateFlow<List<String>> = _recentSlash.asStateFlow()

    private val _recentSearches = MutableStateFlow(readSearchHistory())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }

    fun setFontSize(option: FontSizeOption) = update { it.copy(fontSize = option) }

    fun setGestureGuard(enabled: Boolean) = update { it.copy(gestureGuard = enabled) }

    fun setAutoSave(enabled: Boolean) = update { it.copy(autoSave = enabled) }

    fun recordSlash(command: SlashCommand) {
        val next = SlashCommands.record(_recentSlash.value, command)
        prefs.edit().putString(KEY_RECENT_SLASH, next.joinToString(",")).apply()
        _recentSlash.value = next
    }

    fun recordSearch(query: String) {
        val next = SearchHistory.record(_recentSearches.value, query)
        if (next == _recentSearches.value) return
        persistSearchHistory(next)
    }

    fun removeSearch(query: String) {
        val next = SearchHistory.remove(_recentSearches.value, query)
        if (next == _recentSearches.value) return
        persistSearchHistory(next)
    }

    fun clearSearches() {
        if (_recentSearches.value.isEmpty() && !prefs.contains(KEY_RECENT_SEARCHES)) return
        prefs.edit().remove(KEY_RECENT_SEARCHES).apply()
        _recentSearches.value = emptyList()
    }

    private fun persistSearchHistory(next: List<String>) {
        prefs.edit().putString(KEY_RECENT_SEARCHES, SearchHistory.encode(next)).apply()
        _recentSearches.value = next
    }

    private fun readSearchHistory(): List<String> =
        SearchHistory.decode(prefs.getString(KEY_RECENT_SEARCHES, null))

    private fun update(transform: (NotesSettings) -> NotesSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        prefs.edit()
            .putString(KEY_THEME, next.themeMode.name)
            .putString(KEY_FONT_SIZE, next.fontSize.name)
            .putBoolean(KEY_GESTURE_GUARD, next.gestureGuard)
            .putBoolean(KEY_AUTO_SAVE, next.autoSave)
            .apply()
        _settings.value = next
    }

    private fun readSettings(): NotesSettings = NotesSettings(
        themeMode = NotesSettings.themeFromName(prefs.getString(KEY_THEME, null)),
        fontSize = FontSizeOption.fromName(prefs.getString(KEY_FONT_SIZE, null)),
        gestureGuard = prefs.getBoolean(KEY_GESTURE_GUARD, false),
        autoSave = prefs.getBoolean(KEY_AUTO_SAVE, true),
    )

    private fun readRecent(): List<String> =
        prefs.getString(KEY_RECENT_SLASH, null)
            ?.split(',')
            ?.mapNotNull { SlashCommand.fromName(it.trim())?.name }
            ?.distinct()
            ?.take(SlashCommands.MAX_RECENT)
            .orEmpty()

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_FONT_SIZE = "font_size"
        const val KEY_GESTURE_GUARD = "gesture_guard"
        const val KEY_AUTO_SAVE = "auto_save"
        const val KEY_RECENT_SLASH = "recent_slash"
        const val KEY_RECENT_SEARCHES = "recent_searches"
    }
}
