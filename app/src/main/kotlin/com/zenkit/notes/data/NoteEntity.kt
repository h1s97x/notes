package com.zenkit.notes.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.TagCodec

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val content: String,
    val pinned: Boolean,
    val tags: String,
    val createdAt: Long,
    val updatedAt: Long,
)

internal fun NoteEntity.toDomain(): Note = Note(
    id = id,
    title = title,
    content = content,
    pinned = pinned,
    tags = TagCodec.decode(tags),
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    title = title,
    content = content,
    pinned = pinned,
    tags = TagCodec.encode(tags),
    createdAt = createdAt,
    updatedAt = updatedAt,
)
