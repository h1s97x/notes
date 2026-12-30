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
    val archivedAt: Long? = null,
) {
    /** Plain text of all blocks; kept as a derived value for previews, search and legacy compatibility. */
    val content: String get() = Blocks.plainText(blocks)

    val isTrashed: Boolean get() = deletedAt != null

    /** Archived notes leave the home list but stay editable-free and restorable from the archive. */
    val isArchived: Boolean get() = deletedAt == null && archivedAt != null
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
