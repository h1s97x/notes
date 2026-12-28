package com.zenkit.notes.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.zenkit.notes.domain.Library

@Entity(tableName = "libraries")
data class LibraryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long,
)

internal fun LibraryEntity.toDomain(): Library = Library(id = id, name = name, createdAt = createdAt)

internal fun Library.toEntity(): LibraryEntity = LibraryEntity(id = id, name = name, createdAt = createdAt)
