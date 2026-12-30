package com.zenkit.notes.domain

/** Pure selection rules for list multi-select (home, archive and trash). */
object NoteSelection {
    /** Adds or removes [id] from [selected]. */
    fun toggle(selected: Set<Long>, id: Long): Set<Long> =
        if (id in selected) selected - id else selected + id

    /**
     * Selects every id in [visibleIds] when any of them is still unselected; otherwise clears
     * only the visible ids so selections outside the currently loaded list are preserved.
     */
    fun toggleAll(selected: Set<Long>, visibleIds: Collection<Long>): Set<Long> {
        val visible = visibleIds.toSet()
        if (visible.isEmpty()) return selected
        return if (visible.all { it in selected }) selected - visible else selected + visible
    }

    /** Keeps only ids that still exist in the current list, dropping deleted or filtered notes. */
    fun prune(selected: Set<Long>, existingIds: Collection<Long>): Set<Long> {
        if (selected.isEmpty()) return selected
        val existing = existingIds.toSet()
        return selected.filterTo(linkedSetOf()) { it in existing }
    }

    /** True when [visibleIds] is non-empty and every visible id is selected. */
    fun allSelected(selected: Set<Long>, visibleIds: Collection<Long>): Boolean =
        visibleIds.isNotEmpty() && visibleIds.all { it in selected }
}
