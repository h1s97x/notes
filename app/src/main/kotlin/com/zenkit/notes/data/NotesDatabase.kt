package com.zenkit.notes.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zenkit.notes.domain.BlockCodec
import com.zenkit.notes.domain.NoteFts

@Database(
    entities = [NoteEntity::class, LibraryEntity::class, NoteFtsEntity::class],
    version = 4,
    exportSchema = false,
)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun libraryDao(): LibraryDao

    companion object {
        /**
         * v1 stored a single plain-text `content` column. v2 adds structured blocks plus local
         * libraries and soft delete. Existing rows keep their text as paragraph blocks so no data
         * is lost when upgrading from the MVP build.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN blocks TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE notes ADD COLUMN libraryId INTEGER")
                db.execSQL("ALTER TABLE notes ADD COLUMN deletedAt INTEGER")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS libraries (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL)",
                )
                val legacy = ArrayList<Pair<Long, String>>()
                db.query("SELECT id, content FROM notes").use { cursor ->
                    while (cursor.moveToNext()) {
                        legacy.add(cursor.getLong(0) to (cursor.getString(1) ?: ""))
                    }
                }
                // Write after the cursor is closed so updates never touch an open result window.
                for ((id, content) in legacy) {
                    val blocks = BlockCodec.encode(BlockCodec.fromLegacyContent(content))
                    db.execSQL("UPDATE notes SET blocks = ? WHERE id = ?", arrayOf<Any>(blocks, id))
                }
            }
        }

        /**
         * v3 adds the archive marker. Existing rows stay active because the new column is NULL,
         * so upgrading never hides a note the user can still see today.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN archivedAt INTEGER")
            }
        }

        /**
         * v4 adds DB-side sorting/filtering keys (`sortTitle`, `tagKeys`) and the FTS4 index table.
         * Existing notes are backfilled from their decoded blocks so search works right after the
         * upgrade without waiting for an edit.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN sortTitle TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE notes ADD COLUMN tagKeys TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `note_fts` USING FTS4(`tokens` TEXT NOT NULL)")
                val legacy = ArrayList<NoteEntity>()
                db.query(
                    "SELECT id, title, content, pinned, tags, createdAt, updatedAt, blocks, libraryId, deletedAt, archivedAt FROM notes",
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        legacy.add(
                            NoteEntity(
                                id = cursor.getLong(0),
                                title = cursor.getString(1) ?: "",
                                content = cursor.getString(2) ?: "",
                                pinned = cursor.getInt(3) != 0,
                                tags = cursor.getString(4) ?: "",
                                createdAt = cursor.getLong(5),
                                updatedAt = cursor.getLong(6),
                                blocks = cursor.getString(7) ?: "",
                                libraryId = if (cursor.isNull(8)) null else cursor.getLong(8),
                                deletedAt = if (cursor.isNull(9)) null else cursor.getLong(9),
                                archivedAt = if (cursor.isNull(10)) null else cursor.getLong(10),
                            ),
                        )
                    }
                }
                // Write after the cursor is closed so updates never touch an open result window.
                for (entity in legacy) {
                    val note = entity.toDomain()
                    db.execSQL(
                        "UPDATE notes SET sortTitle = ?, tagKeys = ? WHERE id = ?",
                        arrayOf<Any>(sortTitleFor(note), tagKeysFor(note.tags), note.id),
                    )
                    db.execSQL(
                        "INSERT INTO note_fts(rowid, tokens) VALUES (?, ?)",
                        arrayOf<Any>(note.id, NoteFts.indexTokens(note)),
                    )
                }
            }
        }

        fun build(context: Context): NotesDatabase = Room.databaseBuilder(
            context.applicationContext,
            NotesDatabase::class.java,
            "notes.db",
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()
    }
}
