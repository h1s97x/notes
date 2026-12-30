package com.zenkit.notes.ui

import com.zenkit.notes.data.ImageStore
import com.zenkit.notes.data.SettingsStore
import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.BlockType
import com.zenkit.notes.domain.Library
import com.zenkit.notes.domain.Note
import com.zenkit.notes.export.ExportRenderer
import com.zenkit.notes.testutil.FakeContext
import com.zenkit.notes.testutil.FakeNotesStore
import com.zenkit.notes.testutil.FakeSharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.fail
import org.junit.Before
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
abstract class NotesViewModelTestSupport {
    protected lateinit var dispatcher: TestDispatcher
    protected lateinit var prefs: FakeSharedPreferences
    protected lateinit var filesDir: File
    protected lateinit var settingsStore: SettingsStore
    protected lateinit var imageStore: ImageStore
    protected lateinit var exporter: ExportRenderer
    protected lateinit var store: FakeNotesStore
    protected var now: Long = 1_000L

    @Before
    fun setUpSupport() {
        dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        prefs = FakeSharedPreferences()
        filesDir = Files.createTempDirectory("notes-vm-test").toFile()
        val context = FakeContext(prefs, filesDir)
        settingsStore = SettingsStore(context)
        imageStore = ImageStore(context)
        exporter = ExportRenderer(context, imageStore)
        store = FakeNotesStore()
    }

    @After
    fun tearDownSupport() {
        Dispatchers.resetMain()
        filesDir.deleteRecursively()
    }

    protected fun createVm(
        autoSave: Boolean = false,
        exportRenderer: ExportRenderer = exporter,
    ): NotesViewModel {
        settingsStore.setAutoSave(autoSave)
        return NotesViewModel(store, settingsStore, imageStore, exportRenderer) { now }
    }

    protected fun TestScope.collectEvents(vm: NotesViewModel): MutableList<NotesEvent> {
        val events = CopyOnWriteArrayList<NotesEvent>()
        backgroundScope.launch(dispatcher) { vm.events.collect { events += it } }
        return events
    }

    protected fun TestScope.observeHome(vm: NotesViewModel): HomeObserver {
        val observer = HomeObserver()
        backgroundScope.launch(dispatcher) { vm.homeState.collect { observer.home = it } }
        backgroundScope.launch(dispatcher) { vm.trashState.collect { observer.trash = it } }
        backgroundScope.launch(dispatcher) { vm.trashLoadFailed.collect { observer.trashFailed = it } }
        advanceUntilIdle()
        return observer
    }

    protected fun TestScope.observeArchive(vm: NotesViewModel): ArchiveObserver {
        val observer = ArchiveObserver()
        backgroundScope.launch(dispatcher) { vm.archiveUiState.collect { observer.state = it } }
        advanceUntilIdle()
        return observer
    }

    protected fun awaitTrue(timeoutMs: Long = 5_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!condition()) {
            if (System.currentTimeMillis() > deadline) fail("condition not met within ${timeoutMs}ms")
            Thread.sleep(5)
        }
    }

    protected fun block(id: Long, text: String = "", type: BlockType = BlockType.PARAGRAPH) =
        Block(id = id, type = type, text = text)

    protected fun note(
        id: Long,
        title: String = "Note $id",
        pinned: Boolean = false,
        libraryId: Long? = null,
        updatedAt: Long = id,
        deletedAt: Long? = null,
        blocks: List<Block> = listOf(Block(id = id * 10)),
    ) = Note(
        id = id,
        title = title,
        blocks = blocks,
        pinned = pinned,
        libraryId = libraryId,
        createdAt = 1L,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
    )

    protected fun library(id: Long, name: String) = Library(id = id, name = name, createdAt = 1L)

    class HomeObserver {
        var home: HomeUiState? = null
        var trash: List<Note>? = null
        var trashFailed: Boolean? = null
    }

    class ArchiveObserver {
        var state: ArchiveUiState? = null
    }
}
