package com.zenkit.notes.data

import android.content.Context

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database: NotesDatabase by lazy { NotesDatabase.build(appContext) }

    val noteRepository: NoteRepository by lazy { NoteRepository(database.noteDao(), database.libraryDao()) }
    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val imageStore: ImageStore by lazy { ImageStore(appContext) }
}
