package com.zenkit.notes.export

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import com.zenkit.notes.data.ImageStore
import com.zenkit.notes.domain.Block
import com.zenkit.notes.domain.BlockIndent
import com.zenkit.notes.domain.BlockType
import com.zenkit.notes.domain.ExportColors
import com.zenkit.notes.domain.InlineFormat
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ExportFormat(val ext: String, val mime: String) {
    TXT("txt", "text/plain"),
    MARKDOWN("md", "text/markdown"),
    HTML("html", "text/html"),
    PDF("pdf", "application/pdf"),
    IMAGE("png", "image/png"),
}

data class ExportResult(val truncated: Boolean = false)

/**
 * Exports notes to user picked documents (SAF). Everything is rendered locally on device:
 * TXT/Markdown/HTML via domain serializers, PDF via android.graphics.pdf.PdfDocument with
 * StaticLayout based pagination, and a tall PNG bitmap for long image export.
 */
open class ExportRenderer(context: Context, private val imageStore: ImageStore) {
    private val resolver: ContentResolver = context.applicationContext.contentResolver

    suspend fun exportNote(note: Note, format: ExportFormat, target: Uri): ExportResult = withContext(Dispatchers.IO) {
        when (format) {
            ExportFormat.TXT -> {
                writeText(target, NoteExport.toTxt(note.title, note.blocks))
                ExportResult()
            }
            ExportFormat.MARKDOWN -> {
                writeText(target, NoteExport.toMarkdown(note.title, note.blocks))
                ExportResult()
            }
            ExportFormat.HTML -> {
                writeText(target, NoteExport.toHtml(note.title, note.blocks))
                ExportResult()
            }
            ExportFormat.PDF -> renderPdf(note, target)
            ExportFormat.IMAGE -> renderLongImage(note, target)
        }
    }

    open suspend fun writeBackup(json: String, target: Uri) = withContext(Dispatchers.IO) {
        writeText(target, json)
    }

