package com.zenkit.notes.domain

object BlockCodec {
    fun encode(blocks: List<Block>): String = MiniJson.stringify(blocks.map { it.toJsonMap() })

    fun decode(raw: String): List<Block> {
        if (raw.isBlank()) return emptyList()
        val list = MiniJson.parseOrNull(raw) as? List<*> ?: return emptyList()
        // Block operations are keyed by id, so malformed backups with duplicate or non-positive ids
        // get a fresh unique positive id instead of editing two blocks at once.
        val usedIds = HashSet<Long>()
        return list.mapIndexedNotNull { index, item ->
            val map = item as? Map<*, *> ?: return@mapIndexedNotNull null

            @Suppress("UNCHECKED_CAST")
            val obj = map as Map<String, Any?>
            val type = runCatching { BlockType.valueOf(obj.str("t", BlockType.PARAGRAPH.name)) }
                .getOrDefault(BlockType.PARAGRAPH)
            val fallbackId = (index + 1).toLong()
            var id = obj.long("id", fallbackId).takeIf { it > 0L } ?: fallbackId
            if (!usedIds.add(id)) {
                id = if (id < Long.MAX_VALUE) {
                    Blocks.allocateId(usedIds, id + 1)
                } else {
                    Blocks.allocateId(usedIds)
                }
            }
            // Non-text blocks never render text or inline styles; drop stray fields from
            // imported data so a later type conversion cannot reveal hidden content.
            val text = if (type.isText) obj.str("x") else ""
            val ranges = obj.list("r").mapNotNull { rawRange ->
                val rm = rawRange as? Map<*, *> ?: return@mapNotNull null

                @Suppress("UNCHECKED_CAST")
                val r = rm as Map<String, Any?>
                val range = InlineRange(
                    start = r.int("s"),
                    end = r.int("e"),
                    bold = r.bool("b"),
                    italic = r.bool("i"),
                    underline = r.bool("u"),
                    strike = r.bool("k"),
                    highlight = r.int("h"),
                    color = r.int("c"),
                )
                if (range.end <= range.start || !range.hasStyle) null else range
            }
            val table = obj.list("tb").map { row ->
                (row as? List<*>)?.map { it?.toString().orEmpty() } ?: emptyList()
            }.takeIf { it.isNotEmpty() }?.let { TableData(it) }
            Block(
                id = id,
                type = type,
                text = text,
                ranges = if (!type.isText || type == BlockType.CODE) emptyList() else InlineFormat.sanitize(text, ranges),
                checked = obj.bool("ck") && type == BlockType.TODO,
                images = if (type == BlockType.IMAGE) {
                    obj.list("im").mapNotNull { (it as? String)?.takeIf(String::isNotBlank) }
                } else {
                    emptyList()
                },
                table = if (type == BlockType.TABLE) table?.takeIf { it.rowCount > 0 } ?: TableData() else null,
                indent = BlockIndent.normalize(type, obj.int("in")),
            )
        }
    }

    fun fromLegacyContent(content: String): List<Block> {
        val normalized = content.replace("\r\n", "\n").replace('\r', '\n')
        if (normalized.isBlank()) return emptyList()
        return normalized.split('\n').mapIndexed { index, line ->
            Block(id = (index + 1).toLong(), type = BlockType.PARAGRAPH, text = line)
        }
    }

    private fun Block.toJsonMap(): Map<String, Any?> = linkedMapOf<String, Any?>(
        "id" to id,
        "t" to type.name,
        "x" to text,
        "r" to ranges.map { range ->
            linkedMapOf(
                "s" to range.start,
                "e" to range.end,
                "b" to range.bold,
                "i" to range.italic,
                "u" to range.underline,
                "k" to range.strike,
                "h" to range.highlight,
                "c" to range.color,
            )
        },
        "ck" to checked,
        "im" to images,
        "tb" to table?.rows,
        // Only indented list items carry the key, so notes saved before indent support stay byte-identical.
    ).apply {
        val level = BlockIndent.normalize(type, indent)
        if (level > 0) put("in", level)
    }
}
