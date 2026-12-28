package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NoteSearchTest {
    private val notes = listOf(
        Note(id = 1, title = "周末采购", content = "牛奶、鸡蛋和 Coffee", tags = listOf("生活", "清单"), updatedAt = 300),
        Note(id = 2, title = "工作周报", content = "整理本周项目进度", tags = listOf("工作"), updatedAt = 200),
        Note(id = 3, title = "", content = "记得给妈妈打电话", tags = listOf("家人"), updatedAt = 100),
    )

    @Test
    fun `blank query returns everything`() {
        assertEquals(notes, NoteSearch.filter(notes, "   ", null))
    }

    @Test
    fun `search matches title content and tags ignoring case`() {
        assertEquals(listOf(1L), NoteSearch.filter(notes, "coffee", null).map { it.id })
        assertEquals(listOf(2L), NoteSearch.filter(notes, "周报", null).map { it.id })
        assertEquals(listOf(3L), NoteSearch.filter(notes, "家人", null).map { it.id })
    }

    @Test
    fun `multiple keywords must all match`() {
        assertEquals(listOf(1L), NoteSearch.filter(notes, "周末 牛奶", null).map { it.id })
        assertTrue(NoteSearch.filter(notes, "周末 周报", null).isEmpty())
    }

    @Test
    fun `leading hash and full width spaces are tolerated`() {
        val result = NoteSearch.filter(notes, "　#工作　周报 ", null)

        assertEquals(listOf(2L), result.map { it.id })
    }

    @Test
    fun `tag filter combines with keyword and ignores case`() {
        assertEquals(listOf(1L), NoteSearch.filter(notes, "牛奶", "清单").map { it.id })
        assertEquals(listOf(1L), NoteSearch.filter(notes, "", "清单").map { it.id })
        assertTrue(NoteSearch.filter(notes, "周报", "生活").isEmpty())
    }

    @Test
    fun `tokenize deduplicates repeated terms`() {
        assertEquals(listOf("工作", "周报"), NoteSearch.tokenize("#工作 工作 周报"))
    }
}
