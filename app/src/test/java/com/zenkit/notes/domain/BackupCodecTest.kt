package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupCodecTest {
    @Test
    fun `backup round trips notes libraries and trash`() {
        val libraries = listOf(Library(id = 3, name = "工作", createdAt = 100))
        val notes = listOf(
            Note(
                id = 9,
                title = "周报",
                blocks = listOf(
                    Block(id = 1, type = BlockType.HEADING1, text = "本周"),
                    Block(id = 2, type = BlockType.TODO, text = "完成", checked = true, ranges = listOf(InlineRange(0, 2, bold = true))),
                ),
                pinned = true,
                tags = listOf("工作", "周报"),
                libraryId = 3,
                createdAt = 1000,
                updatedAt = 2000,
            ),
            Note(
                id = 10,
                title = "旧笔记",
                blocks = listOf(Block(id = 1, text = "内容")),
                createdAt = 500,
                updatedAt = 600,
                deletedAt = 700,
            ),
        )

        val encoded = BackupCodec.encode(libraries, notes, exportedAt = 9999)
        val decoded = BackupCodec.decode(encoded)

        assertTrue(decoded != null)
        assertEquals(libraries, decoded.libraries)
        assertEquals(2, decoded.notes.size)
        val first = decoded.notes[0]
        assertEquals("周报", first.title)
        assertEquals(true, first.pinned)
        assertEquals(listOf("工作", "周报"), first.tags)
        assertEquals(3L, first.libraryId)
        assertEquals(BlockType.TODO, first.blocks[1].type)
        assertEquals(true, first.blocks[1].checked)
        assertEquals(listOf(InlineRange(0, 2, bold = true)), first.blocks[1].ranges)
        assertEquals(700L, decoded.notes[1].deletedAt)
        assertNull(decoded.notes[1].libraryId)
    }

    @Test
    fun `invalid or foreign backups are rejected`() {
        assertNull(BackupCodec.decode("not json"))
        assertNull(BackupCodec.decode("{\"app\":\"other\"}"))
        assertTrue(BackupCodec.decode("{\"app\":\"zenkit-notes\",\"notes\":[]}")?.notes?.isEmpty() == true)
        assertTrue(MiniJson.parseObject("{\"a\":\"\\u4f60\\u597d\\n\",\"b\":[1,2.5,true,null]}") != null)
    }
}
