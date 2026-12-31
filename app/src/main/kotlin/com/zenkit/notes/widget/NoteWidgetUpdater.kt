package com.zenkit.notes.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import com.zenkit.notes.NotesApplication
import com.zenkit.notes.domain.Note
import kotlinx.coroutines.flow.first

/** Loads active notes (when not supplied) and pushes fresh RemoteViews to each widget. */
object NoteWidgetUpdater {
    suspend fun update(
        context: Context,
        widgetIds: IntArray,
        notes: List<Note>? = null,
        loadFailed: Boolean = false,
    ) {
        if (widgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        var failed = loadFailed
        val activeNotes = if (notes != null) {
            notes
        } else {
            val repository = (appContext as? NotesApplication)?.container?.noteRepository
            if (repository == null) {
                failed = true
                emptyList()
            } else {
                runCatching { repository.notes.first() }.getOrElse {
                    failed = true
                    emptyList()
                }
            }
        }
        val store = NoteWidgetStore(appContext)
        for (widgetId in widgetIds) {
            runCatching {
                val config = store.load(widgetId)
                val minHeight = manager.getAppWidgetOptions(widgetId)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
                val views = NoteWidgetRenderer.render(
                    context = appContext,
                    widgetId = widgetId,
                    config = config,
                    notes = activeNotes,
                    loadFailed = failed,
                    minHeightDp = minHeight,
                )
                manager.updateAppWidget(widgetId, views)
            }
        }
    }
}
