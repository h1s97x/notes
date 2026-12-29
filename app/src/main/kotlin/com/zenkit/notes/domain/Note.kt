package com.zenkit.notes.domain

data class Note(
    val id: Long = 0L,
    val title: String = "",
    val blocks: List<Block> = emptyList(),
    val pinned: Boolean = false,
    val tags: List<String> = emptyList(),
    val libraryId: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val deletedAt: Long? = null,
) {
    /** Plain text of all blocks; kept as a derived value for previews, search and legacy compatibility. */
    val content: String get() = Blocks.plainText(blocks)

    val isTrashed: Boolean get() = deletedAt != null
}

data class Library(
    val id: Long = 0L,
    val name: String = "",
    val createdAt: Long = 0L,
)

data class ImportSummary(
    val importedNotes: Int,
    val importedLibraries: Int,
    val skipped: Int = 0,
    val duplicates: Int = 0,
)
