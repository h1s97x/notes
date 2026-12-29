package com.zenkit.notes.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TagParserTest {
    @Test
    fun `parses common separators and hashes`() {
        assertEquals(
            listOf("工作", "生活", "旅行", "灵感"),
            TagParser.parse(" #工作，生活、旅行; 灵感 "),
        )
    }

    @Test
    fun `deduplicates tags ignoring case and keeps first spelling`() {
        assertEquals(
            listOf("Work", "生活"),
            TagParser.parse("Work work WORK 生活"),
        )
    }

    @Test
    fun `limits tag count and length`() {
        val parsed = TagParser.parse("一二三四五六七八九十十一十二 二 三 四 五 六 七 八 九")

        assertEquals(8, parsed.size)
        assertEquals(12, parsed.first().codePointCount(0, parsed.first().length))
    }

    @Test
    fun `strips control characters and ignores empty input`() {
        assertEquals(listOf("标签"), TagParser.parse("标\u0000签"))
        assertEquals(emptyList(), TagParser.parse(" ,，、## "))
    }

    @Test
    fun `append adds normalized tag without duplicates`() {
        assertEquals("工作 生活", TagParser.append("工作", "生活"))
        assertEquals("工作 生活", TagParser.append("工作 生活", "工作"))
    }

    @Test
    fun `remove deletes matching tag ignoring case`() {
        assertEquals("生活", TagParser.remove("Work 生活", "work"))
    }

    @Test
    fun `codec round trips tags`() {
        val tags = listOf("工作", "生活", "灵感")

        assertEquals(tags, TagCodec.decode(TagCodec.encode(tags)))
        assertEquals(emptyList(), TagCodec.decode(""))
    }

    @Test
    fun `append and remove keep the tag limit`() {
        val full = "一 二 三 四 五 六 七 八"

        assertEquals(full, TagParser.append(full, "九"))
        assertEquals(full, TagParser.append(full, "三"))
        assertEquals("一 三", TagParser.remove("一 二 三", "二"))
    }

    @Test
    fun `emoji tags are capped by code point without splitting pairs`() {
        val tag = TagParser.parse("😀".repeat(15)).single()

        assertEquals("😀".repeat(12), tag)
        assertEquals(12, tag.codePointCount(0, tag.length))
    }

    @Test
    fun `parse accepts ideographic spaces and repeated hash markers`() {
        assertEquals(listOf("工作", "生活", "灵感"), TagParser.parse("工作　生活 ## 灵感"))
        assertEquals(listOf("工作", "生活"), TagParser.parse("#工作#生活"))
        assertEquals(emptyList(), TagParser.parse("# # 　"))
    }

    @Test
    fun `codec normalizes tags and decodes legacy separators`() {
        val encoded = TagCodec.encode(listOf(" Work ", "work", "#生活", "", "a\u0000b"))

        assertEquals("Work\u001F生活\u001Fab", encoded)
        assertEquals(listOf("Work", "生活", "ab"), TagCodec.decode(encoded))
        // Older rows stored raw names separated by the unit separator; decoding still normalizes.
        assertEquals(listOf("工作", "Work"), TagCodec.decode("工作\u001F工作\u001FWork"))
        assertEquals(emptyList(), TagCodec.decode("\u001F \u001F"))
        assertTrue(TagCodec.decode("\u001F").isEmpty())

        // Encoding applies the same eight-tag cap as manual input.
        assertEquals(8, TagCodec.encode((1..12).map { "标签$it" }).split('\u001F').size)
    }

    @Test
    fun `append and remove handle blanks duplicates and unknown tags`() {
        assertEquals("工作", TagParser.append("工作", "  "))
        assertEquals("灵感", TagParser.append("", "#灵感 灵感"))
        assertEquals("生活", TagParser.remove("Work  work   生活", "WORK"))
        assertEquals("工作", TagParser.remove("工作", "不存在"))
        assertEquals("", TagParser.remove("   ", "工作"))
    }
}
