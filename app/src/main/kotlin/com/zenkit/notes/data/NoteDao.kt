package com.zenkit.notes.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NULL ORDER BY pinned DESC, updatedAt DESC, id DESC")
    fun observeActive(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL AND archivedAt IS NOT NULL ORDER BY archivedAt DESC, id DESC")
    fun observeArchived(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC")
    fun observeTrash(): Flow<List<NoteEntity>>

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
}
