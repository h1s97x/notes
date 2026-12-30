package com.zenkit.notes.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.PrimaryKey

/**
 * FTS4 full-text index row for one note. [rowId] mirrors `notes.id`; [tokens] stores the
 * space-separated vocabulary produced by `NoteFts.indexTokens`.
 */
@Fts4
@Entity(tableName = "note_fts")
data class NoteFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Long,
    @ColumnInfo(name = "tokens") val tokens: String,
)
