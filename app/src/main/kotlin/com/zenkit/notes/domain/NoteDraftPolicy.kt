package com.zenkit.notes.domain

object NoteDraftPolicy {
    const val AUTO_SAVE_DEBOUNCE_MS = 350L
    const val MAX_TITLE_LENGTH = 120
    const val MAX_CONTENT_LENGTH = 100_000

    fun limitTitle(value: String): String = TextUtil.takeCodePoints(value, MAX_TITLE_LENGTH)

    fun limitContent(value: String): String = TextUtil.takeCodePoints(value, MAX_CONTENT_LENGTH)

    fun isBlankDraft(
        title: String,
        content: String,
        tags: List<String>,
    ): Boolean = title.isBlank() && content.isBlank() && tags.isEmpty()

    fun titleForSave(title: String): String = title.trim()
}
