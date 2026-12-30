package com.zenkit.notes.ui

import android.content.Context
import android.net.TestUri
import android.net.Uri
import com.zenkit.notes.data.ImageStore
import com.zenkit.notes.domain.BackupCodec
import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.BlockType
import com.zenkit.notes.domain.ImportSummary
import com.zenkit.notes.export.ExportRenderer
import com.zenkit.notes.testutil.FakeContext
import com.zenkit.notes.testutil.FakeSharedPreferences
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NotesViewModelBackupTest : NotesViewModelTestSupport() {

    private class RecordingExporter(context: Context, imageStore: ImageStore) : ExportRenderer(context, imageStore) {
        var written: String? = null
        var nextRead: String? = null

        override suspend fun writeBackup(json: String, target: Uri) {
            written = json
        }

        override suspend fun readBackup(uri: Uri): String? = nextRead
    }

    private fun recorder(): RecordingExporter =
        RecordingExporter(FakeContext(FakeSharedPreferences(), filesDir), imageStore)

    private fun imageNote(id: Long, title: String, vararg images: String) = note(
        id = id,
        title = title,
        blocks = listOf(Block(id = id * 10, type = BlockType.IMAGE, images = images.toList())),
    )

    @Test
    fun exportEmbedsReferencedImagesAndImportRestoresThemOnAFreshDevice() = runTest(dispatcher) {
        val bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 7, 8, 9)
        imageStore.writeBytes("img_one.png", bytes)
        store.seedNote(imageNote(1, "带图笔记", "img_one.png", "img_one.png", "missing.png"))
        val exporter = recorder()
        val vm = createVm(exportRenderer = exporter)
        val events = collectEvents(vm)
        now = 555L

        vm.exportBackup(TestUri())
        awaitTrue { events.contains(NotesEvent.BackupExported(1)) }

        val json = exporter.written!!
        val exported = BackupCodec.decode(json)!!
        assertEquals(setOf("img_one.png"), exported.images.keys)
        assertTrue(exported.images.getValue("img_one.png").contentEquals(bytes))
        assertTrue(json.contains("\"version\":2"))

        // Simulate a fresh device: the local image and notes are gone, only the backup remains.
        imageStore.delete("img_one.png")
        assertFalse(imageStore.exists("img_one.png"))
        store.notesState.value = emptyList()
        store.importSummary = ImportSummary(importedNotes = 1, importedLibraries = 0)
        exporter.nextRead = json
        events.clear()

        vm.importBackup(TestUri())
        awaitTrue { events.contains(NotesEvent.BackupImported(notes = 1, libraries = 0, skipped = 0)) }

        assertTrue(imageStore.exists("img_one.png"))
        val restored = imageStore.readBytes("img_one.png")
        assertTrue(restored != null && restored.contentEquals(bytes))
        assertTrue(store.importedPayloads.single().images.containsKey("img_one.png"))
    }

    @Test
    fun importDoesNotOverwriteImagesThatAlreadyExistLocally() = runTest(dispatcher) {
        val local = byteArrayOf(1, 1, 1)
        val backupBytes = byteArrayOf(2, 2, 2, 2)
        imageStore.writeBytes("img_shared.png", local)
        val exporter = recorder()
        exporter.nextRead = BackupCodec.encode(
            libraries = emptyList(),
            notes = emptyList(),
            exportedAt = 1L,
            images = mapOf("img_shared.png" to backupBytes, "img_new.png" to backupBytes),
        )
        store.importSummary = ImportSummary(importedNotes = 0, importedLibraries = 0, skipped = 0)
        val vm = createVm(exportRenderer = exporter)
        val events = collectEvents(vm)

        vm.importBackup(TestUri())
        awaitTrue { events.contains(NotesEvent.BackupImported(notes = 0, libraries = 0, skipped = 0)) }

        val kept = imageStore.readBytes("img_shared.png")
        assertTrue(kept != null && kept.contentEquals(local))
        val added = imageStore.readBytes("img_new.png")
        assertTrue(added != null && added.contentEquals(backupBytes))
    }

    @Test
    fun exportSkipsMissingAndOversizedImagesWithoutFailing() = runTest(dispatcher) {
        val oversized = File(File(filesDir, "images").apply { mkdirs() }, "img_big.png")
        oversized.writeBytes(ByteArray(BackupCodec.MAX_IMAGE_BYTES + 1))
        store.seedNote(imageNote(1, "缺图和大图", "img_missing.png", "img_big.png"))
        val exporter = recorder()
        val vm = createVm(exportRenderer = exporter)
        val events = collectEvents(vm)

        vm.exportBackup(TestUri())
        awaitTrue { events.contains(NotesEvent.BackupExported(1)) }

        val decoded = BackupCodec.decode(exporter.written!!)!!
        assertTrue(decoded.images.isEmpty())
        assertFalse(events.contains(NotesEvent.ExportFailed))
    }

    @Test
    fun versionOneBackupsWithoutImagesStillImport() = runTest(dispatcher) {
        val exporter = recorder()
        exporter.nextRead =
            "{\"app\":\"zenkit-notes\",\"version\":1,\"libraries\":[{\"id\":1,\"name\":\"工作\"}]," +
                "\"notes\":[{\"title\":\"旧机备份\",\"blocks\":\"[]\"}]}"
        store.importSummary = ImportSummary(importedNotes = 1, importedLibraries = 1, skipped = 0)
        val vm = createVm(exportRenderer = exporter)
        val events = collectEvents(vm)

        vm.importBackup(TestUri())
        awaitTrue { events.contains(NotesEvent.BackupImported(notes = 1, libraries = 1, skipped = 0)) }

        val payload = store.importedPayloads.single()
        assertEquals("旧机备份", payload.notes.single().title)
        assertTrue(payload.images.isEmpty())
    }
}