    open suspend fun readBackup(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                val builder = StringBuilder()
                val buffer = CharArray(8192)
                while (true) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    builder.append(buffer, 0, read)
                    if (builder.length > MAX_BACKUP_CHARS) return@use null
                }
                builder.toString()
            }
        }.getOrNull()
    }

    private fun writeText(target: Uri, content: String) {
        val stream = resolver.openOutputStream(target, "wt") ?: error("无法打开输出文件")
        stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }

    // ---- PDF ----

    private fun renderPdf(note: Note, target: Uri): ExportResult {
        val theme = RenderTheme(
            width = PDF_WIDTH - PDF_MARGIN * 2f,
            margin = PDF_MARGIN.toFloat(),
            body = 10.6f,
            title = 20f,
            lineMult = 1.42f,
        )
        val ops = buildOps(note, theme)
        val contentHeight = (PDF_HEIGHT - PDF_MARGIN_TOP - PDF_MARGIN_BOTTOM).toFloat()
        // Empty notes still export a valid one page PDF instead of failing with zero pages.
        val pages = paginate(ops, contentHeight).ifEmpty { listOf(emptyList()) }
        val header = NoteExport.pdfHeaderTitle(note.title)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8A8E")
            textSize = 8.5f
            textAlign = Paint.Align.LEFT
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8A8A8E")
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
        }
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, placed ->
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(PDF_WIDTH, PDF_HEIGHT, index + 1).create(),
                )
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                if (header.isNotEmpty()) {
                    canvas.drawText(header, PDF_MARGIN.toFloat(), 26f, headerPaint)
                }
                canvas.drawText(
                    NoteExport.pdfFooterText(index + 1, pages.size),
                    PDF_WIDTH / 2f,
                    PDF_HEIGHT - 20f,
                    footerPaint,
                )
                canvas.save()
                canvas.translate(theme.margin, PDF_MARGIN_TOP.toFloat())
                canvas.clipRect(0f, 0f, theme.width, contentHeight)
                placed.forEach { item -> drawOp(canvas, item.op, item.y, theme) }
                canvas.restore()
                document.finishPage(page)
            }
            // "wt" truncates an existing file so overwriting a longer PDF leaves no trailing bytes.
            val stream = resolver.openOutputStream(target, "wt") ?: error("无法打开输出文件")
            stream.use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return ExportResult(truncated = false)
    }

    // ---- Long PNG image ----

    private fun renderLongImage(note: Note, target: Uri): ExportResult {
        val theme = RenderTheme(
            width = IMAGE_WIDTH - IMAGE_MARGIN * 2f,
            margin = IMAGE_MARGIN.toFloat(),
            body = 30f,
            title = 50f,
            lineMult = 1.42f,
        )
        val ops = buildOps(note, theme)
        val maxContent = (IMAGE_MAX_HEIGHT - IMAGE_MARGIN * 2).toFloat()
        val pages = paginate(ops, maxContent)
        val first = pages.firstOrNull().orEmpty()
        val truncated = pages.size > 1
        var used = 0f
        first.forEach { item -> used = maxOf(used, item.y + (item.op.bottom - item.op.top)) }
        val bitmapWidth = IMAGE_WIDTH
        val bitmapHeight = (used + IMAGE_MARGIN * 2).toInt().coerceIn(IMAGE_MARGIN * 2 + 120, IMAGE_MAX_HEIGHT)
        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            canvas.save()
            canvas.translate(theme.margin, IMAGE_MARGIN.toFloat())
            canvas.clipRect(0f, 0f, theme.width, maxContent.toFloat())
            first.forEach { item -> drawOp(canvas, item.op, item.y, theme) }
            canvas.restore()
            // "wt" truncates an existing file so overwriting a larger PNG leaves no trailing bytes.
            val stream = resolver.openOutputStream(target, "wt") ?: error("无法打开输出文件")
            stream.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            bitmap.recycle()
        }
        return ExportResult(truncated = truncated)
    }

    // ---- Render plan ----

    private data class RenderTheme(
        val width: Float,
        val margin: Float,
        val body: Float,
        val title: Float,
        val lineMult: Float,
        val text: Int = Color.parseColor("#1F1F1F"),
        val muted: Int = Color.parseColor("#8A8A8E"),
        val accent: Int = Color.parseColor("#FE8B28"),
        val codeBg: Int = Color.parseColor("#F5F5F6"),
        val highlightBg: Int = Color.parseColor("#FFF3B0"),
        val tableHeader: Int = Color.parseColor("#F3F3F5"),
        val border: Int = Color.parseColor("#DDDDDD"),
        val placeholder: Int = Color.parseColor("#EFEFF1"),
    ) {
        fun sizeFor(type: BlockType): Float = when (type) {
            BlockType.HEADING1 -> body * 1.85f
            BlockType.HEADING2 -> body * 1.5f
            BlockType.HEADING3 -> body * 1.25f
            BlockType.SUBTITLE -> body * 1.05f
            BlockType.CODE -> body * 0.88f
            else -> body
        }

        fun typefaceFor(type: BlockType): Typeface = when (type) {
            BlockType.HEADING1, BlockType.HEADING2, BlockType.HEADING3, BlockType.SUBTITLE -> Typeface.DEFAULT_BOLD
            BlockType.CODE -> Typeface.MONOSPACE
            else -> Typeface.DEFAULT
        }
    }

    private sealed interface ExportOp {
        val top: Float
        val bottom: Float
    }

    private data class GapOp(override val top: Float, override val bottom: Float) : ExportOp

    private data class RectOp(
        val x: Float,
        val width: Float,
        override val top: Float,
        override val bottom: Float,
        val color: Int,
        val radius: Float = 0f,
    ) : ExportOp

    private data class TextOp(
        val layout: StaticLayout,
        val x: Float,
        val width: Float,
        val originTop: Float,
        val lineStart: Int,
        val lineEnd: Int,
    ) : ExportOp {
        override val top: Float get() = originTop + layout.getLineTop(lineStart)
        override val bottom: Float get() = originTop + layout.getLineBottom(lineEnd - 1)
    }

    private data class ImageRowOp(
        val bitmaps: List<Bitmap?>,
        val x: Float,
        val width: Float,
        override val top: Float,
        override val bottom: Float,
        val cellWidth: Float,
        val cellHeight: Float,
        val gap: Float,
    ) : ExportOp

    private data class TableRowOp(
        val cells: List<StaticLayout?>,
        val cols: Int,
        val x: Float,
        val width: Float,
        override val top: Float,
        override val bottom: Float,
        val padX: Float,
        val padY: Float,
        val header: Boolean,
    ) : ExportOp

    private fun plainLayout(
        text: String,
        width: Float,
        size: Float,
        typeface: Typeface,
        color: Int,
        theme: RenderTheme,
    ): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.typeface = typeface
            this.color = color
        }
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(0f, theme.lineMult)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()
    }

    private fun styledText(block: Block, prefix: String): CharSequence {
        val sb = SpannableStringBuilder()
        if (prefix.isNotEmpty()) sb.append(prefix)
        val base = sb.length
        val raw = block.text
        sb.append(raw)
        for (seg in InlineFormat.segments(raw, block.ranges)) {
            val start = base + seg.start
            val end = base + seg.end
            if (end <= start) continue
            if (seg.bold && seg.italic) {
                sb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (seg.bold) {
                sb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (seg.italic) {
                sb.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (seg.underline) sb.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (seg.strike) sb.setSpan(StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (seg.color in 1..6) {
                runCatching { Color.parseColor(ExportColors.textColors[seg.color]) }.getOrNull()?.let { color ->
                    sb.setSpan(ForegroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
            if (seg.highlight in 1..6) {
                runCatching { Color.parseColor(ExportColors.highlightColors[seg.highlight]) }.getOrNull()?.let { color ->
                    sb.setSpan(BackgroundColorSpan(color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        if (block.type == BlockType.TODO && block.checked) {
            sb.setSpan(StrikethroughSpan(), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sb
    }

    private fun textLayout(block: Block, width: Float, theme: RenderTheme, prefix: String = ""): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = theme.sizeFor(block.type)
            typeface = theme.typefaceFor(block.type)
            color = if (block.type == BlockType.TODO && block.checked) theme.muted else theme.text
        }
        val text = styledText(block, prefix)
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(0f, theme.lineMult)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
            .build()
    }

    private fun buildOps(note: Note, theme: RenderTheme): List<ExportOp> {
        val ops = ArrayList<ExportOp>()
        var y = 0f

        fun gap(height: Float) {
            if (height > 0f) {
                ops.add(GapOp(y, y + height))
                y += height
            }
        }

        fun addLayout(layout: StaticLayout, x: Float, width: Float, top: Float) {
            ops.add(TextOp(layout, x, width, top, 0, layout.lineCount))
        }

        if (note.title.isNotBlank()) {
            val layout = plainLayout(note.title.trim(), theme.width, theme.title, Typeface.DEFAULT_BOLD, theme.text, theme)
            addLayout(layout, 0f, theme.width, y)
            y += layout.height.toFloat()
            gap(theme.body * 0.5f)
        }
        if (note.tags.isNotEmpty()) {
            val layout = plainLayout(
                "标签：" + note.tags.joinToString(" · "),
                theme.width,
                theme.body * 0.82f,
                Typeface.DEFAULT,
                theme.muted,
                theme,
            )
            addLayout(layout, 0f, theme.width, y)
            y += layout.height.toFloat()
        }
        if (note.title.isNotBlank() || note.tags.isNotEmpty()) {
            gap(theme.body * 1.1f)
        }

        var number = 1
        var level = 0
        for (block in note.blocks) {
            val indentLevel = BlockIndent.normalize(block.type, block.indent)
            if (block.type != BlockType.NUMBERED || indentLevel != level) number = 1
            level = indentLevel
            val offset = indentLevel * theme.body * 1.2f
            when (block.type) {
                BlockType.HEADING1, BlockType.HEADING2, BlockType.HEADING3, BlockType.SUBTITLE -> {
                    if (block.text.isBlank()) continue
                    if (y > 0f) gap(theme.body * 0.45f)
                    val layout = textLayout(block, theme.width, theme)
                    addLayout(layout, 0f, theme.width, y)
                    y += layout.height.toFloat()
                    gap(theme.body * 0.4f)
                }
                BlockType.PARAGRAPH, BlockType.BULLET, BlockType.TODO -> {
                    if (block.text.isBlank()) continue
                    val prefix = when (block.type) {
                        BlockType.BULLET -> "•  "
                        BlockType.TODO -> if (block.checked) "☑  " else "☐  "
                        else -> ""
                    }
                    val layout = textLayout(block, theme.width - offset, theme, prefix)
                    addLayout(layout, offset, theme.width - offset, y)
                    y += layout.height.toFloat()
                    gap(theme.body * 0.55f)
                }
                BlockType.NUMBERED -> {
                    if (block.text.isBlank()) continue
                    val layout = textLayout(block, theme.width - offset, theme, "${number++}.  ")
                    addLayout(layout, offset, theme.width - offset, y)
                    y += layout.height.toFloat()
                    gap(theme.body * 0.4f)
                }
                BlockType.QUOTE -> {
                    if (block.text.isBlank()) continue
                    val indent = theme.body * 1.1f
                    val layout = textLayout(block, theme.width - indent, theme)
                    val top = y
                    ops.add(RectOp(0f, theme.body * 0.28f, top, top + layout.height, theme.accent))
                    addLayout(layout, indent, theme.width - indent, top)
                    y = top + layout.height
                    gap(theme.body * 0.6f)
                }
                BlockType.HIGHLIGHT -> {
                    if (block.text.isBlank()) continue
                    val pad = theme.body * 0.5f
                    val layout = textLayout(block, theme.width - pad * 2, theme)
                    val top = y
                    val height = layout.height + pad * 2
                    ops.add(RectOp(0f, theme.width, top, top + height, theme.highlightBg, theme.body * 0.4f))
                    addLayout(layout, pad, theme.width - pad * 2, top + pad)
                    y = top + height
                    gap(theme.body * 0.65f)
                }
                BlockType.CODE -> {
                    if (block.text.isBlank()) continue
                    val padH = theme.body * 0.65f
                    val padV = theme.body * 0.55f
                    val layout = textLayout(block, theme.width - padH * 2, theme)
                    val top = y
                    val height = layout.height + padV * 2
                    ops.add(RectOp(0f, theme.width, top, top + height, theme.codeBg, theme.body * 0.4f))
                    addLayout(layout, padH, theme.width - padH * 2, top + padV)
                    y = top + height
                    gap(theme.body * 0.65f)
                }
                BlockType.DIVIDER -> {
                    gap(theme.body * 0.55f)
                    ops.add(RectOp(0f, theme.width, y, y + 1.2f, theme.border))
                    y += 1.2f
                    gap(theme.body * 0.85f)
                }
                BlockType.IMAGE -> {
                    // Match TXT / Markdown / HTML export: a block without image files renders nothing.
                    if (block.images.isEmpty()) continue
                    val names: List<String?> = block.images
                    val cols = when (names.size) {
                        1 -> 1
                        2 -> 2
                        else -> 3
                    }
                    val cellGap = theme.width * 0.015f
                    val cellWidth = (theme.width - cellGap * (cols - 1)) / cols
                    val cellHeight = if (cols == 1) cellWidth * 0.62f else cellWidth
                    val rows = names.chunked(cols)
                    rows.forEachIndexed { rowIndex, rowNames ->
                        val bitmaps = rowNames.map { name -> name?.let { imageStore.loadBitmap(it, 1400) } }
                        val top = y
                        ops.add(
                            ImageRowOp(
                                bitmaps = bitmaps,
                                x = 0f,
                                width = theme.width,
                                top = top,
                                bottom = top + cellHeight,
                                cellWidth = cellWidth,
                                cellHeight = cellHeight,
                                gap = cellGap,
                            ),
                        )
                        y = top + cellHeight
                        if (rowIndex != rows.lastIndex) y += cellGap
                    }
                    gap(theme.body * 0.8f)
                }
                BlockType.TABLE -> {
                    val table = block.table
                    if (table == null || table.rowCount == 0) continue
                    val cols = table.columnCount.coerceAtLeast(1)
                    val colWidth = theme.width / cols
                    val padX = theme.body * 0.45f
                    val padY = theme.body * 0.4f
                    for (r in 0 until table.rowCount) {
                        val header = r == 0
                        val cells = (0 until cols).map { c ->
                            val value = table.cell(r, c)
                            if (value.isEmpty()) null
                            else plainLayout(
                                value,
                                colWidth - padX * 2,
                                theme.body,
                                if (header) Typeface.DEFAULT_BOLD else Typeface.DEFAULT,
                                theme.text,
                                theme,
                            )
                        }
                        val contentHeight = cells.maxOfOrNull { it?.height?.toFloat() ?: 0f } ?: 0f
                        val rowHeight = maxOf(contentHeight, theme.body * 1.3f) + padY * 2
                        val top = y
                        ops.add(
                            TableRowOp(
                                cells = cells,
                                cols = cols,
                                x = 0f,
                                width = theme.width,
                                top = top,
                                bottom = top + rowHeight,
                                padX = padX,
                                padY = padY,
                                header = header,
                            ),
                        )
                        y = top + rowHeight
                    }
                    gap(theme.body * 0.8f)
                }
            }
        }
        return ops
    }

    // ---- Pagination ----

    private data class Placed(val op: ExportOp, val y: Float)

    private fun paginate(ops: List<ExportOp>, pageHeight: Float): List<List<Placed>> {
        val pages = ArrayList<MutableList<Placed>>()
        var current = ArrayList<Placed>()
        var cursor = 0f
        val queue = ArrayDeque<ExportOp>()
        ops.forEach { if (it.bottom - it.top > 0.01f) queue.addLast(it) }

        fun nextPage() {
            pages.add(current)
            current = ArrayList()
            cursor = 0f
        }

        while (queue.isNotEmpty()) {
            val op = queue.removeFirst()
            val height = op.bottom - op.top
            if (cursor + height <= pageHeight + 0.01f) {
                current.add(Placed(op, cursor))
                cursor += height
                continue
            }
            val available = pageHeight - cursor
            val split = splitOp(op, op.top + available)
            val first = split.first
            if (first != null) {
                current.add(Placed(first, cursor))
                cursor += first.bottom - first.top
                split.second?.let { queue.addFirst(it) }
                nextPage()
            } else if (current.isEmpty()) {
                // Indivisible op taller than a whole page: place it anyway to guarantee progress.
                current.add(Placed(op, 0f))
                cursor = height
                nextPage()
            } else {
                nextPage()
                queue.addFirst(op)
            }
        }
        if (current.isNotEmpty()) pages.add(current)
        return pages
    }

    private fun splitOp(op: ExportOp, limit: Float): Pair<ExportOp?, ExportOp?> {
        if (op is TextOp) {
            var fitEnd = op.lineStart
            var line = op.lineStart
            while (line < op.lineEnd) {
                val lineBottom = op.originTop + op.layout.getLineBottom(line)
                if (lineBottom > limit + 0.5f && line > op.lineStart) break
                if (lineBottom > limit + 0.5f) break
                fitEnd = line + 1
                line++
            }
            if (fitEnd <= op.lineStart) return null to op
            val first = if (fitEnd >= op.lineEnd) op else op.copy(lineEnd = fitEnd)
            val rest = if (fitEnd >= op.lineEnd) null else op.copy(lineStart = fitEnd)
            return first to rest
        }
        return null to op
    }

    // ---- Drawing ----

    private fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    private fun strokePaint(color: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        this.color = color
        strokeWidth = width
    }

    private fun drawOp(canvas: Canvas, op: ExportOp, atTop: Float, theme: RenderTheme) {
        when (op) {
            is GapOp -> Unit
            is RectOp -> {
                val paint = fillPaint(op.color)
                val rect = RectF(op.x, atTop, op.x + op.width, atTop + (op.bottom - op.top))
                if (op.radius > 0f) canvas.drawRoundRect(rect, op.radius, op.radius, paint)
                else canvas.drawRect(rect, paint)
            }
            is TextOp -> {
                val lineTop = op.layout.getLineTop(op.lineStart).toFloat()
                val lineBottom = op.layout.getLineBottom(op.lineEnd - 1).toFloat()
                canvas.save()
                canvas.translate(op.x, atTop - lineTop)
                canvas.clipRect(0f, lineTop, op.width, lineBottom + 1f)
                op.layout.draw(canvas)
                canvas.restore()
            }
            is ImageRowOp -> drawImageRow(canvas, op, atTop, theme)
            is TableRowOp -> drawTableRow(canvas, op, atTop, theme)
        }
    }

    private fun drawImageRow(canvas: Canvas, op: ImageRowOp, atTop: Float, theme: RenderTheme) {
        val placeholderPaint = fillPaint(theme.placeholder)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.muted
            textSize = theme.body * 0.8f
            textAlign = Paint.Align.CENTER
        }
        op.bitmaps.forEachIndexed { index, bitmap ->
            val left = op.x + index * (op.cellWidth + op.gap)
            val right = left + op.cellWidth
            val bottom = atTop + op.cellHeight
            if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) {
                canvas.drawRect(left, atTop, right, bottom, placeholderPaint)
                val baseline = atTop + op.cellHeight / 2f - (labelPaint.ascent() + labelPaint.descent()) / 2f
                canvas.drawText("[图片]", (left + right) / 2f, baseline, labelPaint)
            } else {
                val sw = bitmap.width.toFloat()
                val sh = bitmap.height.toFloat()
                val dstRatio = op.cellWidth / op.cellHeight
                val srcRatio = sw / sh
                val cropW: Float
                val cropH: Float
                if (srcRatio > dstRatio) {
                    cropW = sh * dstRatio
                    cropH = sh
                } else {
                    cropW = sw
                    cropH = sw / dstRatio
                }
                val srcLeft = ((sw - cropW) / 2f).toInt()
                val srcTop = ((sh - cropH) / 2f).toInt()
                val srcRect = Rect(srcLeft, srcTop, srcLeft + cropW.toInt(), srcTop + cropH.toInt())
                val dstRect = Rect(left.toInt(), atTop.toInt(), right.toInt(), bottom.toInt())
                canvas.drawBitmap(bitmap, srcRect, dstRect, null)
            }
        }
    }

    private fun drawTableRow(canvas: Canvas, op: TableRowOp, atTop: Float, theme: RenderTheme) {
        val bottom = atTop + (op.bottom - op.top)
        val colWidth = op.width / op.cols
        if (op.header) {
            canvas.drawRect(op.x, atTop, op.x + op.width, bottom, fillPaint(theme.tableHeader))
        }
        val border = strokePaint(theme.border, 0.9f)
        for (c in 0..op.cols) {
            val x = op.x + c * colWidth
            canvas.drawLine(x, atTop, x, bottom, border)
        }
        canvas.drawLine(op.x, atTop, op.x + op.width, atTop, border)
        canvas.drawLine(op.x, bottom, op.x + op.width, bottom, border)
        op.cells.forEachIndexed { index, layout ->
            if (layout != null) {
                canvas.save()
                canvas.translate(op.x + index * colWidth + op.padX, atTop + op.padY)
                canvas.clipRect(0f, 0f, colWidth - op.padX * 2, op.bottom - op.top - op.padY * 2)
                layout.draw(canvas)
                canvas.restore()
            }
        }
    }

    private companion object {
        const val PDF_WIDTH = 595
        const val PDF_HEIGHT = 842
        const val PDF_MARGIN = 40
        const val PDF_MARGIN_TOP = 44
        const val PDF_MARGIN_BOTTOM = 48
        const val IMAGE_WIDTH = 1080
        const val IMAGE_MARGIN = 56
        const val IMAGE_MAX_HEIGHT = 12000

        // 16M chars of plain notes plus up to BackupCodec.MAX_TOTAL_IMAGE_BYTES of base64 image
        // data (36 MiB raw -> 48M chars); larger files are rejected instead of exhausting memory.
        const val MAX_BACKUP_CHARS = 64_000_000
    }
}
