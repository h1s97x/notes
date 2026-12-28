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
        }
    }
}
