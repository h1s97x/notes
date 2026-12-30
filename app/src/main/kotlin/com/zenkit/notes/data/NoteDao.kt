package com.zenkit.notes.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class ActiveNoteMeta(
    val tags: String,
    val libraryId: Long?,
)

data class NotePageStats(
    val total: Int,
    val pinnedCount: Int,
)

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL ORDER BY pinned DESC, updatedAt DESC, id DESC")
    fun observeActive(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NOT NULL ORDER BY archivedAt DESC, id DESC")
    fun observeArchived(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC")
    fun observeTrash(): Flow<List<NoteEntity>>

    @Query("SELECT tags, libraryId FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL")
    fun observeActiveMeta(): Flow<List<ActiveNoteMeta>>

    @Query(
        "SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL " +
            "AND (:libraryId IS NULL OR libraryId = :libraryId) " +
            "AND (:pinnedOnly = 0 OR pinned = 1) " +
            "AND (:since IS NULL OR updatedAt >= :since) " +
            "AND (:tagNeedle IS NULL OR instr(tagKeys, :tagNeedle) > 0) " +
            "ORDER BY pinned DESC, updatedAt DESC, id DESC LIMIT :limit OFFSET :offset",
    )
    fun observePageUpdated(
        libraryId: Long?,
        pinnedOnly: Int,
        since: Long?,
        tagNeedle: String?,
        limit: Int,
        offset: Int,
    ): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL " +
            "AND (:libraryId IS NULL OR libraryId = :libraryId) " +
            "AND (:pinnedOnly = 0 OR pinned = 1) " +
            "AND (:since IS NULL OR updatedAt >= :since) " +
            "AND (:tagNeedle IS NULL OR instr(tagKeys, :tagNeedle) > 0) " +
            "ORDER BY pinned DESC, createdAt DESC, id DESC LIMIT :limit OFFSET :offset",
    )
    fun observePageCreated(
        libraryId: Long?,
        pinnedOnly: Int,
        since: Long?,
        tagNeedle: String?,
        limit: Int,
        offset: Int,
    ): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL " +
            "AND (:libraryId IS NULL OR libraryId = :libraryId) " +
            "AND (:pinnedOnly = 0 OR pinned = 1) " +
            "AND (:since IS NULL OR updatedAt >= :since) " +
            "AND (:tagNeedle IS NULL OR instr(tagKeys, :tagNeedle) > 0) " +
            "ORDER BY pinned DESC, sortTitle ASC, updatedAt DESC, id DESC LIMIT :limit OFFSET :offset",
    )
    fun observePageTitle(
        libraryId: Long?,
        pinnedOnly: Int,
        since: Long?,
        tagNeedle: String?,
        limit: Int,
        offset: Int,
    ): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL " +
            "AND (:libraryId IS NULL OR libraryId = :libraryId) " +
            "AND (:pinnedOnly = 0 OR pinned = 1) " +
            "AND (:since IS NULL OR updatedAt >= :since) " +
            "AND (:tagNeedle IS NULL OR instr(tagKeys, :tagNeedle) > 0) " +
            "AND id IN (SELECT rowid FROM note_fts WHERE note_fts MATCH :ftsMatch) " +
            "ORDER BY pinned DESC, updatedAt DESC, id DESC LIMIT :limit OFFSET :offset",
    )
    fun observePageUpdatedSearch(
        libraryId: Long?,
        pinnedOnly: Int,
        since: Long?,
        tagNeedle: String?,
        ftsMatch: String,
        limit: Int,
        offset: Int,
    ): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL " +
            "AND (:libraryId IS NULL OR libraryId = :libraryId) " +
            "AND (:pinnedOnly = 0 OR pinned = 1) " +
            "AND (:since IS NULL OR updatedAt >= :since) " +
            "AND (:tagNeedle IS NULL OR instr(tagKeys, :tagNeedle) > 0) " +
            "AND id IN (SELECT rowid FROM note_fts WHERE note_fts MATCH :ftsMatch) " +
            "ORDER BY pinned DESC, createdAt DESC, id DESC LIMIT :limit OFFSET :offset",
    )
    fun observePageCreatedSearch(
        libraryId: Long?,
        pinnedOnly: Int,
        since: Long?,
        tagNeedle: String?,
        ftsMatch: String,
        limit: Int,
        offset: Int,
    ): Flow<List<NoteEntity>>

    @Query(
        "SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL " +
            "AND (:libraryId IS NULL OR libraryId = :libraryId) " +
            "AND (:pinnedOnly = 0 OR pinned = 1) " +
            "AND (:since IS NULL OR updatedAt >= :since) " +
            "AND (:tagNeedle IS NULL OR instr(tagKeys, :tagNeedle) > 0) " +
            "AND id IN (SELECT rowid FROM note_fts WHERE note_fts MATCH :ftsMatch) " +
            "ORDER BY pinned DESC, sortTitle ASC, updatedAt DESC, id DESC LIMIT :limit OFFSET :offset",
    )
    fun observePageTitleSearch(
        libraryId: Long?,
        pinnedOnly: Int,
        since: Long?,
        tagNeedle: String?,
        ftsMatch: String,
        limit: Int,
        offset: Int,
    ): Flow<List<NoteEntity>>

    @Query(
        "SELECT COUNT(*) AS total, COALESCE(SUM(CASE WHEN pinned = 1 THEN 1 ELSE 0 END), 0) AS pinnedCount " +
            "FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL " +
            "AND (:libraryId IS NULL OR libraryId = :libraryId) " +
            "AND (:pinnedOnly = 0 OR pinned = 1) " +
            "AND (:since IS NULL OR updatedAt >= :since) " +
            "AND (:tagNeedle IS NULL OR instr(tagKeys, :tagNeedle) > 0)",
    )
    fun observePageStats(
        libraryId: Long?,
        pinnedOnly: Int,
        since: Long?,
        tagNeedle: String?,
    ): Flow<NotePageStats>

    @Query(
        "SELECT COUNT(*) AS total, COALESCE(SUM(CASE WHEN pinned = 1 THEN 1 ELSE 0 END), 0) AS pinnedCount " +
            "FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL " +
            "AND (:libraryId IS NULL OR libraryId = :libraryId) " +
            "AND (:pinnedOnly = 0 OR pinned = 1) " +
            "AND (:since IS NULL OR updatedAt >= :since) " +
            "AND (:tagNeedle IS NULL OR instr(tagKeys, :tagNeedle) > 0) " +
            "AND id IN (SELECT rowid FROM note_fts WHERE note_fts MATCH :ftsMatch)",
    )
    fun observePageStatsSearch(
        libraryId: Long?,
        pinnedOnly: Int,
        since: Long?,
        tagNeedle: String?,
        ftsMatch: String,
    ): Flow<NotePageStats>

    @Query("SELECT * FROM notes ORDER BY id ASC")
    suspend fun findAll(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity): Long

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE notes SET deletedAt = :deletedAt WHERE id = :id AND deletedAt IS NULL")
    suspend fun markDeleted(id: Long, deletedAt: Long)

    @Query("UPDATE notes SET deletedAt = NULL, archivedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("UPDATE notes SET archivedAt = :archivedAt WHERE id = :id AND deletedAt IS NULL AND archivedAt IS NULL")
    suspend fun archive(id: Long, archivedAt: Long)

    @Query("UPDATE notes SET archivedAt = NULL WHERE id = :id AND deletedAt IS NULL")
    suspend fun unarchive(id: Long)

    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL")
    suspend fun purgeTrash()

    @Query("UPDATE notes SET libraryId = NULL WHERE libraryId = :libraryId")
    suspend fun clearLibrary(libraryId: Long)

    @Insert
    suspend fun insertFts(entity: NoteFtsEntity)

    @Query("DELETE FROM note_fts WHERE rowid = :rowId")
    suspend fun deleteFts(rowId: Long)

    @Query("DELETE FROM note_fts WHERE rowid IN (SELECT id FROM notes WHERE deletedAt IS NOT NULL)")
    suspend fun deleteTrashedFts()
}
