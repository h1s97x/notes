package com.zenkit.notes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.notes.data.NotesStore
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteDraftPolicy
import com.zenkit.notes.domain.NoteSearch
import com.zenkit.notes.domain.TagParser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

data class HomeUiState(
    val notes: List<Note> = emptyList(),
    val visibleNotes: List<Note> = emptyList(),
    val allTags: List<String> = emptyList(),
    val query: String = "",
    val selectedTag: String? = null,
    val isLoading: Boolean = true,
) {
    val isFiltering: Boolean get() = query.isNotBlank() || selectedTag != null
    val pinnedCount: Int get() = notes.count { it.pinned }
}

data class EditorUiState(
    val sessionId: Long = 0L,
    val noteId: Long? = null,
    val title: String = "",
    val content: String = "",
    val tagsInput: String = "",
    val pinned: Boolean = false,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val savedAt: Long? = null,
    val revision: Long = 0L,
    val isSaving: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val isLoading: Boolean = false,
    val isClosing: Boolean = false,
) {
    val tags: List<String> get() = TagParser.parse(tagsInput)
    val isNew: Boolean get() = noteId == null
    val isBlankDraft: Boolean get() = NoteDraftPolicy.isBlankDraft(title, content, tags)
}

enum class NotesEvent {
    NOTE_DELETED,
}

