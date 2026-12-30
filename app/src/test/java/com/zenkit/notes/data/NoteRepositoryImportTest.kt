package com.zenkit.notes.data

import com.zenkit.notes.domain.BackupPayload
import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteFts
import com.zenkit.notes.domain.TagCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeNoteDao : NoteDao {
    val rows = mutableListOf<NoteEntity>()
    val ftsRows = mutableMapOf<Long, String>()
    var failOnUpsertTitle: String? = null
    private var nextId = 1L

    override fun observeActive(): Flow<List<NoteEntity>> = flow { emit(rows.filter { it.deletedAt == null && it.archivedAt == null }) }
    override fun observeArchived(): Flow<List<NoteEntity>> = flow { emit(rows.filter { it.deletedAt == null && it.archivedAt != null }) }
    override fun observeTrash(): Flow<List<NoteEntity>> = flow { emit(rows.filter { it.deletedAt != null }) }
    override fun observeActiveMeta(): Flow<List<ActiveNoteMeta>> = flow {
        emit(rows.filter { it.deletedAt == null && it.archivedAt == null }.map { ActiveNoteMeta(it.tags, it.libraryId) })
    }

    override fun observePageUpdated(libraryId: Long?, pinnedOnly: Int, since: Long?, tagNeedle: String?, limit: Int, offset: Int): Flow<List<NoteEntity>> =
        flow { emit(emptyList()) }
    override fun observePageCreated(libraryId: Long?, pinnedOnly: Int, since: Long?, tagNeedle: String?, limit: Int, offset: Int): Flow<List<NoteEntity>> =
        flow { emit(emptyList()) }
    override fun observePageTitle(libraryId: Long?, pinnedOnly: Int, since: Long?, tagNeedle: String?, limit: Int, offset: Int): Flow<List<NoteEntity>> =
        flow { emit(emptyList()) }
    override fun observePageUpdatedSearch(libraryId: Long?, pinnedOnly: Int, since: Long?, tagNeedle: String?, ftsMatch: String, limit: Int, offset: Int): Flow<List<NoteEntity>> =
        flow { emit(emptyList()) }
    override fun observePageCreatedSearch(libraryId: Long?, pinnedOnly: Int, since: Long?, tagNeedle: String?, ftsMatch: String, limit: Int, offset: Int): Flow<List<NoteEntity>> =
        flow { emit(emptyList()) }
    override fun observePageTitleSearch(libraryId: Long?, pinnedOnly: Int, since: Long?, tagNeedle: String?, ftsMatch: String, limit: Int, offset: Int): Flow<List<NoteEntity>> =
        flow { emit(emptyList()) }
    override fun observePageStats(libraryId: Long?, pinnedOnly: Int, since: Long?, tagNeedle: String?): Flow<NotePageStats> =
        flow { emit(NotePageStats(0, 0)) }
    override fun observePageStatsSearch(libraryId: Long?, pinnedOnly: Int, since: Long?, tagNeedle: String?, ftsMatch: String): Flow<NotePageStats> =
        flow { emit(NotePageStats(0, 0)) }

    override suspend fun insertFts(entity: NoteFtsEntity) {
        ftsRows[entity.rowId] = entity.tokens
    }

    override suspend fun deleteFts(rowId: Long) {
        ftsRows.remove(rowId)
    }

    override suspend fun deleteTrashedFts() {
        val trashed = rows.filter { it.deletedAt != null }.map { it.id }.toSet()
        ftsRows.keys.removeAll(trashed)
    }
    override suspend fun findAll(): List<NoteEntity> = rows.toList()
    override suspend fun findById(id: Long): NoteEntity? = rows.firstOrNull { it.id == id }

    override suspend fun upsert(note: NoteEntity): Long {
        if (failOnUpsertTitle != null && note.title == failOnUpsertTitle) {
            throw IllegalStateException("simulated disk full")
        }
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
        replace(id) { it.copy(deletedAt = null, archivedAt = null) }
    }

    override suspend fun archive(id: Long, archivedAt: Long) {
        replace(id) { if (it.deletedAt == null && it.archivedAt == null) it.copy(archivedAt = archivedAt) else it }
    }

    override suspend fun unarchive(id: Long) {
        replace(id) { if (it.deletedAt == null) it.copy(archivedAt = null) else it }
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
    var failOnDelete: Boolean = false
    private var nextId = 1L

    override fun observeAll(): Flow<List<LibraryEntity>> = flow { emit(rows.toList()) }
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
        if (failOnDelete) throw IllegalStateException("simulated delete failure")
        rows.removeAll { it.id == id }
    }
}

