package com.zenkit.notes.domain

object NoteDraftPolicy {
    const val AUTO_SAVE_DEBOUNCE_MS = 350L
    const val MAX_TITLE_LENGTH = 120
    const val MAX_CONTENT_LENGTH = 100_000
    const val MAX_BLOCKS = 2000

    fun limitTitle(value: String): String = TextUtil.takeCodePoints(value, MAX_TITLE_LENGTH)

    fun limitContent(value: String): String = TextUtil.takeCodePoints(value, MAX_CONTENT_LENGTH)

    fun isBlankDraft(
        title: String,
        blocks: List<Block>,
        tags: List<String>,
    ): Boolean = title.isBlank() && tags.isEmpty() && blocks.all { it.isBlank }

    fun titleForSave(title: String): String = title.trim()
}
