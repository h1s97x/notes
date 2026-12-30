package com.zenkit.notes.data

import com.zenkit.notes.domain.BackupPayload
import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.ImportSummary
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.LibraryRules
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteDraftPolicy
import com.zenkit.notes.domain.NoteSorter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class NoteRepository(
    private val dao: NoteDao,
    private val libraryDao: LibraryDao,
    private val clock: () -> Long = System::currentTimeMillis,
    // Runs the block atomically in production (Room transaction); tests pass their own runner.
    private val transaction: suspend (suspend () -> Unit) -> Unit = { block -> block() },
) : NotesStore {
    private val activeCache = NoteDecodeCache()
    private val trashCache = NoteDecodeCache()
    private val archiveCache = NoteDecodeCache()
    private val allCache = NoteDecodeCache()

    override val notes: Flow<List<Note>> = dao.observeActive().map { entities ->
        NoteSorter.sorted(activeCache.decode(entities))
    }

    override val trash: Flow<List<Note>> = dao.observeTrash().map { entities ->
        trashCache.decode(entities)
    }

    override val archived: Flow<List<Note>> = dao.observeArchived().map { entities ->
        archiveCache.decode(entities)
    }

    override val libraries: Flow<List<Library>> = libraryDao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    override suspend fun findById(id: Long): Note? = dao.findById(id)?.toDomain()

    override suspend fun save(note: Note): Note {
        val id = dao.upsert(note.toEntity())
        return note.copy(id = id)
    }

    override suspend fun delete(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun moveToTrash(id: Long, at: Long) {
        dao.markDeleted(id, at)
    }

    override suspend fun restore(id: Long) {
        dao.restore(id)
    }

    override suspend fun emptyTrash() {
        dao.purgeTrash()
    }

    override suspend fun archive(id: Long, at: Long) {
        dao.archive(id, at)
    }

    override suspend fun unarchive(id: Long) {
        dao.unarchive(id)
    }

    override suspend fun saveLibrary(name: String): Library {
        val clean = LibraryRules.clean(name)
        require(clean.isNotEmpty()) { "library name is blank" }
        // Match case-insensitively after cleaning, same rule as rename and backup import.
        val existing = LibraryRules.findByName(clean, libraryDao.getAll().map { it.toDomain() })
        if (existing != null) return existing
        val now = clock()
        val entity = LibraryEntity(name = clean, createdAt = now)
        val id = libraryDao.upsert(entity)
        return Library(id = id, name = clean, createdAt = now)
    }

    override suspend fun renameLibrary(id: Long, name: String): Boolean {
        val clean = LibraryRules.clean(name)
        if (clean.isEmpty()) return false
        val all = libraryDao.getAll()
        if (all.none { it.id == id }) return false
        if (LibraryRules.isDuplicate(clean, all.map { it.toDomain() }, excludeId = id)) return false
        libraryDao.rename(id, clean)
        return true
    }

    override suspend fun deleteLibrary(id: Long) {
        // Clearing memberships and deleting the library row must be atomic so a crash in between
        // never leaves notes pointing at a missing library or leaves an empty library behind.
        transaction {
            dao.clearLibrary(id)
            libraryDao.deleteById(id)
        }
    }

    override suspend fun allNotes(): List<Note> = allCache.decode(dao.findAll())

    override suspend fun allLibraries(): List<Library> = libraryDao.getAll().map { it.toDomain() }

    override suspend fun importBackup(payload: BackupPayload): ImportSummary {
        var summary: ImportSummary? = null
        // One transaction for the whole import: a write failure midway rolls back imported
        // libraries and notes instead of leaving a half-imported backup behind.
        transaction { summary = importBackupLocked(payload) }
        return checkNotNull(summary) { "transaction did not run" }
    }

    private suspend fun importBackupLocked(payload: BackupPayload): ImportSummary {
        val now = clock()
        val known = libraryDao.getAll().map { it.toDomain() }.toMutableList()
        val libraryMap = HashMap<Long, Long>()
        var importedLibraries = 0
        for (library in payload.libraries) {
            val name = LibraryRules.clean(library.name)
            if (name.isEmpty()) continue
            // Same rule as manual creation: names match case-insensitively after cleaning.
            val match = LibraryRules.findByName(name, known)
            if (match != null) {
                libraryMap[library.id] = match.id
            } else {
                val createdAt = library.createdAt.takeIf { it > 0 } ?: now
                val newId = libraryDao.upsert(LibraryEntity(name = name, createdAt = createdAt))
                known.add(Library(id = newId, name = name, createdAt = createdAt))
                libraryMap[library.id] = newId
                importedLibraries++
            }
        }
        // Fingerprints cover title, timestamps and full block content (ignoring local ids),
        // so importing the same backup twice or repeating entries inside one backup is skipped.
        val seen = HashSet<NoteFingerprint>()
        dao.findAll().map { it.toDomain() }.forEach { seen.add(it.fingerprint()) }
        var importedNotes = 0
        var skipped = 0
        var duplicates = 0
        for (note in payload.notes) {
            // Same definition as the editor: a draft is only blank when it has no title, no tags
            // and no content, so a tag-only note survives a round trip.
            if (NoteDraftPolicy.isBlankDraft(note.title, note.blocks, note.tags)) {
                skipped++
                continue
            }
            val createdAt = note.createdAt.takeIf { it > 0 } ?: now
            val updatedAt = note.updatedAt.takeIf { it > 0 } ?: createdAt
            val fingerprint = fingerprintOf(note.title, createdAt, updatedAt, note.blocks)
            if (!seen.add(fingerprint)) {
                duplicates++
                continue
            }
            val copyNote = Note(
                id = 0L,
                title = note.title,
                blocks = note.blocks,
                pinned = note.pinned,
                tags = note.tags,
                libraryId = note.libraryId?.let { libraryMap[it] },
                createdAt = createdAt,
                updatedAt = updatedAt,
                deletedAt = note.deletedAt,
                archivedAt = note.archivedAt,
            )
            dao.upsert(copyNote.toEntity())
            importedNotes++
        }
        return ImportSummary(
            importedNotes = importedNotes,
            importedLibraries = importedLibraries,
            skipped = skipped,
            duplicates = duplicates,
        )
    }

    private data class NoteFingerprint(
        val title: String,
        val createdAt: Long,
        val updatedAt: Long,
        val blocks: List<Block>,
    )

    private fun fingerprintOf(
        title: String,
        createdAt: Long,
        updatedAt: Long,
        blocks: List<Block>,
    ): NoteFingerprint = NoteFingerprint(
        title = title,
        createdAt = createdAt,
        updatedAt = updatedAt,
        // Block ids are local row keys; two copies with identical content still match.
        blocks = blocks.map { it.copy(id = 0L) },
    )

    private fun Note.fingerprint(): NoteFingerprint =
        fingerprintOf(title, createdAt, updatedAt, blocks)
}
