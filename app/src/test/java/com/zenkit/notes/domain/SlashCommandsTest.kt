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

    @Test
    fun `record drops unknown entries and handles an empty history`() {
        assertEquals(listOf("IMAGE"), SlashCommands.record(emptyList(), SlashCommand.IMAGE))
        assertEquals(
            listOf("HEADING1", "TODO"),
            SlashCommands.record(
                listOf("UNKNOWN", "table", "HEADING1", "HEADING1", "TODO", "HEADING1"),
                SlashCommand.HEADING1,
            ),
        )
    }

    @Test
    fun `menu fills missing slots from defaults without duplicates`() {
        val (recent, rest) = SlashCommands.menu(listOf("TABLE", "UNKNOWN", "table"))

        assertEquals(
            listOf(SlashCommand.TABLE, SlashCommand.HEADING1, SlashCommand.HEADING2, SlashCommand.TODO),
            recent,
        )
        assertEquals(SlashCommand.all.size, recent.size + rest.size)
        assertEquals(SlashCommand.all.toSet(), (recent + rest).toSet())
        assertTrue(rest.none { it in recent })
        assertTrue(SlashCommand.IMAGE in rest)
    }

    @Test
    fun `fromName is case sensitive and every command is listed once`() {
        assertEquals(SlashCommand.TODO, SlashCommand.fromName("TODO"))
        assertEquals(null, SlashCommand.fromName("todo"))
        assertEquals(null, SlashCommand.fromName(" TODO"))
        assertEquals(null, SlashCommand.fromName(""))
        assertEquals(SlashCommand.entries.size, SlashCommand.all.size)
        assertEquals(SlashCommand.entries.toSet(), SlashCommand.all.toSet())
    }

    @Test
    fun `menu caps stored recent at four and falls back to defaults when all names are invalid`() {
        val (recent, rest) = SlashCommands.menu(listOf("CODE", "QUOTE", "TABLE", "DIVIDER", "IMAGE"))
        assertEquals(
            listOf(SlashCommand.CODE, SlashCommand.QUOTE, SlashCommand.TABLE, SlashCommand.DIVIDER),
            recent,
        )
        assertTrue(SlashCommand.IMAGE in rest)
        assertEquals(SlashCommand.all.size, recent.size + rest.size)

        val (fallback, fallbackRest) = SlashCommands.menu(listOf("table", "unknown", ""))
        assertEquals(SlashCommand.defaultRecent, fallback)
        assertEquals(SlashCommand.all.size, fallback.size + fallbackRest.size)

        val (deduped, _) = SlashCommands.menu(listOf("TODO", "TODO", "IMAGE"))
        assertEquals(
            listOf(SlashCommand.TODO, SlashCommand.IMAGE, SlashCommand.HEADING1, SlashCommand.HEADING2),
            deduped,
        )
    }

    @Test
    fun `record keeps the four most recent unique commands`() {
        val recorded = SlashCommands.record(
            listOf("HEADING1", "HEADING2", "HEADING3", "TODO", "IMAGE"),
            SlashCommand.CODE,
        )
        assertEquals(listOf("CODE", "HEADING1", "HEADING2", "HEADING3"), recorded)
    }
}
