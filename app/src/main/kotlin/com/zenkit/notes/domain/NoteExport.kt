package com.zenkit.notes.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ExportColors {
    /** Index 0 means default text color. */
    val textColors: List<String> = listOf(
        "#1F1F1F",
        "#D9483F",
        "#E07A1F",
        "#B58900",
        "#2E9E5B",
        "#2F6FEB",
        "#8E4EC6",
    )

    /** Index 0 means no highlight. */
    val highlightColors: List<String> = listOf(
        "",
        "#FFF3B0",
        "#FFE0C2",
        "#FFD6E0",
        "#D9F2E0",
        "#D6E8FF",
        "#EADFFF",
    )
}

object NoteExport {
    private val fileTimeFormat = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT)

    fun toTxt(title: String, blocks: List<Block>): String = buildString {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) {
            append(cleanTitle).append("\n\n")
        }
        var number = 1
        var level = 0
        for (block in blocks) {
            val indent = BlockIndent.normalize(block.type, block.indent)
            if (block.type != BlockType.NUMBERED || indent != level) number = 1
            level = indent
            val pad = "  ".repeat(indent)
            // Empty image / table blocks are invisible (or skipped) elsewhere; never emit blank lines.
            if (block.type == BlockType.IMAGE && block.images.isEmpty()) continue
            if (block.type == BlockType.TABLE && (block.table == null || block.table.rowCount == 0)) continue
            val line = when (block.type) {
                BlockType.HEADING1, BlockType.HEADING2, BlockType.HEADING3, BlockType.SUBTITLE,
                BlockType.PARAGRAPH, BlockType.HIGHLIGHT, BlockType.CODE -> block.text
                BlockType.QUOTE -> "「${block.text}」"
                BlockType.TODO -> pad + (if (block.checked) "☑ " else "☐ ") + block.text
                BlockType.BULLET -> pad + "• " + block.text
                BlockType.NUMBERED -> pad + "${number++}. " + block.text
                BlockType.DIVIDER -> "————————"
                BlockType.IMAGE -> "[图片]"
                BlockType.TABLE -> block.table?.rows?.joinToString("\n") { row -> row.joinToString("\t") }.orEmpty()
            }
            if (block.type == BlockType.DIVIDER) {
                append(line).append("\n")
            } else {
                append(line).append("\n\n")
            }
        }
    }.trimEnd() + "\n"

    fun toMarkdown(title: String, blocks: List<Block>): String = buildString {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) {
            append("# ").append(cleanTitle).append("\n\n")
        }
        var number = 1
        var level = 0
        for (block in blocks) {
            val indent = BlockIndent.normalize(block.type, block.indent)
            if (block.type != BlockType.NUMBERED || indent != level) number = 1
            level = indent
            val pad = "  ".repeat(indent)
            when (block.type) {
                BlockType.HEADING1 -> append("## ").append(inlineMarkdown(block)).append("\n\n")
                BlockType.HEADING2 -> append("### ").append(inlineMarkdown(block)).append("\n\n")
                BlockType.HEADING3, BlockType.SUBTITLE -> append("#### ").append(inlineMarkdown(block)).append("\n\n")
                BlockType.TODO -> append(pad).append(if (block.checked) "- [x] " else "- [ ] ").append(inlineMarkdown(block)).append("\n")
                BlockType.BULLET -> append(pad).append("- ").append(inlineMarkdown(block)).append("\n")
                BlockType.NUMBERED -> append(pad).append("${number++}. ").append(inlineMarkdown(block)).append("\n")
                BlockType.QUOTE -> append("> ").append(inlineMarkdown(block)).append("\n\n")
                BlockType.DIVIDER -> append("---\n\n")
                BlockType.HIGHLIGHT -> append("== ").append(inlineMarkdown(block)).append(" ==\n\n")
                BlockType.CODE -> append("```\n").append(block.text).append("\n```\n\n")
                BlockType.IMAGE -> {
                    for (name in block.images) {
                        append("![图片](").append(name).append(")\n\n")
                    }
                }
                BlockType.TABLE -> {
                    val table = block.table
                    if (table != null && table.rowCount > 0) {
                        val cols = table.columnCount.coerceAtLeast(1)
                        for (r in 0 until table.rowCount) {
                            append("| ")
                            append((0 until cols).joinToString(" | ") { c -> mdCell(table.cell(r, c)) })
                            append(" |\n")
                            if (r == 0) {
                                append("| ")
                                append((0 until cols).joinToString(" | ") { "---" })
                                append(" |\n")
                            }
                        }
                        append("\n")
                    }
                }
                BlockType.PARAGRAPH -> append(inlineMarkdown(block)).append("\n\n")
            }
        }
    }.trimEnd() + "\n"

    fun toHtml(title: String, blocks: List<Block>): String = buildString {
        append("<!DOCTYPE html>\n<html lang=\"zh-CN\">\n<head>\n<meta charset=\"utf-8\">\n")
        append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
        append("<title>").append(htmlEscape(title.ifBlank { "便签" })).append("</title>\n")
        append(
            "<style>\n" +
                "body{font-family:-apple-system,'PingFang SC','Microsoft YaHei',sans-serif;max-width:760px;" +
                "margin:32px auto;padding:0 20px;color:#1f1f1f;line-height:1.75;background:#fff;}\n" +
                "h1{font-size:28px;}h2{font-size:24px;}h3{font-size:20px;}h4{font-size:17px;color:#555;}\n" +
                "blockquote{margin:12px 0;padding:8px 16px;border-left:4px solid #FE8B28;background:#FFF7EF;color:#444;}\n" +
                "pre{background:#F5F5F6;border-radius:10px;padding:12px 16px;overflow:auto;}\n" +
                "code{font-family:ui-monospace,Menlo,Consolas,monospace;font-size:14px;}\n" +
                "hr{border:none;border-top:1px solid #ddd;margin:20px 0;}\n" +
                ".todo{margin:4px 0;}.highlight{background:#FFF3B0;border-radius:8px;padding:8px 12px;}\n" +
                "table{border-collapse:collapse;margin:12px 0;width:100%;}\n" +
                "td,th{border:1px solid #ddd;padding:6px 10px;text-align:left;}\n" +
                ".image{color:#888;}\n" +
                "</style>\n</head>\n<body>\n",
        )
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) append("<h1>").append(htmlEscape(cleanTitle)).append("</h1>\n")
        var number = 1
        var level = 0
        for (block in blocks) {
            val indent = BlockIndent.normalize(block.type, block.indent)
            if (block.type != BlockType.NUMBERED || indent != level) number = 1
            level = indent
            val style = if (indent > 0) " style=\"margin-left:${indent * 20}px\"" else ""
            when (block.type) {
                BlockType.HEADING1 -> append("<h2>").append(inlineHtml(block)).append("</h2>\n")
                BlockType.HEADING2 -> append("<h3>").append(inlineHtml(block)).append("</h3>\n")
                BlockType.HEADING3, BlockType.SUBTITLE -> append("<h4>").append(inlineHtml(block)).append("</h4>\n")
                BlockType.PARAGRAPH -> append("<p>").append(inlineHtml(block)).append("</p>\n")
                BlockType.TODO -> append("<div class=\"todo\"").append(style).append(">")
                    .append(if (block.checked) "☑ " else "☐ ").append(inlineHtml(block)).append("</div>\n")
                BlockType.BULLET -> append("<ul").append(style).append("><li>").append(inlineHtml(block)).append("</li></ul>\n")
                BlockType.NUMBERED -> append("<ol start=\"${number++}\"").append(style).append("><li>")
                    .append(inlineHtml(block)).append("</li></ol>\n")
                BlockType.QUOTE -> append("<blockquote>").append(inlineHtml(block)).append("</blockquote>\n")
                BlockType.DIVIDER -> append("<hr>\n")
                BlockType.HIGHLIGHT -> append("<div class=\"highlight\">").append(inlineHtml(block)).append("</div>\n")
                BlockType.CODE -> append("<pre><code>").append(htmlEscape(block.text)).append("</code></pre>\n")
                BlockType.IMAGE -> if (block.images.isNotEmpty()) append("<p class=\"image\">[图片]</p>\n")
                BlockType.TABLE -> {
                    val table = block.table
                    if (table != null && table.rowCount > 0) {
                        append("<table>\n")
                        for (r in 0 until table.rowCount) {
                            append("<tr>")
                            for (c in 0 until table.columnCount.coerceAtLeast(1)) {
                                val tag = if (r == 0) "th" else "td"
                                append("<$tag>").append(htmlEscape(table.cell(r, c))).append("</$tag>")
                            }
                            append("</tr>\n")
                        }
                        append("</table>\n")
                    }
                }
            }
        }
        append("</body>\n</html>\n")
    }

    fun inlineMarkdown(block: Block): String = InlineFormat.segments(block.text, block.ranges).joinToString("") { seg ->
        var text = block.text.substring(seg.start, seg.end)
        if (text.isEmpty()) return@joinToString ""
        if (seg.strike) text = "~~$text~~"
        if (seg.underline) text = "<u>$text</u>"
        if (seg.italic) text = "*$text*"
        if (seg.bold) text = "**$text**"
        if (seg.highlight in 1..6) text = "==$text=="
        text
    }

    fun inlineHtml(block: Block): String = InlineFormat.segments(block.text, block.ranges).joinToString("") { seg ->
        val escaped = htmlEscape(block.text.substring(seg.start, seg.end))
        if (escaped.isEmpty()) return@joinToString ""
        val sb = StringBuilder(escaped)
        if (seg.bold) sb.insert(0, "<strong>").append("</strong>")
        if (seg.italic) sb.insert(0, "<em>").append("</em>")
        if (seg.underline) sb.insert(0, "<u>").append("</u>")
        if (seg.strike) sb.insert(0, "<s>").append("</s>")
        if (seg.color in 1..6) sb.insert(0, "<span style=\"color:${ExportColors.textColors[seg.color]}\">").append("</span>")
        if (seg.highlight in 1..6) {
            sb.insert(0, "<mark style=\"background:${ExportColors.highlightColors[seg.highlight]}\">").append("</mark>")
        }
        sb.toString()
    }

    fun htmlEscape(text: String): String = buildString(text.length + 16) {
        for (ch in text) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                else -> append(ch)
            }
        }
    }

    /**
     * Single-line header repeated at the top of every PDF page. Whitespace is collapsed and
     * overly long titles are cut by code point with an ellipsis; blank titles render nothing.
     */
    fun pdfHeaderTitle(title: String): String {
        val clean = TextUtil.collapseWhitespace(title)
        if (clean.isEmpty()) return ""
        val codePoints = clean.codePointCount(0, clean.length)
        if (codePoints <= PDF_HEADER_MAX_CODE_POINTS) return clean
        val end = clean.offsetByCodePoints(0, PDF_HEADER_MAX_CODE_POINTS - 1)
        return clean.substring(0, end) + "…"
    }

    /** Footer printed at the bottom of every PDF page. */
    fun pdfFooterText(page: Int, total: Int): String = "第 $page 页 / 共 $total 页"

    fun exportFileName(
        prefix: String,
        title: String,
        extension: String,
        nowMillis: Long,
        zone: ZoneId,
    ): String {
        val raw = title.trim()
            .map { ch -> if (ch in "\\/:*?\"<>|" || ch.isISOControl()) ' ' else ch }
            .joinToString("")
            .trim()
            .replace(Regex("\\s+"), "-")
        val safe = TextUtil.takeCodePoints(raw, 32).trimEnd('-')
        val stamp = fileTimeFormat.format(Instant.ofEpochMilli(nowMillis).atZone(zone))
        return if (safe.isEmpty()) "$prefix-$stamp.$extension" else "$prefix-$safe-$stamp.$extension"
    }

    private const val PDF_HEADER_MAX_CODE_POINTS = 40

    private fun mdCell(value: String): String = value.replace("|", "\\|").replace("\n", " ").trim()
}
