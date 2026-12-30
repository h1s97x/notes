package com.zenkit.notes.domain

enum class BlockType {
    PARAGRAPH,
    HEADING1,
    HEADING2,
    HEADING3,
    SUBTITLE,
    TODO,
    BULLET,
    NUMBERED,
    QUOTE,
    DIVIDER,
    HIGHLIGHT,
    CODE,
    IMAGE,
    TABLE,
    ;

    val isText: Boolean
        get() = this != DIVIDER && this != IMAGE && this != TABLE

    val isHeading: Boolean
        get() = this == HEADING1 || this == HEADING2 || this == HEADING3 || this == SUBTITLE

    val isList: Boolean
        get() = this == TODO || this == BULLET || this == NUMBERED
}

/**
 * Nesting level of list items (todo / bullet / numbered). 0 is the outermost level and [MAX] the
 * deepest; blocks that are not list items never carry an indent.
 */
object BlockIndent {
    const val MAX = 3

    fun normalize(type: BlockType, indent: Int): Int = if (type.isList) indent.coerceIn(0, MAX) else 0
}

data class InlineRange(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val highlight: Int = 0,
    val color: Int = 0,
) {
    val hasStyle: Boolean
        get() = bold || italic || underline || strike || highlight != 0 || color != 0
}

data class TableData(
    val rows: List<List<String>> = listOf(listOf("", "")),
) {
    val rowCount: Int get() = rows.size
    val columnCount: Int get() = rows.maxOfOrNull { it.size } ?: 0

    fun cell(row: Int, column: Int): String = rows.getOrNull(row)?.getOrNull(column).orEmpty()

    fun withCell(row: Int, column: Int, value: String): TableData {
        if (row !in rows.indices || column < 0 || column >= columnCount) return this
        val updated = rows.mapIndexed { r, cols ->
            if (r != row) {
                cols
            } else if (column < cols.size) {
                cols.mapIndexed { c, v -> if (c == column) value else v }
            } else {
                // Imported or legacy tables may have shorter rows; pad so every visible cell edits.
                cols + List(column - cols.size) { "" } + value
            }
        }
        return copy(rows = updated)
    }

    fun addRow(): TableData {
        val cols = List(columnCount.coerceAtLeast(1)) { "" }
        return copy(rows = rows + listOf(cols))
    }

    fun addColumn(): TableData = copy(rows = rows.map { it + "" })

    fun deleteRow(row: Int): TableData {
        if (row !in rows.indices || rows.size <= 1) return this
        return copy(rows = rows.filterIndexed { index, _ -> index != row })
    }

    fun deleteColumn(column: Int): TableData {
        if (column !in 0 until columnCount || columnCount <= 1) return this
        return copy(rows = rows.map { cols -> cols.filterIndexed { index, _ -> index != column } })
    }
}

data class Block(
    val id: Long,
    val type: BlockType = BlockType.PARAGRAPH,
    val text: String = "",
    val ranges: List<InlineRange> = emptyList(),
    val checked: Boolean = false,
    val images: List<String> = emptyList(),
    val table: TableData? = null,
    val indent: Int = 0,
) {
    val isBlank: Boolean
        get() = when (type) {
            BlockType.DIVIDER -> false
            BlockType.IMAGE -> images.isEmpty()
            BlockType.TABLE -> table?.rows?.any { row -> row.any { it.isNotBlank() } } != true
            else -> text.isBlank() && !(type == BlockType.TODO && checked)
        }
}

data class OutlineItem(
    val blockId: Long,
    val blockIndex: Int,
    val type: BlockType,
    val title: String,
    val level: Int,
)

data class DocumentStats(
    val wordCount: Int,
    val blockCount: Int,
)

object Blocks {
    fun firstImage(blocks: List<Block>): String? = blocks
        .firstOrNull { it.type == BlockType.IMAGE && it.images.isNotEmpty() }
        ?.images
        ?.firstOrNull()

    fun plainText(block: Block): String = when (block.type) {
        BlockType.DIVIDER, BlockType.IMAGE -> ""
        BlockType.TABLE ->
            block.table?.rows
                ?.joinToString("\n") { row -> row.joinToString(" ") }
                .orEmpty()
        else -> block.text
    }

    fun plainText(blocks: List<Block>): String = blocks
        .joinToString("\n") { plainText(it) }
        .trimEnd('\n')

    fun searchableText(blocks: List<Block>): String = blocks
        .joinToString("\n") { block ->
            when (block.type) {
                BlockType.TABLE -> block.table?.rows?.joinToString(" ") { it.joinToString(" ") }.orEmpty()
                BlockType.IMAGE, BlockType.DIVIDER -> ""
                else -> block.text
            }
        }

    fun outline(blocks: List<Block>): List<OutlineItem> = buildList {
        blocks.forEachIndexed { index, block ->
            val level = when (block.type) {
                BlockType.HEADING1 -> 1
                BlockType.HEADING2, BlockType.SUBTITLE -> 2
                BlockType.HEADING3 -> 3
                else -> 0
            }
            if (level > 0) {
                val title = block.text.trim().ifEmpty { if (block.type == BlockType.SUBTITLE) "副标题" else "标题" }
                add(OutlineItem(blockId = block.id, blockIndex = index, type = block.type, title = title, level = level))
            }
        }
    }

    fun stats(title: String, blocks: List<Block>): DocumentStats {
        var count = visibleLength(title)
        var blockCount = if (title.isNotBlank()) 1 else 0
        for (block in blocks) {
            val text = plainText(block)
            count += visibleLength(text)
            if (block.type != BlockType.DIVIDER && !block.isBlank) {
                blockCount++
            }
        }
        return DocumentStats(wordCount = count, blockCount = blockCount)
    }

    private fun visibleLength(text: String): Int {
        var count = 0
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            if (!Character.isWhitespace(codePoint) && !Character.isISOControl(codePoint)) count++
            index += Character.charCount(codePoint)
        }
        return count
    }

    fun nextId(blocks: List<Block>): Long {
        val max = blocks.maxOfOrNull { it.id } ?: 0L
        if (max in 0L until Long.MAX_VALUE) return max + 1L
        // Negative or saturated ids: fall back to the smallest unused positive id.
        val used = blocks.mapTo(HashSet()) { it.id }
        var candidate = 1L
        while (candidate in used) candidate++
        return candidate
    }

    /**
     * Adds and returns the next unused positive id, starting at [start] and wrapping back to 1
     * when the counter reaches [Long.MAX_VALUE] so generated ids never turn negative.
     */
    fun allocateId(used: MutableSet<Long>, start: Long = 1L): Long {
        var candidate = if (start > 0L) start else 1L
        while (true) {
            if (used.add(candidate)) return candidate
            candidate = if (candidate == Long.MAX_VALUE) 1L else candidate + 1L
        }
    }

    fun paragraph(id: Long, type: BlockType = BlockType.PARAGRAPH): Block = when (type) {
        BlockType.TABLE -> Block(id = id, type = BlockType.TABLE, table = TableData(listOf(listOf("", ""), listOf("", ""))))
        else -> Block(id = id, type = type)
    }
}
