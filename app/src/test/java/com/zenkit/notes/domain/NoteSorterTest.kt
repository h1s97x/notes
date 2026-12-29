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

    @Test
    fun `title sort uses untitled body text and breaks ties by updated time then id`() {
        val notes = listOf(
            Note(id = 1, title = "", blocks = BlockCodec.fromLegacyContent("Zebra 笔记"), updatedAt = 100),
            Note(id = 2, title = "", blocks = BlockCodec.fromLegacyContent("   "), updatedAt = 500),
            Note(id = 3, title = "zebra 标题", updatedAt = 300),
            Note(id = 4, title = "ZEBRA", updatedAt = 400),
            Note(id = 5, title = "Alpha", updatedAt = 100),
            Note(id = 6, title = "Zebra", updatedAt = 400),
        )

        // Untitled notes sort by their first body line; only truly blank notes go last.
        assertEquals(
            listOf(5L, 6L, 4L, 3L, 1L, 2L),
            NoteSorter.sorted(notes, NoteSort.TITLE).map { it.id },
        )
    }

    @Test
    fun `pinned blank titled note still sorts before unpinned titles`() {
        val notes = listOf(
            Note(id = 1, title = "Alpha"),
            Note(id = 2, title = ""),
            Note(id = 3, title = "Zulu", pinned = true),
        )

        assertEquals(
            listOf(3L, 1L, 2L),
            NoteSorter.sorted(notes, NoteSort.TITLE).map { it.id },
        )
    }
}
