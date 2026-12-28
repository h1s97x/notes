package com.zenkit.notes.data

import android.content.Context

class AppContainer(context: Context) {
    private val database: NotesDatabase by lazy { NotesDatabase.build(context) }

    val noteRepository: NoteRepository by lazy { NoteRepository(database.noteDao()) }
}
