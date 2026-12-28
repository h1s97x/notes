package com.zenkit.notes.domain

data class Note(
    val id: Long = 0L,
    val title: String = "",
    val content: String = "",
    val pinned: Boolean = false,
    val tags: List<String> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)
