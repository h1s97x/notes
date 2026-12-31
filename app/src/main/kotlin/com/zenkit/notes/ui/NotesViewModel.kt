package com.zenkit.notes.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.notes.data.HomeMeta
import com.zenkit.notes.data.ImageStore
import com.zenkit.notes.data.NotePageResult
import com.zenkit.notes.data.NoteQuery
import com.zenkit.notes.data.NotesStore
import com.zenkit.notes.data.SettingsStore
import com.zenkit.notes.domain.ArchiveFilter
import com.zenkit.notes.domain.ArchiveSort
import com.zenkit.notes.domain.BackupCodec
import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.BlockEditResult
import com.zenkit.notes.domain.BlockOps
import com.zenkit.notes.domain.BlockType
import com.zenkit.notes.domain.EditHistory
import com.zenkit.notes.domain.FontSizeOption
import com.zenkit.notes.domain.InlineFormat
import com.zenkit.notes.domain.InlineRange
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.LibraryRules
import com.zenkit.notes.domain.Loaded
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteDraftPolicy
import com.zenkit.notes.domain.NotePaging
import com.zenkit.notes.domain.NoteSearch
import com.zenkit.notes.domain.NoteSort
import com.zenkit.notes.domain.NoteTimeFilter
import com.zenkit.notes.domain.NotesSettings
import com.zenkit.notes.domain.SearchHistory
import com.zenkit.notes.domain.SlashCommand
import com.zenkit.notes.domain.SlashCommands
import com.zenkit.notes.domain.TableData
import com.zenkit.notes.domain.TagEditor
import com.zenkit.notes.domain.TagParser
import com.zenkit.notes.domain.TextUtil
import com.zenkit.notes.domain.ThemeMode
import com.zenkit.notes.domain.asLoaded
import com.zenkit.notes.domain.sinceMillis
import com.zenkit.notes.export.ExportFormat
import com.zenkit.notes.export.ExportRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class AppScreen { HOME, TRASH, ARCHIVE, SETTINGS }

enum class HomeLayout { LIST, GRID }

enum class InlineFlag { BOLD, ITALIC, UNDERLINE, STRIKE }

data class HomeUiState(
    /** Notes of the loaded pages matching the current filters. */
    val visibleNotes: List<Note> = emptyList(),
    /** Total number of notes matching the current filters (may exceed [visibleNotes]). */
    val totalCount: Int = 0,
    /** Pinned notes among all matching notes, so the header stays right before every page loads. */
    val pinnedCount: Int = 0,
    /** True while more matching notes can be revealed by scrolling to the end of the list. */
    val hasMore: Boolean = false,
    /** Total number of active (not archived, not trashed) notes, independent of filters. */
    val activeCount: Int = 0,
    val allTags: List<String> = emptyList(),
    val libraries: List<Library> = emptyList(),
    val libraryCounts: Map<Long, Int> = emptyMap(),
    val trashCount: Int = 0,
    val archiveCount: Int = 0,
    val query: String = "",
    val selectedTag: String? = null,
    val selectedLibraryId: Long? = null,
    val onlyPinned: Boolean = false,
    val timeFilter: NoteTimeFilter = NoteTimeFilter.ALL,
    val layout: HomeLayout = HomeLayout.LIST,
    val sort: NoteSort = NoteSort.UPDATED,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
) {
    val isFiltering: Boolean
        get() = query.isNotBlank() || selectedTag != null || selectedLibraryId != null || onlyPinned ||
            timeFilter != NoteTimeFilter.ALL
    val filterCount: Int
        get() = (if (selectedTag != null) 1 else 0) +
            (if (onlyPinned) 1 else 0) +
            (if (timeFilter != NoteTimeFilter.ALL) 1 else 0)
    val selectedLibrary: Library?
        get() = libraries.firstOrNull { it.id == selectedLibraryId }
}

data class ArchiveUiState(
    /** Archived notes after applying the current search, time range and sort order. */
    val notes: List<Note> = emptyList(),
    /** Total archived notes regardless of filters. */
    val totalCount: Int = 0,
    val query: String = "",
    val timeFilter: NoteTimeFilter = NoteTimeFilter.ALL,
    val sort: ArchiveSort = ArchiveSort.ARCHIVED,
    val loadFailed: Boolean = false,
) {
    val isFiltering: Boolean
        get() = query.isNotBlank() || timeFilter != NoteTimeFilter.ALL
}

data class BlockSelection(
    val blockId: Long,
    val start: Int,
    val end: Int,
) {
    val isRange: Boolean get() = end > start
}

/** Cell the user last focused inside a table block, so row / column actions target it. */
data class TableCursor(
    val blockId: Long,
    val row: Int,
    val column: Int,
) {
    /** Keeps the cursor inside the table after rows or columns were removed. */
    fun clampedTo(table: TableData): TableCursor = copy(
        row = row.coerceIn(0, (table.rowCount - 1).coerceAtLeast(0)),
        column = column.coerceIn(0, (table.columnCount - 1).coerceAtLeast(0)),
    )
}

data class FocusRequest(
    val blockId: Long,
    val cursor: Int,
    val nonce: Long,
)

data class SlashState(
    val blockId: Long,
    val triggerIndex: Int,
    val recent: List<SlashCommand>,
    val rest: List<SlashCommand>,
)

data class EditorUiState(
    val sessionId: Long = 0L,
    val noteId: Long? = null,
    val title: String = "",
    val blocks: List<Block> = emptyList(),
    val tagsInput: String = "",
    val pinned: Boolean = false,
    val libraryId: Long? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    val savedAt: Long? = null,
    val revision: Long = 0L,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val isLoading: Boolean = false,
    val isClosing: Boolean = false,
    val focusedBlockId: Long? = null,
    val selection: BlockSelection? = null,
    val selectedBlockIds: Set<Long> = emptySet(),
    val tableCursor: TableCursor? = null,
    val slash: SlashState? = null,
    val focusRequest: FocusRequest? = null,
    val undoCount: Int = 0,
    val redoCount: Int = 0,
) {
    val tags: List<String> get() = TagParser.parse(tagsInput)
    val isNew: Boolean get() = noteId == null
    val isBlankDraft: Boolean get() = NoteDraftPolicy.isBlankDraft(title, blocks, tags)
    val stats get() = com.zenkit.notes.domain.Blocks.stats(title, blocks)
    val outline get() = com.zenkit.notes.domain.Blocks.outline(blocks)
    val isSelecting: Boolean get() = selectedBlockIds.isNotEmpty()
    val canUndo: Boolean get() = undoCount > 0
    val canRedo: Boolean get() = redoCount > 0
    val rangeSelection: BlockSelection?
        get() = selection?.takeIf { it.isRange && slash == null && !isSelecting }
    val selectedTextBlock: Block?
        get() = rangeSelection?.let { sel -> blocks.firstOrNull { it.id == sel.blockId } }
}

sealed interface NotesEvent {
    data object NoteTrashed : NotesEvent
    data object NoteRestored : NotesEvent
    data object NotePurged : NotesEvent
    data object TrashEmptied : NotesEvent
    data object NoteArchived : NotesEvent
    data object NoteUnarchived : NotesEvent
    data class Clipboard(val text: String) : NotesEvent
    data class PickImages(val blockId: Long) : NotesEvent
    data object ImageAddFailed : NotesEvent
    data object LibrarySaved : NotesEvent
    data object LibraryDeleted : NotesEvent
    data class LibraryExists(val name: String) : NotesEvent
    data class LibraryRenamed(val name: String) : NotesEvent
    data class TagRenamed(val name: String) : NotesEvent
    data class TagDeleted(val tag: String) : NotesEvent
    data class NoteLibraryChanged(val libraryName: String?) : NotesEvent
    data class BackupExported(val noteCount: Int) : NotesEvent
    data class BackupImported(
        val notes: Int,
        val libraries: Int,
        val skipped: Int,
        val duplicates: Int = 0,
    ) : NotesEvent
    data object BackupImportFailed : NotesEvent
    data object ExportFailed : NotesEvent
    data class ExportDone(val format: ExportFormat, val truncated: Boolean) : NotesEvent
    data object NoteLoadFailed : NotesEvent

    /** A pin / move / trash / library action failed to persist; nothing was changed. */
    data object ActionFailed : NotesEvent
}

