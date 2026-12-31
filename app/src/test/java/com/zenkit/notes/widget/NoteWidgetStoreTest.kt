package com.zenkit.notes.widget

import com.zenkit.notes.testutil.FakeContext
import com.zenkit.notes.testutil.FakeSharedPreferences
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class NoteWidgetStoreTest {
    private val prefs = FakeSharedPreferences()
    private val store = NoteWidgetStore(FakeContext(prefs, File("build/tmp")))

    @Test
    fun `missing widget id loads defaults`() {
        assertEquals(NoteWidgetConfig(), store.load(1))
    }

    @Test
    fun `saved configuration is kept per widget id`() {
        val first = NoteWidgetConfig(
            mode = NoteWidgetMode.SINGLE,
            noteId = 7L,
            sort = NoteWidgetSort.TITLE,
            transparent = true,
            fontSize = NoteWidgetFontSize.LARGE,
        )
        val second = NoteWidgetConfig(fontSize = NoteWidgetFontSize.SMALL)

        store.save(1, first)
        store.save(2, second)

        assertEquals(first, store.load(1))
        assertEquals(second, store.load(2))
        assertEquals(2, prefs.values.size)
    }

    @Test
    fun `remove deletes only the requested widget entries`() {
        store.save(1, NoteWidgetConfig(transparent = true))
        store.save(2, NoteWidgetConfig(fontSize = NoteWidgetFontSize.LARGE))

        store.remove(intArrayOf(1))

        assertEquals(NoteWidgetConfig(), store.load(1))
        assertEquals(NoteWidgetFontSize.LARGE, store.load(2).fontSize)
    }

    @Test
    fun `corrupt preference falls back to defaults`() {
        prefs.edit().putString("widget_3", "not-a-valid-payload").apply()

        assertEquals(NoteWidgetConfig(), store.load(3))
    }
}
