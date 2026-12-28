package com.zenkit.notes.data

import com.zenkit.notes.domain.Note
import kotlinx.coroutines.flow.Flow

interface NotesStore {
    val notes: Flow<List<Note>>
    suspend fun findById(id: Long): Note?
    suspend fun save(note: Note): Note
    suspend fun delete(id: Long)
}
