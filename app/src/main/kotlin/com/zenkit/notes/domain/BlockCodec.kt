package com.zenkit.notes.domain

object BlockCodec {
    fun encode(blocks: List<Block>): String = MiniJson.stringify(blocks.map { it.toJsonMap() })

    fun decode(raw: String): List<Block> {
        if (raw.isBlank()) return emptyList()
        val list = MiniJson.parseOrNull(raw) as? List<*> ?: return emptyList()
        return list.mapIndexedNotNull { index, item ->
            val map = item as? Map<*, *> ?: return@mapIndexedNotNull null
            @Suppress("UNCHECKED_CAST")
            val obj = map as Map<String, Any?>
            val type = runCatching { BlockType.valueOf(obj.str("t", BlockType.PARAGRAPH.name)) }
                .getOrDefault(BlockType.PARAGRAPH)
            val id = obj.long("id", (index + 1).toLong())
            val text = obj.str("x")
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
                ranges = if (type == BlockType.CODE) emptyList() else InlineFormat.sanitize(text, ranges),
                checked = obj.bool("ck"),
                images = obj.list("im").mapNotNull { it as? String },
                table = if (type == BlockType.TABLE) table?.takeIf { it.rowCount > 0 } ?: TableData() else null,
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

    private fun Block.toJsonMap(): Map<String, Any?> = linkedMapOf(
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
    )
}
