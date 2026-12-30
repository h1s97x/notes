package com.zenkit.notes.testutil

import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.zenkit.notes.data.HomeMeta
import com.zenkit.notes.data.NotePageResult
import com.zenkit.notes.data.NoteQuery
import com.zenkit.notes.data.NotesStore
import com.zenkit.notes.domain.BackupPayload
import com.zenkit.notes.domain.ImportSummary
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteFts
import com.zenkit.notes.domain.NoteSorter
import com.zenkit.notes.domain.TagEditor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.util.Locale

class FakeSharedPreferences : SharedPreferences {
    val values = mutableMapOf<String, Any?>()
    var editCount = 0

    override fun getAll(): MutableMap<String, *> = values.toMutableMap()

    override fun getString(key: String?, defValue: String?): String? =
        key?.let { values[it] } as? String ?: defValue

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        key?.let { values[it] } as? MutableSet<String> ?: defValues

    override fun getInt(key: String?, defValue: Int): Int = key?.let { values[it] } as? Int ?: defValue

    override fun getLong(key: String?, defValue: Long): Long = key?.let { values[it] } as? Long ?: defValue

    override fun getFloat(key: String?, defValue: Float): Float = key?.let { values[it] } as? Float ?: defValue

    override fun getBoolean(key: String?, defValue: Boolean): Boolean = key?.let { values[it] } as? Boolean ?: defValue

    override fun contains(key: String?): Boolean = key != null && values.containsKey(key)

    override fun edit(): SharedPreferences.Editor {
        editCount++
        return FakeEditor(values)
    }

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    private class FakeEditor(
        private val values: MutableMap<String, Any?>,
    ) : SharedPreferences.Editor {
        private val updates = mutableMapOf<String, Any?>()
        private val removals = mutableSetOf<String>()
        private var clearAll = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
            if (key != null) {
                if (value == null) removals += key else updates[key] = value
            }
        }

        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
            if (key != null) {
                if (values == null) removals += key else updates[key] = values
            }
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
            if (key != null) updates[key] = value
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
            if (key != null) updates[key] = value
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
            if (key != null) updates[key] = value
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
            if (key != null) updates[key] = value
        }

        override fun remove(key: String?): SharedPreferences.Editor = apply {
            if (key != null) removals += key
        }

        override fun clear(): SharedPreferences.Editor = apply {
            clearAll = true
        }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            if (clearAll) values.clear()
            removals.forEach { values.remove(it) }
            values.putAll(updates)
        }
    }
}

class FakeContext(
    val prefs: FakeSharedPreferences = FakeSharedPreferences(),
    private val filesDirectory: File,
) : ContextWrapper(null) {
    override fun getApplicationContext(): Context = this

    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs

    override fun getFilesDir(): File = filesDirectory

    override fun getContentResolver(): ContentResolver = FakeContentResolver()

    override fun getPackageName(): String = "com.zenkit.notes"
}

class FakeContentResolver : ContentResolver(null)

class FakeNotesStore : NotesStore {
    val notesState = MutableStateFlow<List<Note>>(emptyList())
    val trashState = MutableStateFlow<List<Note>>(emptyList())
    val archivedState = MutableStateFlow<List<Note>>(emptyList())
    val librariesState = MutableStateFlow<List<Library>>(emptyList())

    var failNotesFlow = false
    var failTrashFlow = false
    var failArchiveFlow = false
    var failFind = false
    var failSave = false
    var failDelete = false
    var failMoveToTrash = false
    var failRestore = false
    var failEmptyTrash = false
    var failArchive = false
    var failUnarchive = false
    var failRenameTag = false
    var failDeleteTag = false
    var failSaveLibrary = false
    var failRenameLibrary = false
    var failDeleteLibrary = false
    var failAllNotes = false
    var failAllLibraries = false
    var failImport = false
    var renameLibraryResult = true
    var importSummary = ImportSummary(importedNotes = 0, importedLibraries = 0)

    var nextNoteId = 100L
    var nextLibraryId = 10L

    val savedNotes = mutableListOf<Note>()
    val deletedIds = mutableListOf<Long>()
    val trashed = mutableListOf<Pair<Long, Long>>()
    val restoredIds = mutableListOf<Long>()
    val archiveCalls = mutableListOf<Pair<Long, Long>>()
    val unarchivedIds = mutableListOf<Long>()
    val renamedTags = mutableListOf<Pair<String, String>>()
    val deletedTags = mutableListOf<String>()
    var emptyTrashCalls = 0
    val savedLibraries = mutableListOf<String>()
    val renamedLibraries = mutableListOf<Pair<Long, String>>()
    val deletedLibraries = mutableListOf<Long>()
    val importedPayloads = mutableListOf<BackupPayload>()

