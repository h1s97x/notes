package com.zenkit.notes.widget

import android.content.Context

/** Per-widget configuration persisted in private SharedPreferences; one entry per widget id. */
class NoteWidgetStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(widgetId: Int): NoteWidgetConfig =
        NoteWidgetConfigCodec.decode(prefs.getString(key(widgetId), null))

    fun save(widgetId: Int, config: NoteWidgetConfig) {
        prefs.edit().putString(key(widgetId), NoteWidgetConfigCodec.encode(config)).apply()
    }

    fun remove(widgetIds: IntArray) {
        if (widgetIds.isEmpty()) return
        val editor = prefs.edit()
        widgetIds.forEach { editor.remove(key(it)) }
        editor.apply()
    }

    private fun key(widgetId: Int): String = "widget_$widgetId"

    companion object {
        const val PREFS_NAME = "note_widgets"
    }
}
