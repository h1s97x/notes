package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class TextUtilTest {
    @Test
    fun `collapseWhitespace folds ascii and ideographic whitespace`() {
        assertEquals("a b c", TextUtil.collapseWhitespace("  a\t\n b　　c  "))
        assertEquals("", TextUtil.collapseWhitespace(" \n\t　 "))
        assertEquals("中文", TextUtil.collapseWhitespace("中文"))
    }

    @Test
    fun `takeCodePoints never splits surrogate pairs`() {
        assertEquals("", TextUtil.takeCodePoints("😀😀", 0))
        assertEquals("", TextUtil.takeCodePoints("😀😀", -3))
        assertEquals("😀", TextUtil.takeCodePoints("😀😀", 1))
        assertEquals("😀😀", TextUtil.takeCodePoints("😀😀", 2))
        assertEquals("ab", TextUtil.takeCodePoints("ab", 5))
    }

    @Test
    fun `truncate adds ellipsis only when text is too long`() {
        assertEquals("abc", TextUtil.truncate("abc", 3))
        assertEquals("", TextUtil.truncate("abc", 0))
        assertEquals("a…", TextUtil.truncate("abc", 1))
        assertEquals("😀😀…", TextUtil.truncate("😀😀😀", 2))
    }

    @Test
    fun `truncate trims trailing spaces before the ellipsis`() {
        assertEquals("ab…", TextUtil.truncate("ab cde", 3))
    }

    @Test
    fun `truncate returns empty for non positive limits and keeps short text`() {
        assertEquals("", TextUtil.truncate("abc", -5))
        assertEquals("", TextUtil.truncate("", 10))
        assertEquals("a b", TextUtil.truncate("a b", 3))
        assertEquals("a b…", TextUtil.truncate("a b cd", 3))
    }

    @Test
    fun `collapseWhitespace handles carriage returns and tabs`() {
        assertEquals("", TextUtil.collapseWhitespace("\r\n\t"))
        assertEquals("a b", TextUtil.collapseWhitespace("a\r\nb"))
    }
}
