package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SlashCommandsTest {
    @Test
    fun `empty recent falls back to defaults and rest excludes recent`() {
        val (recent, rest) = SlashCommands.menu(emptyList())

        assertEquals(listOf(SlashCommand.HEADING1, SlashCommand.HEADING2, SlashCommand.TODO, SlashCommand.IMAGE), recent)
        assertTrue(rest.none { it in recent })
        assertTrue(rest.containsAll(listOf(SlashCommand.TABLE, SlashCommand.DIVIDER, SlashCommand.HIGHLIGHT, SlashCommand.CODE)))
    }

    @Test
    fun `record moves command to front deduplicates and caps size`() {
        val recorded = SlashCommands.record(listOf("TABLE", "HEADING1"), SlashCommand.CODE)
        assertEquals(listOf("CODE", "TABLE", "HEADING1"), recorded)

        val again = SlashCommands.record(recorded, SlashCommand.TABLE)
        assertEquals(listOf("TABLE", "CODE", "HEADING1"), again)

        val capped = SlashCommands.record(listOf("A", "B", "TABLE", "CODE", "TODO"), SlashCommand.IMAGE)
        assertEquals(4, capped.size)
        assertEquals("IMAGE", capped.first())
        assertTrue(capped.none { it == "A" || it == "B" })
    }

    @Test
    fun `menu uses stored recent first`() {
        val (recent, rest) = SlashCommands.menu(listOf("TABLE", "UNKNOWN", "CODE"))

        assertEquals(listOf(SlashCommand.TABLE, SlashCommand.CODE, SlashCommand.HEADING1, SlashCommand.HEADING2), recent)
        assertTrue(rest.none { it in recent })
    }
}