/** Counts transaction runs and restores fake DAO snapshots on failure, mimicking Room rollback. */
private class TransactionRecorder(
    private val noteDao: FakeNoteDao,
    private val libraryDao: FakeLibraryDao,
) {
    var runs = 0

    val runner: suspend (suspend () -> Unit) -> Unit = { block ->
        runs++
        val notes = noteDao.rows.toList()
        val libraries = libraryDao.rows.toList()
        val fts = noteDao.ftsRows.toMap()
        try {
            block()
        } catch (error: Throwable) {
            noteDao.rows.clear()
            noteDao.rows.addAll(notes)
            libraryDao.rows.clear()
            libraryDao.rows.addAll(libraries)
            noteDao.ftsRows.clear()
            noteDao.ftsRows.putAll(fts)
            throw error
        }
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
    fun `import deduplicates notes whose blocks only differ by local ids`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val existing = Note(
            title = "同内容",
            blocks = listOf(
                Block(id = 1L, text = "第一段"),
                Block(id = 2L, text = "第二段"),
            ),
            createdAt = 10L,
            updatedAt = 20L,
        )
        noteDao.rows.add(existing.toEntity())
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })

        val summary = repository.importBackup(
            BackupPayload(
                libraries = emptyList(),
                notes = listOf(
                    existing.copy(
                        id = 50L,
                        blocks = listOf(
                            Block(id = 40L, text = "第一段"),
                            Block(id = 41L, text = "第二段"),
                        ),
                    ),
                    existing.copy(
                        id = 51L,
                        blocks = listOf(
                            Block(id = 7L, text = "第一段"),
                            Block(id = 8L, text = "第二段"),
                        ),
                    ),
                    existing.copy(
                        id = 52L,
                        blocks = listOf(
                            Block(id = 9L, text = "第一段"),
                            Block(id = 10L, text = "改过的第二段"),
                        ),
                    ),
                ),
            ),
        )

        assertEquals(1, summary.importedNotes)
        assertEquals(2, summary.duplicates)
        assertEquals(0, summary.skipped)
        assertEquals(listOf("同内容", "同内容"), noteDao.rows.map { it.title })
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

    @Test
    fun `saveLibrary cleans names caps code points and reuses existing libraries`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        var now = 1_000L
        val repository = NoteRepository(noteDao, libraryDao, clock = { now })

        val created = repository.saveLibrary("  工作\r\n ")
        assertEquals(Library(id = 1L, name = "工作", createdAt = 1_000L), created)
        now = 2_000L
        // Case-insensitive and whitespace-insensitive reuse, without creating a duplicate row.
        val reused = repository.saveLibrary("工作")
        assertEquals(created.id, reused.id)
        assertEquals(1_000L, reused.createdAt)
        assertEquals(1, libraryDao.rows.size)

        val emoji = repository.saveLibrary("😀".repeat(30))
        assertEquals(24, emoji.name.codePointCount(0, emoji.name.length))
        assertEquals(2_000L, emoji.createdAt)
        assertFailsWith<IllegalArgumentException> { repository.saveLibrary("  \n\t ") }

        now = 3_000L
        val other = repository.saveLibrary("Work")
        assertEquals(3L, other.id)
        assertFailsWith<IllegalArgumentException> { repository.saveLibrary(" ") }
        assertEquals(listOf("工作", "😀".repeat(24), "Work"), libraryDao.rows.map { it.name })
    }

    @Test
    fun `saveLibrary treats case variants as the same library`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        libraryDao.rows.add(LibraryEntity(id = 7L, name = "Work", createdAt = 100L))
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })

        val reused = repository.saveLibrary(" work ")

        assertEquals(7L, reused.id)
        assertEquals("Work", reused.name)
        assertEquals(100L, reused.createdAt)
        assertEquals(1, libraryDao.rows.size)
    }

    @Test
    fun `renameLibrary enforces unique cleaned names and allows case-only renames`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        libraryDao.rows.add(LibraryEntity(id = 1L, name = "Work", createdAt = 10L))
        libraryDao.rows.add(LibraryEntity(id = 2L, name = "生活", createdAt = 20L))
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })

        assertEquals(false, repository.renameLibrary(1L, "   "))
        assertEquals(false, repository.renameLibrary(99L, "新名字"))
        assertEquals(false, repository.renameLibrary(2L, " WORK "))
        assertEquals("生活", libraryDao.rows.first { it.id == 2L }.name)

        // A library may change only the case of its own name.
        assertTrue(repository.renameLibrary(1L, " work "))
        assertEquals("work", libraryDao.rows.first { it.id == 1L }.name)
        assertTrue(repository.renameLibrary(2L, " 读书\n"))
        assertEquals("读书", libraryDao.rows.first { it.id == 2L }.name)
    }

    @Test
    fun `deleteLibrary clears membership but keeps notes and their content`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        libraryDao.rows.add(LibraryEntity(id = 1L, name = "工作", createdAt = 10L))
        libraryDao.rows.add(LibraryEntity(id = 2L, name = "生活", createdAt = 20L))
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })
        repository.save(note("库内便签", libraryId = 1L))
        repository.save(note("其他库便签", libraryId = 2L))

        repository.deleteLibrary(1L)

        assertEquals(listOf("生活"), libraryDao.rows.map { it.name })
        val notes = repository.allNotes().associateBy { it.title }
        assertEquals(2, notes.size)
        assertNull(notes.getValue("库内便签").libraryId)
        assertEquals(2L, notes.getValue("其他库便签").libraryId)
        assertEquals("库内便签", notes.getValue("库内便签").blocks.single().text)
    }

    @Test
    fun `deleteLibrary runs in one transaction and rolls back membership when delete fails`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        libraryDao.rows.add(LibraryEntity(id = 1L, name = "工作", createdAt = 10L))
        val tx = TransactionRecorder(noteDao, libraryDao)
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L }, transaction = tx.runner)
        repository.save(note("库内便签", libraryId = 1L))
        val baseline = tx.runs

        libraryDao.failOnDelete = true
        assertFailsWith<IllegalStateException> { repository.deleteLibrary(1L) }

        assertEquals(baseline + 1, tx.runs)
        // The membership update made before the failure is rolled back together with the delete.
        assertEquals(1L, repository.findById(1L)?.libraryId)
        assertEquals(listOf("工作"), libraryDao.rows.map { it.name })

        libraryDao.failOnDelete = false
        repository.deleteLibrary(1L)
        assertEquals(baseline + 2, tx.runs)
        assertNull(repository.findById(1L)?.libraryId)
        assertTrue(libraryDao.rows.isEmpty())
    }

    @Test
    fun `importBackup runs in one transaction and rolls back partial writes on failure`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val tx = TransactionRecorder(noteDao, libraryDao)
        val repository = NoteRepository(noteDao, libraryDao, clock = { 500L }, transaction = tx.runner)
        val payload = BackupPayload(
            libraries = listOf(Library(id = 1L, name = "工作", createdAt = 100L)),
            notes = listOf(
                note("第一条入库", libraryId = 1L),
                note("第二条写失败"),
            ),
        )

        noteDao.failOnUpsertTitle = "第二条写失败"
        assertFailsWith<IllegalStateException> { repository.importBackup(payload) }

        assertEquals(1, tx.runs)
        // Neither the library nor the first note may survive a failed import.
        assertTrue(libraryDao.rows.isEmpty())
        assertTrue(noteDao.rows.isEmpty())

        noteDao.failOnUpsertTitle = null
        val summary = repository.importBackup(payload)
        assertEquals(2, tx.runs)
        assertEquals(1, summary.importedLibraries)
        assertEquals(2, summary.importedNotes)
        assertEquals(2, noteDao.rows.size)
    }

    @Test
    fun `save and trash lifecycle round trips through the store`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val repository = NoteRepository(noteDao, libraryDao, clock = { 9_999L })

        val saved = repository.save(Note(title = "第一", blocks = listOf(Block(id = 1L, text = "正文")), createdAt = 10L, updatedAt = 20L))
        assertEquals(1L, saved.id)
        assertNull(repository.findById(2L))
        assertEquals("第一", repository.findById(1L)?.title)
        val second = repository.save(Note(title = "第二", blocks = listOf(Block(id = 1L, text = "正文二")), createdAt = 10L, updatedAt = 30L))
        assertEquals(2L, second.id)
        assertEquals(listOf("第二", "第一"), repository.notes.first().map { it.title })

        repository.moveToTrash(1L, at = 500L)
        assertEquals(listOf("第二"), repository.notes.first().map { it.title })
        assertEquals(listOf(1L), repository.trash.first().map { it.id })
        assertEquals(500L, repository.findById(1L)?.deletedAt)

        repository.restore(1L)
        assertTrue(repository.trash.first().isEmpty())
        assertNull(repository.findById(1L)?.deletedAt)
        assertEquals(2, repository.notes.first().size)

        repository.moveToTrash(2L, at = 600L)
        repository.emptyTrash()
        assertNull(repository.findById(2L))
        assertEquals(listOf(1L), repository.allNotes().map { it.id })

        repository.delete(1L)
        assertTrue(repository.allNotes().isEmpty())
        assertEquals(0, repository.trash.first().size)
    }

    @Test
    fun `import allocates fresh ids and never overwrites existing notes`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })
        repository.save(
            Note(
                title = "本地便签",
                blocks = listOf(Block(id = 1L, text = "本地内容")),
                createdAt = 10L,
                updatedAt = 20L,
            ),
        )

        val summary = repository.importBackup(
            BackupPayload(
                libraries = emptyList(),
                notes = listOf(
                    Note(
                        id = 1L,
                        title = "导入便签",
                        blocks = listOf(Block(id = 1L, text = "导入内容")),
                        createdAt = 30L,
                        updatedAt = 40L,
                    ),
                ),
            ),
        )

        assertEquals(1, summary.importedNotes)
        assertEquals(0, summary.duplicates)
        val byId = noteDao.rows.associateBy { it.id }
        assertEquals(2, byId.size)
        assertEquals("本地便签", byId.getValue(1L).title)
        assertEquals("导入便签", byId.getValue(2L).title)
        assertEquals(30L, byId.getValue(2L).createdAt)
        assertEquals(40L, byId.getValue(2L).updatedAt)
    }

    @Test
    fun `import merges duplicate libraries inside the backup and repoints notes`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val repository = NoteRepository(noteDao, libraryDao, clock = { 500L })

        val summary = repository.importBackup(
            BackupPayload(
                libraries = listOf(
                    Library(id = 10L, name = "Work", createdAt = 100L),
                    Library(id = 11L, name = " work ", createdAt = 200L),
                    Library(id = 12L, name = "生活", createdAt = 50L),
                ),
                notes = listOf(
                    note("归入第一个", libraryId = 10L),
                    note("归入同名库", libraryId = 11L),
                    note("另一个库", libraryId = 12L),
                ),
            ),
        )

        assertEquals(2, summary.importedLibraries)
        assertEquals(3, summary.importedNotes)
        assertEquals(listOf("Work", "生活"), libraryDao.rows.map { it.name })
        val work = libraryDao.rows.first { it.name == "Work" }
        val life = libraryDao.rows.first { it.name == "生活" }
        assertEquals(100L, work.createdAt)
        assertEquals(50L, life.createdAt)
        val byTitle = noteDao.rows.associateBy { it.title }
        assertEquals(work.id, byTitle.getValue("归入第一个").libraryId)
        assertEquals(work.id, byTitle.getValue("归入同名库").libraryId)
        assertEquals(life.id, byTitle.getValue("另一个库").libraryId)
    }

    @Test
    fun `archiving hides a note from the active list and unarchiving brings it back`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })
        val saved = repository.save(note("归档我"))

        repository.archive(saved.id, 500L)
        assertTrue(repository.notes.first().isEmpty())
        val archived = repository.archived.first()
        assertEquals(listOf(saved.id), archived.map { it.id })
        assertEquals(500L, archived.single().archivedAt)
        assertTrue(archived.single().isArchived)

        repository.unarchive(saved.id)
        assertEquals(listOf(saved.id), repository.notes.first().map { it.id })
        assertTrue(repository.archived.first().isEmpty())
        assertNull(repository.notes.first().single().archivedAt)
    }

    @Test
    fun `trashing an archived note and restoring it clears the archive marker`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })
        val saved = repository.save(note("先归档再删除"))
        repository.archive(saved.id, 500L)

        repository.moveToTrash(saved.id, 900L)
        assertTrue(repository.archived.first().isEmpty())
        assertEquals(listOf(saved.id), repository.trash.first().map { it.id })

        repository.restore(saved.id)
        val restored = repository.notes.first().single()
        assertEquals(saved.id, restored.id)
        assertNull(restored.archivedAt)
        assertNull(restored.deletedAt)
    }

    @Test
    fun `import keeps the archive marker of backed up notes`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L })

        val summary = repository.importBackup(
            BackupPayload(
                libraries = emptyList(),
                notes = listOf(note("已归档").copy(archivedAt = 42L), note("正常")),
            ),
        )

        assertEquals(2, summary.importedNotes)
        assertEquals(listOf(42L), repository.archived.first().map { it.archivedAt })
        assertEquals(listOf("正常"), repository.notes.first().map { it.title })
    }

    @Test
    fun `save delete and emptyTrash keep the fts index in sync`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val tx = TransactionRecorder(noteDao, libraryDao)
        val repository = NoteRepository(noteDao, libraryDao, clock = { 1_000L }, transaction = tx.runner)

        val first = repository.save(
            Note(
                title = "Kotlin Guide",
                blocks = listOf(Block(id = 1L, text = "学习协程")),
                tags = listOf("Study"),
                createdAt = 10L,
                updatedAt = 20L,
            ),
        )
        assertEquals(setOf(first.id), noteDao.ftsRows.keys)
        val firstTokens = noteDao.ftsRows.getValue(first.id)
        assertTrue("kotlin" in firstTokens.split(' '))
        assertTrue("协程" in firstTokens.split(' '))

        // Updating the same note replaces its index row instead of duplicating tokens.
        val updated = repository.save(first.copy(title = "Coroutines", tags = listOf("Work")))
        assertEquals(first.id, updated.id)
        assertEquals(1, noteDao.ftsRows.size)
        val updatedTokens = noteDao.ftsRows.getValue(first.id)
        assertFalse("kotlin" in updatedTokens.split(' '))
        assertTrue("coroutines" in updatedTokens.split(' '))

        val second = repository.save(note("临时便签"))
        assertEquals(setOf(first.id, second.id), noteDao.ftsRows.keys)

        // Trashing keeps the index for restore; emptying the trash removes the trashed row only.
        repository.moveToTrash(second.id, at = 500L)
        assertEquals(setOf(first.id, second.id), noteDao.ftsRows.keys)
        repository.emptyTrash()
        assertEquals(setOf(first.id), noteDao.ftsRows.keys)

        repository.delete(first.id)
        assertTrue(noteDao.ftsRows.isEmpty())
        assertEquals(5, tx.runs)
    }

    @Test
    fun `import indexes every imported note and failed imports roll back the index`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val tx = TransactionRecorder(noteDao, libraryDao)
        val repository = NoteRepository(noteDao, libraryDao, clock = { 500L }, transaction = tx.runner)
        val fresh = Note(
            title = "导入便签",
            blocks = listOf(Block(id = 1L, text = "备份正文")),
            tags = listOf("归档"),
            createdAt = 10L,
            updatedAt = 20L,
        )
        val summary = repository.importBackup(
            BackupPayload(libraries = emptyList(), notes = listOf(fresh)),
        )
        assertEquals(1, summary.importedNotes)
        val imported = noteDao.rows.single()
        val tokens = noteDao.ftsRows.getValue(imported.id).split(' ')
        assertTrue("导入" in tokens)
        assertTrue("便签" in tokens)
        assertTrue("备份" in tokens)
        assertTrue("正文" in tokens)
        assertTrue(tokens.any { it.startsWith("tag") })

        val failing = Note(
            title = "写失败",
            blocks = listOf(Block(id = 1L, text = "正文")),
            createdAt = 30L,
            updatedAt = 40L,
        )
        noteDao.failOnUpsertTitle = "写失败"
        assertFailsWith<IllegalStateException> {
            repository.importBackup(BackupPayload(libraries = emptyList(), notes = listOf(failing)))
        }
        // The earlier index row survives and no partial row was left behind.
        assertEquals(1, noteDao.ftsRows.size)
        assertTrue(imported.id in noteDao.ftsRows)
    }

    @Test
    fun `renameTag updates active archived and trash notes without touching timestamps`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val tx = TransactionRecorder(noteDao, libraryDao)
        val repository = NoteRepository(noteDao, libraryDao, clock = { 9_000L }, transaction = tx.runner)

        fun tagged(title: String, tags: List<String>) = Note(
            title = title,
            blocks = listOf(Block(id = 1L, text = "正文")),
            tags = tags,
            createdAt = 10L,
            updatedAt = 20L,
        )
        val active = repository.save(tagged("进行中", listOf("Work", "学习")))
        val archived = repository.save(tagged("归档", listOf("work")))
        repository.archive(archived.id, at = 300L)
        val trashed = repository.save(tagged("回收站", listOf("WORK")))
        repository.moveToTrash(trashed.id, at = 400L)
        val untouched = repository.save(tagged("无关", listOf("生活")))
        val runsBefore = tx.runs

        val changed = repository.renameTag("work", " 编程 ")

        assertEquals(3, changed)
        assertEquals(runsBefore + 1, tx.runs)
        val stored = noteDao.rows.associateBy { it.title }
        assertEquals(listOf("编程", "学习"), stored.getValue("进行中").toDomain().tags)
        assertEquals(listOf("编程"), stored.getValue("归档").toDomain().tags)
        assertEquals(listOf("编程"), stored.getValue("回收站").toDomain().tags)
        assertEquals(listOf("生活"), stored.getValue("无关").toDomain().tags)
        val activeRow = stored.getValue("进行中")
        assertEquals(active.id, activeRow.id)
        assertEquals(10L, activeRow.createdAt)
        assertEquals(20L, activeRow.updatedAt)
        assertEquals(300L, stored.getValue("归档").archivedAt)
        assertEquals(20L, stored.getValue("归档").updatedAt)
        assertEquals(400L, stored.getValue("回收站").deletedAt)
        assertEquals(20L, stored.getValue("回收站").updatedAt)
        assertEquals(untouched.tags, stored.getValue("无关").toDomain().tags)

        // The FTS index is rewritten for the touched rows only.
        for (title in listOf("进行中", "归档", "回收站")) {
            val row = stored.getValue(title)
            val domain = row.toDomain()
            assertFalse(NoteFts.matches(domain, "#work"))
            assertTrue(NoteFts.matches(domain, "#编程"))
            assertEquals(NoteFts.indexTokens(domain), noteDao.ftsRows.getValue(row.id))
        }
        assertEquals(NoteFts.indexTokens(stored.getValue("无关").toDomain()), noteDao.ftsRows.getValue(untouched.id))

        // Blank targets and unknown sources are no-ops.
        assertEquals(0, repository.renameTag("work", "   "))
        assertEquals(0, repository.renameTag("不存在", "新名"))
        assertEquals(listOf("编程", "学习"), noteDao.rows.first { it.title == "进行中" }.toDomain().tags)
    }

    @Test
    fun `deleteTag removes tags across notes and rolls back when a write fails`() = runBlocking {
        val noteDao = FakeNoteDao()
        val libraryDao = FakeLibraryDao()
        val tx = TransactionRecorder(noteDao, libraryDao)
        val repository = NoteRepository(noteDao, libraryDao, clock = { 9_000L }, transaction = tx.runner)

        val first = repository.save(
            Note(
                title = "第一条",
                blocks = listOf(Block(id = 1L, text = "正文一")),
                tags = listOf("Work", "学习"),
                createdAt = 10L,
                updatedAt = 20L,
            ),
        )
        val second = repository.save(
            Note(
                title = "第二条",
                blocks = listOf(Block(id = 1L, text = "正文二")),
                tags = listOf("WORK"),
                createdAt = 30L,
                updatedAt = 40L,
            ),
        )
        repository.archive(second.id, at = 500L)
        val runsBefore = tx.runs

        assertEquals(2, repository.deleteTag(" work "))
        assertEquals(runsBefore + 1, tx.runs)
        val firstRow = noteDao.rows.first { it.title == "第一条" }
        val secondRow = noteDao.rows.first { it.title == "第二条" }
        assertEquals(listOf("学习"), firstRow.toDomain().tags)
        assertEquals(emptyList<String>(), secondRow.toDomain().tags)
        assertEquals(10L, firstRow.createdAt)
        assertEquals(20L, firstRow.updatedAt)
        assertEquals(500L, secondRow.archivedAt)
        assertEquals(40L, secondRow.updatedAt)
        assertFalse(NoteFts.matches(firstRow.toDomain(), "#work"))
        assertTrue(NoteFts.matches(firstRow.toDomain(), "#学习"))
        assertEquals(NoteFts.indexTokens(firstRow.toDomain()), noteDao.ftsRows.getValue(first.id))
        assertEquals(NoteFts.indexTokens(secondRow.toDomain()), noteDao.ftsRows.getValue(second.id))

        // Blank tag is ignored and never opens a transaction.
        assertEquals(0, repository.deleteTag("  "))
        assertEquals(runsBefore + 1, tx.runs)

        // A failure halfway through restores every row and index entry.
        repository.save(
            Note(
                title = "失败点",
                blocks = listOf(Block(id = 1L, text = "正文三")),
                tags = listOf("生活", "学习"),
                createdAt = 50L,
                updatedAt = 60L,
            ),
        )
        val rowsBefore = noteDao.rows.toList()
        val ftsBefore = noteDao.ftsRows.toMap()
        noteDao.failOnUpsertTitle = "失败点"
        assertFailsWith<IllegalStateException> {
            repository.deleteTag("学习")
        }
        assertEquals(rowsBefore, noteDao.rows)
        assertEquals(ftsBefore, noteDao.ftsRows)
    }
}
