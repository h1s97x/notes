package com.zenkit.notes.data

import com.zenkit.notes.domain.BackupPayload
import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.TagCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private class FakeNoteDao : NoteDao {
    val rows = mutableListOf<NoteEntity>()
    private var nextId = 1L

    override fun observeActive(): Flow<List<NoteEntity>> = flowOf(rows.filter { it.deletedAt == null })
    override fun observeTrash(): Flow<List<NoteEntity>> = flowOf(rows.filter { it.deletedAt != null })
    override suspend fun findAll(): List<NoteEntity> = rows.toList()
    override suspend fun findById(id: Long): NoteEntity? = rows.firstOrNull { it.id == id }

    override suspend fun upsert(note: NoteEntity): Long {
        val id = if (note.id != 0L) note.id else nextId++
        rows.removeAll { it.id == id }
        rows.add(note.copy(id = id))
        return id
    }

    override suspend fun deleteById(id: Long) {
        rows.removeAll { it.id == id }
    }

    override suspend fun markDeleted(id: Long, deletedAt: Long) {
        replace(id) { it.copy(deletedAt = deletedAt) }
    }

    override suspend fun restore(id: Long) {
        replace(id) { it.copy(deletedAt = null) }
    }

    override suspend fun purgeTrash() {
        rows.removeAll { it.deletedAt != null }
    }

    override suspend fun clearLibrary(libraryId: Long) {
        rows.replaceAll { if (it.libraryId == libraryId) it.copy(libraryId = null) else it }
    }

    private fun replace(id: Long, transform: (NoteEntity) -> NoteEntity) {
        val index = rows.indexOfFirst { it.id == id }
        if (index >= 0) rows[index] = transform(rows[index])
    }
}

private class FakeLibraryDao : LibraryDao {
    val rows = mutableListOf<LibraryEntity>()
    private var nextId = 1L

    override fun observeAll(): Flow<List<LibraryEntity>> = flowOf(rows.toList())
    override suspend fun getAll(): List<LibraryEntity> = rows.toList()
    override suspend fun findByName(name: String): LibraryEntity? = rows.firstOrNull { it.name == name }
    override suspend fun findById(id: Long): LibraryEntity? = rows.firstOrNull { it.id == id }

    override suspend fun rename(id: Long, name: String) {
        val index = rows.indexOfFirst { it.id == id }
        if (index >= 0) rows[index] = rows[index].copy(name = name)
    }

    override suspend fun upsert(library: LibraryEntity): Long {
        val id = if (library.id != 0L) library.id else nextId++
        rows.removeAll { it.id == id }
        rows.add(library.copy(id = id))
        return id
    }

    override suspend fun deleteById(id: Long) {
        rows.removeAll { it.id == id }
    }
}

class NoteRepositoryImportTest {
    private fun note(title: String, libraryId: Long? = null) = Note(
        title = title,
        blocks = listOf(Block(id = 1L, text = title)),
        libraryId = libraryId,
    )

    @Test
    fun `import merges libraries ignoring case and cleans names`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        libraryDao.rows.add(LibraryEntity(id = 7L, name = "Work", createdAt = 100L))
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })

        val payload = BackupPayload(
            libraries = listOf(
                Library(id = 10L, name = " work ", createdAt = 1L),
                Library(id = 11L, name = "Ideas\n", createdAt = 5L),
                Library(id = 12L, name = "   ", createdAt = 6L),
            ),
            notes = listOf(
                note("归并到已有库", libraryId = 10L),
                note("归入新库", libraryId = 11L),
                note("无库便签"),
                Note(title = "  ", blocks = listOf(Block(id = 1L, text = " "))),
            ),
        )

        val summary = repository.importBackup(payload)

        assertEquals(3, summary.importedNotes)
        assertEquals(1, summary.importedLibraries)
        assertEquals(1, summary.skipped)
        // Existing "Work" is reused instead of creating a case-variant duplicate.
        assertEquals(listOf("Work", "Ideas"), libraryDao.rows.map { it.name })
        assertEquals(5L, libraryDao.rows.last().createdAt)
        val byTitle = noteDao.rows.associateBy { it.title }
        assertEquals(7L, byTitle.getValue("归并到已有库").libraryId)
        assertEquals(libraryDao.rows.last().id, byTitle.getValue("归入新库").libraryId)
        assertNull(byTitle.getValue("无库便签").libraryId)
        // Imported notes always get fresh timestamps when the backup has none.
        val imported = noteDao.rows.first { it.title == "无库便签" }
        assertEquals(1_000L, imported.createdAt)
        assertEquals(1_000L, imported.updatedAt)
    }

    @Test
    fun `import skips notes already present and duplicates inside the backup`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val existing = Note(
            title = "已有便签",
            blocks = listOf(Block(id = 1L, text = "已有便签")),
            createdAt = 123L,
            updatedAt = 456L,
        )
        noteDao.rows.add(existing.toEntity())
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })

        val fresh = Note(
            title = "新便签",
            blocks = listOf(Block(id = 5L, text = "新便签")),
            createdAt = 10L,
            updatedAt = 20L,
        )
        val summary = repository.importBackup(
            BackupPayload(
                libraries = emptyList(),
                notes = listOf(
                    // Same title, timestamps and content as the local note.
                    existing.copy(id = 99L),
                    fresh,
                    // Repeated entry inside the same backup file.
                    fresh.copy(id = 100L),
                    // Same title and content but edited later: this is a newer copy, keep it.
                    existing.copy(id = 101L, updatedAt = 999L),
                    Note(title = "  ", blocks = listOf(Block(id = 1L, text = " "))),
                ),
            ),
        )

        assertEquals(2, summary.importedNotes)
        assertEquals(2, summary.duplicates)
        assertEquals(1, summary.skipped)
        assertEquals(0, summary.importedLibraries)
        assertEquals(listOf("已有便签", "新便签", "已有便签"), noteDao.rows.map { it.title })
    }

    @Test
    fun `import keeps tag only notes and still skips fully blank drafts`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val repository = NoteRepository(noteDao, libraryDao, clock = { 500L })

        val summary = repository.importBackup(
            BackupPayload(
                libraries = emptyList(),
                notes = listOf(
                    Note(
                        title = "",
                        blocks = listOf(Block(id = 1L, text = "   ")),
                        tags = listOf("灵感", "待整理"),
                    ),
                    Note(title = " ", blocks = listOf(Block(id = 1L, text = "")), tags = emptyList()),
                ),
            ),
        )

        assertEquals(1, summary.importedNotes)
        assertEquals(1, summary.skipped)
        assertEquals(listOf("灵感", "待整理"), noteDao.rows.single().tags.let(TagCodec::decode))
    }

    @Test
    fun `import keeps notes pointing at missing libraries unassigned`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val repository = NoteRepository(noteDao, libraryDao, clock = { 500L })

        val summary = repository.importBackup(
            BackupPayload(
                libraries = emptyList(),
                notes = listOf(note("孤儿便签", libraryId = 99L)),
            ),
        )

        assertEquals(1, summary.importedNotes)
        assertEquals(0, summary.importedLibraries)
        assertNull(noteDao.rows.single().libraryId)
    }
}
