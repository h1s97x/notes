package com.zenkit.notes.data

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.room.withTransaction
import com.zenkit.notes.export.ExportRenderer
import com.zenkit.notes.widget.NoteWidgetProvider
import com.zenkit.notes.widget.NoteWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database: NotesDatabase by lazy { NotesDatabase.build(appContext) }
    private val widgetSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val widgetSyncStarted = AtomicBoolean(false)

    val noteRepository: NoteRepository by lazy {
        NoteRepository(
            dao = database.noteDao(),
            libraryDao = database.libraryDao(),
            transaction = { block -> database.withTransaction { block() } },
        )
    }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val imageStore: ImageStore by lazy { ImageStore(appContext) }
    val exportRenderer: ExportRenderer by lazy { ExportRenderer(appContext, imageStore) }

    /** Keeps every placed home-screen widget in sync whenever the active note list changes. */
    fun startWidgetSync() {
        if (!widgetSyncStarted.compareAndSet(false, true)) return
        widgetSyncScope.launch {
            runCatching {
                val manager = AppWidgetManager.getInstance(appContext)
                val provider = ComponentName(appContext, NoteWidgetProvider::class.java)
                noteRepository.notes.collectLatest { notes ->
                    val ids = manager.getAppWidgetIds(provider)
                    if (ids.isEmpty()) return@collectLatest
                    delay(WIDGET_REFRESH_DEBOUNCE_MS)
                    runCatching { NoteWidgetUpdater.update(appContext, ids, notes = notes) }
                }
            }
        }
    }

    private companion object {
        const val WIDGET_REFRESH_DEBOUNCE_MS = 150L
    }
}
