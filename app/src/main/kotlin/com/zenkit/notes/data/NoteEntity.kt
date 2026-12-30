package com.zenkit.notes.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.zenkit.notes.domain.BlockCodec
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.domain.TagCodec
import java.util.Locale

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
    /** Precomputed DB sort key that mirrors `NoteSorter` order for [com.zenkit.notes.domain.NoteSort.TITLE]. */
    @ColumnInfo(defaultValue = "") val sortTitle: String = "",
    /** Delimited lowercase tag list so the DB can match a whole tag with `instr`. */
    @ColumnInfo(defaultValue = "") val tagKeys: String = "",
)

/** Sort key matching `NoteSorter`'s TITLE order: blank titles sort after non-blank ones. */
internal fun sortTitleFor(note: Note): String {
    val display = NoteText.displayTitle(note.title, note.blocks)
    val prefix = if (display.isBlank()) "1" else "0"
    return prefix + display.lowercase(Locale.ROOT)
}

internal fun tagKeysFor(tags: List<String>): String = if (tags.isEmpty()) {
    ""
} else {
    "\u001F" + tags.joinToString("\u001F") { it.lowercase(Locale.ROOT) } + "\u001F"
}

internal fun tagNeedleFor(tag: String?): String? {
    val clean = tag?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
    return "\u001F$clean\u001F"
}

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
    sortTitle = sortTitleFor(this),
    tagKeys = tagKeysFor(tags),
)
