package com.zenkit.notes.domain

data class BlockEditResult(
    val blocks: List<Block>,
    val focusBlockId: Long? = null,
    val cursor: Int = 0,
)

object BlockOps {
    fun indexOf(blocks: List<Block>, blockId: Long): Int = blocks.indexOfFirst { it.id == blockId }

    fun updateText(
        blocks: List<Block>,
        blockId: Long,
        newText: String,
        start: Int,
        end: Int,
    ): List<Block> = blocks.map { block ->
        if (block.id != blockId) block
        else block.copy(
            text = newText,
            ranges = if (block.type == BlockType.CODE) emptyList()
            else InlineFormat.adjustForEdit(block.text, newText, block.ranges),
        )
    }

    fun setRanges(blocks: List<Block>, blockId: Long, ranges: List<InlineRange>): List<Block> =
        blocks.map { block ->
            if (block.id != blockId) block
            else block.copy(
                ranges = if (block.type == BlockType.CODE) emptyList()
                else InlineFormat.sanitize(block.text, ranges),
            )
        }

    /**
     * Handles an edit that contains one or more newlines: the current block keeps the text before
     * the first newline; every following line becomes its own block. List types continue, others
     * become paragraphs. Returns the new blocks and where the cursor should go.
     */
    fun splitOnNewlines(
        blocks: List<Block>,
        blockId: Long,
        newText: String,
        cursorAfter: Int,
    ): BlockEditResult {
        val index = indexOf(blocks, blockId)
        if (index < 0) return BlockEditResult(blocks)
        val lines = newText.split('\n')
        val head = lines.first()
        val tail = lines.drop(1)
        if (tail.isEmpty()) return BlockEditResult(blocks)
        val original = blocks[index]
        val headBlock = original.copy(
            text = head,
            ranges = InlineFormat.adjustForEdit(original.text, head, original.ranges)
                .mapNotNull { r -> if (r.start >= head.length) null else r.copy(end = minOf(r.end, head.length)) },
            indent = BlockIndent.normalize(original.type, original.indent),
        )
        val nextType = when (original.type) {
            BlockType.TODO -> BlockType.TODO
            BlockType.BULLET -> BlockType.BULLET
            BlockType.NUMBERED -> BlockType.NUMBERED
            BlockType.CODE -> BlockType.CODE
            else -> BlockType.PARAGRAPH
        }
        val usedIds = blocks.mapTo(HashSet()) { it.id }
        var nextId = Blocks.nextId(blocks)
        val created = tail.map { line ->
            val id = Blocks.allocateId(usedIds, nextId)
            nextId = if (id == Long.MAX_VALUE) 1L else id + 1L
            // List items created by a newline continue at the same nesting level.
            Block(id = id, type = nextType, text = line, indent = BlockIndent.normalize(nextType, original.indent))
        }
        val newBlocks = blocks.toMutableList()
        newBlocks.removeAt(index)
        newBlocks.addAll(index, listOf(headBlock) + created)
        // Cursor lands after the newline that was typed; compute the offset inside the tail block.
        val newlinePos = newText.indexOf('\n')
        val lastNewline = newText.lastIndexOf('\n')
        val focusBlock = if (tail.size == 1) created.first() else created.last()
        val cursor = if (tail.size == 1) {
            (cursorAfter - (newlinePos + 1)).coerceIn(0, focusBlock.text.length)
        } else {
            (cursorAfter - (lastNewline + 1)).coerceIn(0, focusBlock.text.length)
        }
        return BlockEditResult(newBlocks, focusBlockId = focusBlock.id, cursor = cursor)
    }

    /**
     * Merges a block into its previous neighbour when backspace is pressed at the very start.
     * `cursorInBlock` is the cursor offset inside the current block (normally 0); the resulting
     * cursor lands after the previous block's text plus that offset. Only two adjacent text
     * blocks merge: the previous block keeps its type, the current block's inline ranges are
     * shifted to follow the appended text (code blocks never carry ranges). Returns null for
     * the first block or when either neighbour is not editable text (divider, image, table).
     */
    fun mergeWithPrevious(blocks: List<Block>, blockId: Long, cursorInBlock: Int = 0): BlockEditResult? {
        val index = indexOf(blocks, blockId)
        if (index <= 0) return null
        val current = blocks[index]
        val previous = blocks[index - 1]
        if (!previous.type.isText || !current.type.isText) return null
        val offset = previous.text.length
        val mergedText = previous.text + current.text
        val mergedRanges: List<InlineRange> = when {
            previous.type == BlockType.CODE -> emptyList()
            current.type == BlockType.CODE -> InlineFormat.sanitize(mergedText, previous.ranges)
            else -> InlineFormat.sanitize(
                mergedText,
                previous.ranges + current.ranges.map { it.copy(start = it.start + offset, end = it.end + offset) },
            )
        }
        val merged = previous.copy(text = mergedText, ranges = mergedRanges)
        val updated = blocks.toMutableList()
        updated.removeAt(index)
        updated[index - 1] = merged
        val cursor = (offset + cursorInBlock.coerceIn(0, current.text.length)).coerceIn(0, mergedText.length)
        return BlockEditResult(updated, focusBlockId = previous.id, cursor = cursor)
    }

