package com.zenkit.notes.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Query("SELECT * FROM libraries ORDER BY createdAt ASC, id ASC")
    fun observeAll(): Flow<List<LibraryEntity>>

    @Query("SELECT * FROM libraries ORDER BY createdAt ASC, id ASC")
    suspend fun getAll(): List<LibraryEntity>

    @Query("SELECT * FROM libraries WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): LibraryEntity?

    @Query("SELECT * FROM libraries WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): LibraryEntity?

    @Query("UPDATE libraries SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(library: LibraryEntity): Long

    @Query("DELETE FROM libraries WHERE id = :id")
    suspend fun deleteById(id: Long)
}
