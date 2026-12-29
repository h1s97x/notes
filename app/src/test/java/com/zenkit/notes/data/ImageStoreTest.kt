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
}
