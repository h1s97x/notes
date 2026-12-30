package com.zenkit.notes.domain

import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NoteExportTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = ZonedDateTime.of(2026, 12, 28, 15, 30, 0, 0, zone).toInstant().toEpochMilli()

    private val blocks = listOf(
        Block(id = 1, type = BlockType.HEADING1, text = "今天计划"),
        Block(id = 2, type = BlockType.TODO, text = "买牛奶", checked = true),
        Block(id = 3, type = BlockType.TODO, text = "写周报"),
        Block(
            id = 4,
            type = BlockType.PARAGRAPH,
            text = "很重要",
            ranges = listOf(InlineRange(0, 3, bold = true, color = 1, highlight = 1)),
        ),
        Block(id = 5, type = BlockType.DIVIDER),
        Block(
            id = 6,
            type = BlockType.TABLE,
            table = TableData(listOf(listOf("项目", "金额"), listOf("午餐", "25|30"))),
        ),
        Block(id = 7, type = BlockType.CODE, text = "fun main() {}"),
        Block(id = 8, type = BlockType.IMAGE, images = listOf("a.jpg")),
        Block(id = 9, type = BlockType.QUOTE, text = "引用一句话"),
    )

    @Test
    fun `markdown export includes block syntax and inline markers`() {
        val md = NoteExport.toMarkdown("周末 计划", blocks)

        assertTrue(md.startsWith("# 周末 计划\n\n"))
        assertTrue(md.contains("## 今天计划"))
        assertTrue(md.contains("- [x] 买牛奶"))
        assertTrue(md.contains("- [ ] 写周报"))
        assertTrue(md.contains("==**很重要**=="))
        assertTrue(md.contains("---"))
        assertTrue(md.contains("| 项目 | 金额 |"))
        assertTrue(md.contains("| --- | --- |"))
        assertTrue(md.contains("25\\|30"))
        assertTrue(md.contains("```\nfun main() {}\n```"))
        assertTrue(md.contains("![图片](a.jpg)"))
        assertTrue(md.contains("> 引用一句话"))
    }

    @Test
    fun `html export escapes markup and keeps inline styles`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.PARAGRAPH, text = "a < b & c", ranges = listOf(InlineRange(0, 1, bold = true, strike = true, highlight = 2))),
            Block(id = 2, type = BlockType.TODO, text = "任务", checked = true),
            Block(id = 3, type = BlockType.CODE, text = "<script>"),
        )
        val html = NoteExport.toHtml("<测试>", blocks)

        assertTrue(html.contains("<title>&lt;测试&gt;</title>"))
        assertTrue(html.contains("&lt; b &amp; c"))
        assertTrue(html.contains("<strong>a</strong>"))
        assertTrue(html.contains("<s>"))
        assertTrue(html.contains("<mark style=\"background:"))
        assertTrue(html.contains("☑ 任务"))
        assertTrue(html.contains("<pre><code>&lt;script&gt;</code></pre>"))
    }

    @Test
    fun `txt export keeps readable structure`() {
        val txt = NoteExport.toTxt("标题", blocks)

        assertTrue(txt.startsWith("标题\n\n"))
        assertTrue(txt.contains("☑ 买牛奶"))
        assertTrue(txt.contains("☐ 写周报"))
        assertTrue(txt.contains("午餐\t25|30"))
        assertTrue(txt.contains("[图片]"))
        assertTrue(txt.endsWith("\n"))
        assertFalse(txt.contains("\n\n\n"))
    }

    @Test
    fun `pdf header and footer text follow chinese conventions`() {
        assertEquals("周末 计划", NoteExport.pdfHeaderTitle("  周末 \n\t 计划  "))
        assertEquals("", NoteExport.pdfHeaderTitle("   \n "))
        val longTitle = "计".repeat(60)
        val header = NoteExport.pdfHeaderTitle(longTitle)
        assertEquals(40, header.codePointCount(0, header.length))
        assertTrue(header.endsWith("…"))
        assertEquals(39, header.dropLast(1).length)
        // Emoji outside the BMP never gets cut in half.
        val emoji = "😀".repeat(45)
        val emojiHeader = NoteExport.pdfHeaderTitle(emoji)
        assertEquals(40, emojiHeader.codePointCount(0, emojiHeader.length))
        assertEquals("第 2 页 / 共 5 页", NoteExport.pdfFooterText(2, 5))
    }

    @Test
    fun `export file name sanitizes illegal characters`() {
        val name = NoteExport.exportFileName("便签", " 周末/计划: A?B*C ", "md", now, zone)
        val untitled = NoteExport.exportFileName("便签", "   ", "txt", now, zone)
        val backup = NoteExport.exportFileName("zenkit-notes-backup", "", "json", now, zone)

        assertEquals("便签-周末-计划-A-B-C-20261228-1530.md", name)
        assertEquals("便签-20261228-1530.txt", untitled)
        assertEquals("zenkit-notes-backup-20261228-1530.json", backup)

        val control = NoteExport.exportFileName("便签", "周末\u0000计划\u0007A", "md", now, zone)
        assertEquals("便签-周末-计划-A-20261228-1530.md", control)
    }

    @Test
    fun `markdown export keeps every image in a multi image block and skips empty ones`() {
        val md = NoteExport.toMarkdown(
            "",
            listOf(
                Block(id = 1, type = BlockType.IMAGE, images = listOf("a.jpg", "b.png")),
                Block(id = 2, type = BlockType.IMAGE),
                Block(id = 3, type = BlockType.PARAGRAPH, text = "完"),
            ),
        )

        assertEquals("![图片](a.jpg)\n\n![图片](b.png)\n\n完\n", md)
    }

    @Test
    fun `txt and html export skip empty image blocks like markdown`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.IMAGE, images = listOf("a.jpg")),
            Block(id = 2, type = BlockType.IMAGE),
            Block(id = 3, type = BlockType.PARAGRAPH, text = "完"),
        )

        assertEquals("[图片]\n\n完\n", NoteExport.toTxt("", blocks))

        val html = NoteExport.toHtml("", blocks)
        assertEquals(1, html.split("<p class=\"image\">").size - 1)
        assertTrue(html.contains("<p>完</p>"))

        // Notes whose only blocks are empty images export no placeholder at all.
        val emptyImages = listOf(Block(id = 1, type = BlockType.IMAGE))
        assertEquals("\n", NoteExport.toTxt("", emptyImages))
        assertFalse(NoteExport.toHtml("", emptyImages).contains("class=\"image\""))
    }

    @Test
    fun `header collapses ideographic spaces and long emoji file names stay intact`() {
        assertEquals("周末 计划", NoteExport.pdfHeaderTitle("周末　计划"))
        assertEquals("", NoteExport.pdfHeaderTitle("　 "))

        val emojiName = NoteExport.exportFileName("便签", "😀".repeat(40), "md", now, zone)
        assertEquals("便签-" + "😀".repeat(32) + "-20261228-1530.md", emojiName)

        // Truncating right after a separator should not leave a dangling dash.
        val dashed = NoteExport.exportFileName("便签", "a".repeat(31) + " b", "txt", now, zone)
        assertEquals("便签-" + "a".repeat(31) + "-20261228-1530.txt", dashed)
    }

    @Test
    fun `numbered lists restart after interruption and empty notes export safely`() {
        val numbered = listOf(
            Block(id = 1, type = BlockType.NUMBERED, text = "一"),
            Block(id = 2, type = BlockType.NUMBERED, text = "二"),
            Block(id = 3, type = BlockType.PARAGRAPH, text = "中断"),
            Block(id = 4, type = BlockType.NUMBERED, text = "重新开始"),
        )
        val md = NoteExport.toMarkdown("", numbered)
        assertTrue(md.contains("1. 一"))
        assertTrue(md.contains("2. 二"))
        assertTrue(md.contains("1. 重新开始"))

        val html = NoteExport.toHtml("", numbered)
        assertTrue(html.contains("<ol start=\"1\"><li>一</li></ol>"))
        assertTrue(html.contains("<ol start=\"2\"><li>二</li></ol>"))
        assertTrue(NoteExport.toHtml("", emptyList()).contains("<title>便签</title>"))
        assertEquals("\n", NoteExport.toTxt("", emptyList()))
    }

    @Test
    fun `tables without content are skipped in markdown and html`() {
        val blocks = listOf(
            Block(id = 1, text = "前"),
            Block(id = 2, type = BlockType.TABLE, table = null),
            Block(id = 3, type = BlockType.TABLE, table = TableData(emptyList())),
            Block(id = 4, text = "后"),
        )

        assertEquals("前\n\n后\n", NoteExport.toMarkdown("", blocks))
        val html = NoteExport.toHtml("", blocks)
        assertFalse(html.contains("<table>"))
        assertTrue(html.contains("<p>前</p>"))
        assertTrue(html.contains("<p>后</p>"))

        // TXT follows the same rule and does not leave extra blank lines behind.
        val txt = NoteExport.toTxt("", blocks + Block(id = 5, type = BlockType.IMAGE))
        assertEquals("前\n\n后\n", txt)
        assertFalse(txt.contains("\n\n\n"))
    }

    @Test
    fun `inline styles nest consistently and out of range colors are ignored`() {
        val full = Block(
            id = 1,
            text = "abc",
            ranges = listOf(
                InlineRange(0, 3, bold = true, italic = true, underline = true, strike = true, highlight = 1, color = 5),
            ),
        )
        assertEquals("==***<u>~~abc~~</u>***==", NoteExport.inlineMarkdown(full))
        assertEquals(
            "<mark style=\"background:#FFF3B0\"><span style=\"color:#2F6FEB\"><s><u><em><strong>abc</strong></em></u></s></span></mark>",
            NoteExport.inlineHtml(full),
        )

        // Invalid palette indices from imported data do not produce markers in markdown or html.
        val outOfRange = Block(
            id = 2,
            text = "abc",
            ranges = listOf(InlineRange(0, 3, color = 9, highlight = 7)),
        )
        assertEquals("abc", NoteExport.inlineMarkdown(outOfRange))
        assertEquals("abc", NoteExport.inlineHtml(outOfRange))
    }

    @Test
    fun `blank or symbol only titles fall back to the timestamped file name`() {
        assertEquals("便签-20261228-1530.md", NoteExport.exportFileName("便签", "///***???", "md", now, zone))
        assertEquals("便签-20261228-1530.md", NoteExport.exportFileName("便签", "----", "md", now, zone))
        assertEquals("便签-20261228-1530.md", NoteExport.exportFileName("便签", "   ", "md", now, zone))
    }

    @Test
    fun `ragged tables pad missing cells consistently across exports`() {
        val block = Block(
            id = 1,
            type = BlockType.TABLE,
            table = TableData(listOf(listOf("a", "b"), listOf("c"))),
        )

        assertEquals("a\tb\nc\n", NoteExport.toTxt("", listOf(block)))
        assertEquals("| a | b |\n| --- | --- |\n| c |  |\n", NoteExport.toMarkdown("", listOf(block)))
        val html = NoteExport.toHtml("", listOf(block))
        assertTrue(html.contains("<tr><th>a</th><th>b</th></tr>"))
        assertTrue(html.contains("<tr><td>c</td><td></td></tr>"))
    }

    @Test
    fun `markdown table cells escape pipes and flatten newlines`() {
        val block = Block(
            id = 1,
            type = BlockType.TABLE,
            table = TableData(listOf(listOf("a|b", "x\ny"))),
        )

        assertEquals("| a\\|b | x y |\n| --- | --- |\n", NoteExport.toMarkdown("", listOf(block)))
    }

    @Test
    fun `html and markdown cover highlight bullet subtitle quote and code blocks`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.HEADING2, text = "二级"),
            Block(id = 2, type = BlockType.HEADING3, text = "三级"),
            Block(id = 3, type = BlockType.SUBTITLE, text = "副标题"),
            Block(id = 4, type = BlockType.BULLET, text = "条目"),
            Block(id = 5, type = BlockType.HIGHLIGHT, text = "重点"),
            Block(id = 6, type = BlockType.QUOTE, text = "引用"),
            Block(id = 7, type = BlockType.CODE, text = "**not bold** <tag>"),
        )

        val md = NoteExport.toMarkdown("", blocks)
        assertTrue(md.contains("### 二级"))
        assertTrue(md.contains("#### 三级"))
        assertTrue(md.contains("#### 副标题"))
        assertTrue(md.contains("- 条目"))
        assertTrue(md.contains("== 重点 =="))
        assertTrue(md.contains("> 引用"))
        assertTrue(md.contains("```\n**not bold** <tag>\n```"))

        val html = NoteExport.toHtml("", blocks)
        assertTrue(html.contains("<h3>二级</h3>"))
        assertTrue(html.contains("<h4>三级</h4>"))
        assertTrue(html.contains("<h4>副标题</h4>"))
        assertTrue(html.contains("<ul><li>条目</li></ul>"))
        assertTrue(html.contains("<div class=\"highlight\">重点</div>"))
        assertTrue(html.contains("<blockquote>引用</blockquote>"))
        assertTrue(html.contains("<pre><code>**not bold** &lt;tag&gt;</code></pre>"))
    }

    @Test
    fun `html escapes quotes in titles and falls back for blank titles`() {
        val html = NoteExport.toHtml("\"引号\" & <尖括号>", emptyList())
        assertTrue(html.contains("<title>&quot;引号&quot; &amp; &lt;尖括号&gt;</title>"))
        assertTrue(html.contains("<h1>&quot;引号&quot; &amp; &lt;尖括号&gt;</h1>"))

        val blank = NoteExport.toHtml("   ", emptyList())
        assertTrue(blank.contains("<title>便签</title>"))
        assertFalse(blank.contains("<h1>"))
    }

    @Test
    fun `pdf header leaves titles at the limit untouched and truncates past it`() {
        val exact = "计".repeat(40)
        assertEquals(exact, NoteExport.pdfHeaderTitle(exact))
        assertEquals("计".repeat(39) + "…", NoteExport.pdfHeaderTitle("计".repeat(41)))
    }

    @Test
    fun `export file names collapse internal whitespace and keep the limit exact`() {
        assertEquals(
            "便签-A-B-C-20261228-1530.md",
            NoteExport.exportFileName("便签", "A\tB\nC", "md", now, zone),
        )
        assertEquals(
            "便签-" + "a".repeat(32) + "-20261228-1530.md",
            NoteExport.exportFileName("便签", "a".repeat(32), "md", now, zone),
        )
    }

    @Test
    fun `txt divider is followed by a single newline before the next block`() {
        val txt = NoteExport.toTxt(
            "",
            listOf(
                Block(id = 1, type = BlockType.DIVIDER),
                Block(id = 2, text = "正文"),
            ),
        )

        assertEquals("————————\n正文\n", txt)
    }

    @Test
    fun `exports keep list indent and restart numbering per level`() {
        val blocks = listOf(
            Block(id = 1, type = BlockType.NUMBERED, text = "一级一"),
            Block(id = 2, type = BlockType.NUMBERED, text = "二级一", indent = 1),
            Block(id = 3, type = BlockType.NUMBERED, text = "二级二", indent = 1),
            Block(id = 4, type = BlockType.NUMBERED, text = "一级二"),
            Block(id = 5, type = BlockType.TODO, text = "子任务", indent = 2),
            Block(id = 6, type = BlockType.BULLET, text = "子条目", indent = 1),
        )

        val txt = NoteExport.toTxt("", blocks)
        assertTrue(txt.contains("1. 一级一\n\n  1. 二级一\n\n  2. 二级二\n\n1. 一级二"))
        assertTrue(txt.contains("    ☐ 子任务"))
        assertTrue(txt.contains("  • 子条目"))

        val md = NoteExport.toMarkdown("", blocks)
        assertTrue(md.contains("1. 一级一\n  1. 二级一\n  2. 二级二\n1. 一级二"))
        assertTrue(md.contains("    - [ ] 子任务"))
        assertTrue(md.contains("  - 子条目"))

        val html = NoteExport.toHtml("", blocks)
        assertTrue(html.contains("<ol start=\"1\" style=\"margin-left:20px\"><li>二级一</li></ol>"))
        assertTrue(html.contains("<ol start=\"2\" style=\"margin-left:20px\"><li>二级二</li></ol>"))
        assertTrue(html.contains("<ol start=\"1\"><li>一级二</li></ol>"))
        assertTrue(html.contains("<div class=\"todo\" style=\"margin-left:40px\">☐ 子任务</div>"))
        assertTrue(html.contains("<ul style=\"margin-left:20px\"><li>子条目</li></ul>"))
    }
}
