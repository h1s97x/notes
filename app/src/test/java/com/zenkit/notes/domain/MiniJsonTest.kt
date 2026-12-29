package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MiniJsonTest {
    @Test
    fun `round trips nested values and escapes`() {
        val value = linkedMapOf(
            "title" to "带\"引号\"\n换行\t制表\\斜杠",
            "emoji" to "😀 中文",
            "control" to "\u0001",
            "list" to listOf(1, 2.5, true, null, "text"),
            "nested" to linkedMapOf("long" to 9_000_000_000L, "zero" to 0),
        )

        val encoded = MiniJson.stringify(value)
        val decoded = MiniJson.parse(encoded) as Map<*, *>

        assertEquals(value["title"], decoded["title"])
        assertEquals("😀 中文", decoded["emoji"])
        assertEquals("\u0001", decoded["control"])
        assertEquals(listOf(1.0, 2.5, true, null, "text"), decoded["list"])
        val nested = decoded["nested"] as Map<*, *>
        assertEquals(9_000_000_000L, (nested["long"] as Number).toLong())
        assertEquals(0.0, nested["zero"])
        assertTrue(encoded.contains("\\u0001"))
        assertTrue(encoded.contains("\\\"引号\\\""))
    }

    @Test
    fun `whole doubles are written without decimal point and non finite values become null`() {
        assertEquals("3", MiniJson.stringify(3.0))
        assertEquals("2.5", MiniJson.stringify(2.5))
        assertEquals("2", MiniJson.stringify(2.0f))
        assertEquals("null", MiniJson.stringify(Double.NaN))
        assertEquals("null", MiniJson.stringify(Double.POSITIVE_INFINITY))
        assertEquals("null", MiniJson.stringify(Float.NEGATIVE_INFINITY))
        assertEquals("{\"a\":[null,null]}", MiniJson.stringify(mapOf("a" to listOf(Double.NaN, Double.NEGATIVE_INFINITY))))
    }

    @Test
    fun `parser decodes escapes and whitespace`() {
        val parsed = MiniJson.parse(" { \"a\" : \"\\u4f60\\u597d\\/\\b\\f\\r\\n\\t\" , \"b\" : [ true , -1.5e2 ] } ")

        val obj = parsed as Map<*, *>
        assertEquals("你好/\b\u000C\r\n\t", obj["a"])
        assertEquals(listOf(true, -150.0), obj["b"])
    }

    @Test
    fun `malformed input fails parsing and parseOrNull returns null`() {
        listOf(
            "",
            "   ",
            "{broken",
            "{\"a\":}",
            "[1,]",
            "\"unterminated",
            "true false",
            "{\"a\":1} trailing",
            "{\"a\": tru}",
            "\"bad \\x escape\"",
            "\"\\u12\"",
            "1e999",
            "1e",
            "-",
            "NaN",
        ).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("expected failure for: $raw") { MiniJson.parse(raw) }
            assertNull(MiniJson.parseOrNull(raw), "expected null for: $raw")
            assertNull(MiniJson.parseObject(raw), "expected null object for: $raw")
        }
    }

    @Test
    fun `typed field helpers use safe fallbacks`() {
        val obj = MiniJson.parseObject(
            "{\"s\":\"文字\",\"n\":12,\"d\":2.9,\"b\":true,\"o\":{\"k\":1},\"l\":[1,\"x\"]}",
        )!!

        assertEquals("文字", obj.str("s"))
        assertEquals("默认", obj.str("missing", "默认"))
        assertEquals("默认", obj.str("n", "默认"))
        assertEquals(12L, obj.long("n"))
        assertEquals(2, obj.int("d"))
        assertEquals(42L, obj.long("missing", 42L))
        assertEquals(true, obj.bool("b"))
        assertEquals(true, obj.bool("missing", true))
        assertEquals(mapOf("k" to 1.0), obj.obj("o"))
        assertNull(obj.obj("s"))
        assertEquals(listOf(1.0, "x"), obj.list("l"))
        assertTrue(obj.list("missing").isEmpty())
    }

    @Test
    fun `escaped surrogate pairs empty containers and duplicate keys are handled`() {
        assertEquals("😀", MiniJson.parse("\"\\ud83d\\ude00\""))
        assertEquals(
            "{\"neg\":-0.5,\"list\":[],\"map\":{}}",
            MiniJson.stringify(linkedMapOf("neg" to -0.5, "list" to emptyList<String>(), "map" to emptyMap<String, Any?>())),
        )
        assertEquals(2.0, MiniJson.parseObject("{\"a\":1,\"a\":2}")!!["a"])
    }

    @Test
    fun `unpaired surrogates are escaped and survive utf-8 round trips`() {
        val raw = "前" + 0xD83D.toChar() + "后" + 0xDE00.toChar() + "尾"
        val encoded = MiniJson.stringify(raw)

        assertTrue(encoded.contains("\\ud83d"))
        assertTrue(encoded.contains("\\ude00"))
        assertEquals(encoded, String(encoded.toByteArray(Charsets.UTF_8), Charsets.UTF_8))
        assertEquals(raw, MiniJson.parse(encoded))
        assertTrue(MiniJson.stringify("😀").contains("😀"))
    }

    @Test
    fun `additional malformed inputs are rejected`() {
        listOf(
            "{",
            "[",
            "{\"a\":1",
            "[1,2",
            "{\"a\":1,}",
            "[,1]",
            "{\"a\" 1}",
            "{\"a\":1 \"b\":2}",
            "truex",
            "nul",
            "\"\\uZZZZ\"",
            "\"\\u12G4\"",
            "\"\\u123\"",
            "]",
            "}",
        ).forEach { raw ->
            assertFailsWith<IllegalArgumentException>("expected failure for: $raw") { MiniJson.parse(raw) }
            assertNull(MiniJson.parseOrNull(raw), "expected null for: $raw")
        }
    }

    @Test
    fun `parseObject accepts only json objects and empty containers parse cleanly`() {
        assertNull(MiniJson.parseObject("[]"))
        assertNull(MiniJson.parseObject("[1]"))
        assertNull(MiniJson.parseObject("5"))
        assertNull(MiniJson.parseObject("\"text\""))
        assertEquals(emptyMap<String, Any?>(), MiniJson.parse(" { } "))
        assertEquals(emptyList<Any?>(), MiniJson.parse(" [ ] "))
        val nested = MiniJson.parse("[[],{}]") as List<*>
        assertEquals(emptyList<Any?>(), nested[0])
        assertEquals(emptyMap<String, Any?>(), nested[1])
    }

    @Test
    fun `nesting depth is capped so deeply nested input fails cleanly`() {
        val depth = MiniJson.MAX_DEPTH
        val maxArrays = "[".repeat(depth) + "]".repeat(depth)
        assertTrue(MiniJson.parse(maxArrays) is List<*>)
        val maxObjects = "{\"a\":".repeat(depth) + "1" + "}".repeat(depth)
        assertTrue(MiniJson.parse(maxObjects) is Map<*, *>)

        val tooDeepArrays = "[".repeat(depth + 1) + "]".repeat(depth + 1)
        assertFailsWith<IllegalArgumentException> { MiniJson.parse(tooDeepArrays) }
        assertNull(MiniJson.parseOrNull(tooDeepArrays))

        val tooDeepObjects = "{\"a\":".repeat(depth + 1) + "1" + "}".repeat(depth + 1)
        assertFailsWith<IllegalArgumentException> { MiniJson.parse(tooDeepObjects) }
        assertNull(MiniJson.parseObject(tooDeepObjects))

        // Hostile input far beyond the cap is rejected without overflowing the stack.
        val hostile = "[".repeat(50_000)
        assertFailsWith<IllegalArgumentException> { MiniJson.parse(hostile) }
        assertNull(MiniJson.parseOrNull(hostile))
    }

    @Test
    fun `stringify converts map keys and accepts any iterable and unknown objects`() {
        assertEquals(
            "{\"1\":\"a\",\"true\":null}",
            MiniJson.stringify(linkedMapOf(1 to "a", true to null)),
        )
        assertEquals("[\"a\",\"b\"]", MiniJson.stringify(linkedSetOf("a", "b")))
        assertEquals("\"x\"", MiniJson.stringify(StringBuilder("x")))
    }
}
