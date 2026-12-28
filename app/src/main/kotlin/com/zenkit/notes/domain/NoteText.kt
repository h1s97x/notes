package com.zenkit.notes.domain

object NoteText {
    const val TITLE_MAX_CODE_POINTS = 24
    const val PREVIEW_MAX_CODE_POINTS = 90

    fun displayTitle(
        title: String,
        content: String,
        maxCodePoints: Int = TITLE_MAX_CODE_POINTS,
    ): String {
        val explicit = TextUtil.collapseWhitespace(title)
        if (explicit.isNotEmpty()) return explicit
        val firstLine = content.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
        return TextUtil.truncate(TextUtil.collapseWhitespace(firstLine), maxCodePoints)
    }

    fun preview(
        title: String,
        content: String,
        maxCodePoints: Int = PREVIEW_MAX_CODE_POINTS,
    ): String {
        val lines = content.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val bodyLines = if (title.isBlank()) lines.drop(1) else lines
        return TextUtil.truncate(TextUtil.collapseWhitespace(bodyLines.joinToString(" ")), maxCodePoints)
    }
}