    fun convert(blocks: List<Block>, blockId: Long, type: BlockType): List<Block> =
        blocks.map { block ->
            if (block.id != blockId) block
            else {
                // Non-text blocks (divider / image / table) can carry stray text and ranges from
                // malformed data; never let a conversion to a text type reveal them.
                val source = if (block.type.isText) block else block.copy(text = "", ranges = emptyList())
                // Only list items keep a nesting level; converting to another type resets it.
                val indent = BlockIndent.normalize(type, source.indent)
                when (type) {
                    BlockType.TABLE -> source.copy(
                        type = type,
                        text = "",
                        ranges = emptyList(),
                        images = emptyList(),
                        table = if (source.type == BlockType.TABLE && source.table != null) source.table
                        else TableData(listOf(listOf("", ""), listOf("", ""))),
                        checked = false,
                        indent = indent,
                    )
                    BlockType.IMAGE -> source.copy(
                        type = type,
                        images = if (source.type == BlockType.IMAGE) source.images else emptyList(),
                        text = "",
                        ranges = emptyList(),
                        table = null,
                        checked = false,
                        indent = indent,
                    )
                    BlockType.CODE -> source.copy(
                        type = type,
                        images = emptyList(),
                        table = null,
                        ranges = emptyList(),
                        checked = false,
                        indent = indent,
                    )
                    BlockType.DIVIDER -> source.copy(
                        type = type,
                        text = "",
                        ranges = emptyList(),
                        images = emptyList(),
                        table = null,
                        checked = false,
                        indent = indent,
                    )
                    else -> source.copy(
                        type = type,
                        images = emptyList(),
                        table = null,
                        checked = if (type == BlockType.TODO && source.type == BlockType.TODO) source.checked else false,
                        indent = indent,
                    )
                }
            }
        }

    fun insertAfter(blocks: List<Block>, afterIndex: Int, newBlocks: List<Block>): List<Block> {
        val result = blocks.toMutableList()
        val at = (afterIndex + 1).coerceIn(0, result.size)
        result.addAll(at, newBlocks)
        return result
    }

    fun removeBlocks(blocks: List<Block>, ids: Set<Long>): List<Block> {
        val remaining = blocks.filterNot { it.id in ids }
        return if (remaining.isEmpty()) listOf(Block(id = Blocks.nextId(blocks))) else remaining
    }

    fun moveBlock(blocks: List<Block>, fromIndex: Int, toIndex: Int): List<Block> {
        if (fromIndex !in blocks.indices) return blocks
        val target = toIndex.coerceIn(0, blocks.size - 1)
        if (fromIndex == target) return blocks
        val result = blocks.toMutableList()
        val item = result.removeAt(fromIndex)
        result.add(target, item)
        return result
    }

    /** Indents one list item by one level; non-list blocks and the deepest level stay unchanged. */
    fun indent(blocks: List<Block>, blockId: Long): List<Block> = shiftIndent(blocks, setOf(blockId), 1)

    /** Outdents one list item by one level; non-list blocks and the outermost level stay unchanged. */
    fun outdent(blocks: List<Block>, blockId: Long): List<Block> = shiftIndent(blocks, setOf(blockId), -1)

    /**
     * Indents ([delta] > 0) or outdents ([delta] < 0) every selected list item at once, clamped to
     * the supported levels. Blocks that are not list items never gain an indent.
     */
    fun shiftIndent(blocks: List<Block>, ids: Set<Long>, delta: Int): List<Block> {
        if (delta == 0 || ids.isEmpty()) return blocks
        return blocks.map { block ->
            if (block.id !in ids || !block.type.isList) block
            else block.copy(indent = BlockIndent.normalize(block.type, block.indent + delta))
        }
    }

    /**
     * Moves the selected blocks one step up ([delta] < 0) or down ([delta] > 0), treating them as
     * one group: the group only crosses blocks that are not selected, so its internal order and
     * every unselected block stay untouched. At the list edges the group stops.
     */
    fun moveBlocksBy(blocks: List<Block>, ids: Set<Long>, delta: Int): List<Block> {
        if (delta == 0 || ids.isEmpty() || blocks.size < 2) return blocks
        val result = blocks.toMutableList()
        if (delta < 0) {
            var index = 1
            while (index < result.size) {
                if (result[index].id in ids && result[index - 1].id !in ids) {
                    val item = result.removeAt(index)
                    result.add(index - 1, item)
                }
                index++
            }
        } else {
            var index = result.size - 2
            while (index >= 0) {
                if (result[index].id in ids && result[index + 1].id !in ids) {
                    val item = result.removeAt(index)
                    result.add(index + 1, item)
                }
                index--
            }
        }
        return result
    }

    fun toggleChecked(blocks: List<Block>, blockId: Long): List<Block> =
        blocks.map { if (it.id == blockId && it.type == BlockType.TODO) it.copy(checked = !it.checked) else it }

