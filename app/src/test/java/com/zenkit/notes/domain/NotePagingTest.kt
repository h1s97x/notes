package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotePagingTest {
    private fun notes(count: Int): List<Note> = (0 until count).map { Note(id = it.toLong() + 1, title = "笔记 $it") }

    @Test
    fun `first page is capped at page size and reports the full total`() {
        val page = NotePaging.page(notes(150), 1)

        assertEquals(NotePaging.PAGE_SIZE, page.notes.size)
        assertEquals(150, page.total)
        assertTrue(page.hasMore)
        assertEquals((1L..NotePaging.PAGE_SIZE).toList(), page.notes.map { it.id })
    }

    @Test
    fun `later pages append without gaps or duplicates`() {
        val all = notes(150)

        val second = NotePaging.page(all, 2)
        assertEquals(120, second.notes.size)
        assertEquals(150, second.total)
        assertTrue(second.hasMore)
        assertEquals((1L..120L).toList(), second.notes.map { it.id })

        val third = NotePaging.page(all, 3)
        assertEquals(150, third.notes.size)
        assertEquals(150, third.total)
        assertFalse(third.hasMore)
        assertTrue(third.notes === all)

        val fourth = NotePaging.page(all, 4)
        assertEquals(150, fourth.notes.size)
        assertFalse(fourth.hasMore)
    }

    @Test
    fun `exact multiple of page size stops on the last full page`() {
        val all = notes(NotePaging.PAGE_SIZE * 2)

        val second = NotePaging.page(all, 2)
        assertEquals(NotePaging.PAGE_SIZE * 2, second.notes.size)
        assertFalse(second.hasMore)
    }

    @Test
    fun `small and empty lists fit into a single page`() {
        val small = NotePaging.page(notes(5), 1)
        assertEquals(5, small.notes.size)
        assertEquals(5, small.total)
        assertFalse(small.hasMore)

        val empty = NotePaging.page(emptyList(), 1)
        assertTrue(empty.notes.isEmpty())
        assertEquals(0, empty.total)
        assertFalse(empty.hasMore)
    }

    @Test
    fun `non positive page counts behave like the first page`() {
        val all = notes(100)

        assertEquals(NotePaging.PAGE_SIZE, NotePaging.page(all, 0).notes.size)
        assertEquals(NotePaging.PAGE_SIZE, NotePaging.page(all, -3).notes.size)
        assertEquals((1L..NotePaging.PAGE_SIZE).toList(), NotePaging.page(all, -3).notes.map { it.id })
    }

    @Test
    fun `huge page counts clamp without overflowing`() {
        val all = notes(100)

        val page = NotePaging.page(all, Int.MAX_VALUE)
        assertEquals(100, page.notes.size)
        assertEquals(100, page.total)
        assertFalse(page.hasMore)
    }
}
