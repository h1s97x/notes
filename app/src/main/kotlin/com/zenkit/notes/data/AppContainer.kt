package com.zenkit.notes.data

import android.content.Context
import androidx.room.withTransaction
import com.zenkit.notes.export.ExportRenderer

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database: NotesDatabase by lazy { NotesDatabase.build(appContext) }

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
}
