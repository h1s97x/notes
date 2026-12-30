package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchHistoryTest {
    @Test
    fun `record trims normalizes dedupes ignoring case and keeps newest first`() {
        assertEquals(listOf("Kotlin"), SearchHistory.record(emptyList(), "  Kotlin  "))
        assertEquals(listOf("kotlin", "笔记"), SearchHistory.record(listOf("Kotlin", "笔记"), "kotlin"))
        assertEquals(listOf("新 词"), SearchHistory.record(emptyList(), "新\n词"))
        assertEquals(listOf("a", "b"), SearchHistory.record(listOf("a", "b"), "   "))
    }

    @Test
    fun `record caps the list at the maximum size`() {
        var history = emptyList<String>()
        for (i in 1..10) history = SearchHistory.record(history, "查询$i")

        assertEquals(SearchHistory.MAX_ITEMS, history.size)
        assertEquals("查询10", history.first())
        assertEquals("查询3", history.last())
    }

    @Test
    fun `remove ignores case and blanks`() {
        val history = listOf("Kotlin", "笔记", "Travel")

        assertEquals(listOf("笔记", "Travel"), SearchHistory.remove(history, "kotlin"))
        assertEquals(history, SearchHistory.remove(history, "   "))
        assertEquals(history, SearchHistory.remove(history, "不存在"))
    }

    @Test
    fun `decode tolerates malformed data and sanitizes entries`() {
        assertTrue(SearchHistory.decode(null).isEmpty())
        assertTrue(SearchHistory.decode("").isEmpty())
        assertTrue(SearchHistory.decode("{oops").isEmpty())
        assertTrue(SearchHistory.decode("{}").isEmpty())
        assertEquals(
            listOf("a", "b"),
            SearchHistory.decode("[1, null, \"  \", \"a\", \"A\", \"b\"]"),
        )
        val many = (1..12).joinToString(",", "[", "]") { "\"q$it\"" }
        assertEquals(SearchHistory.MAX_ITEMS, SearchHistory.decode(many).size)
        assertEquals(listOf("line1 line2"), SearchHistory.decode("[\" line1\\nline2 \"]"))
    }

    @Test
    fun `encode round trips cleaned history`() {
        val items = listOf(" Kotlin ", "笔记", "kotlin", "", "Travel")

        val encoded = SearchHistory.encode(items)

        assertEquals(listOf("Kotlin", "笔记", "Travel"), SearchHistory.decode(encoded))
        assertEquals("[]", SearchHistory.encode(emptyList()))
    }
}
