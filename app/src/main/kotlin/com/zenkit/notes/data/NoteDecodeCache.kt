package com.zenkit.notes.data

import com.zenkit.notes.domain.Note

/**
 * Memoizes `NoteEntity` to `Note` decoding (block JSON, tags) across database emissions.
 *
 * Room re-emits every matching row whenever the notes table changes. Rows whose content did not
 * change reuse the previously decoded [Note] instead of reparsing all block JSON on every write.
 */
class NoteDecodeCache {
    private class Entry(val entity: NoteEntity, val note: Note)

    private val entries = HashMap<Long, Entry>()
    private val lock = Any()

    fun decode(entities: List<NoteEntity>): List<Note> = synchronized(lock) {
        val next = HashMap<Long, Entry>(entities.size * 4 / 3 + 1)
        val notes = ArrayList<Note>(entities.size)
        for (entity in entities) {
            val cached = entries[entity.id]
            val entry = if (cached != null && cached.entity == entity) {
                cached
            } else {
                Entry(entity, entity.toDomain())
            }
            next[entity.id] = entry
            notes.add(entry.note)
        }
        entries.clear()
        entries.putAll(next)
        notes
    }
}
