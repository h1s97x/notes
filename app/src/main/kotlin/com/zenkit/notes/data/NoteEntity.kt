package com.zenkit.notes.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.zenkit.notes.domain.BlockCodec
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
    @ColumnInfo(defaultValue = "") val blocks: String = "",
    val libraryId: Long? = null,
    val deletedAt: Long? = null,
    val archivedAt: Long? = null,
)

internal fun NoteEntity.toDomain(): Note {
    // Structured blocks win when readable; corrupted or empty block JSON still falls back to the
    // cached plain-text column so a damaged row never turns into an empty note.
    val parsed = if (blocks.isNotBlank()) {
        BlockCodec.decode(blocks).ifEmpty { BlockCodec.fromLegacyContent(content) }
    } else {
        BlockCodec.fromLegacyContent(content)
    }
    return Note(
        id = id,
        title = title,
        blocks = parsed,
        pinned = pinned,
        tags = TagCodec.decode(tags),
        libraryId = libraryId,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        archivedAt = archivedAt,
    )
}

internal fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    title = title,
    content = content,
    pinned = pinned,
    tags = TagCodec.encode(tags),
    createdAt = createdAt,
    updatedAt = updatedAt,
    blocks = BlockCodec.encode(blocks),
    libraryId = libraryId,
    deletedAt = deletedAt,
    archivedAt = archivedAt,
)
