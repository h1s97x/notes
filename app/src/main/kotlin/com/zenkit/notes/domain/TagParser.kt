package com.zenkit.notes.domain

import java.util.Locale

object TagParser {
    const val MAX_TAGS = 8
    const val MAX_TAG_LENGTH = 12
    private val separators = Regex("[\\s\\u3000,，、;；#]+")

    fun parse(input: String): List<String> {
        if (input.isBlank()) return emptyList()
        val tags = LinkedHashMap<String, String>()
        for (raw in input.split(separators)) {
            val cleaned = raw.filterNot { it.isISOControl() }.trim().trimStart('#').trim()
            if (cleaned.isEmpty()) continue
            val tag = TextUtil.takeCodePoints(cleaned, MAX_TAG_LENGTH).trim()
            if (tag.isEmpty()) continue
            tags.putIfAbsent(tag.lowercase(Locale.ROOT), tag)
            if (tags.size >= MAX_TAGS) break
        }
        return tags.values.toList()
    }

    fun join(tags: List<String>): String = tags.joinToString(" ")

    fun append(currentInput: String, tag: String): String = join(parse("$currentInput $tag"))

    fun remove(currentInput: String, tag: String): String {
        val target = tag.lowercase(Locale.ROOT)
        return join(parse(currentInput).filterNot { it.lowercase(Locale.ROOT) == target })
    }
}

object TagCodec {
    private const val DELIMITER = "\u001F"

    fun encode(tags: List<String>): String = TagParser.parse(tags.joinToString(" ")).joinToString(DELIMITER)

    fun decode(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return TagParser.parse(raw.split(DELIMITER).joinToString(" "))
    }
}
