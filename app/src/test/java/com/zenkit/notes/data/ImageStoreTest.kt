package com.zenkit.notes.data

import android.net.TestUri
import com.zenkit.notes.testutil.FakeContext
import com.zenkit.notes.testutil.FakeSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ImageStoreTest {

    private val filesDir: File = Files.createTempDirectory("notes-image-test").toFile()
    private val store = ImageStore(FakeContext(FakeSharedPreferences(), filesDir))

    @Test
    fun fileResolvesInsideImagesDirectoryAndStripsTraversal() {
        val file = store.file("../nested/pic.png")

        assertEquals(File(filesDir, "images"), file.parentFile)
        assertEquals("pic.png", file.name)
        assertTrue(file.parentFile.isDirectory)
    }

    @Test
    fun existsChecksNonBlankExistingFile() {
        assertFalse(store.exists(""))
        assertFalse(store.exists("   "))
        assertFalse(store.exists("missing.png"))

        val target = store.file("present.png")
        target.writeText("data")

        assertTrue(store.exists("present.png"))
    }

    @Test
    fun deleteRemovesFileAndIgnoresBlankOrMissingNames() {
        val target = store.file("remove-me.png")
        target.writeText("data")

        store.delete("remove-me.png")
        assertFalse(target.exists())

        store.delete("remove-me.png")
        store.delete("")
        store.delete("   ")
        assertFalse(store.exists("remove-me.png"))
    }

    @Test
    fun importReturnsNullWhenResolverCannotOpenUri() {
        assertNull(store.import(TestUri()))
        assertTrue(store.importAll(listOf(TestUri(), TestUri("content://zenkit.test/two"))).isEmpty())
        assertTrue(store.importAll(emptyList()).isEmpty())
    }

    @Test
    fun loadBitmapReturnsNullForMissingOrUnreadableFiles() {
        assertNull(store.loadBitmap("missing.png"))

        val notAnImage = store.file("not-image.png")
        notAnImage.writeText("not a bitmap")

        assertNull(store.loadBitmap("not-image.png"))
        assertNull(store.loadBitmap("not-image.png", maxSide = 32))
    }

    @Test
    fun writeBytesStoresOverwritesAndReadsBackTheSameContent() {
        val bytes = byteArrayOf(1, 2, 3, 4, 5)
        assertTrue(store.writeBytes("backup_a.png", bytes))
        assertTrue(store.exists("backup_a.png"))
        val read = store.readBytes("backup_a.png")
        assertTrue(read != null && bytes.contentEquals(read))
        // The temporary part file must not linger after a successful write.
        assertFalse(store.file("backup_a.png.part").exists())

        val updated = byteArrayOf(9, 8)
        assertTrue(store.writeBytes("backup_a.png", updated))
        val reread = store.readBytes("backup_a.png")
        assertTrue(reread != null && updated.contentEquals(reread))
        assertFalse(store.file("backup_a.png.part").exists())
    }

    @Test
    fun writeBytesRejectsUnsafeNamesEmptyAndOversizedPayloads() {
        assertFalse(store.writeBytes("../evil.png", byteArrayOf(1)))
        assertFalse(store.writeBytes("sub/dir.png", byteArrayOf(1)))
        assertFalse(store.writeBytes("", byteArrayOf(1)))
        assertFalse(store.writeBytes(".hidden", byteArrayOf(1)))
        assertFalse(store.writeBytes("empty.png", ByteArray(0)))
        assertFalse(store.writeBytes("too-big.png", ByteArray(11), maxBytes = 10))
        assertFalse(store.exists("too-big.png"))
        assertFalse(File(filesDir, "evil.png").exists())

        assertTrue(store.writeBytes("limit.png", ByteArray(10), maxBytes = 10))
        assertEquals(10, store.readBytes("limit.png", maxBytes = 10)?.size)
    }

    @Test
    fun readBytesReturnsNullForMissingUnsafeEmptyOrTooLargeFiles() {
        assertNull(store.readBytes("missing.png"))
        assertNull(store.readBytes("../escape.png"))
        assertNull(store.readBytes(""))
        assertNull(store.readBytes("   "))

        store.file("zero.png").writeBytes(ByteArray(0))
        assertNull(store.readBytes("zero.png"))

        store.file("bigger.png").writeBytes(ByteArray(11))
        assertNull(store.readBytes("bigger.png", maxBytes = 10))
        assertNull(store.readBytes("bigger.png", maxBytes = 0))
        assertEquals(11, store.readBytes("bigger.png", maxBytes = 11)?.size)
    }
}