    fun setChecked(blocks: List<Block>, ids: Set<Long>, checked: Boolean): List<Block> =
        blocks.map { if (it.id in ids && it.type == BlockType.TODO) it.copy(checked = checked) else it }

    fun toggleTodoForSelection(blocks: List<Block>, ids: Set<Long>): List<Block> = blocks.map { block ->
        if (block.id !in ids) block
        else when {
            block.type == BlockType.TODO -> block.copy(
                type = BlockType.PARAGRAPH,
                checked = false,
                indent = BlockIndent.normalize(BlockType.PARAGRAPH, block.indent),
            )
            block.type.isText -> block.copy(
                type = BlockType.TODO,
                checked = false,
                indent = BlockIndent.normalize(BlockType.TODO, block.indent),
            )
            else -> block
        }
    }

    fun appendImagesToBlock(blocks: List<Block>, blockId: Long, names: List<String>): List<Block> =
        blocks.map { block ->
            if (block.id == blockId) block.copy(
                type = BlockType.IMAGE,
                images = (block.images + names).distinct(),
                text = "",
                ranges = emptyList(),
                table = null,
                checked = false,
                indent = 0,
            )
            else block
        }

    fun removeImage(blocks: List<Block>, blockId: Long, name: String): List<Block> = blocks.map { block ->
        if (block.id == blockId) block.copy(images = block.images.filterNot { it == name }) else block
    }

    fun setTableCell(blocks: List<Block>, blockId: Long, row: Int, column: Int, value: String): List<Block> =
        blocks.map { block ->
            if (block.id != blockId || block.table == null) block
            else block.copy(table = block.table.withCell(row, column, value))
        }

    fun tableAddRow(blocks: List<Block>, blockId: Long): List<Block> = blocks.map { block ->
        if (block.id != blockId || block.table == null) block
        else block.copy(table = block.table.addRow())
    }

    fun tableAddColumn(blocks: List<Block>, blockId: Long): List<Block> = blocks.map { block ->
        if (block.id != blockId || block.table == null) block
        else block.copy(table = block.table.addColumn())
    }

    /**
     * Row targeted by a delete action: the focused row when there is one, otherwise the last row.
     * Out-of-range values (for example after an undo shrinks the table) fall back safely.
     */
    fun tableRowIndex(table: TableData, focusedRow: Int?): Int =
        (focusedRow ?: (table.rowCount - 1)).coerceIn(0, (table.rowCount - 1).coerceAtLeast(0))

    /** Column targeted by a delete action: the focused column when there is one, otherwise the last. */
    fun tableColumnIndex(table: TableData, focusedColumn: Int?): Int =
        (focusedColumn ?: (table.columnCount - 1)).coerceIn(0, (table.columnCount - 1).coerceAtLeast(0))

    fun tableDeleteRow(blocks: List<Block>, blockId: Long, row: Int): List<Block> = blocks.map { block ->
        if (block.id != blockId || block.table == null) block
        else block.copy(table = block.table.deleteRow(row))
    }

    fun tableDeleteColumn(blocks: List<Block>, blockId: Long, column: Int): List<Block> = blocks.map { block ->
        if (block.id != blockId || block.table == null) block
        else block.copy(table = block.table.deleteColumn(column))
    }

    /** Deletes a whole table by turning its block back into an empty paragraph. */
    fun removeTable(blocks: List<Block>, blockId: Long): List<Block> = blocks.map { block ->
        if (block.id != blockId || block.type != BlockType.TABLE) block
        else block.copy(
            type = BlockType.PARAGRAPH,
            text = "",
            ranges = emptyList(),
            checked = false,
            images = emptyList(),
            table = null,
            indent = 0,
        )
    }

    fun copyText(blocks: List<Block>, ids: Set<Long>): String {
        val ordered = blocks.filter { block ->
            block.id in ids &&
                !(block.type == BlockType.IMAGE && block.images.isEmpty()) &&
                !(block.type == BlockType.TABLE && (block.table == null || block.table.rowCount == 0))
        }
        var number = 1
        var level = 0
        return ordered.joinToString("\n") { block ->
            val indent = BlockIndent.normalize(block.type, block.indent)
            // Numbering restarts whenever a numbered run ends or the nesting level changes.
            if (block.type != BlockType.NUMBERED || indent != level) number = 1
            level = indent
            val pad = "  ".repeat(indent)
            when (block.type) {
                BlockType.TODO -> pad + (if (block.checked) "[x] " else "[ ] ") + block.text
                BlockType.BULLET -> pad + "• " + block.text
                BlockType.NUMBERED -> pad + "${number++}. " + block.text
                BlockType.QUOTE -> "> " + block.text
                BlockType.DIVIDER -> "———"
                BlockType.IMAGE -> "[图片]"
                BlockType.TABLE -> block.table?.rows?.joinToString("\n") { it.joinToString("\t") }.orEmpty()
                else -> block.text
            }
        }
    }

    fun referencedImages(blocks: List<Block>): Set<String> =
        blocks.filter { it.type == BlockType.IMAGE }.flatMap { it.images }.toSet()
}
