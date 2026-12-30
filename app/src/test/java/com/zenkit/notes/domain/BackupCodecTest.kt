package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupCodecTest {
    @Test
    fun `backup round trips notes libraries and trash`() {
        val libraries = listOf(Library(id = 3, name = "工作", createdAt = 100))
        val notes = listOf(
            Note(
                id = 9,
                title = "周报",
                blocks = listOf(
                    Block(id = 1, type = BlockType.HEADING1, text = "本周"),
                    Block(id = 2, type = BlockType.TODO, text = "完成", checked = true, ranges = listOf(InlineRange(0, 2, bold = true))),
                ),
                pinned = true,
                tags = listOf("工作", "周报"),
                libraryId = 3,
                createdAt = 1000,
                updatedAt = 2000,
            ),
            Note(
                id = 10,
                title = "旧笔记",
                blocks = listOf(Block(id = 1, text = "内容")),
                createdAt = 500,
                updatedAt = 600,
                deletedAt = 700,
            ),
        )

        val encoded = BackupCodec.encode(libraries, notes, exportedAt = 9999)
        val decoded = BackupCodec.decode(encoded)

        assertTrue(decoded != null)
        assertEquals(libraries, decoded.libraries)
        assertEquals(2, decoded.notes.size)
        val first = decoded.notes[0]
        assertEquals("周报", first.title)
        assertEquals(true, first.pinned)
        assertEquals(listOf("工作", "周报"), first.tags)
        assertEquals(3L, first.libraryId)
        assertEquals(BlockType.TODO, first.blocks[1].type)
        assertEquals(true, first.blocks[1].checked)
        assertEquals(listOf(InlineRange(0, 2, bold = true)), first.blocks[1].ranges)
        assertEquals(700L, decoded.notes[1].deletedAt)
        assertNull(decoded.notes[1].libraryId)
    }

    @Test
    fun `archive marker survives a round trip and stays absent in older backups`() {
        val notes = listOf(
            Note(id = 1, title = "已归档", blocks = listOf(Block(id = 1, text = "内容")), archivedAt = 800),
            Note(id = 2, title = "正常", blocks = listOf(Block(id = 1, text = "内容"))),
        )

        val decoded = BackupCodec.decode(BackupCodec.encode(emptyList(), notes, exportedAt = 1))

        assertEquals(800L, decoded!!.notes[0].archivedAt)
        assertTrue(decoded.notes[0].isArchived)
        assertNull(decoded.notes[1].archivedAt)
        // Backups written before archiving existed simply lack the key.
        val legacy = BackupCodec.decode("{\"app\":\"zenkit-notes\",\"notes\":[{\"title\":\"旧备份\",\"blocks\":\"[]\"}]}")
        assertNull(legacy!!.notes.single().archivedAt)
    }

    @Test
    fun `invalid or foreign backups are rejected`() {
        assertNull(BackupCodec.decode("not json"))
        assertNull(BackupCodec.decode("{\"app\":\"other\"}"))
        assertTrue(BackupCodec.decode("{\"app\":\"zenkit-notes\",\"notes\":[]}")?.notes?.isEmpty() == true)
        assertTrue(MiniJson.parseObject("{\"a\":\"\\u4f60\\u597d\\n\",\"b\":[1,2.5,true,null]}") != null)
    }

    @Test
    fun `objects without note or library lists are rejected`() {
        assertNull(BackupCodec.decode("{}"))
        assertNull(BackupCodec.decode("\"text\""))
        assertNull(BackupCodec.decode("{\"app\":\"zenkit-notes\"}"))
        assertNull(BackupCodec.decode("{\"notes\": 5}"))
        assertNull(BackupCodec.decode("{\"libraries\": \"x\"}"))
        assertNull(BackupCodec.decode("{\"notes\": {}, \"libraries\": []}"))

        // Empty backups produced by the app stay valid and have empty containers.
        val empty = BackupCodec.decode("{\"app\":\"zenkit-notes\",\"libraries\":[],\"notes\":[]}")
        assertTrue(empty != null && empty.notes.isEmpty() && empty.libraries.isEmpty())
        val librariesOnly = BackupCodec.decode("{\"libraries\":[{\"id\":1,\"name\":\"工作\"}]}")
        assertEquals(1, librariesOnly?.libraries?.size)
        assertTrue(librariesOnly?.notes?.isEmpty() == true)
    }

    @Test
    fun `malformed entries are skipped while valid records keep safe defaults`() {
        val payload = BackupCodec.decode(
            """
            {
              "app": "zenkit-notes",
              "libraries": [null, 5, {"name": "   "}, {"name": " 工作 ", "createdAt": "bad"}],
              "notes": [
                null,
                "not-an-object",
                {
                  "title": "只标题",
                  "tags": ["Work", "work", 5, " #生活 "],
                  "blocks": "{broken",
                  "libraryId": "missing"
                }
              ]
            }
            """.trimIndent(),
        )!!

        assertEquals(listOf(Library(id = 0, name = "工作", createdAt = 0)), payload.libraries)
        val note = payload.notes.single()
        assertEquals("只标题", note.title)
        assertTrue(note.blocks.isEmpty())
        assertEquals(listOf("Work", "生活"), note.tags)
        assertEquals(false, note.pinned)
        assertNull(note.libraryId)
        assertEquals(0L, note.createdAt)
        assertEquals(0L, note.updatedAt)
        assertNull(note.deletedAt)
    }

    @Test
    fun `backup with leading utf-8 bom is accepted`() {
        val raw = "{\"libraries\":[{\"id\":1,\"name\":\"工作\"}],\"notes\":[{\"title\":\"带 BOM\",\"blocks\":\"[]\"}]}"
        val payload = BackupCodec.decode("\uFEFF$raw")!!
        assertEquals(listOf("工作"), payload.libraries.map { it.name })
        assertEquals("带 BOM", payload.notes.single().title)

        // Whitespace before the BOM and after it is still tolerated.
        assertTrue(BackupCodec.decode(" \uFEFF {\"notes\":[]}")?.notes?.isEmpty() == true)
        // A file that only contains a BOM is not a valid backup.
        assertNull(BackupCodec.decode("\uFEFF"))
        // BOM inside the document is not stripped and remains invalid JSON.
        assertNull(BackupCodec.decode("\uFEFFnot json"))
    }

    @Test
    fun `backups without app marker are accepted and deletedAt survives`() {
        val payload = BackupCodec.decode(
            "{\"notes\":[{\"title\":\"回收站便签\",\"deletedAt\":123,\"libraryId\":4}]}",
        )!!

        assertTrue(payload.libraries.isEmpty())
        val note = payload.notes.single()
        assertEquals("回收站便签", note.title)
        assertEquals(123L, note.deletedAt)
        assertEquals(4L, note.libraryId)
        val blankApp = BackupCodec.decode("{\"app\":\"\",\"notes\":[]}")
        assertTrue(blankApp != null && blankApp.notes.isEmpty())
    }

    @Test
    fun `wrong field types fall back to safe defaults instead of crashing`() {
        val payload = BackupCodec.decode(
            """
            {
              "notes": [
                {
                  "id": "x",
                  "title": 5,
                  "blocks": ["not", "a", "string"],
                  "tags": [1, true, null],
                  "pinned": "yes",
                  "libraryId": "4",
                  "deletedAt": "old",
                  "createdAt": true,
                  "updatedAt": null
                }
              ],
              "libraries": [{"id": "1", "name": 7, "createdAt": "y"}]
            }
            """.trimIndent(),
        )!!

        // A library without a string name is skipped.
        assertTrue(payload.libraries.isEmpty())
        val note = payload.notes.single()
        assertEquals(0L, note.id)
        assertEquals("", note.title)
        assertTrue(note.blocks.isEmpty())
        assertTrue(note.tags.isEmpty())
        assertEquals(false, note.pinned)
        assertNull(note.libraryId)
        assertNull(note.deletedAt)
        assertEquals(0L, note.createdAt)
        assertEquals(0L, note.updatedAt)
    }

    @Test
    fun `nullable containers and unknown future fields are tolerated`() {
        val notesNull = BackupCodec.decode("{\"notes\": null, \"libraries\": [{\"name\": \"工作\"}]}")!!
        assertTrue(notesNull.notes.isEmpty())
        assertEquals(listOf("工作"), notesNull.libraries.map { it.name })

        val librariesNull = BackupCodec.decode("{\"notes\": [{\"title\": \"甲\"}], \"libraries\": null}")!!
        assertTrue(librariesNull.libraries.isEmpty())
        assertEquals("甲", librariesNull.notes.single().title)

        val future = BackupCodec.decode(
            "{\"app\":\"zenkit-notes\",\"version\":99,\"future\":{\"x\":1},\"notes\":[{\"title\":\"乙\",\"extra\":true}],\"libraries\":[]}",
        )!!
        assertEquals("乙", future.notes.single().title)
        assertEquals("丙", BackupCodec.decode("{\"notes\":[{\"title\":\"丙\"}]}")!!.notes.single().title)
    }

    @Test
    fun `encode writes metadata and null optional fields round trip`() {
        val note = Note(
            title = "无库便签",
            blocks = listOf(Block(id = 1, text = "正文")),
            createdAt = 10L,
            updatedAt = 20L,
        )
        val encoded = BackupCodec.encode(emptyList(), listOf(note), exportedAt = 1234L)
        assertTrue(encoded.contains("\"app\":\"zenkit-notes\""))
        assertTrue(encoded.contains("\"version\":2"))
        assertTrue(encoded.contains("\"exportedAt\":1234"))

        val decoded = BackupCodec.decode(encoded)!!
        val restored = decoded.notes.single()
        assertEquals("无库便签", restored.title)
        assertNull(restored.libraryId)
        assertNull(restored.deletedAt)
        assertTrue(decoded.libraries.isEmpty())
        assertEquals(10L, restored.createdAt)
        assertEquals(20L, restored.updatedAt)
        assertTrue(decoded.images.isEmpty())
    }

    @Test
    fun `embedded images round trip and unsafe or oversized entries are skipped`() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3)
        val jpg = ByteArray(16) { it.toByte() }
        val encoded = BackupCodec.encode(
            libraries = emptyList(),
            notes = emptyList(),
            exportedAt = 1L,
            images = linkedMapOf(
                "img_a.png" to png,
                "img_b.jpg" to jpg,
                "../evil.png" to byteArrayOf(1),
                "sub/dir.png" to byteArrayOf(1),
                ".hidden" to byteArrayOf(1),
                "中文.png" to byteArrayOf(1),
                "a..png" to byteArrayOf(1),
                "empty.png" to ByteArray(0),
                "too-big.png" to ByteArray(BackupCodec.MAX_IMAGE_BYTES + 1),
            ),
        )

        assertTrue(encoded.contains("\"version\":2"))
        assertTrue(encoded.contains("\"images\":{"))
        assertTrue(!encoded.contains("evil"))
        val decoded = BackupCodec.decode(encoded)!!
        assertEquals(setOf("img_a.png", "img_b.jpg"), decoded.images.keys)
        assertTrue(png.contentEquals(decoded.images.getValue("img_a.png")))
        assertTrue(jpg.contentEquals(decoded.images.getValue("img_b.jpg")))
    }

    @Test
    fun `version 1 backups without images decode with an empty image map`() {
        val payload = BackupCodec.decode(
            "{\"app\":\"zenkit-notes\",\"version\":1,\"libraries\":[{\"id\":1,\"name\":\"工作\"}],\"notes\":[{\"title\":\"旧备份\",\"blocks\":\"[]\"}]}",
        )!!
        assertTrue(payload.images.isEmpty())
        assertEquals("旧备份", payload.notes.single().title)
        assertEquals("工作", payload.libraries.single().name)
    }

    @Test
    fun `malformed image entries are skipped while valid images survive`() {
        val good = java.util.Base64.getEncoder().encodeToString(byteArrayOf(9, 8, 7))
        // Encoded as escaped JSON newlines so the parser yields a wrapped Base64 string.
        val wrapped = good.chunked(2).joinToString("\\n")
        val payload = BackupCodec.decode(
            """
            {
              "notes": [],
              "images": {
                "../evil.png": "$good",
                "ok.png": "$good",
                "wrapped.png": "$wrapped",
                "number.png": 5,
                "bad.png": "!!!notbase64",
                "empty.png": "",
                "blank.png": "   ",
                "null.png": null
              }
            }
            """.trimIndent(),
        )!!
        assertEquals(setOf("ok.png", "wrapped.png"), payload.images.keys)
        assertTrue(payload.images.getValue("ok.png").contentEquals(byteArrayOf(9, 8, 7)))
        assertTrue(payload.images.getValue("wrapped.png").contentEquals(byteArrayOf(9, 8, 7)))
    }

    @Test
    fun `non map images field is ignored and oversized base64 payloads are rejected`() {
        assertTrue(BackupCodec.decode("{\"notes\":[],\"images\":[1,2]}")!!.images.isEmpty())
        assertTrue(BackupCodec.decode("{\"notes\":[],\"images\":\"text\"}")!!.images.isEmpty())
        assertTrue(BackupCodec.decode("{\"notes\":[],\"images\":null}")!!.images.isEmpty())

        val tooLarge = "A".repeat(((BackupCodec.MAX_IMAGE_BYTES + 2) / 3) * 4 + 8)
        val payload = BackupCodec.decode("{\"notes\":[],\"images\":{\"huge.png\":\"$tooLarge\"}}")!!
        assertTrue(payload.images.isEmpty())
    }

    @Test
    fun `safe image names only allow plain ascii file names`() {
        assertTrue(BackupCodec.isSafeImageName("img_1234abcd_1700000000.jpg"))
        assertTrue(BackupCodec.isSafeImageName("A.png"))
        assertTrue(!BackupCodec.isSafeImageName(""))
        assertTrue(!BackupCodec.isSafeImageName(".png"))
        assertTrue(!BackupCodec.isSafeImageName("../a.png"))
        assertTrue(!BackupCodec.isSafeImageName("dir\\a.png"))
        assertTrue(!BackupCodec.isSafeImageName("a..b.png"))
        assertTrue(!BackupCodec.isSafeImageName("a b.png"))
        assertTrue(!BackupCodec.isSafeImageName("中文.png"))
        assertTrue(!BackupCodec.isSafeImageName("a".repeat(129)))
        assertTrue(BackupCodec.isSafeImageName("a".repeat(128)))
    }
}
