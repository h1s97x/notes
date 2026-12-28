package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NoteDraftPolicyTest {
    @Test
    fun `draft is blank only when no user content exists`() {
        assertTrue(NoteDraftPolicy.isBlankDraft("  ", "\n", emptyList()))
        assertFalse(NoteDraftPolicy.isBlankDraft("标题", "", emptyList()))
        assertFalse(NoteDraftPolicy.isBlankDraft("", "正文", emptyList()))
        assertFalse(NoteDraftPolicy.isBlankDraft("", "", listOf("标签")))
    }

    @Test
    fun `title is trimmed for storage and length is capped`() {
        assertEquals("标题", NoteDraftPolicy.titleForSave("  标题 "))
        assertEquals(120, NoteDraftPolicy.limitTitle("字".repeat(200)).length)
    }

    @Test
    fun `content length is capped by code points`() {
        val limited = NoteDraftPolicy.limitContent("😀".repeat(NoteDraftPolicy.MAX_CONTENT_LENGTH + 5))

        assertEquals(NoteDraftPolicy.MAX_CONTENT_LENGTH, limited.codePointCount(0, limited.length))
    }
}
