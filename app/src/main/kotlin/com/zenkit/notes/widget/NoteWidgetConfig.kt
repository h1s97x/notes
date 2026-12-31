package com.zenkit.notes.widget

import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteSort
import com.zenkit.notes.domain.NoteSorter
import com.zenkit.notes.domain.NoteText

enum class NoteWidgetMode { RECENT, SINGLE }

enum class NoteWidgetSort { UPDATED, CREATED, TITLE }

enum class NoteWidgetFontSize(val titleSp: Float, val bodySp: Float, val metaSp: Float) {
    SMALL(12.5f, 11f, 10f),
    STANDARD(14.5f, 12f, 10.5f),
    LARGE(17f, 14f, 12f),
}

data class NoteWidgetConfig(
    val mode: NoteWidgetMode = NoteWidgetMode.RECENT,
    val noteId: Long? = null,
    val sort: NoteWidgetSort = NoteWidgetSort.UPDATED,
    val transparent: Boolean = false,
    val fontSize: NoteWidgetFontSize = NoteWidgetFontSize.STANDARD,
) {
    companion object {
        const val MAX_ROWS = 5
    }
}

/** One rendered row of the recent-notes widget. */
data class NoteWidgetRow(
    val noteId: Long,
    val title: String,
    val preview: String,
    val updatedAt: Long,
)

/** Pure selection and ordering rules shared by the widget provider, config screen and unit tests. */
object NoteWidgetContent {
    fun normalize(config: NoteWidgetConfig): NoteWidgetConfig {
        if (config.mode != NoteWidgetMode.SINGLE) return config.copy(noteId = null)
        return if (config.noteId == null || config.noteId <= 0L) {
            config.copy(mode = NoteWidgetMode.RECENT, noteId = null)
        } else {
            config
        }
    }

    fun recentRows(
        config: NoteWidgetConfig,
        notes: List<Note>,
        limit: Int = NoteWidgetConfig.MAX_ROWS,
    ): List<NoteWidgetRow> {
        if (config.mode != NoteWidgetMode.RECENT) return emptyList()
        val active = notes.filter { !it.isTrashed && !it.isArchived }
        val sorted = NoteSorter.sorted(active, sortFor(config.sort))
        return sorted.take(limit.coerceIn(0, NoteWidgetConfig.MAX_ROWS)).map(::rowFor)
    }

    fun singleNote(config: NoteWidgetConfig, notes: List<Note>): Note? {
        if (config.mode != NoteWidgetMode.SINGLE) return null
        val id = config.noteId ?: return null
        return notes.firstOrNull { it.id == id && !it.isTrashed && !it.isArchived }
    }

    fun rowFor(note: Note): NoteWidgetRow = NoteWidgetRow(
        noteId = note.id,
        title = NoteText.displayTitle(note.title, note.blocks),
        preview = NoteText.preview(note.title, note.blocks),
        updatedAt = note.updatedAt,
    )

    /**
     * How many recent rows fit in the widget's current height. Zero or negative options
     * (provided before the launcher reports a size) fall back to the full list.
     */
    fun rowLimit(minHeightDp: Int): Int {
        if (minHeightDp <= 0) return NoteWidgetConfig.MAX_ROWS
        val rows = (minHeightDp - HEADER_OVERHEAD_DP) / ROW_HEIGHT_DP
        return rows.coerceIn(1, NoteWidgetConfig.MAX_ROWS)
    }

    private fun sortFor(sort: NoteWidgetSort): NoteSort = when (sort) {
        NoteWidgetSort.UPDATED -> NoteSort.UPDATED
        NoteWidgetSort.CREATED -> NoteSort.CREATED
        NoteWidgetSort.TITLE -> NoteSort.TITLE
    }

    private const val HEADER_OVERHEAD_DP = 50
    private const val ROW_HEIGHT_DP = 38
}
