package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class NoteSorterTest {
    @Test
    fun `pinned notes come first then newest updated then newest id`() {
        val notes = listOf(
            Note(id = 1, updatedAt = 500, pinned = false),
            Note(id = 2, updatedAt = 100, pinned = true),
            Note(id = 3, updatedAt = 900, pinned = false),
            Note(id = 4, updatedAt = 100, pinned = true),
            Note(id = 5, updatedAt = 900, pinned = false),
        )

        assertEquals(listOf(4L, 2L, 5L, 3L, 1L), NoteSorter.sorted(notes).map { it.id })
    }

    @Test
    fun `created sort keeps pinned first and orders by creation time`() {
        val notes = listOf(
            Note(id = 1, createdAt = 300, updatedAt = 900, pinned = false),
            Note(id = 2, createdAt = 100, updatedAt = 100, pinned = true),
            Note(id = 3, createdAt = 500, updatedAt = 500, pinned = false),
            Note(id = 4, createdAt = 400, updatedAt = 800, pinned = true),
        )

        assertEquals(
            listOf(4L, 2L, 3L, 1L),
            NoteSorter.sorted(notes, NoteSort.CREATED).map { it.id },
        )
    }

    @Test
    fun `title sort is alphabetical with blanks last and pinned first`() {
        val notes = listOf(
            Note(id = 1, title = "banana"),
            Note(id = 2, title = "Apple", pinned = true),
            Note(id = 3, title = ""),
            Note(id = 4, title = "apple"),
            Note(id = 5, title = "Cherry"),
        )

        assertEquals(
            listOf(2L, 4L, 1L, 5L, 3L),
            NoteSorter.sorted(notes, NoteSort.TITLE).map { it.id },
        )
    }
}
