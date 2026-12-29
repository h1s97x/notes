package com.zenkit.notes.domain

data class BackupPayload(
    val libraries: List<Library>,
    val notes: List<Note>,
)

object BackupCodec {
    const val VERSION = 1

    fun encode(libraries: List<Library>, notes: List<Note>, exportedAt: Long): String =
        MiniJson.stringify(
            linkedMapOf(
                "app" to "zenkit-notes",
                "version" to VERSION,
                "exportedAt" to exportedAt,
                "libraries" to libraries.map { library ->
                    linkedMapOf(
                        "id" to library.id,
                        "name" to library.name,
                        "createdAt" to library.createdAt,
                    )
                },
                "notes" to notes.map { note ->
                    linkedMapOf(
                        "id" to note.id,
                        "title" to note.title,
                        "blocks" to BlockCodec.encode(note.blocks),
                        "pinned" to note.pinned,
                        "tags" to note.tags,
                        "libraryId" to note.libraryId,
                        "createdAt" to note.createdAt,
                        "updatedAt" to note.updatedAt,
                        "deletedAt" to note.deletedAt,
                    )
                },
            ),
        )

    fun decode(raw: String): BackupPayload? {
        // Tolerate a leading UTF-8 BOM (e.g. a backup re-saved by a desktop editor).
        val root = MiniJson.parseObject(raw.trim().removePrefix("\uFEFF").trim()) ?: return null
        val app = root.str("app")
        if (app.isNotEmpty() && app != "zenkit-notes") return null
        val notesRaw = root["notes"]
        val librariesRaw = root["libraries"]
        // Reject unrelated JSON objects instead of treating them as an empty backup.
        if (notesRaw == null && librariesRaw == null) return null
        if (notesRaw != null && notesRaw !is List<*>) return null
        if (librariesRaw != null && librariesRaw !is List<*>) return null
        val libraries = root.list("libraries").mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null

            @Suppress("UNCHECKED_CAST")
            val obj = map as Map<String, Any?>
            val name = obj.str("name").trim()
            if (name.isEmpty()) null
            else Library(id = obj.long("id"), name = name, createdAt = obj.long("createdAt"))
        }
        val notes = root.list("notes").mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null

            @Suppress("UNCHECKED_CAST")
            val obj = map as Map<String, Any?>
            val blocksRaw = obj.str("blocks")
            val blocks = if (blocksRaw.isNotBlank()) BlockCodec.decode(blocksRaw) else emptyList()
            Note(
                id = obj.long("id"),
                title = obj.str("title"),
                blocks = blocks,
                pinned = obj.bool("pinned"),
                tags = TagParser.parse(obj.list("tags").mapNotNull { it as? String }.joinToString(" ")),
                libraryId = (obj["libraryId"] as? Number)?.toLong(),
                createdAt = obj.long("createdAt"),
                updatedAt = obj.long("updatedAt"),
                deletedAt = (obj["deletedAt"] as? Number)?.toLong(),
            )
        }
        return BackupPayload(libraries = libraries, notes = notes)
    }
}
