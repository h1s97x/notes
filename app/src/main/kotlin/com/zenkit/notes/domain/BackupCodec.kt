package com.zenkit.notes.domain

import java.util.Base64

data class BackupPayload(
    val libraries: List<Library>,
    val notes: List<Note>,
    /** Image file name to raw image bytes embedded in the backup; empty for version 1 backups. */
    val images: Map<String, ByteArray> = emptyMap(),
)

object BackupCodec {
    /**
     * Version 2 adds the embedded `images` object; version 1 backups stay readable. Fields added
     * later (`archivedAt`) are optional, so older readers simply ignore them.
     */
    const val VERSION = 2

    /** Largest single image written into or read from a backup. */
    const val MAX_IMAGE_BYTES = 5 * 1024 * 1024

    /** Total raw image budget of one backup, so the encoded JSON stays within the read limit. */
    const val MAX_TOTAL_IMAGE_BYTES = 36 * 1024 * 1024

    private const val MAX_IMAGE_NAME_LENGTH = 128
    private const val MAX_BASE64_CHARS = ((MAX_IMAGE_BYTES + 2) / 3) * 4

    /**
     * Image names travel through a backup file, so only plain file names stored by [ImageStore]
     * are accepted: no directories, no traversal, no unusual characters.
     */
    fun isSafeImageName(name: String): Boolean {
        if (name.length !in 1..MAX_IMAGE_NAME_LENGTH) return false
        if (!isAsciiLetterOrDigit(name[0])) return false
        if (name.contains("..")) return false
        return name.all { isAsciiLetterOrDigit(it) || it == '.' || it == '_' || it == '-' }
    }

    private fun isAsciiLetterOrDigit(ch: Char): Boolean =
        ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9'

    fun encode(
        libraries: List<Library>,
        notes: List<Note>,
        exportedAt: Long,
        images: Map<String, ByteArray> = emptyMap(),
    ): String {
        val encodedImages = LinkedHashMap<String, String>()
        for ((name, bytes) in images) {
            if (!isSafeImageName(name)) continue
            if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) continue
            encodedImages[name] = Base64.getEncoder().encodeToString(bytes)
        }
        return MiniJson.stringify(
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
                        "archivedAt" to note.archivedAt,
                    )
                },
                "images" to encodedImages,
            ),
        )
    }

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
                archivedAt = (obj["archivedAt"] as? Number)?.toLong(),
            )
        }
        return BackupPayload(
            libraries = libraries,
            notes = notes,
            images = decodeImages(root["images"]),
        )
    }

    private fun decodeImages(raw: Any?): Map<String, ByteArray> {
        val map = raw as? Map<*, *> ?: return emptyMap()
        val images = LinkedHashMap<String, ByteArray>()
        for ((key, value) in map) {
            val name = key as? String ?: continue
            if (!isSafeImageName(name)) continue
            val encoded = value as? String ?: continue
            // Editors and mail clients may wrap long lines; Base64 payloads ignore whitespace.
            val compact = encoded.filterNot { it.isWhitespace() }
            if (compact.isEmpty() || compact.length > MAX_BASE64_CHARS + 4) continue
            val bytes = try {
                Base64.getDecoder().decode(compact)
            } catch (_: IllegalArgumentException) {
                continue
            }
            if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) continue
            images[name] = bytes
        }
        return images
    }
}
