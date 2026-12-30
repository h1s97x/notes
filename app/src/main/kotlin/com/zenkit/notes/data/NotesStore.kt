package com.zenkit.notes.data

import com.zenkit.notes.domain.BackupPayload
import com.zenkit.notes.domain.ImportSummary
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NotePaging
import com.zenkit.notes.domain.NoteSort
import kotlinx.coroutines.flow.Flow

/** Database-level home list query: filters, sort order and a page window. */
data class NoteQuery(
    val search: String = "",
    val tag: String? = null,
    val libraryId: Long? = null,
    val onlyPinned: Boolean = false,
    /** Only notes updated at or after this timestamp (inclusive). */
    val since: Long? = null,
    val sort: NoteSort = NoteSort.UPDATED,
    val limit: Int = NotePaging.PAGE_SIZE,
    val offset: Int = 0,
)

/** One page of home notes plus counts covering every row matching the filters. */
data class NotePageResult(
    val notes: List<Note> = emptyList(),
    val total: Int = 0,
    val pinnedCount: Int = 0,
    val hasMore: Boolean = false,
)

/** Counters and facets derived from all active notes without loading their blocks. */
data class HomeMeta(
    val activeCount: Int = 0,
    val allTags: List<String> = emptyList(),
    val libraryCounts: Map<Long, Int> = emptyMap(),
)

interface NotesStore {
    val notes: Flow<List<Note>>
    val trash: Flow<List<Note>>
    val archived: Flow<List<Note>>
    val libraries: Flow<List<Library>>

    fun observeNotePage(query: NoteQuery): Flow<NotePageResult>
    fun observeHomeMeta(): Flow<HomeMeta>

    suspend fun findById(id: Long): Note?
    suspend fun save(note: Note): Note
    suspend fun delete(id: Long)
    suspend fun moveToTrash(id: Long, at: Long)
    suspend fun restore(id: Long)
    suspend fun emptyTrash()
    suspend fun archive(id: Long, at: Long)
    suspend fun unarchive(id: Long)

    /** Renames tag [from] to [to] across every note (including archived / trashed) and returns changed count. */
    suspend fun renameTag(from: String, to: String): Int

    /** Removes tag [tag] from every note (including archived / trashed) and returns changed count. */
    suspend fun deleteTag(tag: String): Int

    suspend fun saveLibrary(name: String): Library
    suspend fun renameLibrary(id: Long, name: String): Boolean
    suspend fun deleteLibrary(id: Long)

    suspend fun allNotes(): List<Note>
    suspend fun allLibraries(): List<Library>
    suspend fun importBackup(payload: BackupPayload): ImportSummary
}
