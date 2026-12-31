package com.zenkit.notes.widget

import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.Note
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NoteWidgetConfigTest {
    @Test
    fun `defaults survive encode and decode`() {
        val config = NoteWidgetConfig()

        assertEquals(config, NoteWidgetConfigCodec.decode(NoteWidgetConfigCodec.encode(config)))
        assertEquals(config, NoteWidgetConfigCodec.decode(null))
        assertEquals(config, NoteWidgetConfigCodec.decode(""))
    }

    @Test
    fun `every supported option survives a round trip`() {
        val config = NoteWidgetConfig(
            mode = NoteWidgetMode.SINGLE,
            noteId = 42L,
            sort = NoteWidgetSort.TITLE,
            transparent = true,
            fontSize = NoteWidgetFontSize.LARGE,
        )

        val raw = NoteWidgetConfigCodec.encode(config)

        assertEquals("1|SINGLE|42|TITLE|1|LARGE", raw)
        assertEquals(config, NoteWidgetConfigCodec.decode(raw))
    }

    @Test
    fun `malformed or unknown payloads fall back to defaults`() {
        listOf(
            "garbage",
            "1|RECENT|-1|UPDATED|1",
            "1|RECENT|-1|UPDATED|1|STANDARD|extra",
            "2|RECENT|-1|UPDATED|1|STANDARD",
            "1|BOGUS|-1|UPDATED|1|STANDARD",
            "1|RECENT|-1|BOGUS|1|STANDARD",
            "1|RECENT|-1|UPDATED|yes|STANDARD",
            "1|RECENT|-1|UPDATED|1|BOGUS",
        ).forEach { raw ->
            assertEquals(NoteWidgetConfig(), NoteWidgetConfigCodec.decode(raw), raw)
        }
    }

    @Test
    fun `single mode without a usable note falls back to recent`() {
        assertEquals(
            NoteWidgetConfig(),
            NoteWidgetConfigCodec.decode("1|SINGLE|-1|UPDATED|0|STANDARD"),
        )
        assertEquals(
            NoteWidgetConfig(),
            NoteWidgetConfigCodec.decode("1|SINGLE|abc|UPDATED|0|STANDARD"),
        )
        assertEquals(
            NoteWidgetConfig(mode = NoteWidgetMode.RECENT, noteId = null, transparent = true),
            NoteWidgetContent.normalize(
                NoteWidgetConfig(mode = NoteWidgetMode.SINGLE, noteId = null, transparent = true),
            ),
        )
    }

    @Test
    fun `recent rows hide archived and trashed notes and apply each sort`() {
        val notes = listOf(
            note(id = 1, title = "Zebra", updatedAt = 300, createdAt = 100),
            note(id = 2, title = "Apple", updatedAt = 200, createdAt = 400, pinned = true),
            note(id = 3, title = "Middle", updatedAt = 500, createdAt = 300),
            note(id = 4, title = "Trashed", updatedAt = 900, deletedAt = 1L),
            note(id = 5, title = "Archived", updatedAt = 900, archivedAt = 1L),
        )

        assertEquals(
            listOf(2L, 3L, 1L),
            NoteWidgetContent.recentRows(NoteWidgetConfig(sort = NoteWidgetSort.UPDATED), notes).map { it.noteId },
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            NoteWidgetContent.recentRows(NoteWidgetConfig(sort = NoteWidgetSort.CREATED), notes).map { it.noteId },
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            NoteWidgetContent.recentRows(NoteWidgetConfig(sort = NoteWidgetSort.TITLE), notes).map { it.noteId },
        )
    }

    @Test
    fun `recent rows are capped at the widget row limit`() {
        val notes = (1L..8L).map { note(id = it, title = "Note $it", updatedAt = it) }
        val config = NoteWidgetConfig()

        assertEquals(
            listOf(8L, 7L, 6L, 5L, 4L),
            NoteWidgetContent.recentRows(config, notes).map { it.noteId },
        )
        assertEquals(2, NoteWidgetContent.recentRows(config, notes, limit = 2).size)
        assertTrue(NoteWidgetContent.recentRows(config, notes, limit = 0).isEmpty())
    }

    @Test
    fun `single note returns only the selected active note`() {
        val notes = listOf(
            note(id = 1, title = "Active"),
            note(id = 2, title = "Trashed", deletedAt = 10L),
            note(id = 3, title = "Archived", archivedAt = 10L),
        )
        val config = NoteWidgetConfig(mode = NoteWidgetMode.SINGLE, noteId = 1L)

        assertEquals(1L, NoteWidgetContent.singleNote(config, notes)?.id)
        assertNull(NoteWidgetContent.singleNote(config.copy(noteId = 2L), notes))
        assertNull(NoteWidgetContent.singleNote(config.copy(noteId = 3L), notes))
        assertNull(NoteWidgetContent.singleNote(config.copy(noteId = 99L), notes))
        assertNull(NoteWidgetContent.singleNote(NoteWidgetConfig(), notes))
        assertTrue(NoteWidgetContent.recentRows(config, notes).isEmpty())
    }

    @Test
    fun `row falls back to the first body line and builds a preview`() {
        val note = Note(
            id = 7L,
            title = "",
            blocks = listOf(Block(id = 1L, text = "第一行标题\n第二行正文")),
            updatedAt = 123L,
        )

        val row = NoteWidgetContent.rowFor(note)

        assertEquals("第一行标题", row.title)
        assertEquals("第二行正文", row.preview)
        assertEquals(123L, row.updatedAt)
    }

    @Test
    fun `row limit follows widget height and clamps between one and five`() {
        assertEquals(5, NoteWidgetContent.rowLimit(0))
        assertEquals(5, NoteWidgetContent.rowLimit(-10))
        assertEquals(1, NoteWidgetContent.rowLimit(60))
        assertEquals(2, NoteWidgetContent.rowLimit(140))
        assertEquals(5, NoteWidgetContent.rowLimit(1000))
    }

    private fun note(
        id: Long,
        title: String = "",
        updatedAt: Long = 0L,
        createdAt: Long = 0L,
        pinned: Boolean = false,
        deletedAt: Long? = null,
        archivedAt: Long? = null,
    ): Note = Note(
        id = id,
        title = title,
        updatedAt = updatedAt,
        createdAt = createdAt,
        pinned = pinned,
        deletedAt = deletedAt,
        archivedAt = archivedAt,
    )
}
