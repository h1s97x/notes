package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArchiveFilterTest {
    private fun archived(
        id: Long,
        title: String,
        body: String = "",
        tags: List<String> = emptyList(),
        updatedAt: Long = id,
        archivedAt: Long = id,
    ) = Note(
        id = id,
        title = title,
        blocks = listOf(Block(id = id * 10, text = body)),
        tags = tags,
        createdAt = 1L,
        updatedAt = updatedAt,
        archivedAt = archivedAt,
    )

    private val sample = listOf(
        archived(1, "Kotlin 指南", "协程与 Flow", listOf("work"), updatedAt = 300, archivedAt = 100),
        archived(2, "购物清单", "牛奶和面包", listOf("home"), updatedAt = 100, archivedAt = 300),
        archived(3, "Alpha", "kotlin notes", listOf("Study"), updatedAt = 200, archivedAt = 200),
    )

    @Test
    fun `default order is newest archive first`() {
        assertEquals(listOf(2L, 3L, 1L), ArchiveFilter.filter(sample).map { it.id })
    }

    @Test
    fun `sort by updated time and title with blank titles last`() {
        assertEquals(
            listOf(1L, 3L, 2L),
            ArchiveFilter.filter(sample, sort = ArchiveSort.UPDATED).map { it.id },
        )
        val withBlank = sample + archived(4, "", updatedAt = 999, archivedAt = 999)
        assertEquals(
            listOf(3L, 1L, 2L, 4L),
            ArchiveFilter.filter(withBlank, sort = ArchiveSort.TITLE).map { it.id },
        )
    }

    @Test
    fun `search matches title body tags and hash tags`() {
        assertEquals(listOf(3L, 1L), ArchiveFilter.filter(sample, query = "kotlin").map { it.id })
        assertEquals(listOf(1L), ArchiveFilter.filter(sample, query = "协程").map { it.id })
        assertEquals(listOf(1L), ArchiveFilter.filter(sample, query = "#work").map { it.id })
        assertEquals(listOf(3L), ArchiveFilter.filter(sample, query = "#study").map { it.id })
        assertTrue(ArchiveFilter.filter(sample, query = "missing").isEmpty())
        assertEquals(3, ArchiveFilter.filter(sample, query = "  ").size)
    }

    @Test
    fun `time filter keeps notes updated at or after the boundary`() {
        assertEquals(listOf(3L, 1L), ArchiveFilter.filter(sample, sinceMillis = 200).map { it.id })
        assertTrue(ArchiveFilter.filter(sample, sinceMillis = 301).isEmpty())
        assertEquals(3, ArchiveFilter.filter(sample, sinceMillis = null).size)
    }

    @Test
    fun `filters combine and empty input stays empty`() {
        assertEquals(
            listOf(1L),
            ArchiveFilter.filter(sample, query = "kotlin", sinceMillis = 250, sort = ArchiveSort.UPDATED)
                .map { it.id },
        )
        assertTrue(ArchiveFilter.filter(emptyList(), query = "kotlin").isEmpty())
    }
}
