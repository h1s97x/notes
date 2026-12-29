package com.zenkit.notes.ui.components

import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** Keeps a text field's text, cursor and selection across configuration changes. */
val TextFieldValueSaver = listSaver<TextFieldValue, Any>(
    save = { listOf<Any>(it.text, it.selection.start, it.selection.end) },
    restore = { TextFieldValue(it[0] as String, TextRange(it[1] as Int, it[2] as Int)) },
)
