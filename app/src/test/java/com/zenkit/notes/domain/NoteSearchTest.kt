package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NoteSearchTest {
    private fun textBlocks(text: String): List<Block> = BlockCodec.fromLegacyContent(text)

    private val notes = listOf(
        Note(
            id = 1,
            title = "周末采购",
            blocks = textBlocks("牛奶、鸡蛋和 Coffee"),
            tags = listOf("生活", "清单"),
            updatedAt = 300,
            libraryId = 10,
        ),
        Note(
            id = 2,
            title = "工作周报",
            blocks = textBlocks("整理本周项目进度"),
            tags = listOf("工作"),
            updatedAt = 200,
            pinned = true,
        ),
        Note(
            id = 3,
            title = "",
            blocks = textBlocks("记得给妈妈打电话"),
            tags = listOf("家人"),
            updatedAt = 100,
        ),
        Note(
            id = 4,
            title = "已删除",
            blocks = textBlocks("回收站里的内容"),
            updatedAt = 400,
            deletedAt = 500,
        ),
    )

    @Test
    fun `blank query returns active notes`() {
        assertEquals(listOf(1L, 2L, 3L), NoteSearch.filter(notes, "   ", null).map { it.id })
    }

    @Test
    fun `search matches title blocks and tags ignoring case`() {
        assertEquals(listOf(1L), NoteSearch.filter(notes, "coffee", null).map { it.id })
        assertEquals(listOf(2L), NoteSearch.filter(notes, "周报", null).map { it.id })
        assertEquals(listOf(3L), NoteSearch.filter(notes, "家人", null).map { it.id })
    }

    @Test
    fun `multiple keywords must all match`() {
        assertEquals(listOf(1L), NoteSearch.filter(notes, "周末 牛奶", null).map { it.id })
        assertTrue(NoteSearch.filter(notes, "周末 周报", null).isEmpty())
    }

    @Test
    fun `leading hash and full width spaces are tolerated`() {
        val result = NoteSearch.filter(notes, "　#工作　周报 ", null)

        assertEquals(listOf(2L), result.map { it.id })
    }

    @Test
    fun `tag filter combines with keyword and ignores case`() {
        assertEquals(listOf(1L), NoteSearch.filter(notes, "牛奶", "清单").map { it.id })
        assertEquals(listOf(1L), NoteSearch.filter(notes, "", "清单").map { it.id })
        assertTrue(NoteSearch.filter(notes, "周报", "生活").isEmpty())
    }

    @Test
    fun `library and pinned filters narrow results`() {
        assertEquals(listOf(1L), NoteSearch.filter(notes, "", null, libraryId = 10).map { it.id })
        assertEquals(listOf(2L), NoteSearch.filter(notes, "", null, onlyPinned = true).map { it.id })
    }

    @Test
    fun `search also looks inside table cells`() {
        val tableNote = Note(
            id = 5,
            blocks = listOf(
                Block(id = 1, type = BlockType.TABLE, table = TableData(listOf(listOf("季度", "预算"), listOf("Q4", "三千")))),
            ),
        )

        assertEquals(listOf(5L), NoteSearch.filter(listOf(tableNote), "预算", null).map { it.id })
    }

    @Test
    fun `tokenize deduplicates repeated terms`() {
        assertEquals(listOf("工作", "周报"), NoteSearch.tokenize("#工作 工作 周报"))
    }

    @Test
    fun `hash only query matches everything and unknown tag matches nothing`() {
        assertEquals(listOf(1L, 2L, 3L), NoteSearch.filter(notes, "#", null).map { it.id })
        assertTrue(NoteSearch.filter(notes, "", "不存在的标签").isEmpty())
    }

    @Test
    fun `tag filter matches whole tag only and combines with library and pinned`() {
        assertTrue(NoteSearch.filter(notes, "", "生").isEmpty())
        assertTrue(NoteSearch.filter(notes, "", null, libraryId = 10, onlyPinned = true).isEmpty())
        assertTrue(NoteSearch.filter(notes, "", "生活", libraryId = 10).map { it.id } == listOf(1L))
        assertTrue(NoteSearch.filter(notes, "", "家人", onlyPinned = true).isEmpty())
    }

    @Test
    fun `trashed notes stay excluded under every filter`() {
        val trashNote = Note(id = 9, title = "已删除", blocks = textBlocks("内容"), tags = listOf("清单"), libraryId = 10, pinned = true, deletedAt = 1)
        assertTrue(NoteSearch.filter(listOf(trashNote), "", null).isEmpty())
        assertTrue(NoteSearch.filter(listOf(trashNote), "内容", null).isEmpty())
        assertTrue(NoteSearch.filter(listOf(trashNote), "", "清单").isEmpty())
        assertTrue(NoteSearch.filter(listOf(trashNote), "", null, libraryId = 10, onlyPinned = true).isEmpty())
    }

    @Test
    fun `tokenize handles blank punctuation only and repeated hash prefixes`() {
        assertTrue(NoteSearch.tokenize("   ").isEmpty())
        assertEquals(listOf("工作"), NoteSearch.tokenize("##工作 工作 #工作"))
        assertEquals(listOf("a", "周末"), NoteSearch.tokenize("a　周末\ta"))
    }

    @Test
    fun `hidden text in divider and image blocks is not searchable`() {
        val notes = listOf(
            Note(
                id = 1,
                blocks = listOf(
                    Block(id = 1, type = BlockType.IMAGE, text = "隐藏图片字", images = listOf("a.jpg")),
                    Block(id = 2, type = BlockType.DIVIDER, text = "隐藏分割字"),
                    Block(id = 3, text = "正文"),
                ),
            ),
        )

        assertTrue(NoteSearch.filter(notes, "隐藏", null).isEmpty())
        assertEquals(1, NoteSearch.filter(notes, "正文", null).size)
    }

    @Test
    fun `limitQuery keeps short input and turns newlines into spaces`() {
        assertEquals("周末 牛奶", NoteSearch.limitQuery("周末\n牛奶"))
        assertEquals("  前后空格保留  ", NoteSearch.limitQuery("  前后空格保留  "))
        assertEquals("", NoteSearch.limitQuery(""))
    }

    @Test
    fun `limitQuery truncates long input at one hundred code points without splitting emoji`() {
        val exact = "a".repeat(NoteSearch.MAX_QUERY_LENGTH)
        assertEquals(exact, NoteSearch.limitQuery(exact))
        assertEquals(exact, NoteSearch.limitQuery(exact + "b"))

        // 99 plain characters followed by emoji: the emoji is the 100th code point and stays whole.
        val withEmoji = "a".repeat(NoteSearch.MAX_QUERY_LENGTH - 1) + "😀tail"
        val limited = NoteSearch.limitQuery(withEmoji)
        assertEquals("a".repeat(NoteSearch.MAX_QUERY_LENGTH - 1) + "😀", limited)
        assertEquals(NoteSearch.MAX_QUERY_LENGTH, limited.codePointCount(0, limited.length))
        assertFalse(limited.last().isHighSurrogate())

        // A newline-heavy query is normalized before the length check so the cap still holds.
        val padded = "\n".repeat(150) + "a".repeat(150)
        val normalized = NoteSearch.limitQuery(padded)
        assertEquals(NoteSearch.MAX_QUERY_LENGTH, normalized.codePointCount(0, normalized.length))
        assertTrue('\n' !in normalized)
    }

    @Test
    fun `limitQuery never leaves an unpaired high surrogate`() {
        val query = "😀".repeat(NoteSearch.MAX_QUERY_LENGTH + 5)
        val limited = NoteSearch.limitQuery(query)

        assertEquals("😀".repeat(NoteSearch.MAX_QUERY_LENGTH), limited)
        assertEquals(NoteSearch.MAX_QUERY_LENGTH * 2, limited.length)
    }
}
