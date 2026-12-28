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
}
