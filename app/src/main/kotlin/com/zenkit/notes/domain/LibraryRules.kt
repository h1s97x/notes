package com.zenkit.notes.domain

import java.util.Locale

/** Naming rules for note libraries (笔记库), shared by persistence and UI validation. */
object LibraryRules {
    const val NAME_MAX_LENGTH = 24

    /**
     * Strips line breaks, trims and caps the length (by code points, so emoji are never cut in
     * half) so stored names and UI input always agree.
     */
    fun clean(name: String): String {
        val flattened = name.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').trim()
        return TextUtil.takeCodePoints(flattened, NAME_MAX_LENGTH).trim()
    }

    fun isValid(name: String): Boolean = clean(name).isNotEmpty()

    /**
     * Live input filter used while typing: flattens line breaks and caps the length by code
     * points, but deliberately keeps surrounding spaces so a space typed in the middle of a name
     * is not swallowed before the next character arrives. Callers still run [clean] on confirm.
     */
    fun limitInput(name: String): String {
        val flattened = name.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        return TextUtil.takeCodePoints(flattened, NAME_MAX_LENGTH)
    }

    /** Finds an existing library whose name matches [name] after cleaning, ignoring case. */
    fun findByName(name: String, libraries: List<Library>): Library? {
        val target = clean(name).lowercase(Locale.ROOT)
        if (target.isEmpty()) return null
        return libraries.firstOrNull { clean(it.name).lowercase(Locale.ROOT) == target }
    }

    /**
     * True when [name] is already used by another library (case-insensitive).
     * [excludeId] lets a library keep its own name while being renamed.
     */
    fun isDuplicate(name: String, libraries: List<Library>, excludeId: Long? = null): Boolean {
        val match = findByName(name, libraries) ?: return false
        return match.id != excludeId
    }
}
