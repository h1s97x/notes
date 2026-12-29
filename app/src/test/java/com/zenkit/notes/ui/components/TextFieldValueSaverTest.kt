package com.zenkit.notes.ui.components

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals

class TextFieldValueSaverTest {
    private val scope = object : SaverScope {
        override fun canBeSaved(value: Any): Boolean = true
    }

    private fun roundTrip(original: TextFieldValue): Pair<List<Any>?, TextFieldValue?> {
        val saved = with(TextFieldValueSaver) { with(scope) { save(original) } } as List<Any>?
        val restored = saved?.let { TextFieldValueSaver.restore(it) }
        return saved to restored
    }

    @Test
    fun `round trips text and selection through save and restore`() {
        val original = TextFieldValue(text = "工作 Notes 😀", selection = TextRange(2, 7))

        val (saved, restored) = roundTrip(original)

        assertEquals(listOf("工作 Notes 😀", 2, 7), saved)
        assertEquals(original, restored)
    }

    @Test
    fun `restores a collapsed cursor at the end of empty text`() {
        val original = TextFieldValue(text = "", selection = TextRange(0))

        val (saved, restored) = roundTrip(original)

        assertEquals(listOf("", 0, 0), saved)
        assertEquals(original, restored)
    }
}
