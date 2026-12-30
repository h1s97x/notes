package com.zenkit.notes.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

enum class AppIconKind {
    Back,
    Plus,
    Search,
    Close,
    More,
    Trash,
    Tag,
    Pin,
    PinFilled,
    Note,
    Undo,
    Redo,
    Outline,
    Edit,
    Drag,
    Copy,
    Cut,
    Grid,
    ListView,
    Filter,
    Settings,
    Restore,
    Check,
    Library,
    Image,
    Export,
    Sort,
    Indent,
    Outdent,
    MoveUp,
    MoveDown,
    Archive,
}

@Composable
fun AppIcon(
    kind: AppIconKind,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color,
    strokeWidth: Dp = 2.dp,
) {
    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Canvas(
        modifier = modifier
            .size(24.dp)
            .then(semanticsModifier),
    ) {
        val scale = size.minDimension / 24f
        val stroke = strokeWidth.toPx()
        fun pt(x: Float, y: Float) = Offset(x * scale, y * scale)
        val lineStyle = Stroke(
            width = stroke,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        when (kind) {
            AppIconKind.Export -> {
                drawLine(tint, pt(12f, 4.5f), pt(12f, 14.5f), stroke, StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(8f * scale, 8.5f * scale)
                    lineTo(12f * scale, 4.5f * scale)
                    lineTo(16f * scale, 8.5f * scale)
                }
                drawPath(arrow, color = tint, style = lineStyle)
                val tray = Path().apply {
                    moveTo(5f * scale, 14f * scale)
                    lineTo(5f * scale, 18f * scale)
                    cubicTo(5f * scale, 19.1f * scale, 5.9f * scale, 20f * scale, 7f * scale, 20f * scale)
                    lineTo(17f * scale, 20f * scale)
                    cubicTo(18.1f * scale, 20f * scale, 19f * scale, 19.1f * scale, 19f * scale, 18f * scale)
                    lineTo(19f * scale, 14f * scale)
                }
                drawPath(tray, color = tint, style = lineStyle)
            }

            AppIconKind.Back -> {
                val path = Path().apply {
                    moveTo(14.5f * scale, 5f * scale)
                    lineTo(7.5f * scale, 12f * scale)
                    lineTo(14.5f * scale, 19f * scale)
                }
                drawPath(path, color = tint, style = lineStyle)
            }

            AppIconKind.Plus -> {
                drawLine(tint, pt(12f, 5f), pt(12f, 19f), stroke, StrokeCap.Round)
                drawLine(tint, pt(5f, 12f), pt(19f, 12f), stroke, StrokeCap.Round)
            }

            AppIconKind.Search -> {
                drawCircle(
                    color = tint,
                    radius = 6f * scale,
                    center = pt(10.5f, 10.5f),
                    style = lineStyle,
                )
                drawLine(tint, pt(15.1f, 15.1f), pt(19.3f, 19.3f), stroke, StrokeCap.Round)
            }

            AppIconKind.Close -> {
                drawLine(tint, pt(7f, 7f), pt(17f, 17f), stroke, StrokeCap.Round)
                drawLine(tint, pt(17f, 7f), pt(7f, 17f), stroke, StrokeCap.Round)
            }

            AppIconKind.More -> {
                drawCircle(tint, 1.5f * scale, pt(12f, 5.5f))
                drawCircle(tint, 1.5f * scale, pt(12f, 12f))
                drawCircle(tint, 1.5f * scale, pt(12f, 18.5f))
            }

            AppIconKind.Trash -> {
                drawLine(tint, pt(5f, 7f), pt(19f, 7f), stroke, StrokeCap.Round)
                val handle = Path().apply {
                    moveTo(9f * scale, 7f * scale)
                    lineTo(9f * scale, 4.5f * scale)
                    lineTo(15f * scale, 4.5f * scale)
                    lineTo(15f * scale, 7f * scale)
                }
                drawPath(handle, tint, style = lineStyle)
                val body = Path().apply {
                    moveTo(7f * scale, 7f * scale)
                    lineTo(8.2f * scale, 19.2f * scale)
                    lineTo(15.8f * scale, 19.2f * scale)
                    lineTo(17f * scale, 7f * scale)
                }
                drawPath(body, tint, style = lineStyle)
                drawLine(tint, pt(10.2f, 11f), pt(10.6f, 16f), stroke, StrokeCap.Round)
                drawLine(tint, pt(13.8f, 11f), pt(13.4f, 16f), stroke, StrokeCap.Round)
            }

            AppIconKind.Tag -> {
                val tag = Path().apply {
                    moveTo(4f * scale, 11.5f * scale)
                    lineTo(11.5f * scale, 4f * scale)
                    lineTo(20f * scale, 4f * scale)
                    lineTo(20f * scale, 12.5f * scale)
                    lineTo(12.5f * scale, 20f * scale)
                    close()
                }
                drawPath(tag, tint, style = lineStyle)
                drawCircle(tint, 1.4f * scale, pt(16f, 8f))
            }

            AppIconKind.Pin, AppIconKind.PinFilled -> {
                val filled = kind == AppIconKind.PinFilled
                val headCenter = pt(15.5f, 8.5f)
                if (filled) {
                    drawCircle(tint, 4.3f * scale, headCenter)
                } else {
                    drawCircle(tint, 4.3f * scale, headCenter, style = lineStyle)
                }
                drawLine(tint, pt(12.5f, 11.5f), pt(5f, 19f), stroke, StrokeCap.Round)
                drawLine(tint, pt(9f, 11.2f), pt(12.8f, 15f), stroke, StrokeCap.Round)
            }

            AppIconKind.Note -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(4.5f, 3f),
                    size = Size(15f * scale, 18f * scale),
                    cornerRadius = CornerRadius(3f * scale, 3f * scale),
                    style = lineStyle,
                )
                drawLine(tint, pt(8f, 8.5f), pt(16f, 8.5f), stroke, StrokeCap.Round)
                drawLine(tint, pt(8f, 12.5f), pt(16f, 12.5f), stroke, StrokeCap.Round)
                drawLine(tint, pt(8f, 16.5f), pt(12.5f, 16.5f), stroke, StrokeCap.Round)
            }

            AppIconKind.Undo -> {
                val arrow = Path().apply {
                    moveTo(9f * scale, 14f * scale)
                    lineTo(4f * scale, 9f * scale)
                    lineTo(9f * scale, 4f * scale)
                }
                drawPath(arrow, tint, style = lineStyle)
                val curve = Path().apply {
                    moveTo(4f * scale, 9f * scale)
                    lineTo(14f * scale, 9f * scale)
                    cubicTo(17.5f * scale, 9f * scale, 20f * scale, 11.5f * scale, 20f * scale, 15f * scale)
                    cubicTo(20f * scale, 18f * scale, 17.5f * scale, 20f * scale, 14f * scale, 20f * scale)
                    lineTo(11f * scale, 20f * scale)
                }
                drawPath(curve, tint, style = lineStyle)
            }

            AppIconKind.Redo -> {
                val arrow = Path().apply {
                    moveTo(15f * scale, 14f * scale)
                    lineTo(20f * scale, 9f * scale)
                    lineTo(15f * scale, 4f * scale)
                }
                drawPath(arrow, tint, style = lineStyle)
                val curve = Path().apply {
                    moveTo(20f * scale, 9f * scale)
                    lineTo(10f * scale, 9f * scale)
                    cubicTo(6.5f * scale, 9f * scale, 4f * scale, 11.5f * scale, 4f * scale, 15f * scale)
                    cubicTo(4f * scale, 18f * scale, 6.5f * scale, 20f * scale, 10f * scale, 20f * scale)
                    lineTo(13f * scale, 20f * scale)
                }
                drawPath(curve, tint, style = lineStyle)
            }

            AppIconKind.Outline -> {
                for (y in listOf(6.5f, 12f, 17.5f)) {
                    drawCircle(tint, 1.4f * scale, pt(5f, y))
                    drawLine(tint, pt(9.5f, y), pt(20f, y), stroke, StrokeCap.Round)
                }
            }

            AppIconKind.Edit -> {
                val pencil = Path().apply {
                    moveTo(5f * scale, 19f * scale)
                    lineTo(5.6f * scale, 14.8f * scale)
                    lineTo(15f * scale, 5.4f * scale)
                    lineTo(18.6f * scale, 9f * scale)
                    lineTo(9.2f * scale, 18.4f * scale)
                    close()
                }
                drawPath(pencil, tint, style = lineStyle)
                drawLine(tint, pt(12.8f, 7.6f), pt(16.4f, 11.2f), stroke, StrokeCap.Round)
            }

            AppIconKind.Drag -> {
                for (y in listOf(7f, 12f, 17f)) {
                    drawCircle(tint, 1.5f * scale, pt(9f, y))
                    drawCircle(tint, 1.5f * scale, pt(15f, y))
                }
            }

            AppIconKind.Copy -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(8.5f, 8.5f),
                    size = Size(11.5f * scale, 11.5f * scale),
                    cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale),
                    style = lineStyle,
                )
                val back = Path().apply {
                    moveTo(15.5f * scale, 5.5f * scale)
                    lineTo(6.5f * scale, 5.5f * scale)
                    cubicTo(5.4f * scale, 5.5f * scale, 4.5f * scale, 6.4f * scale, 4.5f * scale, 7.5f * scale)
                    lineTo(4.5f * scale, 16.5f * scale)
                }
                drawPath(back, tint, style = lineStyle)
            }

            AppIconKind.Cut -> {
                drawCircle(tint, 2.6f * scale, pt(7f, 7.5f), style = lineStyle)
                drawCircle(tint, 2.6f * scale, pt(7f, 16.5f), style = lineStyle)
                drawLine(tint, pt(9.2f, 9f), pt(20f, 16.5f), stroke, StrokeCap.Round)
                drawLine(tint, pt(9.2f, 15f), pt(20f, 7.5f), stroke, StrokeCap.Round)
            }

            AppIconKind.Grid -> {
                val cell = 7f * scale
                for (x in listOf(4f, 13f)) {
                    for (y in listOf(4f, 13f)) {
                        drawRoundRect(
                            color = tint,
                            topLeft = pt(x, y),
                            size = Size(cell, cell),
                            cornerRadius = CornerRadius(1.6f * scale, 1.6f * scale),
                            style = lineStyle,
                        )
                    }
                }
            }

            AppIconKind.ListView -> {
                for (y in listOf(6.5f, 12f, 17.5f)) {
                    drawLine(tint, pt(4f, y), pt(20f, y), stroke, StrokeCap.Round)
                }
            }

            AppIconKind.Filter -> {
                val funnel = Path().apply {
                    moveTo(4f * scale, 5f * scale)
                    lineTo(20f * scale, 5f * scale)
                    lineTo(14f * scale, 12.2f * scale)
                    lineTo(14f * scale, 19f * scale)
                    lineTo(10f * scale, 16.6f * scale)
                    lineTo(10f * scale, 12.2f * scale)
                    close()
                }
                drawPath(funnel, tint, style = lineStyle)
            }

            AppIconKind.Sort -> {
                drawLine(tint, pt(4f, 6.5f), pt(16f, 6.5f), stroke, StrokeCap.Round)
                drawLine(tint, pt(4f, 12f), pt(13f, 12f), stroke, StrokeCap.Round)
                drawLine(tint, pt(4f, 17.5f), pt(10f, 17.5f), stroke, StrokeCap.Round)
                drawLine(tint, pt(19f, 9f), pt(19f, 18.5f), stroke, StrokeCap.Round)
                drawLine(tint, pt(16f, 15.5f), pt(19f, 18.5f), stroke, StrokeCap.Round)
                drawLine(tint, pt(22f, 15.5f), pt(19f, 18.5f), stroke, StrokeCap.Round)
            }

            AppIconKind.Settings -> {
                drawCircle(tint, 3.2f * scale, pt(12f, 12f), style = lineStyle)
                for (i in 0 until 8) {
                    val angle = Math.toRadians((i * 45).toDouble())
                    val c = cos(angle).toFloat()
                    val s = sin(angle).toFloat()
                    drawLine(
                        tint,
                        pt(12f + 6f * c, 12f + 6f * s),
                        pt(12f + 9f * c, 12f + 9f * s),
                        stroke,
                        StrokeCap.Round,
                    )
                }
            }

            AppIconKind.Restore -> {
                drawArc(
                    color = tint,
                    startAngle = -60f,
                    sweepAngle = 300f,
                    useCenter = false,
                    topLeft = pt(5f, 5f),
                    size = Size(14f * scale, 14f * scale),
                    style = lineStyle,
                )
                val tip = pt(12f + 7f * cos(Math.toRadians(240.0)).toFloat(), 12f + 7f * sin(Math.toRadians(240.0)).toFloat())
                drawLine(tint, tip, pt(5.6f, 8.6f), stroke, StrokeCap.Round)
                drawLine(tint, tip, pt(9.6f, 5.2f), stroke, StrokeCap.Round)
            }

            AppIconKind.Check -> {
                val check = Path().apply {
                    moveTo(5f * scale, 12.5f * scale)
                    lineTo(10f * scale, 17.5f * scale)
                    lineTo(19f * scale, 7.5f * scale)
                }
                drawPath(check, tint, style = lineStyle)
            }

            AppIconKind.Library -> {
                val folder = Path().apply {
                    moveTo(3f * scale, 7f * scale)
                    lineTo(3f * scale, 19f * scale)
                    lineTo(21f * scale, 19f * scale)
                    lineTo(21f * scale, 8f * scale)
                    lineTo(12f * scale, 8f * scale)
                    lineTo(10f * scale, 5f * scale)
                    lineTo(3f * scale, 5f * scale)
                    close()
                }
                drawPath(folder, tint, style = lineStyle)
            }

            AppIconKind.Image -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3f, 5f),
                    size = Size(18f * scale, 14f * scale),
                    cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale),
                    style = lineStyle,
                )
                drawCircle(tint, 1.6f * scale, pt(8.5f, 10f))
                val hill = Path().apply {
                    moveTo(5f * scale, 17f * scale)
                    lineTo(10f * scale, 12.5f * scale)
                    lineTo(14f * scale, 16f * scale)
                    lineTo(17f * scale, 13.5f * scale)
                    lineTo(20f * scale, 16.5f * scale)
                }
                drawPath(hill, tint, style = lineStyle)
            }

            AppIconKind.Indent, AppIconKind.Outdent -> {
                for (y in listOf(6f, 12f, 18f)) {
                    drawLine(tint, pt(11f, y), pt(20f, y), stroke, StrokeCap.Round)
                }
                val arrow = Path().apply {
                    if (kind == AppIconKind.Indent) {
                        moveTo(4f * scale, 9.5f * scale)
                        lineTo(7.5f * scale, 12f * scale)
                        lineTo(4f * scale, 14.5f * scale)
                    } else {
                        moveTo(7.5f * scale, 9.5f * scale)
                        lineTo(4f * scale, 12f * scale)
                        lineTo(7.5f * scale, 14.5f * scale)
                    }
                }
                drawPath(arrow, tint, style = lineStyle)
            }

            AppIconKind.MoveUp, AppIconKind.MoveDown -> {
                val up = kind == AppIconKind.MoveUp
                drawLine(tint, pt(12f, if (up) 19.5f else 4.5f), pt(12f, if (up) 5f else 19f), stroke, StrokeCap.Round)
                val head = Path().apply {
                    if (up) {
                        moveTo(6.5f * scale, 10.5f * scale)
                        lineTo(12f * scale, 5f * scale)
                        lineTo(17.5f * scale, 10.5f * scale)
                    } else {
                        moveTo(6.5f * scale, 13.5f * scale)
                        lineTo(12f * scale, 19f * scale)
                        lineTo(17.5f * scale, 13.5f * scale)
                    }
                }
                drawPath(head, tint, style = lineStyle)
            }

            AppIconKind.Archive -> {
                drawRoundRect(
                    color = tint,
                    topLeft = pt(3.5f, 4.5f),
                    size = Size(17f * scale, 4.5f * scale),
                    cornerRadius = CornerRadius(1.5f * scale, 1.5f * scale),
                    style = lineStyle,
                )
                val box = Path().apply {
                    moveTo(5f * scale, 9f * scale)
                    lineTo(5f * scale, 19.5f * scale)
                    lineTo(19f * scale, 19.5f * scale)
                    lineTo(19f * scale, 9f * scale)
                }
                drawPath(box, tint, style = lineStyle)
                drawLine(tint, pt(10f, 13f), pt(14f, 13f), stroke, StrokeCap.Round)
            }
        }
    }
}