class NotesViewModel(
    private val store: NotesStore,
    private val settingsStore: SettingsStore,
    private val imageStore: ImageStore,
    private val exporter: ExportRenderer,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private data class DraftSnapshot(
        val title: String,
        val blocks: List<Block>,
        val tagsInput: String,
        val pinned: Boolean,
        val libraryId: Long?,
    )

    private data class QueryState(
        val input: String = "",
        val applied: String = "",
    )

    private val queryState = MutableStateFlow(QueryState())
    private var queryDebounceJob: Job? = null
    private val appliedQuery = queryState.map { it.applied }.distinctUntilChanged()
    private val inputQuery = queryState.map { it.input }.distinctUntilChanged()

    private val selectedTag = MutableStateFlow<String?>(null)
    private val selectedLibraryId = MutableStateFlow<Long?>(null)
    private val onlyPinned = MutableStateFlow(false)
    private val timeFilter = MutableStateFlow(NoteTimeFilter.ALL)
    private val layout = MutableStateFlow(HomeLayout.LIST)
    private val sortMode = MutableStateFlow(NoteSort.UPDATED)

    private val filterFlow = combine(
        combine(selectedTag, selectedLibraryId, onlyPinned) { tag, library, pinned ->
            Triple(tag, library, pinned)
        },
        combine(timeFilter, layout, sortMode) { time, layoutMode, sort ->
            Triple(time, layoutMode, sort)
        },
    ) { filters, ui ->
        FilterValues(
            tag = filters.first,
            libraryId = filters.second,
            onlyPinned = filters.third,
            timeFilter = ui.first,
            layout = ui.second,
            sort = ui.third,
        )
    }

    /** Number of loaded pages of [NotePaging.PAGE_SIZE]; reset whenever the result set changes. */
    private val loadedPages = MutableStateFlow(1)

    private data class RequestState(
        val search: String,
        val effectiveTag: String?,
        val effectiveLibraryId: Long?,
        val onlyPinned: Boolean,
        val timeFilter: NoteTimeFilter,
        val since: Long?,
        val layout: HomeLayout,
        val sort: NoteSort,
        val limit: Int,
    )

    /** Bumped by [retryHomeLoad] so the guarded storage flows subscribe to the database again. */
    private val homeReload = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> reloadable(source: () -> Flow<T>, fallback: T): Flow<Loaded<T>> =
        homeReload.flatMapLatest { source().asLoaded(fallback) }

    private val metaFlow = reloadable({ store.observeHomeMeta() }, HomeMeta())
    private val trashFlow = reloadable({ store.trash }, emptyList())
    private val archivedFlow = reloadable({ store.archived }, emptyList())
    private val librariesFlow = reloadable({ store.libraries }, emptyList())

    /**
     * Re-runs the database page query whenever text, filters, sort or loaded pages change. Only
     * the requested rows (`LIMIT`) are read and decoded, so large note collections never have to
     * be loaded into memory at once.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val pageFlow: Flow<Pair<RequestState, Loaded<NotePageResult>>> = combine(
        appliedQuery,
        filterFlow,
        loadedPages,
        librariesFlow,
        metaFlow,
    ) { applied, f, pages, librariesLoaded, metaLoaded ->
        val tags = metaLoaded.value.allTags
        val effectiveTag = f.tag?.takeIf { selected -> tags.any { it.equals(selected, ignoreCase = true) } }
        val effectiveLibraryId = f.libraryId?.takeIf { id -> librariesLoaded.value.any { it.id == id } }
        val safePages = pages.coerceAtLeast(1)
        val limit = (safePages.toLong() * NotePaging.PAGE_SIZE).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        RequestState(
            search = applied,
            effectiveTag = effectiveTag,
            effectiveLibraryId = effectiveLibraryId,
            onlyPinned = f.onlyPinned,
            timeFilter = f.timeFilter,
            since = f.timeFilter.sinceMillis(clock()),
            layout = f.layout,
            sort = f.sort,
            limit = limit,
        )
    }.distinctUntilChanged().flatMapLatest { request ->
        reloadable(
            source = {
                store.observeNotePage(
                    NoteQuery(
                        search = request.search,
                        tag = request.effectiveTag,
                        libraryId = request.effectiveLibraryId,
                        onlyPinned = request.onlyPinned,
                        since = request.since,
                        sort = request.sort,
                        limit = request.limit,
                        offset = 0,
                    ),
                )
            },
            fallback = NotePageResult(),
        ).map { loaded -> request to loaded }
    }

    /** Trash and archive counts share one slot so the home state keeps the five-way combine. */
    private val sideCountsFlow = combine(trashFlow, archivedFlow) { trashLoaded, archivedLoaded ->
        trashLoaded to archivedLoaded
    }

    val homeState: StateFlow<HomeUiState> = combine(
        pageFlow,
        metaFlow,
        librariesFlow,
        sideCountsFlow,
        inputQuery,
    ) { pageLoaded, metaLoaded, librariesLoaded, side, queryText ->
        val (request, pageResult) = pageLoaded
        val page = pageResult.value
        val meta = metaLoaded.value
        val (trashLoaded, archivedLoaded) = side
        HomeUiState(
            visibleNotes = page.notes,
            totalCount = page.total,
            pinnedCount = page.pinnedCount,
            hasMore = page.hasMore,
            activeCount = meta.activeCount,
            allTags = meta.allTags,
            libraries = librariesLoaded.value,
            libraryCounts = meta.libraryCounts,
            trashCount = trashLoaded.value.size,
            archiveCount = archivedLoaded.value.size,
            query = queryText,
            selectedTag = request.effectiveTag,
            selectedLibraryId = request.effectiveLibraryId,
            onlyPinned = request.onlyPinned,
            timeFilter = request.timeFilter,
            layout = request.layout,
            sort = request.sort,
            isLoading = false,
            loadFailed = pageResult.failed || metaLoaded.failed ||
                librariesLoaded.failed || trashLoaded.failed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    val trashState: StateFlow<List<Note>> = trashFlow
        .map { it.value }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** True when the trash list could not be read; the trash screen then offers a retry. */
    val trashLoadFailed: StateFlow<Boolean> = trashFlow
        .map { it.failed }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    private data class ArchiveQueryState(
        val query: String = "",
        val timeFilter: NoteTimeFilter = NoteTimeFilter.ALL,
        val sort: ArchiveSort = ArchiveSort.ARCHIVED,
    )

    private val archiveQueryState = MutableStateFlow(ArchiveQueryState())

    val archiveUiState: StateFlow<ArchiveUiState> = combine(archivedFlow, archiveQueryState) { loaded, controls ->
        ArchiveUiState(
            notes = ArchiveFilter.filter(
                notes = loaded.value,
                query = controls.query,
                sinceMillis = controls.timeFilter.sinceMillis(clock()),
                sort = controls.sort,
            ),
            totalCount = loaded.value.size,
            query = controls.query,
            timeFilter = controls.timeFilter,
            sort = controls.sort,
            loadFailed = loaded.failed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ArchiveUiState(),
    )

    val settings: StateFlow<NotesSettings> = settingsStore.settings
    val recentSlash: StateFlow<List<String>> = settingsStore.recentSlash
    val recentSearches: StateFlow<List<String>> = settingsStore.recentSearches

    private val _screen = MutableStateFlow(AppScreen.HOME)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _editorState = MutableStateFlow<EditorUiState?>(null)
    val editorState: StateFlow<EditorUiState?> = _editorState.asStateFlow()

    private val _events = MutableSharedFlow<NotesEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<NotesEvent> = _events.asSharedFlow()

    private val _exporting = MutableStateFlow(false)
    val exporting: StateFlow<Boolean> = _exporting.asStateFlow()

    private var sessionCounter = 0L
    private var focusNonce = 0L
    private var debounceJob: Job? = null
    private var saveJob: Job? = null
    private var widgetOpenJob: Job? = null
    private val persistMutex = Mutex()

    private val history = EditHistory<DraftSnapshot>(
        maxDepth = MAX_HISTORY,
        coalesceWindowMs = COALESCE_WINDOW_MS,
    )

    /** Snapshot of the block changed into an image block so a cancelled picker can restore it. */
    private data class PendingImagePick(
        val blockId: Long,
        val previous: Block?,
        val created: Boolean,
        val fallbackFocusId: Long?,
    )

    private var pendingImagePick: PendingImagePick? = null

    /** Image files imported during the current editor session, so unsaved removals can be cleaned. */
    private val sessionImages = mutableSetOf<String>()

    private data class FilterValues(
        val tag: String?,
        val libraryId: Long?,
        val onlyPinned: Boolean,
        val timeFilter: NoteTimeFilter,
        val layout: HomeLayout,
        val sort: NoteSort,
    )

    // ---- Navigation & home filters ----

    fun openHome() {
        _screen.value = AppScreen.HOME
    }

    fun openTrash() {
        _screen.value = AppScreen.TRASH
    }

    fun openArchive() {
        _screen.value = AppScreen.ARCHIVE
    }

    fun openSettings() {
        _screen.value = AppScreen.SETTINGS
    }

    private fun resetPaging() {
        loadedPages.value = 1
    }

    /** Reveals the next page of home notes when the list is scrolled near its end. */
    fun loadMore() {
        if (!homeState.value.hasMore) return
        if (loadedPages.value < Int.MAX_VALUE) loadedPages.value += 1
    }

    fun onQueryChange(value: String) {
        val next = NoteSearch.limitQuery(value)
        val current = queryState.value
        if (current.input == next) return
        queryState.value = current.copy(input = next)
        queryDebounceJob?.cancel()
        if (next.isBlank()) {
            // Clearing the search box applies immediately so the full list comes back at once.
            queryState.value = queryState.value.copy(applied = next)
            resetPaging()
            return
        }
        queryDebounceJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val previous = queryState.value.applied
            queryState.value = queryState.value.copy(applied = next)
            if (next != previous) resetPaging()
        }
    }

    /** Applies the submitted query immediately and stores it in the recent search history. */
    fun onSearchSubmitted(query: String) {
        applySearch(SearchHistory.clean(query), remember = true)
    }

    /** Re-runs a stored recent search and moves it back to the front of the list. */
    fun onRecentSearchSelected(query: String) {
        applySearch(SearchHistory.clean(query), remember = true)
    }

    fun onRemoveRecentSearch(query: String) = settingsStore.removeSearch(query)

    fun onClearSearchHistory() = settingsStore.clearSearches()

    private fun applySearch(next: String, remember: Boolean) {
        if (next.isEmpty()) return
        queryDebounceJob?.cancel()
        val current = queryState.value
        val previous = current.applied
        queryState.value = current.copy(input = next, applied = next)
        if (next != previous) resetPaging()
        if (remember) settingsStore.recordSearch(next)
    }

    fun onTagSelected(tag: String?) {
        selectedTag.value = when {
            tag == null -> null
            tag.equals(selectedTag.value, ignoreCase = true) -> null
            else -> tag
        }
        resetPaging()
    }

    fun onLibrarySelected(libraryId: Long?) {
        selectedLibraryId.value = when {
            libraryId == null -> null
            libraryId == selectedLibraryId.value -> null
            else -> libraryId
        }
        resetPaging()
    }

    /** Explicitly switches to a library (or all notes when null), without toggling. */
    fun selectLibrary(libraryId: Long?) {
        selectedLibraryId.value = libraryId
        resetPaging()
    }

    fun onSortSelected(sort: NoteSort) {
        sortMode.value = sort
        resetPaging()
    }

    fun onTogglePinnedFilter() {
        onlyPinned.value = !onlyPinned.value
        resetPaging()
    }

    /** Picks a time range; tapping the active range again returns to "any time". */
    fun onTimeFilterSelected(filter: NoteTimeFilter) {
        timeFilter.value = if (filter == timeFilter.value) NoteTimeFilter.ALL else filter
        resetPaging()
    }

    fun onClearFilters() {
        queryDebounceJob?.cancel()
        queryState.value = QueryState()
        selectedTag.value = null
        selectedLibraryId.value = null
        onlyPinned.value = false
        timeFilter.value = NoteTimeFilter.ALL
        resetPaging()
    }

    fun onLayoutToggle() {
        layout.value = if (layout.value == HomeLayout.LIST) HomeLayout.GRID else HomeLayout.LIST
    }

    // ---- Archive filters ----

    fun onArchiveQueryChange(value: String) {
        val next = NoteSearch.limitQuery(value)
        val current = archiveQueryState.value
        if (current.query == next) return
        archiveQueryState.value = current.copy(query = next)
    }

    /** Picks a time range; tapping the active range again returns to "any time". */
    fun onArchiveTimeFilterSelected(filter: NoteTimeFilter) {
        val current = archiveQueryState.value
        val next = if (filter == current.timeFilter) NoteTimeFilter.ALL else filter
        archiveQueryState.value = current.copy(timeFilter = next)
    }

    fun onArchiveSortSelected(sort: ArchiveSort) {
        val current = archiveQueryState.value
        if (current.sort == sort) return
        archiveQueryState.value = current.copy(sort = sort)
    }

    fun onArchiveClearFilters() {
        val current = archiveQueryState.value
        archiveQueryState.value = current.copy(query = "", timeFilter = NoteTimeFilter.ALL)
    }

    /** Re-subscribes the home, trash and archive storage flows after a read failure. */
    fun retryHomeLoad() {
        resetPaging()
        homeReload.value += 1
    }

    // ---- Settings ----

    fun setThemeMode(mode: ThemeMode) = settingsStore.setThemeMode(mode)

    fun setFontSize(option: FontSizeOption) = settingsStore.setFontSize(option)

    fun setGestureGuard(enabled: Boolean) = settingsStore.setGestureGuard(enabled)

    fun setAutoSave(enabled: Boolean) = settingsStore.setAutoSave(enabled)

    // ---- Note actions outside editor ----

    fun toggleNotePinned(note: Note) {
        viewModelScope.launch {
            persistMutex.withLock {
                // Reload inside the lock so a stale UI snapshot cannot overwrite fields that
                // other queued actions (library moves, editor saves) just changed.
                val reloaded = runCatching { store.findById(note.id) }
                if (reloaded.isFailure) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                val latest = reloaded.getOrNull() ?: return@withLock
                if (latest.isTrashed) return@withLock
                if (runCatching { store.save(latest.copy(pinned = !latest.pinned, updatedAt = clock())) }.isFailure) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    fun moveNoteToTrash(note: Note) {
        viewModelScope.launch {
            persistMutex.withLock {
                if (runCatching { store.moveToTrash(note.id, clock()) }.isSuccess) {
                    _events.tryEmit(NotesEvent.NoteTrashed)
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    /** Archives every id in one serialized pass and reports a single result event. */
    fun archiveNotes(ids: List<Long>) {
        val unique = ids.distinct()
        if (unique.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                var changed = false
                var failed = false
                for (id in unique) {
                    if (runCatching { store.archive(id, clock()) }.isSuccess) {
                        changed = true
                    } else {
                        failed = true
                    }
                }
                if (changed) _events.tryEmit(NotesEvent.NoteArchived)
                if (failed) _events.tryEmit(NotesEvent.ActionFailed)
            }
        }
    }

    /** Unarchives every id in one serialized pass and reports a single result event. */
    fun unarchiveNotes(ids: List<Long>) {
        val unique = ids.distinct()
        if (unique.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                var changed = false
                var failed = false
                for (id in unique) {
                    if (runCatching { store.unarchive(id) }.isSuccess) {
                        changed = true
                    } else {
                        failed = true
                    }
                }
                if (changed) _events.tryEmit(NotesEvent.NoteUnarchived)
                if (failed) _events.tryEmit(NotesEvent.ActionFailed)
            }
        }
    }

    /** Moves every id to the trash in one serialized pass. */
    fun moveNotesToTrash(ids: List<Long>) {
        val unique = ids.distinct()
        if (unique.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                var changed = false
                var failed = false
                for (id in unique) {
                    if (runCatching { store.moveToTrash(id, clock()) }.isSuccess) {
                        changed = true
                    } else {
                        failed = true
                    }
                }
                if (changed) _events.tryEmit(NotesEvent.NoteTrashed)
                if (failed) _events.tryEmit(NotesEvent.ActionFailed)
            }
        }
    }

    fun restoreNote(note: Note) {
        viewModelScope.launch {
            persistMutex.withLock {
                if (runCatching { store.restore(note.id) }.isSuccess) {
                    _events.tryEmit(NotesEvent.NoteRestored)
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    /** Hides a note from the home list; it stays restorable from the archive screen. */
    fun archiveNote(note: Note) {
        viewModelScope.launch {
            persistMutex.withLock {
                if (runCatching { store.archive(note.id, clock()) }.isSuccess) {
                    _events.tryEmit(NotesEvent.NoteArchived)
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    /** Brings an archived note back to the home list. */
    fun unarchiveNote(note: Note) {
        viewModelScope.launch {
            persistMutex.withLock {
                if (runCatching { store.unarchive(note.id) }.isSuccess) {
                    _events.tryEmit(NotesEvent.NoteUnarchived)
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    fun purgeNote(note: Note) {
        viewModelScope.launch {
            persistMutex.withLock {
                if (runCatching { store.delete(note.id) }.isSuccess) {
                    cleanupImages(listOf(note))
                    _events.tryEmit(NotesEvent.NotePurged)
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    /** Restores every id from the trash in one serialized pass. */
    fun restoreNotes(ids: List<Long>) {
        val unique = ids.distinct()
        if (unique.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                var changed = false
                var failed = false
                for (id in unique) {
                    if (runCatching { store.restore(id) }.isSuccess) {
                        changed = true
                    } else {
                        failed = true
                    }
                }
                if (changed) _events.tryEmit(NotesEvent.NoteRestored)
                if (failed) _events.tryEmit(NotesEvent.ActionFailed)
            }
        }
    }

    /** Permanently deletes every trashed id and cleans up images only they referenced. */
    fun purgeNotes(ids: List<Long>) {
        val unique = ids.distinct()
        if (unique.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                val targets = mutableListOf<Note>()
                var failed = false
                for (id in unique) {
                    val loaded = runCatching { store.findById(id) }
                    if (loaded.isFailure) {
                        failed = true
                        continue
                    }
                    val note = loaded.getOrNull()
                    if (note != null && note.isTrashed) targets += note
                }
                val removed = mutableListOf<Note>()
                for (target in targets) {
                    if (runCatching { store.delete(target.id) }.isSuccess) {
                        removed += target
                    } else {
                        failed = true
                    }
                }
                if (removed.isNotEmpty()) {
                    cleanupImages(removed)
                    _events.tryEmit(NotesEvent.NotePurged)
                }
                if (failed) _events.tryEmit(NotesEvent.ActionFailed)
            }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            persistMutex.withLock {
                // If the trashed notes cannot be read, abort instead of purging without
                // knowing which image files become unreferenced (they would leak forever).
                val removed = runCatching { store.allNotes().filter { it.isTrashed } }.getOrNull()
                if (removed == null) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                if (runCatching { store.emptyTrash() }.isSuccess) {
                    cleanupImages(removed)
                    _events.tryEmit(NotesEvent.TrashEmptied)
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    fun createLibrary(name: String) {
        val clean = LibraryRules.clean(name)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                val all = runCatching { store.allLibraries() }.getOrNull()
                if (all == null) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                if (LibraryRules.isDuplicate(clean, all)) {
                    _events.tryEmit(NotesEvent.LibraryExists(clean))
                    return@withLock
                }
                if (runCatching { store.saveLibrary(clean) }.isSuccess) {
                    _events.tryEmit(NotesEvent.LibrarySaved)
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    fun renameLibrary(id: Long, name: String) {
        val clean = LibraryRules.clean(name)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                val all = runCatching { store.allLibraries() }.getOrNull()
                if (all == null) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                val current = all.firstOrNull { it.id == id } ?: return@withLock
                if (current.name == clean) return@withLock
                if (LibraryRules.isDuplicate(clean, all, excludeId = id)) {
                    _events.tryEmit(NotesEvent.LibraryExists(clean))
                    return@withLock
                }
                if (runCatching { store.renameLibrary(id, clean) }.getOrDefault(false)) {
                    _events.tryEmit(NotesEvent.LibraryRenamed(clean))
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    fun deleteLibrary(id: Long) {
        viewModelScope.launch {
            persistMutex.withLock {
                if (runCatching { store.deleteLibrary(id) }.isSuccess) {
                    if (selectedLibraryId.value == id) selectedLibraryId.value = null
                    _events.tryEmit(NotesEvent.LibraryDeleted)
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    /** Renames a tag on every note; related notes merge when the target tag already exists. */
    fun renameTag(from: String, to: String) {
        val source = TagEditor.cleanTag(from) ?: return
        val target = TagEditor.cleanTag(to) ?: return
        if (source == target) return
        viewModelScope.launch {
            persistMutex.withLock {
                if (runCatching { store.renameTag(source, target) }.isSuccess) {
                    if (selectedTag.value?.equals(source, ignoreCase = true) == true) {
                        selectedTag.value = target
                    }
                    resetPaging()
                    _events.tryEmit(NotesEvent.TagRenamed(target))
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    /** Removes a tag from every note and clears it from the home filter when it was active. */
    fun deleteTag(tag: String) {
        val source = TagEditor.cleanTag(tag) ?: return
        viewModelScope.launch {
            persistMutex.withLock {
                if (runCatching { store.deleteTag(source) }.isSuccess) {
                    if (selectedTag.value?.equals(source, ignoreCase = true) == true) {
                        selectedTag.value = null
                    }
                    resetPaging()
                    _events.tryEmit(NotesEvent.TagDeleted(source))
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    /** Moves an existing note into [libraryId] (or out of any library when null) without touching its updatedAt. */
    fun moveNoteToLibrary(note: Note, libraryId: Long?) {
        if (note.libraryId == libraryId) return
        viewModelScope.launch {
            persistMutex.withLock {
                val reloaded = runCatching { store.findById(note.id) }
                if (reloaded.isFailure) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                val latest = reloaded.getOrNull() ?: return@withLock
                if (latest.isTrashed) return@withLock
                val libraryName = if (libraryId == null) {
                    null
                } else {
                    val found = runCatching { store.allLibraries() }.getOrNull()?.firstOrNull { it.id == libraryId }
                    if (found == null) {
                        _events.tryEmit(NotesEvent.ActionFailed)
                        return@withLock
                    }
                    found.name
                }
                if (runCatching { store.save(latest.copy(libraryId = libraryId)) }.isSuccess) {
                    _events.tryEmit(NotesEvent.NoteLibraryChanged(libraryName))
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    /** Creates a library if needed and moves [note] into it in one step. */
    fun moveNoteToNewLibrary(note: Note, name: String) {
        val clean = LibraryRules.clean(name)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                val reloaded = runCatching { store.findById(note.id) }
                if (reloaded.isFailure) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                val latest = reloaded.getOrNull() ?: return@withLock
                if (latest.isTrashed) return@withLock
                val all = runCatching { store.allLibraries() }.getOrNull()
                if (all == null) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                val existing = LibraryRules.findByName(clean, all)
                val library = existing ?: runCatching { store.saveLibrary(clean) }.getOrNull()
                if (library == null) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                if (runCatching { store.save(latest.copy(libraryId = library.id)) }.isSuccess) {
                    _events.tryEmit(NotesEvent.NoteLibraryChanged(library.name))
                } else {
                    _events.tryEmit(NotesEvent.ActionFailed)
                }
            }
        }
    }

    /** Moves every id into [libraryId] (or out of all libraries when null). */
    fun moveNotesToLibrary(ids: List<Long>, libraryId: Long?) {
        val unique = ids.distinct()
        if (unique.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                val libraryName = if (libraryId == null) {
                    null
                } else {
                    val found = runCatching { store.allLibraries() }.getOrNull()?.firstOrNull { it.id == libraryId }
                    if (found == null) {
                        _events.tryEmit(NotesEvent.ActionFailed)
                        return@withLock
                    }
                    found.name
                }
                moveNotesToLibraryLocked(unique, libraryId, libraryName)
            }
        }
    }

    /** Creates a library when needed, then moves every id into it in one pass. */
    fun moveNotesToNewLibrary(ids: List<Long>, name: String) {
        val clean = LibraryRules.clean(name)
        if (clean.isEmpty()) return
        val unique = ids.distinct()
        if (unique.isEmpty()) return
        viewModelScope.launch {
            persistMutex.withLock {
                val all = runCatching { store.allLibraries() }.getOrNull()
                if (all == null) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                val library = LibraryRules.findByName(clean, all)
                    ?: runCatching { store.saveLibrary(clean) }.getOrNull()
                if (library == null) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                moveNotesToLibraryLocked(unique, library.id, library.name)
            }
        }
    }

    private suspend fun moveNotesToLibraryLocked(ids: List<Long>, libraryId: Long?, libraryName: String?) {
        var changed = false
        var failed = false
        for (id in ids) {
            val reloaded = runCatching { store.findById(id) }
            if (reloaded.isFailure) {
                failed = true
                continue
            }
            val latest = reloaded.getOrNull() ?: continue
            if (latest.isTrashed || latest.libraryId == libraryId) continue
            if (runCatching { store.save(latest.copy(libraryId = libraryId)) }.isSuccess) {
                changed = true
            } else {
                failed = true
            }
        }
        if (changed) _events.tryEmit(NotesEvent.NoteLibraryChanged(libraryName))
        if (failed) _events.tryEmit(NotesEvent.ActionFailed)
    }

    private suspend fun cleanupImages(removed: List<Note>) {
        cleanupUnreferencedImages(removed.flatMap { BlockOps.referencedImages(it.blocks) }.toSet())
    }

    /**
     * Deletes image files that nothing points at anymore. Returns false when the note list
     * cannot be read (candidates are kept on disk: leaking a file is safer than deleting one
     * still in use).
     */
    private suspend fun cleanupUnreferencedImages(
        candidates: Set<String>,
        extraProtected: Set<String> = emptySet(),
    ): Boolean {
        if (candidates.isEmpty()) return true
        val allNotes = runCatching { store.allNotes() }.getOrNull() ?: return false
        val stillUsed = allNotes
            .flatMap { BlockOps.referencedImages(it.blocks) }
            .toSet() + extraProtected
        withContext(Dispatchers.IO) {
            candidates.filterNot { it in stillUsed }.forEach { imageStore.delete(it) }
        }
        return true
    }

    /** Cleans session images the live editor no longer references (for example a discarded draft). */
    private suspend fun cleanupDetachedSessionImages() {
        val liveRefs = BlockOps.referencedImages(_editorState.value?.blocks.orEmpty())
        val candidates = sessionImages - liveRefs
        if (candidates.isEmpty()) return
        if (cleanupUnreferencedImages(candidates, liveRefs)) {
            sessionImages.removeAll(candidates)
        }
    }

    // ---- Export & backup ----

    fun exportCurrentNote(format: ExportFormat, uri: Uri) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing || _exporting.value) return
        val now = clock()
        val note = Note(
            id = current.noteId ?: 0L,
            title = current.title.trim(),
            blocks = current.blocks.filterNot { it.isBlank },
            pinned = current.pinned,
            tags = current.tags,
            libraryId = current.libraryId,
            createdAt = current.createdAt ?: now,
            updatedAt = current.updatedAt ?: now,
        )
        viewModelScope.launch {
            _exporting.value = true
            val result = runCatching { exporter.exportNote(note, format, uri) }.getOrNull()
            _exporting.value = false
            if (result == null) {
                _events.tryEmit(NotesEvent.ExportFailed)
            } else {
                _events.tryEmit(NotesEvent.ExportDone(format, result.truncated))
            }
        }
    }

    fun exportBackup(uri: Uri) {
        if (_exporting.value) return
        viewModelScope.launch {
            _exporting.value = true
            val count = runCatching {
                val notes = store.allNotes()
                val libraries = store.allLibraries()
                val images = withContext(Dispatchers.IO) { collectBackupImages(notes) }
                val json = BackupCodec.encode(libraries, notes, clock(), images)
                exporter.writeBackup(json, uri)
                notes.size
            }.getOrNull()
            _exporting.value = false
            if (count == null) {
                _events.tryEmit(NotesEvent.ExportFailed)
            } else {
                _events.tryEmit(NotesEvent.BackupExported(count))
            }
        }
    }

    /** Reads every image referenced by [notes] that fits into the per-backup size budget. */
    private fun collectBackupImages(notes: List<Note>): Map<String, ByteArray> {
        val names = notes.flatMap { BlockOps.referencedImages(it.blocks) }.distinct()
        val images = LinkedHashMap<String, ByteArray>()
        var totalBytes = 0L
        for (name in names) {
            val bytes = runCatching { imageStore.readBytes(name) }.getOrNull() ?: continue
            if (totalBytes + bytes.size > BackupCodec.MAX_TOTAL_IMAGE_BYTES) continue
            images[name] = bytes
            totalBytes += bytes.size
        }
        return images
    }

    /** Writes images carried by a backup without overwriting files already on this device. */
    private fun restoreBackupImages(images: Map<String, ByteArray>) {
        for ((name, bytes) in images) {
            runCatching {
                if (!imageStore.exists(name)) imageStore.writeBytes(name, bytes)
            }
        }
    }

    fun importBackup(uri: Uri) {
        if (_exporting.value) return
        viewModelScope.launch {
            _exporting.value = true
            val summary = runCatching {
                val raw = exporter.readBackup(uri) ?: return@runCatching null
                val payload = BackupCodec.decode(raw) ?: return@runCatching null
                val imported = persistMutex.withLock { store.importBackup(payload) }
                withContext(Dispatchers.IO) { restoreBackupImages(payload.images) }
                imported
            }.getOrNull()
            _exporting.value = false
            if (summary == null) {
                _events.tryEmit(NotesEvent.BackupImportFailed)
            } else {
                _events.tryEmit(
                    NotesEvent.BackupImported(
                        notes = summary.importedNotes,
                        libraries = summary.importedLibraries,
                        skipped = summary.skipped,
                        duplicates = summary.duplicates,
                    ),
                )
            }
        }
    }

    // ---- Editor lifecycle ----

    fun openNewNote() {
        if (_editorState.value != null) return
        resetHistory()
        // New notes created while browsing a library land directly in that library.
        _editorState.value = EditorUiState(
            sessionId = ++sessionCounter,
            blocks = listOf(Block(id = 1L)),
            libraryId = selectedLibraryId.value,
            isLoading = false,
        )
    }

    /**
     * Opens [noteId], or a new draft when null, after a tap on the home-screen widget.
     * If another note is open, it is saved and closed first; when that save fails the
     * current editor stays open so no unsaved text is lost.
     */
    fun openFromWidget(noteId: Long?) {
        widgetOpenJob?.cancel()
        widgetOpenJob = viewModelScope.launch {
            _screen.value = AppScreen.HOME
            val current = _editorState.value
            if (current != null) {
                closeEditor()
                val closed = withTimeoutOrNull(WIDGET_CLOSE_TIMEOUT_MS) {
                    _editorState.first { it == null }
                    true
                }
                if (closed != true) return@launch
            }
            if (noteId != null) openNote(noteId) else openNewNote()
        }
    }

    fun openNote(id: Long) {
        if (_editorState.value != null) return
        // Opening a result is a strong signal that the applied search was useful.
        queryState.value.applied.trim().takeIf { it.isNotEmpty() }?.let { settingsStore.recordSearch(it) }
        val session = ++sessionCounter
        resetHistory()
        _editorState.value = EditorUiState(sessionId = session, isLoading = true)
        viewModelScope.launch {
            val result = runCatching { store.findById(id) }
            val current = _editorState.value
            if (current == null || current.sessionId != session) return@launch
            if (result.isFailure) {
                // A storage error is not a deleted note: close the editor and tell the user.
                _editorState.value = null
                _events.tryEmit(NotesEvent.NoteLoadFailed)
                return@launch
            }
            _editorState.value = result.getOrNull()?.toEditorState(session)
        }
    }

    fun onTitleChange(value: String) = mutateEditor(coalesce = true, coalesceKey = COALESCE_TITLE) {
        it.copy(title = NoteDraftPolicy.limitTitle(value))
    }

    fun onTagsInputChange(value: String) = mutateEditor(record = false) {
        it.copy(tagsInput = TextUtil.takeCodePoints(value, 200))
    }

    fun onAddTag(tag: String) = mutateEditor {
        it.copy(tagsInput = TextUtil.takeCodePoints(TagParser.append(it.tagsInput, tag), 200))
    }

    fun onRemoveTag(tag: String) = mutateEditor {
        it.copy(tagsInput = TagParser.remove(it.tagsInput, tag))
    }

    fun togglePinned() = mutateEditor {
        it.copy(pinned = !it.pinned)
    }

    fun setEditorLibrary(libraryId: Long?) = mutateEditor {
        it.copy(libraryId = libraryId)
    }

    fun saveNow() {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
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
        if (current.saveFailed) {
            // The previous save failed and the failure has been shown; the second tap leaves anyway.
            _editorState.value = null
            resetHistory()
            return
        }
        if (!current.hasUnsavedChanges || (current.isNew && current.isBlankDraft)) {
            _editorState.value = null
            resetHistory()
            return
        }
        _editorState.value = current.copy(isClosing = true)
        viewModelScope.launch {
            try {
                awaitSavesClean()
            } finally {
                val latest = _editorState.value
                if (latest != null && latest.hasUnsavedChanges) {
                    // Save failed: stay in the editor so nothing is lost silently.
                    _editorState.value = latest.copy(isClosing = false, saveFailed = true)
                } else {
                    _editorState.value = null
                    resetHistory()
                }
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
                val latest = _editorState.value ?: return@withLock
                if (latest.hasUnsavedChanges) {
                    // The final save failed (or a new draft never got saved): trashing now would
                    // silently drop the latest text, so keep the editor open with an error state.
                    _editorState.value = latest.copy(isClosing = false, saveFailed = true)
                    return@withLock
                }
                val id = latest.noteId
                if (id == null) {
                    // A blank new draft that was never persisted has nothing to trash.
                    _editorState.value = null
                    resetHistory()
                    return@withLock
                }
                if (runCatching { store.moveToTrash(id, clock()) }.isSuccess) {
                    _editorState.value = null
                    resetHistory()
                    _events.tryEmit(NotesEvent.NoteTrashed)
                } else {
                    // Stay in the editor with an error state so the user can retry the delete.
                    _editorState.value = latest.copy(isClosing = false, saveFailed = true)
                }
            }
        }
    }

    // ---- Undo / redo ----

    fun undo() {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val snapshot = history.undo(current.toSnapshot()) ?: return
        applySnapshot(current, snapshot)
    }

    fun redo() {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val snapshot = history.redo(current.toSnapshot()) ?: return
        applySnapshot(current, snapshot)
    }

    private fun applySnapshot(current: EditorUiState, snapshot: DraftSnapshot) {
        val next = current.copy(
            title = snapshot.title,
            blocks = snapshot.blocks.ifEmpty { listOf(Block(id = 1L)) },
            tagsInput = snapshot.tagsInput,
            pinned = snapshot.pinned,
            libraryId = snapshot.libraryId,
            revision = current.revision + 1,
            hasUnsavedChanges = true,
            // A fresh edit supersedes the previous failure: back/close must retry the save
            // instead of treating the editor as "failure already shown" and dropping this edit.
            saveFailed = false,
            focusedBlockId = null,
            selection = null,
            selectedBlockIds = emptySet(),
            tableCursor = null,
            slash = null,
            focusRequest = null,
            undoCount = history.undoCount,
            redoCount = history.redoCount,
        )
        history.breakCoalescing()
        pendingImagePick = null
        _editorState.value = next
        scheduleAutosave()
    }

    // ---- Inline text editing ----

    fun onBlockSelectionChange(blockId: Long, start: Int, end: Int) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val selection = BlockSelection(blockId, start.coerceAtLeast(0), end.coerceAtLeast(0))
        val sameSelection = current.selection == selection
        if (sameSelection && current.focusedBlockId == blockId) return
        _editorState.value = current.copy(selection = selection, focusedBlockId = blockId)
    }

    fun onBlockFocused(blockId: Long) {
        val current = _editorState.value ?: return
        // Drop a stale range selection from another block so the format panel never
        // points at text the user is no longer editing.
        val selection = current.selection?.takeIf { it.blockId == blockId }
        if (current.focusedBlockId == blockId && current.selection == selection) return
        _editorState.value = current.copy(focusedBlockId = blockId, selection = selection)
    }

    fun onBlockTextChange(blockId: Long, newText: String, selectionStart: Int, selectionEnd: Int) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val block = current.blocks.firstOrNull { it.id == blockId } ?: return
        val old = block.text
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, newText.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, newText.length)
        if (newText == old) {
            onBlockSelectionChange(blockId, start, end)
            return
        }
        val safeCursor = end

        // Detect a newly typed "/" in a regular text block to open the insert menu.
        val typedSlash = block.type.isText && block.type != BlockType.CODE &&
            newText.length == old.length + 1 &&
            safeCursor in 1..newText.length &&
            newText[safeCursor - 1] == '/' &&
            newText.removeRange(safeCursor - 1, safeCursor) == old
        if (typedSlash) {
            val (recent, rest) = SlashCommands.menu(settingsStore.recentSlash.value)
            mutateEditor(blockId = blockId, coalesce = true) { state ->
                state.copy(
                    blocks = BlockOps.updateText(state.blocks, blockId, newText, safeCursor - 1, safeCursor),
                    selection = BlockSelection(blockId, safeCursor, safeCursor),
                    focusedBlockId = blockId,
                    slash = SlashState(blockId, safeCursor - 1, recent, rest),
                    selectedBlockIds = emptySet(),
                )
            }
            return
        }

        if (newText.contains('\n') && block.type != BlockType.CODE) {
            val result: BlockEditResult = BlockOps.splitOnNewlines(current.blocks, blockId, newText, safeCursor)
            val focusId = result.focusBlockId ?: blockId
            mutateEditor(blockId = blockId) { state ->
                state.copy(
                    blocks = result.blocks,
                    focusRequest = FocusRequest(focusId, result.cursor, ++focusNonce),
                    focusedBlockId = focusId,
                    selection = BlockSelection(focusId, result.cursor, result.cursor),
                    slash = null,
                    selectedBlockIds = emptySet(),
                )
            }
            return
        }

        mutateEditor(blockId = blockId, coalesce = true) { state ->
            val slash = state.slash?.takeIf {
                it.blockId == blockId && it.triggerIndex in 0 until newText.length && newText[it.triggerIndex] == '/'
            }
            state.copy(
                blocks = BlockOps.updateText(state.blocks, blockId, newText, safeCursor, safeCursor),
                selection = BlockSelection(blockId, safeCursor, safeCursor),
                focusedBlockId = blockId,
                slash = slash,
                selectedBlockIds = emptySet(),
            )
        }
    }

    /** Backspace at the very start of a text block: merge it into the previous text block. */
    fun onBlockBackspaceAtStart(blockId: Long) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val result = BlockOps.mergeWithPrevious(current.blocks, blockId) ?: return
        val focusId = result.focusBlockId ?: return
        mutateEditor {
            it.copy(
                blocks = result.blocks,
                selection = BlockSelection(focusId, result.cursor, result.cursor),
                focusedBlockId = focusId,
                focusRequest = FocusRequest(focusId, result.cursor, ++focusNonce),
                slash = null,
                selectedBlockIds = emptySet(),
                tableCursor = it.tableCursor?.takeIf { cursor -> cursor.blockId != blockId },
            )
        }
    }

    // ---- Inline formatting ----

    private fun toggleFlag(block: Block, start: Int, end: Int, flag: InlineFlag): List<InlineRange> {
        val text = block.text
        val ranges = block.ranges
        return when (flag) {
            InlineFlag.BOLD -> InlineFormat.toggleFlag(text, ranges, start, end, { it.bold }, { r, on -> r.copy(bold = on) })
            InlineFlag.ITALIC -> InlineFormat.toggleFlag(text, ranges, start, end, { it.italic }, { r, on -> r.copy(italic = on) })
            InlineFlag.UNDERLINE -> InlineFormat.toggleFlag(text, ranges, start, end, { it.underline }, { r, on -> r.copy(underline = on) })
            InlineFlag.STRIKE -> InlineFormat.toggleFlag(text, ranges, start, end, { it.strike }, { r, on -> r.copy(strike = on) })
        }
    }

    fun onFormatFlag(flag: InlineFlag) {
        val current = _editorState.value ?: return
        val selection = current.selection ?: return
        if (!selection.isRange) return
        val block = current.blocks.firstOrNull { it.id == selection.blockId } ?: return
        if (!block.type.isText || block.type == BlockType.CODE) return
        val start = selection.start.coerceIn(0, block.text.length)
        val end = selection.end.coerceIn(0, block.text.length)
        if (end <= start) return
        val ranges = toggleFlag(block, start, end, flag)
        mutateEditor {
            it.copy(blocks = BlockOps.setRanges(it.blocks, selection.blockId, ranges))
        }
    }

    fun onTextColor(colorIndex: Int) {
        val current = _editorState.value ?: return
        val selection = current.selection ?: return
        if (!selection.isRange) return
        val block = current.blocks.firstOrNull { it.id == selection.blockId } ?: return
        if (!block.type.isText || block.type == BlockType.CODE) return
        val start = selection.start.coerceIn(0, block.text.length)
        val end = selection.end.coerceIn(0, block.text.length)
        if (end <= start) return
        val ranges = InlineFormat.setColor(block.text, block.ranges, start, end, colorIndex)
        mutateEditor {
            it.copy(blocks = BlockOps.setRanges(it.blocks, selection.blockId, ranges))
        }
    }

    fun onHighlightColor(colorIndex: Int) {
        val current = _editorState.value ?: return
        val selection = current.selection ?: return
        if (!selection.isRange) return
        val block = current.blocks.firstOrNull { it.id == selection.blockId } ?: return
        if (!block.type.isText || block.type == BlockType.CODE) return
        val start = selection.start.coerceIn(0, block.text.length)
        val end = selection.end.coerceIn(0, block.text.length)
        if (end <= start) return
        val ranges = InlineFormat.setHighlight(block.text, block.ranges, start, end, colorIndex)
        mutateEditor {
            it.copy(blocks = BlockOps.setRanges(it.blocks, selection.blockId, ranges))
        }
    }

    fun onDismissSelectionMenu() {
        val current = _editorState.value ?: return
        if (current.isSelecting) return
        if (current.selection == null) return
        _editorState.value = current.copy(selection = null)
    }

    // ---- Slash menu ----

    fun onDismissSlash() {
        val current = _editorState.value ?: return
        if (current.slash == null) return
        _editorState.value = current.copy(slash = null)
    }

    fun onSlashCommand(command: SlashCommand) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val slash = current.slash ?: return
        settingsStore.recordSlash(command)
        val block = current.blocks.firstOrNull { it.id == slash.blockId } ?: run {
            _editorState.value = current.copy(slash = null)
            return
        }
        val textAfter = if (slash.triggerIndex in block.text.indices && block.text[slash.triggerIndex] == '/') {
            block.text.removeRange(slash.triggerIndex, slash.triggerIndex + 1)
        } else {
            block.text
        }
        var blocks = BlockOps.updateText(current.blocks, block.id, textAfter, slash.triggerIndex, slash.triggerIndex)
        val updated = blocks.first { it.id == block.id }
        val blank = updated.text.isBlank()
        val target = command.targetType
        var focusBlockId: Long? = null
        var focusCursor = 0
        var pickImageBlockId: Long? = null
        var pendingPick: PendingImagePick? = null

        when {
            target == BlockType.DIVIDER || target == BlockType.TABLE || target == BlockType.IMAGE -> {
                val newBlockId: Long
                var trailingId: Long? = null
                if (blank) {
                    blocks = BlockOps.convert(blocks, block.id, target)
                    newBlockId = block.id
                    if (target == BlockType.DIVIDER) {
                        // A divider has no text field, so always leave an editable paragraph after it.
                        val paragraphId = com.zenkit.notes.domain.Blocks.nextId(blocks)
                        blocks = BlockOps.insertAfter(
                            blocks,
                            BlockOps.indexOf(blocks, block.id),
                            listOf(Block(id = paragraphId, type = BlockType.PARAGRAPH)),
                        )
                        trailingId = paragraphId
                    }
                } else {
                    newBlockId = com.zenkit.notes.domain.Blocks.nextId(blocks)
                    val inserted = mutableListOf(com.zenkit.notes.domain.Blocks.paragraph(newBlockId, target))
                    if (target == BlockType.DIVIDER) {
                        val paragraphId = com.zenkit.notes.domain.Blocks.nextId(blocks + Block(id = newBlockId))
                        inserted.add(Block(id = paragraphId, type = BlockType.PARAGRAPH))
                        trailingId = paragraphId
                    }
                    blocks = BlockOps.insertAfter(blocks, BlockOps.indexOf(blocks, block.id), inserted)
                }
                when (target) {
                    BlockType.IMAGE -> {
                        pickImageBlockId = newBlockId
                        focusBlockId = newBlockId
                        pendingPick = if (blank) {
                            PendingImagePick(newBlockId, previous = updated, created = false, fallbackFocusId = block.id)
                        } else {
                            PendingImagePick(newBlockId, previous = null, created = true, fallbackFocusId = block.id)
                        }
                    }
                    BlockType.TABLE -> focusBlockId = null
                    else -> {
                        focusBlockId = trailingId ?: if (!blank) block.id else null
                        focusCursor = if (focusBlockId == block.id) updated.text.length else 0
                    }
                }
            }
            else -> {
                if (blank) {
                    blocks = BlockOps.convert(blocks, block.id, target)
                    focusBlockId = block.id
                    focusCursor = 0
                } else {
                    val newId = com.zenkit.notes.domain.Blocks.nextId(blocks)
                    val newBlock = com.zenkit.notes.domain.Blocks.paragraph(newId, target)
                    blocks = BlockOps.insertAfter(blocks, BlockOps.indexOf(blocks, block.id), listOf(newBlock))
                    focusBlockId = newId
                    focusCursor = 0
                }
            }
        }

        val focus = focusBlockId
        mutateEditor {
            it.copy(
                blocks = blocks,
                slash = null,
                selectedBlockIds = emptySet(),
                selection = focus?.let { id -> BlockSelection(id, focusCursor, focusCursor) },
                focusedBlockId = focus,
                focusRequest = focus?.let { id -> FocusRequest(id, focusCursor, ++focusNonce) },
            )
        }
        pickImageBlockId?.let {
            pendingImagePick = pendingPick
            _events.tryEmit(NotesEvent.PickImages(it))
        }
    }

    fun onPickImagesResult(blockId: Long, uris: List<Uri>) {
        if (uris.isEmpty()) {
            revertPendingImagePick(blockId)
            return
        }
        viewModelScope.launch {
            val names = withContext(Dispatchers.IO) { imageStore.importAll(uris) }
            if (names.isEmpty()) {
                _events.tryEmit(NotesEvent.ImageAddFailed)
                revertPendingImagePick(blockId)
                return@launch
            }
            val editor = _editorState.value
            if (editor == null || editor.isClosing || editor.blocks.none { it.id == blockId } ||
                pendingImagePick?.blockId != blockId
            ) {
                // The picker returned after the editor closed, switched to another note or the
                // pending image change was undone: drop the already imported files instead of
                // leaving orphans or attaching them to an unrelated block in the new session.
                if (pendingImagePick?.blockId == blockId) pendingImagePick = null
                withContext(Dispatchers.IO) { names.forEach { imageStore.delete(it) } }
                return@launch
            }
            pendingImagePick = null
            mutateEditor {
                it.copy(blocks = BlockOps.appendImagesToBlock(it.blocks, blockId, names))
            }
            sessionImages.addAll(names)
        }
    }

    private fun revertPendingImagePick(blockId: Long) {
        val pending = pendingImagePick?.takeIf { it.blockId == blockId } ?: return
        pendingImagePick = null
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        if (current.blocks.none { it.id == blockId }) return
        val restoredBlocks = if (pending.created) {
            BlockOps.removeBlocks(current.blocks, setOf(blockId))
        } else {
            val previous = pending.previous?.takeIf { it.id == blockId } ?: return
            current.blocks.map { if (it.id == blockId) previous else it }
        }
        val focusId = pending.fallbackFocusId?.takeIf { id -> restoredBlocks.any { it.id == id } }
        val focusBlock = focusId?.let { id -> restoredBlocks.first { it.id == id } }
        val cursor = focusBlock?.text?.length ?: 0
        mutateEditor {
            it.copy(
                blocks = restoredBlocks,
                selectedBlockIds = it.selectedBlockIds - blockId,
                selection = focusId?.let { id -> BlockSelection(id, cursor, cursor) },
                focusedBlockId = focusId,
                focusRequest = focusId?.let { id -> FocusRequest(id, cursor, ++focusNonce) } ?: it.focusRequest,
                tableCursor = if (it.tableCursor?.blockId == blockId) null else it.tableCursor,
            )
        }
    }

    fun onRemoveImage(blockId: Long, name: String) {
        val current = _editorState.value ?: return
        val block = current.blocks.firstOrNull { it.id == blockId } ?: return
        if (name !in block.images) return
        // The file is cleaned when the note is saved, not here: undo could still restore the block
        // that references it before any save happens.
        mutateEditor { it.copy(blocks = BlockOps.removeImage(it.blocks, blockId, name)) }
    }

    // ---- Block operations ----

    fun onConvertBlock(blockId: Long, type: BlockType) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val block = current.blocks.firstOrNull { it.id == blockId } ?: return
        if (block.type == type) return
        val blocks = BlockOps.convert(current.blocks, blockId, type)
        val cursor = blocks.firstOrNull { it.id == blockId }?.text?.length ?: 0
        val shouldFocus = current.focusedBlockId == blockId && type.isText
        mutateEditor {
            it.copy(
                blocks = blocks,
                slash = null,
                selectedBlockIds = emptySet(),
                focusRequest = if (shouldFocus) FocusRequest(blockId, cursor, ++focusNonce) else it.focusRequest,
                selection = if (shouldFocus) BlockSelection(blockId, cursor, cursor) else null,
            )
        }
        if (type == BlockType.IMAGE) {
            pendingImagePick = PendingImagePick(
                blockId = blockId,
                previous = block,
                created = false,
                fallbackFocusId = blockId.takeIf { block.type.isText },
            )
            _events.tryEmit(NotesEvent.PickImages(blockId))
        }
    }

    fun onToggleTodo(blockId: Long) {
        val blocks = BlockOps.toggleChecked(_editorState.value?.blocks ?: return, blockId)
        mutateEditor { it.copy(blocks = blocks) }
    }

    fun onInsertBlockAfter(blockId: Long?, type: BlockType = BlockType.PARAGRAPH) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val blocks = current.blocks
        val index = blockId?.let { BlockOps.indexOf(blocks, it) }?.takeIf { it >= 0 } ?: (blocks.size - 1)
        val newId = com.zenkit.notes.domain.Blocks.nextId(blocks)
        val newBlock = com.zenkit.notes.domain.Blocks.paragraph(newId, type)
        val updated = BlockOps.insertAfter(blocks, index, listOf(newBlock))
        mutateEditor {
            it.copy(
                blocks = updated,
                slash = null,
                selection = BlockSelection(newId, 0, 0),
                focusedBlockId = newId,
                focusRequest = FocusRequest(newId, 0, ++focusNonce),
            )
        }
    }

    fun requestFocusBlock(blockId: Long) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val block = current.blocks.firstOrNull { it.id == blockId } ?: return
        val cursor = block.text.length
        _editorState.value = current.copy(
            focusedBlockId = blockId,
            selection = BlockSelection(blockId, cursor, cursor),
            slash = null,
            selectedBlockIds = emptySet(),
            focusRequest = FocusRequest(blockId, cursor, ++focusNonce),
        )
    }

    /** Bottom toolbar "+": adds (or reuses) a trailing paragraph and opens the insert menu on it. */
    fun onInsertMenuAtEnd() {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val last = current.blocks.lastOrNull()
        var blocks = current.blocks
        val targetId: Long
        if (last == null || !last.type.isText || last.text.isNotEmpty()) {
            targetId = com.zenkit.notes.domain.Blocks.nextId(blocks)
            blocks = BlockOps.insertAfter(blocks, blocks.size - 1, listOf(Block(id = targetId)))
        } else {
            targetId = last.id
        }
        val (recent, rest) = SlashCommands.menu(settingsStore.recentSlash.value)
        mutateEditor {
            it.copy(
                blocks = blocks,
                slash = SlashState(targetId, -1, recent, rest),
                selection = BlockSelection(targetId, 0, 0),
                focusedBlockId = targetId,
                selectedBlockIds = emptySet(),
                focusRequest = FocusRequest(targetId, 0, ++focusNonce),
            )
        }
    }

    fun createLibraryForEditor(name: String) {
        val clean = LibraryRules.clean(name)
        if (clean.isEmpty()) return
        val session = _editorState.value?.sessionId ?: return
        viewModelScope.launch {
            persistMutex.withLock {
                val all = runCatching { store.allLibraries() }.getOrNull()
                if (all == null) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                val existing = LibraryRules.findByName(clean, all)
                if (existing != null) {
                    applyEditorLibrary(session, existing.id)
                    _events.tryEmit(NotesEvent.LibraryExists(existing.name))
                    return@withLock
                }
                val library = runCatching { store.saveLibrary(clean) }.getOrNull()
                if (library == null) {
                    _events.tryEmit(NotesEvent.ActionFailed)
                    return@withLock
                }
                applyEditorLibrary(session, library.id)
                _events.tryEmit(NotesEvent.LibrarySaved)
            }
        }
    }

    /** Links [libraryId] only when the editor session that asked for it is still open. */
    private fun applyEditorLibrary(session: Long, libraryId: Long) {
        if (_editorState.value?.sessionId == session) setEditorLibrary(libraryId)
    }

    // ---- Block multi-select & batch actions ----

    fun onToggleBlockSelected(blockId: Long) {
        val current = _editorState.value ?: return
        if (current.slash != null) return
        val selected = if (blockId in current.selectedBlockIds) current.selectedBlockIds - blockId else current.selectedBlockIds + blockId
        _editorState.value = current.copy(
            selectedBlockIds = selected,
            selection = null,
            slash = null,
            focusRequest = null,
            focusedBlockId = null,
        )
    }

    fun onSelectAllBlocks() {
        val current = _editorState.value ?: return
        _editorState.value = current.copy(
            selectedBlockIds = current.blocks.map { it.id }.toSet(),
            selection = null,
            slash = null,
            focusRequest = null,
            focusedBlockId = null,
        )
    }

    fun onClearBlockSelection() {
        val current = _editorState.value ?: return
        if (current.selectedBlockIds.isEmpty()) return
        _editorState.value = current.copy(selectedBlockIds = emptySet())
    }

    fun onMoveBlock(blockId: Long, toIndex: Int) {
        val current = _editorState.value ?: return
        val fromIndex = BlockOps.indexOf(current.blocks, blockId)
        if (fromIndex < 0) return
        val blocks = BlockOps.moveBlock(current.blocks, fromIndex, toIndex)
        if (blocks == current.blocks) return
        mutateEditor { it.copy(blocks = blocks) }
    }

    /** Indents (or outdents) a single list item, used by Tab / Shift+Tab inside a list block. */
    fun onIndentBlock(blockId: Long, outdent: Boolean = false) {
        val current = _editorState.value ?: return
        val blocks = if (outdent) BlockOps.outdent(current.blocks, blockId) else BlockOps.indent(current.blocks, blockId)
        if (blocks == current.blocks) return
        mutateEditor { it.copy(blocks = blocks) }
    }

    /** Indents ([delta] > 0) or outdents ([delta] < 0) every selected list item; the selection stays. */
    fun onShiftIndentSelected(delta: Int) {
        val current = _editorState.value ?: return
        val ids = current.selectedBlockIds
        if (ids.isEmpty()) return
        val blocks = BlockOps.shiftIndent(current.blocks, ids, delta)
        if (blocks == current.blocks) return
        mutateEditor { it.copy(blocks = blocks) }
    }

    /** Moves the selected blocks one step up ([delta] < 0) or down ([delta] > 0) as one group. */
    fun onMoveSelected(delta: Int) {
        val current = _editorState.value ?: return
        val ids = current.selectedBlockIds
        if (ids.isEmpty()) return
        val blocks = BlockOps.moveBlocksBy(current.blocks, ids, delta)
        if (blocks == current.blocks) return
        mutateEditor { it.copy(blocks = blocks) }
    }

    fun onBatchToggleTodo() {
        val current = _editorState.value ?: return
        val ids = current.selectedBlockIds
        if (ids.isEmpty()) return
        val blocks = BlockOps.toggleTodoForSelection(current.blocks, ids)
        mutateEditor { it.copy(blocks = blocks, selectedBlockIds = emptySet()) }
    }

    fun onBatchConvert(type: BlockType) {
        val current = _editorState.value ?: return
        val ids = current.selectedBlockIds
        if (ids.isEmpty()) return
        var blocks = current.blocks
        ids.forEach { id ->
            val block = blocks.firstOrNull { it.id == id } ?: return@forEach
            if (block.type.isText && block.type != type) {
                blocks = BlockOps.convert(blocks, id, type)
            }
        }
        mutateEditor { it.copy(blocks = blocks, selectedBlockIds = emptySet()) }
    }

    fun onBatchCopy() {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val ids = current.selectedBlockIds
        if (ids.isEmpty()) return
        _events.tryEmit(NotesEvent.Clipboard(BlockOps.copyText(current.blocks, ids)))
    }

    fun onBatchCut() {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val ids = current.selectedBlockIds
        if (ids.isEmpty()) return
        _events.tryEmit(NotesEvent.Clipboard(BlockOps.copyText(current.blocks, ids)))
        val blocks = BlockOps.removeBlocks(current.blocks, ids)
        mutateEditor { it.copy(blocks = blocks, selectedBlockIds = emptySet(), selection = null, focusRequest = null) }
    }

    fun onBatchDelete() {
        val current = _editorState.value ?: return
        val ids = current.selectedBlockIds
        if (ids.isEmpty()) return
        val blocks = BlockOps.removeBlocks(current.blocks, ids)
        mutateEditor { it.copy(blocks = blocks, selectedBlockIds = emptySet(), selection = null, focusRequest = null) }
    }

    // ---- Table editing ----

    /** Remembers which cell is active without marking the note dirty or touching undo history. */
    fun onTableCellFocused(blockId: Long, row: Int, column: Int) {
        val current = _editorState.value ?: return
        val cursor = TableCursor(blockId, row, column)
        if (current.tableCursor == cursor) return
        _editorState.value = current.copy(tableCursor = cursor)
    }

    fun onTableCellChange(blockId: Long, row: Int, column: Int, value: String) {
        val current = _editorState.value ?: return
        val blocks = BlockOps.setTableCell(current.blocks, blockId, row, column, value)
        if (blocks == current.blocks) return
        mutateEditor(blockId = blockId, coalesce = true) {
            it.copy(blocks = blocks, tableCursor = TableCursor(blockId, row, column))
        }
    }

    fun onTableAddRow(blockId: Long) {
        val blocks = BlockOps.tableAddRow(_editorState.value?.blocks ?: return, blockId)
        mutateEditor { it.copy(blocks = blocks) }
    }

    fun onTableAddColumn(blockId: Long) {
        val blocks = BlockOps.tableAddColumn(_editorState.value?.blocks ?: return, blockId)
        mutateEditor { it.copy(blocks = blocks) }
    }

    fun onTableDeleteRow(blockId: Long) {
        val current = _editorState.value ?: return
        val table = current.blocks.firstOrNull { it.id == blockId }?.table ?: return
        val cursor = current.tableCursor?.takeIf { it.blockId == blockId }
        val row = BlockOps.tableRowIndex(table, cursor?.row)
        val blocks = BlockOps.tableDeleteRow(current.blocks, blockId, row)
        val remaining = blocks.firstOrNull { it.id == blockId }?.table ?: return
        mutateEditor {
            it.copy(
                blocks = blocks,
                tableCursor = cursor?.clampedTo(remaining),
            )
        }
    }

    fun onTableDeleteColumn(blockId: Long) {
        val current = _editorState.value ?: return
        val table = current.blocks.firstOrNull { it.id == blockId }?.table ?: return
        val cursor = current.tableCursor?.takeIf { it.blockId == blockId }
        val column = BlockOps.tableColumnIndex(table, cursor?.column)
        val blocks = BlockOps.tableDeleteColumn(current.blocks, blockId, column)
        val remaining = blocks.firstOrNull { it.id == blockId }?.table ?: return
        mutateEditor {
            it.copy(
                blocks = blocks,
                tableCursor = cursor?.clampedTo(remaining),
            )
        }
    }

    /** Deletes the whole table and leaves an empty paragraph ready for typing. */
    fun onTableDelete(blockId: Long) {
        val current = _editorState.value ?: return
        val block = current.blocks.firstOrNull { it.id == blockId } ?: return
        if (block.type != BlockType.TABLE) return
        val blocks = BlockOps.removeTable(current.blocks, blockId)
        mutateEditor {
            it.copy(
                blocks = blocks,
                tableCursor = null,
                selection = BlockSelection(blockId, 0, 0),
                focusedBlockId = blockId,
                focusRequest = FocusRequest(blockId, 0, ++focusNonce),
            )
        }
    }

    // ---- Persistence core ----

    private fun resetHistory() {
        history.clear()
        pendingImagePick = null
        val leftover = sessionImages.toSet()
        sessionImages.clear()
        if (leftover.isNotEmpty()) {
            // Closing a draft that was never saved (for example a new note whose only image was
            // removed before autosave ran) must still delete the image files imported this session.
            viewModelScope.launch {
                cleanupUnreferencedImages(leftover, BlockOps.referencedImages(_editorState.value?.blocks.orEmpty()))
            }
        }
    }

    private fun EditorUiState.toSnapshot(): DraftSnapshot = DraftSnapshot(
        title = title,
        blocks = blocks,
        tagsInput = tagsInput,
        pinned = pinned,
        libraryId = libraryId,
    )

    private fun mutateEditor(
        blockId: Long? = null,
        coalesce: Boolean = false,
        coalesceKey: Long? = blockId,
        record: Boolean = true,
        transform: (EditorUiState) -> EditorUiState,
    ) {
        val current = _editorState.value ?: return
        if (current.isLoading || current.isClosing) return
        val updated = transform(current)
        if (updated == current) return
        if (record) {
            history.record(
                current = current.toSnapshot(),
                coalesce = coalesce,
                coalesceKey = coalesceKey,
                now = clock(),
            )
        } else {
            history.breakCoalescing()
        }
        _editorState.value = updated.copy(
            revision = current.revision + 1,
            hasUnsavedChanges = true,
            // Editing again after a failed save clears the stale error state so the status line
            // returns to pending and a quick back press saves the new text instead of discarding it.
            saveFailed = false,
            undoCount = history.undoCount,
            redoCount = history.redoCount,
        )
        scheduleAutosave()
    }

    private fun scheduleAutosave() {
        debounceJob?.cancel()
        if (!settingsStore.settings.value.autoSave) return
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
                            // Removing the last image of a new note makes it blank: clean the file
                            // right away instead of waiting for the editor to close.
                            cleanupDetachedSessionImages()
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
                            saveFailed = false,
                            hasUnsavedChanges = latest.revision > current.revision,
                        )
                        if (_editorState.value?.hasUnsavedChanges != true) break
                    }
                } catch (_: Exception) {
                    // Keep the dirty flag so the next edit, close or onStop retries the save,
                    // and surface the failure instead of silently pretending everything is fine.
                    _editorState.value?.let { _editorState.value = it.copy(saveFailed = true) }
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
        val previousNote = snapshot.noteId?.let { id -> runCatching { store.findById(id) }.getOrNull() }
        val note = Note(
            id = snapshot.noteId ?: 0L,
            title = NoteDraftPolicy.titleForSave(snapshot.title),
            blocks = snapshot.blocks,
            pinned = snapshot.pinned,
            tags = snapshot.tags,
            libraryId = snapshot.libraryId,
            createdAt = snapshot.createdAt ?: now,
            updatedAt = now,
            // Saving an archived note must not silently bring it back to the home list.
            archivedAt = previousNote?.archivedAt,
        )
        val trackedImages = sessionImages.toSet()
        val previousImages = previousNote?.let { BlockOps.referencedImages(it.blocks) }.orEmpty() + trackedImages
        val saved = store.save(note)
        val removedImages = previousImages - BlockOps.referencedImages(note.blocks)
        if (removedImages.isNotEmpty()) {
            // Converting or deleting an image block drops its reference; remove the file once no
            // note (including recycled ones) or the live editor still points at it.
            val liveRefs = BlockOps.referencedImages(_editorState.value?.blocks.orEmpty())
            if (cleanupUnreferencedImages(removedImages, liveRefs)) {
                sessionImages.removeAll(removedImages - liveRefs)
            }
        }
        return saved
    }

    private fun Note.toEditorState(sessionId: Long): EditorUiState = EditorUiState(
        sessionId = sessionId,
        noteId = id,
        title = title,
        blocks = blocks.ifEmpty { listOf(Block(id = 1L)) },
        tagsInput = TagParser.join(tags),
        pinned = pinned,
        libraryId = libraryId,
        createdAt = createdAt,
        updatedAt = updatedAt,
        savedAt = updatedAt,
        isLoading = false,
    )

    companion object {
        private const val MAX_HISTORY = 60
        private const val COALESCE_WINDOW_MS = 1800L
        private const val SEARCH_DEBOUNCE_MS = 250L
        private const val WIDGET_CLOSE_TIMEOUT_MS = 3_000L
        private const val COALESCE_TITLE = -1L

        fun factory(
            store: NotesStore,
            settingsStore: SettingsStore,
            imageStore: ImageStore,
            exporter: ExportRenderer,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { NotesViewModel(store, settingsStore, imageStore, exporter) }
        }
    }
}