    override val notes: Flow<List<Note>> get() = flow {
        if (failNotesFlow) throw IllegalStateException("notes query failed")
        notesState.collect { emit(it) }
    }

    override val trash: Flow<List<Note>> get() = flow {
        if (failTrashFlow) throw IllegalStateException("trash query failed")
        trashState.collect { emit(it) }
    }

    override val archived: Flow<List<Note>> get() = flow {
        if (failArchiveFlow) throw IllegalStateException("archive query failed")
        archivedState.collect { emit(it) }
    }

    override val libraries: Flow<List<Library>> get() = flow {
        if (failNotesFlow) throw IllegalStateException("libraries query failed")
        librariesState.collect { emit(it) }
    }

    override fun observeNotePage(query: NoteQuery): Flow<NotePageResult> = flow {
        if (failNotesFlow) throw IllegalStateException("notes query failed")
        notesState.collect { emit(pageResult(it, query)) }
    }

    override fun observeHomeMeta(): Flow<HomeMeta> = flow {
        if (failNotesFlow) throw IllegalStateException("meta query failed")
        notesState.collect { emit(metaFor(it)) }
    }

    private fun metaFor(all: List<Note>): HomeMeta {
        val active = all.filter { it.deletedAt == null && it.archivedAt == null }
        return HomeMeta(
            activeCount = active.size,
            allTags = active
                .flatMap { it.tags }
                .distinctBy { it.lowercase(Locale.ROOT) }
                .sortedBy { it.lowercase(Locale.ROOT) },
            libraryCounts = active.mapNotNull { it.libraryId }.groupingBy { it }.eachCount(),
        )
    }

    private fun pageResult(all: List<Note>, query: NoteQuery): NotePageResult {
        val needle = query.tag?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val matched = all.filter { note ->
            note.deletedAt == null &&
                note.archivedAt == null &&
                (query.libraryId == null || note.libraryId == query.libraryId) &&
                (!query.onlyPinned || note.pinned) &&
                (query.since == null || note.updatedAt >= query.since) &&
                (needle == null || note.tags.any { it.lowercase(Locale.ROOT) == needle }) &&
                NoteFts.matches(note, query.search)
        }
        val sorted = NoteSorter.sorted(matched, query.sort)
        val safeOffset = query.offset.coerceAtLeast(0)
        val safeLimit = query.limit.coerceAtLeast(0)
        val end = (safeOffset.toLong() + safeLimit).coerceAtMost(sorted.size.toLong()).toInt()
        val notes = if (safeOffset >= sorted.size) emptyList() else sorted.subList(safeOffset, end)
        return NotePageResult(
            notes = notes,
            total = matched.size,
            pinnedCount = matched.count { it.pinned },
            hasMore = end < matched.size,
        )
    }

    fun seedNote(note: Note): Note {
        val id = if (note.id == 0L) nextNoteId++ else note.id
        val stored = note.copy(id = id)
        notesState.value = notesState.value.filterNot { it.id == id }
        trashState.value = trashState.value.filterNot { it.id == id }
        archivedState.value = archivedState.value.filterNot { it.id == id }
        when {
            stored.deletedAt != null -> trashState.value = trashState.value + stored
            stored.archivedAt != null -> archivedState.value = archivedState.value + stored
            else -> notesState.value = notesState.value + stored
        }
        return stored
    }

    fun seedLibrary(library: Library): Library {
        val id = if (library.id == 0L) nextLibraryId++ else library.id
        val stored = library.copy(id = id)
        librariesState.value = librariesState.value.filterNot { it.id == id } + stored
        return stored
    }

    override suspend fun findById(id: Long): Note? {
        if (failFind) throw IllegalStateException("find failed")
        return notesState.value.firstOrNull { it.id == id }
            ?: archivedState.value.firstOrNull { it.id == id }
            ?: trashState.value.firstOrNull { it.id == id }
    }

    override suspend fun save(note: Note): Note {
        if (failSave) throw IllegalStateException("save failed")
        val id = if (note.id == 0L) nextNoteId++ else note.id
        val stored = note.copy(id = id)
        savedNotes += stored
        notesState.value = notesState.value.filterNot { it.id == id }
        trashState.value = trashState.value.filterNot { it.id == id }
        archivedState.value = archivedState.value.filterNot { it.id == id }
        when {
            stored.deletedAt != null -> trashState.value = trashState.value + stored
            stored.archivedAt != null -> archivedState.value = archivedState.value + stored
            else -> notesState.value = notesState.value + stored
        }
        return stored
    }

