package com.hiro.melomelo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class IconType {
    Home,
    Search,
    Library,
    Settings,
    Play,
    Pause,
    Close,
    Heart,
    Shuffle,
    Previous,
    Next,
    Repeat,
    Lyrics,
    Queue,
    ChevronDown,
    Disc,
    Moon,
    Sun,
    Back,
    ChevronRight,
    Check,
    Grip,
    User,
    Note,
}

@Composable
internal fun MeloIcon(
    type: IconType,
    modifier: Modifier,
    color: Color,
    filled: Boolean = false,
) {
    Canvas(modifier) {
        val unit = size.minDimension
        val strokeWidth = unit * 0.095f
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(
                color = color,
                start = Offset(unit * x1, unit * y1),
                end = Offset(unit * x2, unit * y2),
                strokeWidth = strokeWidth,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
        fun triangle(points: List<Offset>) {
            val path = Path().apply {
                moveTo(points.first().x * unit, points.first().y * unit)
                points.drop(1).forEach { lineTo(it.x * unit, it.y * unit) }
                close()
            }
            drawPath(path, color)
        }

        when (type) {
            IconType.Home -> {
                line(0.16f, 0.48f, 0.5f, 0.18f)
                line(0.5f, 0.18f, 0.84f, 0.48f)
                line(0.25f, 0.42f, 0.25f, 0.83f)
                line(0.75f, 0.42f, 0.75f, 0.83f)
                line(0.25f, 0.83f, 0.75f, 0.83f)
                line(0.5f, 0.83f, 0.5f, 0.64f)
            }
            IconType.Search -> {
                drawCircle(color, radius = unit * 0.28f, center = Offset(unit * 0.42f, unit * 0.42f), style = Stroke(strokeWidth))
                line(0.62f, 0.62f, 0.86f, 0.86f)
            }
            IconType.Library -> {
                // Stacked album sleeves.
                drawRoundRect(
                    color = color,
                    topLeft = Offset(unit * 0.32f, unit * 0.14f),
                    size = Size(unit * 0.54f, unit * 0.64f),
                    cornerRadius = CornerRadius(unit * 0.08f),
                    style = Stroke(strokeWidth),
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(unit * 0.14f, unit * 0.26f),
                    size = Size(unit * 0.54f, unit * 0.64f),
                    cornerRadius = CornerRadius(unit * 0.08f),
                    style = Stroke(strokeWidth),
                )
                drawCircle(color, radius = unit * 0.08f, center = Offset(unit * 0.41f, unit * 0.58f))
            }
            IconType.Settings -> {
                // Sliders.
                val rows = listOf(0.3f to 0.62f, 0.5f to 0.38f, 0.7f to 0.56f)
                rows.forEach { (y, knobX) ->
                    line(0.16f, y, 0.86f, y)
                    drawCircle(color, radius = unit * 0.095f, center = Offset(unit * knobX, unit * y))
                }
            }
            IconType.Play -> triangle(listOf(Offset(0.35f, 0.2f), Offset(0.78f, 0.5f), Offset(0.35f, 0.8f)))
            IconType.Pause -> {
                drawRoundRect(color, Offset(unit * 0.25f, unit * 0.2f), Size(unit * 0.18f, unit * 0.6f), CornerRadius(unit * 0.04f))
                drawRoundRect(color, Offset(unit * 0.57f, unit * 0.2f), Size(unit * 0.18f, unit * 0.6f), CornerRadius(unit * 0.04f))
            }
            IconType.Close -> {
                line(0.27f, 0.27f, 0.73f, 0.73f)
                line(0.73f, 0.27f, 0.27f, 0.73f)
            }
            IconType.Heart -> {
                val heart = Path().apply {
                    moveTo(unit * 0.5f, unit * 0.82f)
                    cubicTo(unit * 0.43f, unit * 0.74f, unit * 0.16f, unit * 0.54f, unit * 0.16f, unit * 0.35f)
                    cubicTo(unit * 0.16f, unit * 0.08f, unit * 0.46f, unit * 0.08f, unit * 0.5f, unit * 0.32f)
                    cubicTo(unit * 0.54f, unit * 0.08f, unit * 0.84f, unit * 0.08f, unit * 0.84f, unit * 0.35f)
                    cubicTo(unit * 0.84f, unit * 0.54f, unit * 0.57f, unit * 0.74f, unit * 0.5f, unit * 0.82f)
                    close()
                }
                drawPath(heart, color, style = if (filled) androidx.compose.ui.graphics.drawscope.Fill else Stroke(strokeWidth))
            }
            IconType.Shuffle -> {
                line(0.18f, 0.29f, 0.34f, 0.29f)
                line(0.34f, 0.29f, 0.67f, 0.71f)
                line(0.18f, 0.71f, 0.34f, 0.71f)
                line(0.34f, 0.71f, 0.67f, 0.29f)
                line(0.67f, 0.29f, 0.82f, 0.29f)
                line(0.67f, 0.71f, 0.82f, 0.71f)
                triangle(listOf(Offset(0.75f, 0.18f), Offset(0.88f, 0.29f), Offset(0.75f, 0.4f)))
                triangle(listOf(Offset(0.75f, 0.6f), Offset(0.88f, 0.71f), Offset(0.75f, 0.82f)))
            }
            IconType.Previous -> {
                line(0.26f, 0.2f, 0.26f, 0.8f)
                triangle(listOf(Offset(0.73f, 0.2f), Offset(0.37f, 0.5f), Offset(0.73f, 0.8f)))
            }
            IconType.Next -> {
                line(0.74f, 0.2f, 0.74f, 0.8f)
                triangle(listOf(Offset(0.27f, 0.2f), Offset(0.63f, 0.5f), Offset(0.27f, 0.8f)))
            }
            IconType.Repeat -> {
                line(0.24f, 0.34f, 0.74f, 0.34f)
                line(0.74f, 0.34f, 0.65f, 0.24f)
                line(0.74f, 0.34f, 0.65f, 0.44f)
                line(0.76f, 0.66f, 0.26f, 0.66f)
                line(0.26f, 0.66f, 0.35f, 0.56f)
                line(0.26f, 0.66f, 0.35f, 0.76f)
                line(0.24f, 0.34f, 0.24f, 0.44f)
                line(0.76f, 0.56f, 0.76f, 0.66f)
            }
            IconType.Lyrics -> {
                line(0.22f, 0.28f, 0.78f, 0.28f)
                line(0.22f, 0.5f, 0.68f, 0.5f)
                line(0.22f, 0.72f, 0.58f, 0.72f)
            }
            IconType.Queue -> {
                listOf(0.3f, 0.5f, 0.7f).forEachIndexed { rowIndex, y ->
                    drawCircle(color, radius = unit * 0.055f, center = Offset(unit * 0.22f, unit * y))
                    line(0.36f, y, if (rowIndex == 2) 0.62f else 0.8f, y)
                }
            }
            IconType.ChevronDown -> {
                line(0.28f, 0.38f, 0.5f, 0.62f)
                line(0.5f, 0.62f, 0.72f, 0.38f)
            }
            IconType.Disc -> {
                drawCircle(color, radius = unit * 0.36f, center = Offset(unit * 0.5f, unit * 0.5f), style = Stroke(strokeWidth))
                drawCircle(color, radius = unit * 0.09f, center = Offset(unit * 0.5f, unit * 0.5f))
                drawArc(
                    color = color,
                    startAngle = -60f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(unit * 0.28f, unit * 0.28f),
                    size = Size(unit * 0.44f, unit * 0.44f),
                    style = Stroke(strokeWidth),
                )
            }
            IconType.Moon -> {
                val outer = Path().apply {
                    addOval(Rect(Offset(unit * 0.16f, unit * 0.12f), Size(unit * 0.68f, unit * 0.76f)))
                }
                val inner = Path().apply {
                    addOval(Rect(Offset(unit * 0.40f, unit * 0.08f), Size(unit * 0.62f, unit * 0.72f)))
                }
                val crescent = Path().apply { op(outer, inner, PathOperation.Difference) }
                drawPath(crescent, color)
            }
            IconType.Sun -> {
                drawCircle(color, radius = unit * 0.17f, center = Offset(unit * 0.5f, unit * 0.5f))
                for (i in 0 until 8) {
                    val angle = i * PI / 4.0
                    val cosA = cos(angle).toFloat()
                    val sinA = sin(angle).toFloat()
                    line(0.5f + 0.27f * cosA, 0.5f + 0.27f * sinA, 0.5f + 0.39f * cosA, 0.5f + 0.39f * sinA)
                }
            }
            IconType.Back -> {
                line(0.2f, 0.5f, 0.82f, 0.5f)
                line(0.2f, 0.5f, 0.45f, 0.25f)
                line(0.2f, 0.5f, 0.45f, 0.75f)
            }
            IconType.ChevronRight -> {
                line(0.4f, 0.28f, 0.62f, 0.5f)
                line(0.62f, 0.5f, 0.4f, 0.72f)
            }
            IconType.Check -> {
                line(0.2f, 0.52f, 0.42f, 0.73f)
                line(0.42f, 0.73f, 0.8f, 0.29f)
            }
            IconType.Grip -> {
                line(0.24f, 0.4f, 0.76f, 0.4f)
                line(0.24f, 0.6f, 0.76f, 0.6f)
            }
            IconType.User -> {
                drawCircle(color, radius = unit * 0.17f, center = Offset(unit * 0.5f, unit * 0.32f), style = Stroke(strokeWidth))
                drawArc(
                    color = color,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(unit * 0.2f, unit * 0.58f),
                    size = Size(unit * 0.6f, unit * 0.52f),
                    style = Stroke(strokeWidth, cap = StrokeCap.Round),
                )
            }
            IconType.Note -> {
                drawCircle(color, radius = unit * 0.14f, center = Offset(unit * 0.34f, unit * 0.74f))
                line(0.45f, 0.72f, 0.45f, 0.2f)
                line(0.45f, 0.2f, 0.74f, 0.32f)
            }
        }
    }
}
