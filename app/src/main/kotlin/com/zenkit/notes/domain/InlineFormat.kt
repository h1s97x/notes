package com.zenkit.notes.domain

/**
 * Inline formatting ranges over a block's plain text.
 * Ranges are kept sorted, non-overlapping and free of style-less entries.
 */
object InlineFormat {
    fun sanitize(text: String, ranges: List<InlineRange>): List<InlineRange> {
        if (text.isEmpty() || ranges.isEmpty()) return emptyList()
        val clipped = ranges.mapNotNull { range ->
            val start = range.start.coerceIn(0, text.length)
            val end = range.end.coerceIn(0, text.length)
            if (end <= start || !range.hasStyle) null else range.copy(start = start, end = end)
        }
        if (clipped.isEmpty()) return emptyList()
        val boundaries = sortedSetOf(0, text.length)
        clipped.forEach { boundaries.add(it.start); boundaries.add(it.end) }
        val points = boundaries.toList()
        val result = ArrayList<InlineRange>()
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            if (b <= a) continue
            val covering = clipped.lastOrNull { it.start <= a && it.end >= b } ?: continue
            appendMerged(result, covering.copy(start = a, end = b))
        }
        return result
    }

    private fun appendMerged(target: MutableList<InlineRange>, segment: InlineRange) {
        if (!segment.hasStyle || segment.end <= segment.start) return
        val last = target.lastOrNull()
        if (last != null && last.end == segment.start && sameStyle(last, segment)) {
            target[target.size - 1] = last.copy(end = segment.end)
        } else {
            target.add(segment)
        }
    }

    /** Splits [0, text.length) into contiguous styled segments (unstyled ones use default flags). */
    fun segments(text: String, ranges: List<InlineRange>): List<InlineRange> {
        if (text.isEmpty()) return emptyList()
        val clean = sanitize(text, ranges)
        val result = ArrayList<InlineRange>()
        var cursor = 0
        for (range in clean) {
            if (range.start > cursor) result.add(InlineRange(cursor, range.start))
            result.add(range)
            cursor = range.end
        }
        if (cursor < text.length) result.add(InlineRange(cursor, text.length))
        return result
    }

    fun applyRange(
        text: String,
        ranges: List<InlineRange>,
        start: Int,
        end: Int,
        update: (InlineRange) -> InlineRange,
    ): List<InlineRange> {
        val from = start.coerceIn(0, text.length)
        val to = end.coerceIn(0, text.length)
        if (to <= from || text.isEmpty()) return sanitize(text, ranges)
        val clean = sanitize(text, ranges)
        val boundaries = sortedSetOf(0, text.length, from, to)
        clean.forEach { boundaries.add(it.start); boundaries.add(it.end) }
        val points = boundaries.toList()
        val result = ArrayList<InlineRange>()
        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            if (b <= a) continue
            val covering = clean.lastOrNull { it.start <= a && it.end >= b }
            val base = (covering ?: InlineRange(a, b)).copy(start = a, end = b)
            val styled = if (a >= from && b <= to) update(base) else base
            appendMerged(result, styled)
        }
        return result
    }

    fun selectionAll(
        text: String,
        ranges: List<InlineRange>,
        start: Int,
        end: Int,
        predicate: (InlineRange) -> Boolean,
    ): Boolean {
        val from = start.coerceIn(0, text.length)
        val to = end.coerceIn(0, text.length)
        if (to <= from) return false
        return segments(text, ranges)
            .filter { it.start < to && it.end > from }
            .all { predicate(it) }
    }

    fun toggleFlag(
        text: String,
        ranges: List<InlineRange>,
        start: Int,
        end: Int,
        predicate: (InlineRange) -> Boolean,
        update: (InlineRange, Boolean) -> InlineRange,
    ): List<InlineRange> {
        val allSet = selectionAll(text, ranges, start, end, predicate)
        return applyRange(text, ranges, start, end) { current -> update(current, !allSet) }
    }

    fun setColor(text: String, ranges: List<InlineRange>, start: Int, end: Int, color: Int): List<InlineRange> {
        val allSame = selectionAll(text, ranges, start, end) { it.color == color }
        return applyRange(text, ranges, start, end) { current ->
            if (allSame) current.copy(color = 0) else current.copy(color = color)
        }
    }

    fun setHighlight(text: String, ranges: List<InlineRange>, start: Int, end: Int, highlight: Int): List<InlineRange> {
        val allSame = selectionAll(text, ranges, start, end) { it.highlight == highlight }
        return applyRange(text, ranges, start, end) { current ->
            if (allSame) current.copy(highlight = 0) else current.copy(highlight = highlight)
        }
    }

    /**
     * Adjusts ranges after replacing [oldText] with [newText].
     * Keeps styling of untouched text, shrinks or trims ranges when part of them is deleted,
     * and expands ranges when typing inside them or replacing them.
     */
    fun adjustForEdit(oldText: String, newText: String, ranges: List<InlineRange>): List<InlineRange> {
        if (ranges.isEmpty()) return emptyList()
        if (oldText == newText) return sanitize(newText, ranges)
        var prefix = 0
        val maxPrefix = minOf(oldText.length, newText.length)
        while (prefix < maxPrefix && oldText[prefix] == newText[prefix]) prefix++
        var suffix = 0
        val maxSuffix = minOf(oldText.length, newText.length) - prefix
        while (suffix < maxSuffix &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }
        val oldEnd = oldText.length - suffix
        val insertLen = newText.length - prefix - suffix
        val delta = newText.length - oldText.length

        val shifted = ranges.mapNotNull { range ->
            // Both edges map through the changed span: surviving characters on either side keep
            // their style, replacement text inherits the style of the range it replaces, and a
            // range whose characters are all deleted collapses to an empty span and is dropped.
            val newStart = mapPos(range.start, prefix, oldEnd, delta, insertLen, isEnd = false)
            val newEnd = mapPos(range.end, prefix, oldEnd, delta, insertLen, isEnd = true)
            val start = newStart.coerceIn(0, newText.length)
            val end = newEnd.coerceIn(0, newText.length)
            if (end <= start) null else range.copy(start = start, end = end)
        }
        return sanitize(newText, shifted)
    }

    private fun mapPos(pos: Int, prefix: Int, oldEnd: Int, delta: Int, insertLen: Int, isEnd: Boolean): Int = when {
        pos < prefix -> pos
        pos > oldEnd -> pos + delta
        pos == prefix && pos == oldEnd -> pos // pure insertion point: ranges touching it stay outside
        pos == prefix -> pos
        // Both range edges sitting at the end of a changed span move to the span's new end.
        // Mapping a start to the old coordinate would collapse ranges right after a deletion.
        pos == oldEnd -> prefix + insertLen
        else -> if (isEnd) prefix + insertLen else prefix
    }

    fun sameStyle(a: InlineRange, b: InlineRange): Boolean =
        a.bold == b.bold && a.italic == b.italic && a.underline == b.underline &&
            a.strike == b.strike && a.highlight == b.highlight && a.color == b.color
}
