package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NoteFtsTest {
    private fun note(title: String, body: String = "", tags: List<String> = emptyList()) = Note(
        id = 1L,
        title = title,
        blocks = listOf(Block(id = 10L, text = body)),
        tags = tags,
    )

    @Test
    fun `ascii words are indexed lowercase and queried by prefix`() {
        val sample = note("Kotlin Notes", "Learn Coroutines")
        assertTrue(NoteFts.matches(sample, "kotlin"))
        assertTrue(NoteFts.matches(sample, "KOT"))
        assertTrue(NoteFts.matches(sample, "coro"))
        assertFalse(NoteFts.matches(sample, "otlin"))
        assertEquals("kot*", NoteFts.matchExpression("kot"))
        assertEquals("kot* cor*", NoteFts.matchExpression("kot cor"))
    }

    @Test
    fun `multiple keywords are combined with implicit and`() {
        val sample = note("Alpha Beta", "gamma delta")
        assertTrue(NoteFts.matches(sample, "alpha gamma"))
        assertTrue(NoteFts.matches(sample, " alp\tgamma "))
        assertFalse(NoteFts.matches(sample, "alpha epsilon"))
    }

    @Test
    fun `cjk text matches by unigram and contiguous bigrams`() {
        val sample = note("中文搜索测试", "记录生活")
        assertTrue(NoteFts.matches(sample, "中"))
        assertTrue(NoteFts.matches(sample, "中文"))
        assertTrue(NoteFts.matches(sample, "文搜"))
        assertTrue(NoteFts.matches(sample, "中文搜索"))
        assertTrue(NoteFts.matches(sample, "生活"))
        assertFalse(NoteFts.matches(sample, "文中"))
        assertFalse(NoteFts.matches(sample, "搜中"))
        // Non-adjacent characters are not contiguous, so no bigram spans them.
        assertFalse(NoteFts.matches(sample, "中测"))
    }

    @Test
    fun `cjk queries require every bigram so the match stays contiguous`() {
        val sample = note("生活", "中文搜索")
        assertEquals("中文 文搜 搜索", NoteFts.matchExpression("中文搜索"))
        assertTrue(NoteFts.matches(sample, "中文搜索"))
        assertFalse(NoteFts.matches(sample, "中文测"))
    }

    @Test
    fun `tags are searchable as text and exactly with a hash prefix`() {
        val sample = note("Weekly plan", "finish report", tags = listOf("Study", "工作"))
        assertTrue(NoteFts.matches(sample, "study"))
        assertTrue(NoteFts.matches(sample, "stu"))
        assertTrue(NoteFts.matches(sample, "#study"))
        assertTrue(NoteFts.matches(sample, "#STUDY"))
        assertTrue(NoteFts.matches(sample, "#工作"))
        assertFalse(NoteFts.matches(sample, "#stu"))
        assertFalse(NoteFts.matches(sample, "#work"))
        assertFalse(NoteFts.matches(sample, "#学"))
    }

    @Test
    fun `hash prefixed query ignores empty tags and keeps old behaviour`() {
        val sample = note("Hello")
        assertNull(NoteFts.matchExpression("   "))
        assertNull(NoteFts.matchExpression("#"))
        assertNull(NoteFts.matchExpression("# #"))
        assertTrue(NoteFts.matches(sample, ""))
        assertTrue(NoteFts.matches(sample, "#"))
        assertEquals(NoteFts.matchExpression("#   "), null)
    }

    @Test
    fun `unknown characters and emoji become stable hex tokens`() {
        val sample = note("心情 😀!", "标点：中文")
        assertTrue(NoteFts.matches(sample, "😀"))
        assertFalse(NoteFts.matches(sample, "😁"))
        assertTrue(NoteFts.matches(sample, "!"))
        assertTrue(NoteFts.matches(sample, "："))
        assertEquals("u01f600", NoteFts.matchExpression("😀"))
        val emoji = "😀"
        assertTrue(emoji.codePointCount(0, emoji.length) == 1)
    }

    @Test
    fun `index tokens are deduplicated and stable`() {
        val tokens = NoteFts.indexTokens("Hello hello", "HELLO world", listOf("Work"))
        val parts = tokens.split(' ')
        assertEquals(parts.size, parts.toSet().size)
        assertTrue("hello" in parts)
        assertTrue("world" in parts)
        assertTrue("work" in parts)
        assertTrue(parts.any { it.startsWith("tag") })
    }

    @Test
    fun `matchExpression skips whitespace and joins atoms with spaces`() {
        assertEquals("hello* u01f600", NoteFts.matchExpression("  hello   😀  "))
        assertTrue(NoteFts.matchesTokens(setOf("hello", "world"), listOf("hell*", "wor*")))
        assertFalse(NoteFts.matchesTokens(setOf("hello"), listOf("hell*", "wor*")))
        assertFalse(NoteFts.matchesTokens(emptySet(), listOf("hell*")))
    }

    @Test
    fun `table cell text is indexed through searchableText`() {
        val table = Block(
            id = 2L,
            type = BlockType.TABLE,
            table = TableData(rows = listOf(listOf("单元格内容", "second"))),
        )
        val sample = Note(id = 5L, title = "", blocks = listOf(table))
        assertTrue(NoteFts.matches(sample, "单元格"))
        assertTrue(NoteFts.matches(sample, "second"))
    }
}
