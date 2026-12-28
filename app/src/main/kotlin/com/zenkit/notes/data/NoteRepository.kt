package com.zenkit.notes.data

import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteSorter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NoteRepository(private val dao: NoteDao) : NotesStore {
    override val notes: Flow<List<Note>> = dao.observeAll().map { entities ->
        NoteSorter.sorted(entities.map { it.toDomain() })
    }

    override suspend fun findById(id: Long): Note? = dao.findById(id)?.toDomain()

    override suspend fun save(note: Note): Note {
        val id = dao.upsert(note.toEntity())
        return note.copy(id = id)
    }

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }
}
