package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LibraryRulesTest {
    @Test
    fun `clean trims line breaks and caps length`() {
        assertEquals("工作", LibraryRules.clean("  工作  "))
        assertEquals("a b", LibraryRules.clean("a\r\nb"))
        assertEquals(24, LibraryRules.clean("一二三四五六七八九十".repeat(4)).length)
        assertTrue(LibraryRules.isValid(" 生活 "))
        assertFalse(LibraryRules.isValid("   "))
        assertFalse(LibraryRules.isValid("\n"))
    }

    @Test
    fun `clean truncates by code points and trims trailing spaces left by the cap`() {
        val emoji = LibraryRules.clean("😀".repeat(30))

        assertEquals(24, emoji.codePointCount(0, emoji.length))
        assertEquals("😀".repeat(24), emoji)
        assertEquals("a".repeat(23), LibraryRules.clean("a".repeat(23) + "  b"))
        // Names whose first 24 units end in a space keep no trailing whitespace.
        assertEquals("工作", LibraryRules.clean("  工作  "))
    }

    @Test
    fun `duplicate detection ignores case and the library being renamed`() {
        val libraries = listOf(
            Library(id = 1, name = "Work"),
            Library(id = 2, name = "生活"),
        )
        assertTrue(LibraryRules.isDuplicate("work", libraries))
        assertTrue(LibraryRules.isDuplicate(" 生活 ", libraries))
        assertFalse(LibraryRules.isDuplicate("读书", libraries))
        assertFalse(LibraryRules.isDuplicate("Work", libraries, excludeId = 1))
        assertFalse(LibraryRules.isDuplicate("   ", libraries))
    }

    @Test
    fun `findByName matches after cleaning and ignores case`() {
        val libraries = listOf(
            Library(id = 1, name = "Work"),
            Library(id = 2, name = "生活"),
        )
        assertEquals(1L, LibraryRules.findByName(" work ", libraries)?.id)
        assertEquals(2L, LibraryRules.findByName("生活", libraries)?.id)
        assertEquals(null, LibraryRules.findByName("读书", libraries))
        assertEquals(null, LibraryRules.findByName("   ", libraries))
    }
}
