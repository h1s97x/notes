package com.zenkit.notes.domain

/**
 * Bounded undo / redo history for editor snapshots. Kept free of Android and coroutine
 * dependencies so the boundary rules can be unit tested on the JVM.
 *
 * Consecutive edits that ask for coalescing with the same non-null [coalesceKey] within
 * [coalesceWindowMs] share one undo step (typing a title should not create one step per key).
 * Any other edit pushes a snapshot and clears the redo stack. The stack never grows beyond
 * [maxDepth], dropping the oldest snapshot first.
 */
class EditHistory<T>(
    private val maxDepth: Int = 60,
    private val coalesceWindowMs: Long = 1_800L,
) {
    init {
        require(maxDepth > 0) { "maxDepth must be positive" }
        require(coalesceWindowMs >= 0L) { "coalesceWindowMs must not be negative" }
    }

    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()
    private var lastKey: Any? = null
    private var lastTime: Long = 0L

    val undoCount: Int get() = undoStack.size
    val redoCount: Int get() = redoStack.size

    /**
     * Records the state before an edit. When [coalesce] is true and matches the previous key
     * within the window, the pending undo step is kept as-is.
     */
    fun record(current: T, coalesce: Boolean = false, coalesceKey: Any? = null, now: Long = 0L) {
        val merge = coalesce &&
            coalesceKey != null &&
            coalesceKey == lastKey &&
            now >= lastTime &&
            now - lastTime < coalesceWindowMs
        if (merge) {
            lastTime = now
            return
        }
        undoStack.addLast(current)
        while (undoStack.size > maxDepth) undoStack.removeFirst()
        redoStack.clear()
        lastKey = if (coalesce) coalesceKey else null
        lastTime = now
    }

    /** Ends the current typing run so the next coalescing edit starts a fresh undo step. */
    fun breakCoalescing() {
        lastKey = null
    }

    /** Pops the last snapshot to restore; [current] is pushed onto the redo stack. */
    fun undo(current: T): T? {
        val snapshot = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        lastKey = null
        return snapshot
    }

    /** Pops the last undone snapshot; [current] is pushed back onto the undo stack. */
    fun redo(current: T): T? {
        val snapshot = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        lastKey = null
        return snapshot
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        lastKey = null
        lastTime = 0L
    }
}
