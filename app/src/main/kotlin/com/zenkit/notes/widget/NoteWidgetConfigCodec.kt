package com.zenkit.notes.widget

/** Serializes one widget's configuration into a single preference string. */
object NoteWidgetConfigCodec {
    private const val VERSION = "1"
    private const val SEPARATOR = "|"
    private const val FIELD_COUNT = 6

    fun encode(config: NoteWidgetConfig): String {
        val clean = NoteWidgetContent.normalize(config)
        return listOf(
            VERSION,
            clean.mode.name,
            (clean.noteId ?: NO_NOTE).toString(),
            clean.sort.name,
            if (clean.transparent) "1" else "0",
            clean.fontSize.name,
        ).joinToString(SEPARATOR)
    }

    fun decode(raw: String?): NoteWidgetConfig {
        if (raw.isNullOrBlank()) return NoteWidgetConfig()
        val parts = raw.split(SEPARATOR)
        if (parts.size != FIELD_COUNT || parts[0] != VERSION) return NoteWidgetConfig()
        val mode = enumOrNull<NoteWidgetMode>(parts[1]) ?: return NoteWidgetConfig()
        val sort = enumOrNull<NoteWidgetSort>(parts[3]) ?: return NoteWidgetConfig()
        val transparent = when (parts[4]) {
            "1" -> true
            "0" -> false
            else -> return NoteWidgetConfig()
        }
        val fontSize = enumOrNull<NoteWidgetFontSize>(parts[5]) ?: return NoteWidgetConfig()
        val noteId = parts[2].toLongOrNull()?.takeIf { it > 0L }
        return NoteWidgetContent.normalize(
            NoteWidgetConfig(
                mode = mode,
                noteId = noteId,
                sort = sort,
                transparent = transparent,
                fontSize = fontSize,
            ),
        )
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? =
        enumValues<T>().firstOrNull { it.name == name }

    private const val NO_NOTE = -1L
}
