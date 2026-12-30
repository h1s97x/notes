package com.zenkit.notes.data

import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.BlockCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class NoteDecodeCacheTest {
    private fun entity(id: Long, title: String = "Note $id", text: String = "body $id"): NoteEntity {
        val blocks = listOf(Block(id = 1, text = text))
        return NoteEntity(
            id = id,
            title = title,
            content = text,
            pinned = false,
            tags = "",
            createdAt = 1,
            updatedAt = 2,
            blocks = BlockCodec.encode(blocks),
        )
    }

    @Test
    fun unchangedEntitiesReuseDecodedNotes() {
        val cache = NoteDecodeCache()
        val entities = listOf(entity(1), entity(2))

        val first = cache.decode(entities)
        val second = cache.decode(entities.map { it.copy() })

        assertEquals(listOf(1L, 2L), first.map { it.id })
        assertEquals(listOf("body 1", "body 2"), second.map { it.blocks.single().text })
        assertSame(first[0], second[0])
        assertSame(first[1], second[1])
    }

    @Test
    fun onlyChangedEntitiesAreDecodedAgain() {
        val cache = NoteDecodeCache()
        val before = cache.decode(listOf(entity(1), entity(2)))

        val edited = listOf(entity(1), entity(2, title = "Changed", text = "new body"))
        val after = cache.decode(edited)

        assertSame(before[0], after[0])
        assertNotSame(before[1], after[1])
        assertEquals("Changed", after[1].title)
        assertEquals("new body", after[1].blocks.single().text)
    }

    @Test
    fun removedEntitiesAreDroppedFromCache() {
        val cache = NoteDecodeCache()
        cache.decode(listOf(entity(1), entity(2)))

        val after = cache.decode(listOf(entity(2)))
        assertEquals(listOf(2L), after.map { it.id })

        // Re-adding a previously removed id decodes it fresh instead of reviving stale content.
        val restored = cache.decode(listOf(entity(2), entity(1, title = "Back")))
        assertEquals("Back", restored.first { it.id == 1L }.title)
    }

    @Test
    fun corruptedBlockJsonStillFallsBackToPlainTextThroughCache() {
        val cache = NoteDecodeCache()
        val broken = NoteEntity(
            id = 7,
            title = "损坏",
            content = "旧正文",
            pinned = false,
            tags = "",
            createdAt = 1,
            updatedAt = 2,
            blocks = "{broken",
        )

        val decoded = cache.decode(listOf(broken)).single()
        assertEquals("损坏", decoded.title)
        assertEquals("旧正文", decoded.blocks.single().text)
    }
}