    override suspend fun delete(id: Long) {
        if (failDelete) throw IllegalStateException("delete failed")
        deletedIds += id
        notesState.value = notesState.value.filterNot { it.id == id }
        trashState.value = trashState.value.filterNot { it.id == id }
        archivedState.value = archivedState.value.filterNot { it.id == id }
    }

    override suspend fun moveToTrash(id: Long, at: Long) {
        if (failMoveToTrash) throw IllegalStateException("moveToTrash failed")
        trashed += id to at
        val found = notesState.value.firstOrNull { it.id == id }
            ?: archivedState.value.firstOrNull { it.id == id }
        if (found != null) {
            notesState.value = notesState.value.filterNot { it.id == id }
            archivedState.value = archivedState.value.filterNot { it.id == id }
            trashState.value = trashState.value.filterNot { it.id == id } + found.copy(deletedAt = at)
        }
    }

    override suspend fun restore(id: Long) {
        if (failRestore) throw IllegalStateException("restore failed")
        restoredIds += id
        val found = trashState.value.firstOrNull { it.id == id }
        if (found != null) {
            trashState.value = trashState.value.filterNot { it.id == id }
            notesState.value = notesState.value.filterNot { it.id == id } +
                found.copy(deletedAt = null, archivedAt = null)
        }
    }

    override suspend fun emptyTrash() {
        if (failEmptyTrash) throw IllegalStateException("emptyTrash failed")
        emptyTrashCalls++
        trashState.value = emptyList()
    }

    override suspend fun archive(id: Long, at: Long) {
        if (failArchive) throw IllegalStateException("archive failed")
        archiveCalls += id to at
        val found = notesState.value.firstOrNull { it.id == id } ?: return
        notesState.value = notesState.value.filterNot { it.id == id }
        archivedState.value = archivedState.value.filterNot { it.id == id } + found.copy(archivedAt = at)
    }

    override suspend fun unarchive(id: Long) {
        if (failUnarchive) throw IllegalStateException("unarchive failed")
        unarchivedIds += id
        val found = archivedState.value.firstOrNull { it.id == id } ?: return
        archivedState.value = archivedState.value.filterNot { it.id == id }
        notesState.value = notesState.value.filterNot { it.id == id } + found.copy(archivedAt = null)
    }

    override suspend fun renameTag(from: String, to: String): Int {
        if (failRenameTag) throw IllegalStateException("renameTag failed")
        val target = TagEditor.cleanTag(to) ?: return 0
        renamedTags += from to target
        return updateTags { tags -> TagEditor.rename(tags, from, target) }
    }

    override suspend fun deleteTag(tag: String): Int {
        if (failDeleteTag) throw IllegalStateException("deleteTag failed")
        deletedTags += tag
        return updateTags { tags -> TagEditor.remove(tags, tag) }
    }

    private fun updateTags(transform: (List<String>) -> List<String>?): Int {
        var changed = 0
        fun apply(list: List<Note>): List<Note> = list.map { note ->
            val nextTags = transform(note.tags)
            if (nextTags == null || nextTags == note.tags) {
                note
            } else {
                changed++
                note.copy(tags = nextTags)
            }
        }
        notesState.value = apply(notesState.value)
        archivedState.value = apply(archivedState.value)
        trashState.value = apply(trashState.value)
        return changed
    }

    override suspend fun saveLibrary(name: String): Library {
        if (failSaveLibrary) throw IllegalStateException("saveLibrary failed")
        savedLibraries += name
        val library = Library(id = nextLibraryId++, name = name, createdAt = 1L)
        librariesState.value = librariesState.value + library
        return library
    }

    override suspend fun renameLibrary(id: Long, name: String): Boolean {
        if (failRenameLibrary) throw IllegalStateException("renameLibrary failed")
        if (!renameLibraryResult) return false
        renamedLibraries += id to name
        librariesState.value = librariesState.value.map { if (it.id == id) it.copy(name = name) else it }
        return true
    }

    override suspend fun deleteLibrary(id: Long) {
        if (failDeleteLibrary) throw IllegalStateException("deleteLibrary failed")
        deletedLibraries += id
        librariesState.value = librariesState.value.filterNot { it.id == id }
    }

    override suspend fun allNotes(): List<Note> {
        if (failAllNotes) throw IllegalStateException("allNotes failed")
        return (notesState.value + archivedState.value + trashState.value).distinctBy { it.id }
    }

    override suspend fun allLibraries(): List<Library> {
        if (failAllLibraries) throw IllegalStateException("allLibraries failed")
        return librariesState.value
    }

    override suspend fun importBackup(payload: BackupPayload): ImportSummary {
        if (failImport) throw IllegalStateException("import failed")
        importedPayloads += payload
        return importSummary
    }
}
