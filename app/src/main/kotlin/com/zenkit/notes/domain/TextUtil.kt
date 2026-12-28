package com.zenkit.notes.domain

internal object TextUtil {
    private val whitespace = Regex("[\\s\\u3000]+")

    fun collapseWhitespace(text: String): String = text.trim().replace(whitespace, " ")

    fun takeCodePoints(text: String, max: Int): String {
        if (max <= 0) return ""
        if (text.codePointCount(0, text.length) <= max) return text
        return text.substring(0, text.offsetByCodePoints(0, max))
    }

    fun truncate(text: String, maxCodePoints: Int): String {
        if (maxCodePoints <= 0) return ""
        if (text.codePointCount(0, text.length) <= maxCodePoints) return text
        return takeCodePoints(text, maxCodePoints).trimEnd() + "…"
    }
}
