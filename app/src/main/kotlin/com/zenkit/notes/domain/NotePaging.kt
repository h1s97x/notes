package com.zenkit.notes.domain

/** A slice of the filtered and sorted home list. */
data class NotePage(
    val notes: List<Note>,
    /** Total number of notes matching the current filters, regardless of loaded pages. */
    val total: Int,
    /** True when more notes exist beyond [notes]. */
    val hasMore: Boolean,
)

/**
 * Slices the already filtered and sorted note list into fixed-size pages for the home list.
 *
 * The domain list stays the single source of truth for filtering, sorting and full-text search;
 * paging only limits how many items the UI has to compose at once.
 */
object NotePaging {
    const val PAGE_SIZE = 60

    fun page(all: List<Note>, pages: Int): NotePage {
        val safePages = pages.coerceAtLeast(1)
        val total = all.size
        // Long math keeps pages * PAGE_SIZE from overflowing Int for huge page counts.
        val limit = minOf(total.toLong(), safePages.toLong() * PAGE_SIZE).toInt()
        return NotePage(
            notes = if (limit == total) all else all.subList(0, limit),
            total = total,
            hasMore = limit < total,
        )
    }
}
