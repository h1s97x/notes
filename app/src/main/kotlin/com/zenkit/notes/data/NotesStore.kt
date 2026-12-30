package com.zenkit.notes.data

import com.zenkit.notes.domain.BackupPayload
import com.zenkit.notes.domain.ImportSummary
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.Note
import kotlinx.coroutines.flow.Flow

interface NotesStore {
    val notes: Flow<List<Note>>
    val trash: Flow<List<Note>>
    val archived: Flow<List<Note>>
    val libraries: Flow<List<Library>>

    suspend fun findById(id: Long): Note?
    suspend fun save(note: Note): Note
    suspend fun delete(id: Long)
    suspend fun moveToTrash(id: Long, at: Long)
    suspend fun restore(id: Long)
    suspend fun emptyTrash()
    suspend fun archive(id: Long, at: Long)
    suspend fun unarchive(id: Long)

    suspend fun saveLibrary(name: String): Library
    suspend fun renameLibrary(id: Long, name: String): Boolean
    suspend fun deleteLibrary(id: Long)

    suspend fun allNotes(): List<Note>
    suspend fun allLibraries(): List<Library>
    suspend fun importBackup(payload: BackupPayload): ImportSummary
}
