package com.zenkit.notes.data

import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.BlockType
import com.zenkit.notes.domain.Note
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NoteEntityTest {
    @Test
    fun `note survives entity round trip with blocks tags and flags`() {
        val note = Note(
            id = 7,
            title = "旅行清单",
            blocks = listOf(
                Block(id = 1, type = BlockType.TODO, text = "订机票", checked = true),
                Block(id = 2, type = BlockType.PARAGRAPH, text = "记得带护照"),
            ),
            pinned = true,
            tags = listOf("出行", "生活"),
            libraryId = 12,
            createdAt = 1000,
            updatedAt = 2000,
            deletedAt = 3000,
        )

        val restored = note.toEntity().toDomain()

        assertEquals(note, restored)
        assertEquals(listOf("出行", "生活"), restored.tags)
        assertEquals(12, restored.libraryId)
        assertEquals(3000, restored.deletedAt)
        assertTrue(restored.pinned)
    }

    @Test
    fun `blank blocks fall back to legacy content lines`() {
        val entity = NoteEntity(
            id = 5,
            title = "旧便签",
            content = "第一行\r\n第二行\r第三行",
            pinned = false,
            tags = "",
            createdAt = 10,
            updatedAt = 20,
            blocks = "   ",
        )

        val note = entity.toDomain()

        assertEquals(listOf("第一行", "第二行", "第三行"), note.blocks.map { it.text })
        assertEquals(listOf(1L, 2L, 3L), note.blocks.map { it.id })
        assertTrue(note.blocks.all { it.type == BlockType.PARAGRAPH })
        assertTrue(note.tags.isEmpty())
    }

    @Test
    fun `legacy blank content yields no blocks`() {
        val entity = NoteEntity(
            id = 6,
            title = "",
            content = "  \n  ",
            pinned = false,
            tags = "",
            createdAt = 10,
            updatedAt = 20,
        )

        assertTrue(entity.toDomain().blocks.isEmpty())
    }

    @Test
    fun `structured blocks take precedence over legacy content`() {
        val blocks = listOf(Block(id = 4, type = BlockType.HEADING1, text = "新标题"))
        val entity = NoteEntity(
            id = 8,
            title = "",
            content = "过时的纯文本",
            pinned = false,
            tags = "工作",
            createdAt = 1,
            updatedAt = 2,
            blocks = com.zenkit.notes.domain.BlockCodec.encode(blocks),
        )

        val note = entity.toDomain()

        assertEquals(blocks, note.blocks)
        assertEquals(listOf("工作"), note.tags)
    }

    @Test
    fun `tags with spaces round trip through the tag codec`() {
        val note = Note(id = 9, tags = listOf("待办", "工作"))
        val entity = note.toEntity()

        assertEquals(listOf("待办", "工作"), entity.toDomain().tags)
        assertEquals("待办\u001F工作", entity.tags)
    }
}