class NotesViewModel(
    private val store: NotesStore,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val selectedTag = MutableStateFlow<String?>(null)

    private val allNotes: StateFlow<List<Note>?> = store.notes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val homeState: StateFlow<HomeUiState> = combine(allNotes, query, selectedTag) { notes, currentQuery, tag ->
        val loaded = notes.orEmpty()
        val tags = loaded
            .flatMap { it.tags }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedBy { it.lowercase(Locale.ROOT) }
        val effectiveTag = tag?.takeIf { selected ->
            tags.any { it.equals(selected, ignoreCase = true) }
        }
        HomeUiState(
            notes = loaded,
            visibleNotes = NoteSearch.filter(loaded, currentQuery, effectiveTag),
            allTags = tags,
            query = currentQuery,
            selectedTag = effectiveTag,
            isLoading = notes == null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    private val _editorState = MutableStateFlow<EditorUiState?>(null)
    val editorState: StateFlow<EditorUiState?> = _editorState.asStateFlow()

    private val _events = MutableSharedFlow<NotesEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<NotesEvent> = _events.asSharedFlow()

    private var sessionCounter = 0L
    private var debounceJob: Job? = null
    private var saveJob: Job? = null
    private val persistMutex = Mutex()

    init {
        viewModelScope.launch {
            allNotes.collect { notes ->
                val selected = selectedTag.value ?: return@collect
                if (notes != null && notes.none { note -> note.tags.any { it.equals(selected, ignoreCase = true) } }) {
                    selectedTag.value = null
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        query.value = value.take(100)
    }

    fun onTagSelected(tag: String?) {
        selectedTag.value = when {
            tag == null -> null
            tag.equals(selectedTag.value, ignoreCase = true) -> null
            else -> tag
        }
    }

    fun openNewNote() {
        if (_editorState.value != null) return
        _editorState.value = EditorUiState(
            sessionId = ++sessionCounter,
            isLoading = false,
        )
    }

    fun openNote(id: Long) {
        if (_editorState.value != null) return
        val session = ++sessionCounter
        _editorState.value = EditorUiState(sessionId = session, isLoading = true)
        viewModelScope.launch {
            val note = runCatching { store.findById(id) }.getOrNull()
            val current = _editorState.value
            if (current == null || current.sessionId != session) return@launch
            _editorState.value = note?.toEditorState(session)
        }
    }

    fun onTitleChange(value: String) = editDraft {
        it.copy(title = NoteDraftPolicy.limitTitle(value))
    }

    fun onContentChange(value: String) = editDraft {
        it.copy(content = NoteDraftPolicy.limitContent(value))
    }

    fun onTagsInputChange(value: String) = editDraft {
        it.copy(tagsInput = value.take(200))
    }

    fun onAddTag(tag: String) = editDraft {
        it.copy(tagsInput = TagParser.append(it.tagsInput, tag).take(200))
    }

    fun onRemoveTag(tag: String) = editDraft {
        it.copy(tagsInput = TagParser.remove(it.tagsInput, tag))
    }

    fun togglePinned() = editDraft {
        it.copy(pinned = !it.pinned)
    }

    fun saveNow() {
        val current = _editorState.value ?: return
        if (current.isLoading) return
        debounceJob?.cancel()
        requestSave()
    }

    fun closeEditor() {
        val current = _editorState.value ?: return
        if (current.isClosing) return
        debounceJob?.cancel()
        if (current.isLoading) {
            _editorState.value = null
            return
        }
        if (!current.hasUnsavedChanges || (current.isNew && current.isBlankDraft)) {
            _editorState.value = null
            return
        }
        _editorState.value = current.copy(isClosing = true)
        viewModelScope.launch {
            try {
                awaitSavesClean()
            } finally {
                _editorState.value = null
            }
        }
    }

    fun deleteCurrentNote() {
        val current = _editorState.value ?: return
        if (current.isClosing) return
        debounceJob?.cancel()
        if (current.isLoading) {
            _editorState.value = null
            return
        }
        _editorState.value = current.copy(isClosing = true)
        viewModelScope.launch {
            runCatching { awaitSavesClean() }
            persistMutex.withLock {
                val id = _editorState.value?.noteId
                _editorState.value = null
                if (id != null && runCatching { store.delete(id) }.isSuccess) {
                    _events.tryEmit(NotesEvent.NOTE_DELETED)
                }
            }
        }
    }

    fun toggleNotePinned(note: Note) {
        viewModelScope.launch {
            persistMutex.withLock {
                runCatching {
                    store.save(note.copy(pinned = !note.pinned, updatedAt = clock()))
                }
            }
        }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            persistMutex.withLock {
                if (runCatching { store.delete(note.id) }.isSuccess) {
                    _events.tryEmit(NotesEvent.NOTE_DELETED)
                }
            }
        }
    }

    private fun editDraft(transform: (EditorUiState) -> EditorUiState) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val updated = transform(current)
        if (updated == current) return
        _editorState.value = updated.copy(
            revision = current.revision + 1,
            hasUnsavedChanges = true,
        )
        scheduleAutosave()
    }

    private fun scheduleAutosave() {
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(NoteDraftPolicy.AUTO_SAVE_DEBOUNCE_MS)
            requestSave()
        }
    }

    private fun requestSave() {
        if (saveJob?.isActive == true) return
        saveJob = viewModelScope.launch {
            persistMutex.withLock {
                val entry = _editorState.value ?: return@withLock
                if (entry.isLoading) return@withLock
                _editorState.value = entry.copy(isSaving = true)
                try {
                    while (true) {
                        val current = _editorState.value ?: break
                        if (current.isLoading || !current.hasUnsavedChanges) break
                        if (current.isNew && current.isBlankDraft) {
                            _editorState.value = current.copy(
                                hasUnsavedChanges = false,
                                isSaving = false,
                            )
                            break
                        }
                        val saved = saveSnapshot(current)
                        val latest = _editorState.value ?: break
                        if (latest.sessionId != current.sessionId) break
                        _editorState.value = latest.copy(
                            noteId = saved.id,
                            createdAt = saved.createdAt,
                            updatedAt = saved.updatedAt,
                            savedAt = saved.updatedAt,
                            hasUnsavedChanges = latest.revision > current.revision,
                        )
                        if (_editorState.value?.hasUnsavedChanges != true) break
                    }
                } catch (_: Exception) {
                    // Keep the dirty flag so the next edit or close retries the save.
                } finally {
                    val latest = _editorState.value
                    if (latest != null && !latest.isLoading) {
                        _editorState.value = latest.copy(isSaving = false)
                    }
                }
            }
        }
    }

    private suspend fun awaitSavesClean() {
        saveJob?.join()
        if (_editorState.value?.hasUnsavedChanges == true) {
            requestSave()
            saveJob?.join()
        }
    }

    private suspend fun saveSnapshot(snapshot: EditorUiState): Note {
        val now = clock()
        val note = Note(
            id = snapshot.noteId ?: 0L,
            title = NoteDraftPolicy.titleForSave(snapshot.title),
            content = snapshot.content,
            pinned = snapshot.pinned,
            tags = snapshot.tags,
            createdAt = snapshot.createdAt ?: now,
            updatedAt = now,
        )
        return store.save(note)
    }

    private fun Note.toEditorState(sessionId: Long): EditorUiState = EditorUiState(
        sessionId = sessionId,
        noteId = id,
        title = title,
        content = content,
        tagsInput = TagParser.join(tags),
        pinned = pinned,
        createdAt = createdAt,
        updatedAt = updatedAt,
        savedAt = updatedAt,
        isLoading = false,
    )

    companion object {
        fun factory(store: NotesStore): ViewModelProvider.Factory = viewModelFactory {
            initializer { NotesViewModel(store) }
        }
    }
}
