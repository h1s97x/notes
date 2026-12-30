package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TagEditorTest {
    @Test
    fun `cleanTag normalizes the first parsed tag`() {
        assertEquals("工作", TagEditor.cleanTag(" #工作 生活 "))
        assertEquals("Work", TagEditor.cleanTag("Work"))
        assertEquals("一二三四五六七八九十甲乙", TagEditor.cleanTag("一二三四五六七八九十甲乙丙丁"))
        assertNull(TagEditor.cleanTag("  "))
        assertNull(TagEditor.cleanTag("# , 　"))
    }

    @Test
    fun `rename replaces matching tags ignoring case and spelling`() {
        assertEquals(
            listOf("编程", "学习"),
            TagEditor.rename(listOf("Work", "学习"), "work", "编程"),
        )
        // Renaming only casing keeps the new spelling.
        assertEquals(listOf("work"), TagEditor.rename(listOf("Work"), "Work", "work"))
        // The new spelling wins when the target already exists.
        assertEquals(listOf("WORK"), TagEditor.rename(listOf("Work", "work"), "work", "WORK"))
        assertEquals(listOf("编程", "生活"), TagEditor.rename(listOf("工作", "生活"), "工作", " 编程 "))
    }

    @Test
    fun `rename merges into an existing target without duplicates`() {
        assertEquals(
            listOf("工作", "生活"),
            TagEditor.rename(listOf("Work", "生活", "工作"), "work", "工作"),
        )
        assertEquals(
            listOf("B", "AB"),
            TagEditor.rename(listOf("a", "B", "AB"), "a", "B"),
        )
    }

    @Test
    fun `rename rejects invalid inputs and unknown sources`() {
        assertNull(TagEditor.rename(listOf("Work"), "   ", "生活"))
        assertNull(TagEditor.rename(listOf("Work"), "Work", " ## "))
        assertNull(TagEditor.rename(listOf("Work"), "生活", "灵感"))
        assertNull(TagEditor.rename(emptyList(), "Work", "生活"))
    }

    @Test
    fun `rename keeps the tag limit`() {
        val full = listOf("一", "二", "三", "四", "五", "六", "七", "八")
        assertEquals(
            listOf("九", "二", "三", "四", "五", "六", "七", "八"),
            TagEditor.rename(full, "一", "九"),
        )
    }

    @Test
    fun `remove drops the matching tag ignoring case`() {
        assertEquals(
            listOf("学习"),
            TagEditor.remove(listOf("Work", "学习", "WORK"), "work"),
        )
        assertEquals(emptyList(), TagEditor.remove(listOf("只有这一个"), "只有这一个"))
        assertNull(TagEditor.remove(listOf("Work"), "不存在"))
        assertNull(TagEditor.remove(listOf("Work"), "  "))
        assertNull(TagEditor.remove(emptyList(), "Work"))
    }
}
