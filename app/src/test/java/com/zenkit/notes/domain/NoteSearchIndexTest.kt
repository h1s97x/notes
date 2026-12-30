package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NoteSearchIndexTest {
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
        Note(
            id = 5,
            blocks = listOf(
                Block(id = 1, type = BlockType.TABLE, table = TableData(listOf(listOf("季度", "预算"), listOf("Q4", "三千")))),
            ),
        ),
    )

    @Test
    fun `indexed filtering matches plain note search for every combination`() {
        val index = NoteSearchIndex()
        val queries = listOf("", "   ", "#", "coffee", "COFFEE", "周报", "家人", "周末 牛奶", "周末 周报", "预算", "#工作　周报 ")
        val tags = listOf(null, "清单", "工作", "WORK", "不存在", " ")
        for (query in queries) {
            for (tag in tags) {
                for (library in listOf(null, 10L, 99L)) {
                    for (pinned in listOf(false, true)) {
                        val expected = NoteSearch.filter(notes, query, tag, library, pinned).map { it.id }
                        val actual = index.filter(notes, query, tag, library, pinned).map { it.id }
                        assertEquals(expected, actual, "query=$query tag=$tag library=$library pinned=$pinned")
                    }
                }
            }
        }
    }

    @Test
    fun `unchanged notes stay cached while edited notes are reindexed`() {
        val index = NoteSearchIndex()

        index.filter(notes, "")
        assertEquals(notes.size, index.lastIndexed)
        index.filter(notes, "牛奶")
        assertEquals(0, index.lastIndexed)

        val edited = notes.map { if (it.id == 2L) it.copy(title = "工作月报") else it }
        assertEquals(listOf(2L), index.filter(edited, "月报").map { it.id })
        assertEquals(1, index.lastIndexed)
        assertTrue(index.filter(edited, "周报").isEmpty())
        assertEquals(listOf(2L), index.filter(edited, "月报", onlyPinned = true).map { it.id })
        assertTrue(index.filter(edited, "月报", onlyPinned = true, libraryId = 10L).isEmpty())
    }

    @Test
    fun `removed notes drop out of the index and clear resets it`() {
        val index = NoteSearchIndex()
        assertEquals(listOf(1L), index.filter(notes, "Coffee").map { it.id })

        val withoutFirst = notes.filterNot { it.id == 1L }
        assertTrue(index.filter(withoutFirst, "Coffee").isEmpty())
        assertTrue(index.filter(withoutFirst, "清单").isEmpty())

        index.clear()
        index.filter(notes, "")
        assertEquals(notes.size, index.lastIndexed)
    }

    @Test
    fun `hidden text in divider and image blocks is not indexed`() {
        val index = NoteSearchIndex()
        val hidden = listOf(
            Note(
                id = 1,
                blocks = listOf(
                    Block(id = 1, type = BlockType.IMAGE, text = "隐藏图片字", images = listOf("a.jpg")),
                    Block(id = 2, type = BlockType.DIVIDER, text = "隐藏分割字"),
                    Block(id = 3, text = "正文"),
                ),
            ),
        )

        assertTrue(index.filter(hidden, "隐藏").isEmpty())
        assertEquals(listOf(1L), index.filter(hidden, "正文").map { it.id })
    }

    @Test
    fun `index handles an empty list`() {
        val index = NoteSearchIndex()
        assertTrue(index.filter(emptyList(), "任何").isEmpty())
        assertEquals(0, index.lastIndexed)
    }
}
