package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlockCodecTest {
    @Test
    fun `round trips every block attribute`() {
        val blocks = listOf(
            Block(
                id = 7,
                type = BlockType.TODO,
                text = "买牛奶",
                checked = true,
                ranges = listOf(InlineRange(0, 2, bold = true, underline = true, color = 3, highlight = 2)),
            ),
            Block(id = 8, type = BlockType.IMAGE, images = listOf("a.jpg", "b.png")),
            Block(
                id = 9,
                type = BlockType.TABLE,
                table = TableData(listOf(listOf("列1", "列2"), listOf("值1", "值2"))),
            ),
            Block(id = 10, type = BlockType.DIVIDER),
            Block(id = 11, type = BlockType.CODE, text = "val x = 1\nval y = 2", ranges = listOf(InlineRange(0, 3, bold = true))),
        )

        val encoded = BlockCodec.encode(blocks)
        val decoded = BlockCodec.decode(encoded)

        assertEquals(blocks.size, decoded.size)
        assertEquals(BlockType.TODO, decoded[0].type)
        assertTrue(decoded[0].checked)
        assertEquals(listOf(InlineRange(0, 2, bold = true, underline = true, color = 3, highlight = 2)), decoded[0].ranges)
        assertEquals(listOf("a.jpg", "b.png"), decoded[1].images)
        assertEquals("值2", decoded[2].table?.cell(1, 1))
        assertEquals(BlockType.DIVIDER, decoded[3].type)
        assertTrue(decoded[4].ranges.isEmpty(), "code blocks drop inline styles")
        assertEquals("val x = 1\nval y = 2", decoded[4].text)
    }

    @Test
    fun `legacy content becomes one paragraph per line`() {
        val blocks = BlockCodec.fromLegacyContent("第一行\n第二行\n第三行")

        assertEquals(3, blocks.size)
        assertEquals("第二行", blocks[1].text)
        assertEquals(BlockType.PARAGRAPH, blocks[1].type)
        assertEquals(listOf(1L, 2L, 3L), blocks.map { it.id })
        assertTrue(BlockCodec.fromLegacyContent("   ").isEmpty())
    }

    @Test
    fun `legacy windows line endings become clean paragraph text`() {
        val blocks = BlockCodec.fromLegacyContent("第一行\r\n第二行\r第三行\n")

        assertEquals(listOf("第一行", "第二行", "第三行", ""), blocks.map { it.text })
    }

    @Test
    fun `broken json degrades to empty list`() {
        assertTrue(BlockCodec.decode("not json").isEmpty())
        assertTrue(BlockCodec.decode("").isEmpty())
        assertTrue(BlockCodec.decode("[{\"t\":\"UNKNOWN\"}]").single().type == BlockType.PARAGRAPH)
        assertNull(MiniJson.parseObject("{broken"))
    }

    @Test
    fun `checked flag is only kept on todo blocks`() {
        val decoded = BlockCodec.decode(
            """
            [
              {"id": 1, "t": "PARAGRAPH", "x": "字", "ck": true},
              {"id": 2, "t": "TODO", "x": "待办", "ck": true},
              {"id": 3, "t": "IMAGE", "im": ["a.jpg"], "ck": true},
              {"id": 4, "t": "TODO", "x": "未办", "ck": false}
            ]
            """.trimIndent(),
        )

        assertFalse(decoded[0].checked)
        assertTrue(decoded[1].checked)
        assertFalse(decoded[2].checked)
        assertFalse(decoded[3].checked)
    }

    @Test
    fun `non image blocks ignore stray image references`() {
        val decoded = BlockCodec.decode(
            """
            [
              {"id": 1, "t": "PARAGRAPH", "x": "字", "im": ["stale.jpg"]},
              {"id": 2, "t": "IMAGE", "im": ["a.jpg"]}
            ]
            """.trimIndent(),
        )

        assertTrue(decoded[0].images.isEmpty())
        assertEquals(listOf("a.jpg"), decoded[1].images)
    }

    @Test
    fun `duplicate or invalid ids are replaced and blank image names dropped`() {
        val decoded = BlockCodec.decode(
            """
            [
              {"id": 7, "x": "第一"},
              {"id": 7, "x": "重复"},
              {"id": 0, "x": "零"},
              {"id": -3, "x": "负数"},
              {"id": 2, "t": "IMAGE", "im": ["a.jpg", "", "  ", 5]},
              {"x": "缺省"}
            ]
            """.trimIndent(),
        )

        assertEquals(6, decoded.size)
        assertEquals(listOf(2L, 3L, 4L, 6L, 7L, 8L), decoded.map { it.id }.sorted())
        assertEquals(6, decoded.map { it.id }.distinct().size)
        assertEquals(7L, decoded[0].id)
        assertEquals("第一", decoded[0].text)
        assertTrue(decoded.all { it.id > 0L })
        assertEquals(listOf("a.jpg"), decoded[4].images)
    }

    @Test
    fun `duplicate extreme ids wrap to unused positive ids`() {
        val max = Long.MAX_VALUE
        val decoded = BlockCodec.decode(
            """
            [
              {"id": $max, "x": "甲"},
              {"id": $max, "x": "乙"},
              {"id": ${max - 1}, "x": "丙"},
              {"id": ${max - 1}, "x": "丁"}
            ]
            """.trimIndent(),
        )

        assertEquals(4, decoded.size)
        // JSON numbers near Long.MAX_VALUE are parsed as doubles and round up to the max value,
        // so every duplicate wraps to the next free small positive id instead of overflowing.
        assertEquals(listOf(1L, 2L, 3L, Long.MAX_VALUE), decoded.map { it.id }.sorted())
        assertTrue(decoded.all { it.id > 0L })
    }

    @Test
    fun `decode ignores non object entries and non list payloads`() {
        assertTrue(BlockCodec.decode("{}").isEmpty())
        assertTrue(BlockCodec.decode("null").isEmpty())
        assertTrue(BlockCodec.decode("[]").isEmpty())

        val blocks = BlockCodec.decode("[null, 5, \"x\", {\"id\": 4, \"x\": \"保留\"}]")
        assertEquals(1, blocks.size)
        assertEquals(4L, blocks.single().id)
        assertEquals("保留", blocks.single().text)
    }

    @Test
    fun `table fields tolerate loose rows and mixed cell types`() {
        val decoded = BlockCodec.decode(
            """
            [
              {"id": 1, "t": "TABLE", "tb": [["a", 2, null, true], "bad", ["b"]]},
              {"id": 2, "t": "TABLE", "tb": []},
              {"id": 3, "t": "TABLE", "tb": "oops"},
              {"id": 4, "t": "PARAGRAPH", "x": "字", "tb": [["ignored"]]}
            ]
            """.trimIndent(),
        )

        val table = decoded[0].table!!
        assertEquals(3, table.rowCount)
        // JSON numbers are parsed as doubles, so integral cells stringify with a trailing ".0".
        assertEquals(listOf("a", "2.0", "", "true"), table.rows[0])
        assertEquals(emptyList(), table.rows[1])
        assertEquals(listOf("b"), table.rows[2])
        assertEquals("", table.cell(1, 0))
        // Missing or malformed table payloads fall back to the default editable table.
        assertEquals(TableData(), decoded[1].table)
        assertEquals(TableData(), decoded[2].table)
        assertNull(decoded[3].table)
    }

    @Test
    fun `non text blocks drop hidden text and ranges`() {
        val decoded = BlockCodec.decode(
            """
            [
              {"id": 1, "t": "IMAGE", "x": "隐藏", "r": [{"s": 0, "e": 2, "b": true}], "im": ["a.jpg"]},
              {"id": 2, "t": "TABLE", "x": "隐藏", "r": [{"s": 0, "e": 2, "u": true}], "tb": [["a", "b"]]},
              {"id": 3, "t": "DIVIDER", "x": "隐藏", "r": [{"s": 0, "e": 2, "i": true}]},
              {"id": 4, "t": "CODE", "x": "代码", "r": [{"s": 0, "e": 2, "b": true}]}
            ]
            """.trimIndent(),
        )

        assertEquals(4, decoded.size)
        for (block in decoded.take(3)) {
            assertEquals("", block.text)
            assertTrue(block.ranges.isEmpty())
        }
        assertEquals(listOf("a.jpg"), decoded[0].images)
        assertEquals(TableData(listOf(listOf("a", "b"))), decoded[1].table)
        // Real text blocks keep their content, while code blocks still drop inline styles.
        assertEquals("代码", decoded[3].text)
        assertTrue(decoded[3].ranges.isEmpty())
    }

    @Test
    fun `malformed ranges are dropped and clipped while inverted ones vanish`() {
        val decoded = BlockCodec.decode(
            """
            [
              {
                "id": 1,
                "t": "PARAGRAPH",
                "x": "abcd",
                "r": [
                  null,
                  5,
                  {"s": 0, "e": 2},
                  {"s": 3, "e": 1, "b": true},
                  {"s": "x", "e": "y", "u": true},
                  {"s": -3, "e": 1, "b": true},
                  {"s": 2, "e": 99, "i": true}
                ]
              }
            ]
            """.trimIndent(),
        )

        assertEquals(
            listOf(InlineRange(0, 1, bold = true), InlineRange(2, 4, italic = true)),
            decoded.single().ranges,
        )
    }

    @Test
    fun `indent round trips for list items`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.TODO, text = "一级"),
            Block(id = 2, type = BlockType.BULLET, text = "二级", indent = 2),
            Block(id = 3, type = BlockType.NUMBERED, text = "三级", indent = BlockIndent.MAX),
        )

        val encoded = BlockCodec.encode(blocks)
        assertTrue(encoded.contains("\"in\""))

        assertEquals(listOf(0, 2, BlockIndent.MAX), BlockCodec.decode(encoded).map { it.indent })
    }

    @Test
    fun `decode clamps indent and drops it for non list blocks`() {
        val decoded = BlockCodec.decode(
            """
            [
              {"id": 1, "t": "TODO", "x": "太深", "in": 9},
              {"id": 2, "t": "PARAGRAPH", "x": "正文", "in": 2},
              {"id": 3, "t": "BULLET", "x": "负数", "in": -4},
              {"id": 4, "t": "TODO", "x": "旧数据"}
            ]
            """.trimIndent(),
        )

        assertEquals(listOf(BlockIndent.MAX, 0, 0, 0), decoded.map { it.indent })
    }

    @Test
    fun `encode omits the indent key for unindented blocks`() {
        val encoded = BlockCodec.encode(listOf(Block(id = 1, type = BlockType.TODO, text = "任务")))

        assertFalse(encoded.contains("\"in\""))
        assertEquals(0, BlockCodec.decode(encoded).single().indent)
    }
}
