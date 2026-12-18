package app.degenview.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.degenview.android.data.DrawToolType
import app.degenview.android.data.MagnetMode

@Composable
fun WatchlistNavIcon(color: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.10f
        // Bookmark / list lines
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.16f)
            lineTo(w * 0.78f, h * 0.16f)
            lineTo(w * 0.78f, h * 0.84f)
            lineTo(w * 0.50f, h * 0.67f)
            lineTo(w * 0.22f, h * 0.84f)
            close()
        }
        drawPath(path, color, style = Stroke(width = s, join = StrokeJoin.Round))
    }
}

@Composable
fun ChartNavIcon(color: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.09f
        // Left candle
        drawLine(color, Offset(w * 0.28f, h * 0.22f), Offset(w * 0.28f, h * 0.78f), strokeWidth = s, cap = StrokeCap.Round)
        drawRect(color, topLeft = Offset(w * 0.20f, h * 0.36f), size = Size(w * 0.16f, h * 0.28f))
        // Right candle
        drawLine(color, Offset(w * 0.68f, h * 0.14f), Offset(w * 0.68f, h * 0.72f), strokeWidth = s, cap = StrokeCap.Round)
        drawRect(color, topLeft = Offset(w * 0.60f, h * 0.26f), size = Size(w * 0.16f, h * 0.32f))
    }
}

@Composable
fun SignalsNavIcon(color: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.10f
        val path = Path().apply {
            moveTo(w * 0.10f, h * 0.55f)
            lineTo(w * 0.30f, h * 0.55f)
            lineTo(w * 0.44f, h * 0.22f)
            lineTo(w * 0.58f, h * 0.78f)
            lineTo(w * 0.72f, h * 0.45f)
            lineTo(w * 0.90f, h * 0.45f)
        }
        drawPath(path, color, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ExploreNavIcon(color: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val s = w * 0.10f
        val r = w * 0.30f
        val center = Offset(w * 0.44f, w * 0.44f)
        drawCircle(color, radius = r, center = center, style = Stroke(width = s))
        drawLine(color, Offset(w * 0.66f, w * 0.66f), Offset(w * 0.86f, w * 0.86f), strokeWidth = s * 1.1f, cap = StrokeCap.Round)
    }
}

@Composable
fun PencilToolIcon(color: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.10f
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.82f)
            lineTo(w * 0.26f, h * 0.58f)
            lineTo(w * 0.68f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.32f)
            lineTo(w * 0.42f, h * 0.74f)
            close()
        }
        drawPath(path, color, style = Stroke(width = s, join = StrokeJoin.Round))
    }
}

@Composable
fun UndoIcon(color: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.10f
        val arc = Path().apply {
            moveTo(w * 0.22f, h * 0.42f)
            lineTo(w * 0.64f, h * 0.42f)
            cubicTo(w * 0.84f, h * 0.42f, w * 0.84f, h * 0.76f, w * 0.56f, h * 0.76f)
            lineTo(w * 0.34f, h * 0.76f)
        }
        drawPath(arc, color, style = Stroke(width = s, cap = StrokeCap.Round))
        val head = Path().apply {
            moveTo(w * 0.36f, h * 0.26f)
            lineTo(w * 0.18f, h * 0.42f)
            lineTo(w * 0.36f, h * 0.58f)
        }
        drawPath(head, color, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun RedoIcon(color: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.10f
        val arc = Path().apply {
            moveTo(w * 0.78f, h * 0.42f)
            lineTo(w * 0.36f, h * 0.42f)
            cubicTo(w * 0.16f, h * 0.42f, w * 0.16f, h * 0.76f, w * 0.44f, h * 0.76f)
            lineTo(w * 0.66f, h * 0.76f)
        }
        drawPath(arc, color, style = Stroke(width = s, cap = StrokeCap.Round))
        val head = Path().apply {
            moveTo(w * 0.64f, h * 0.26f)
            lineTo(w * 0.82f, h * 0.42f)
            lineTo(w * 0.64f, h * 0.58f)
        }
        drawPath(head, color, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun FlagBookmarkIcon(filled: Boolean, color: Color, size: Dp = 16.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.14f)
            lineTo(w * 0.76f, h * 0.14f)
            lineTo(w * 0.76f, h * 0.86f)
            lineTo(w * 0.50f, h * 0.66f)
            lineTo(w * 0.24f, h * 0.86f)
            close()
        }
        if (filled) {
            drawPath(path, color)
        } else {
            drawPath(path, color, style = Stroke(width = w * 0.10f, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun MagnetIcon(mode: MagnetMode, color: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.10f
        val path = Path().apply {
            moveTo(w * 0.25f, h * 0.20f)
            lineTo(w * 0.25f, h * 0.56f)
            cubicTo(w * 0.25f, h * 0.88f, w * 0.75f, h * 0.88f, w * 0.75f, h * 0.56f)
            lineTo(w * 0.75f, h * 0.20f)
        }
        drawPath(path, color, style = Stroke(width = s, cap = StrokeCap.Round))
        drawLine(color, Offset(w * 0.19f, h * 0.30f), Offset(w * 0.31f, h * 0.30f), strokeWidth = s)
        drawLine(color, Offset(w * 0.69f, h * 0.30f), Offset(w * 0.81f, h * 0.30f), strokeWidth = s)
        if (mode == MagnetMode.STRONG) {
            drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.24f))
        }
    }
}

@Composable
fun EyeToggleIcon(hidden: Boolean, color: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.09f
        val arcTop = Path().apply {
            moveTo(w * 0.12f, h * 0.50f)
            cubicTo(w * 0.32f, h * 0.22f, w * 0.68f, h * 0.22f, w * 0.88f, h * 0.50f)
            cubicTo(w * 0.68f, h * 0.78f, w * 0.32f, h * 0.78f, w * 0.12f, h * 0.50f)
        }
        drawPath(arcTop, color, style = Stroke(width = s, join = StrokeJoin.Round))
        drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = s))
        if (hidden) {
            drawLine(color, Offset(w * 0.18f, h * 0.82f), Offset(w * 0.82f, h * 0.18f), strokeWidth = s * 1.1f, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun LockIcon(locked: Boolean, color: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.095f
        drawRect(
            color,
            topLeft = Offset(w * 0.22f, h * 0.44f),
            size = Size(w * 0.56f, h * 0.40f),
            style = Stroke(width = s, join = StrokeJoin.Round),
        )
        val shackle = Path().apply {
            moveTo(w * 0.32f, h * 0.44f)
            lineTo(w * 0.32f, h * 0.30f)
            cubicTo(w * 0.32f, h * 0.14f, w * 0.68f, h * 0.14f, w * 0.68f, h * 0.30f)
            if (locked) lineTo(w * 0.68f, h * 0.44f)
        }
        drawPath(shackle, color, style = Stroke(width = s, cap = StrokeCap.Round))
    }
}

@Composable
fun LayersObjectTreeIcon(color: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.09f
        val topDia = Path().apply {
            moveTo(w * 0.50f, h * 0.14f)
            lineTo(w * 0.84f, h * 0.38f)
            lineTo(w * 0.50f, h * 0.62f)
            lineTo(w * 0.16f, h * 0.38f)
            close()
        }
        drawPath(topDia, color, style = Stroke(width = s, join = StrokeJoin.Round))
        val botV = Path().apply {
            moveTo(w * 0.18f, h * 0.60f)
            lineTo(w * 0.50f, h * 0.84f)
            lineTo(w * 0.82f, h * 0.60f)
        }
        drawPath(botV, color, style = Stroke(width = s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun TrashIcon(color: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.095f
        drawLine(color, Offset(w * 0.20f, h * 0.26f), Offset(w * 0.80f, h * 0.26f), strokeWidth = s, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.62f, h * 0.16f), strokeWidth = s, cap = StrokeCap.Round)
        val body = Path().apply {
            moveTo(w * 0.28f, h * 0.26f)
            lineTo(w * 0.32f, h * 0.84f)
            lineTo(w * 0.68f, h * 0.84f)
            lineTo(w * 0.72f, h * 0.26f)
        }
        drawPath(body, color, style = Stroke(width = s, join = StrokeJoin.Round))
    }
}

@Composable
fun ToolGlyph(tool: DrawToolType, color: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w * 0.10f
        when (tool) {
            DrawToolType.NONE -> {
                drawLine(color, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.86f), strokeWidth = s)
                drawLine(color, Offset(w * 0.14f, h * 0.5f), Offset(w * 0.86f, h * 0.5f), strokeWidth = s)
            }
            DrawToolType.ERASER -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.68f)
                    lineTo(w * 0.56f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.44f)
                    lineTo(w * 0.48f, h * 0.84f)
                    lineTo(w * 0.20f, h * 0.84f)
                    close()
                }
                drawPath(p, color, style = Stroke(width = s, join = StrokeJoin.Round))
            }
            DrawToolType.HORIZONTAL_LINE -> {
                drawLine(color, Offset(w * 0.10f, h * 0.5f), Offset(w * 0.90f, h * 0.5f), strokeWidth = s)
                drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.5f))
            }
            DrawToolType.HORIZONTAL_RAY -> {
                drawLine(color, Offset(w * 0.24f, h * 0.5f), Offset(w * 0.90f, h * 0.5f), strokeWidth = s)
                drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.22f, h * 0.5f))
            }
            DrawToolType.VERTICAL_LINE -> {
                drawLine(color, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.5f, h * 0.88f), strokeWidth = s)
                drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.5f))
            }
            DrawToolType.CROSS_LINE -> {
                drawLine(color, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.86f), strokeWidth = s * 0.85f)
                drawLine(color, Offset(w * 0.14f, h * 0.5f), Offset(w * 0.86f, h * 0.5f), strokeWidth = s * 0.85f)
                drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.5f))
            }
            DrawToolType.TREND_LINE, DrawToolType.INFO_LINE -> {
                drawLine(color, Offset(w * 0.18f, h * 0.80f), Offset(w * 0.82f, h * 0.20f), strokeWidth = s)
                drawCircle(color, radius = w * 0.11f, center = Offset(w * 0.18f, h * 0.80f))
                drawCircle(color, radius = w * 0.11f, center = Offset(w * 0.82f, h * 0.20f))
            }
            DrawToolType.RAY -> {
                drawLine(color, Offset(w * 0.16f, h * 0.78f), Offset(w * 0.88f, h * 0.18f), strokeWidth = s)
                drawCircle(color, radius = w * 0.11f, center = Offset(w * 0.16f, h * 0.78f))
                drawCircle(color, radius = w * 0.11f, center = Offset(w * 0.52f, h * 0.48f))
            }
            DrawToolType.EXTENDED_LINE -> {
                drawLine(color, Offset(w * 0.12f, h * 0.86f), Offset(w * 0.88f, h * 0.14f), strokeWidth = s)
                drawCircle(color, radius = w * 0.10f, center = Offset(w * 0.34f, h * 0.65f))
                drawCircle(color, radius = w * 0.10f, center = Offset(w * 0.66f, h * 0.35f))
            }
            DrawToolType.PARALLEL_CHANNEL -> {
                drawLine(color, Offset(w * 0.14f, h * 0.62f), Offset(w * 0.86f, h * 0.18f), strokeWidth = s * 0.9f)
                drawLine(color, Offset(w * 0.14f, h * 0.84f), Offset(w * 0.86f, h * 0.40f), strokeWidth = s * 0.9f)
            }
            DrawToolType.FIB_RETRACEMENT, DrawToolType.FIB_EXTENSION -> {
                for (f in listOf(0.18f, 0.40f, 0.62f, 0.82f)) {
                    drawLine(color, Offset(w * 0.14f, h * f), Offset(w * 0.86f, h * f), strokeWidth = s * 0.75f)
                }
            }
            DrawToolType.LONG_POSITION -> {
                drawRect(Color(0xFF089981).copy(alpha = 0.35f), topLeft = Offset(w * 0.18f, h * 0.16f), size = Size(w * 0.64f, h * 0.38f))
                drawRect(Color(0xFFF23645).copy(alpha = 0.35f), topLeft = Offset(w * 0.18f, h * 0.54f), size = Size(w * 0.64f, h * 0.28f))
                drawLine(color, Offset(w * 0.16f, h * 0.54f), Offset(w * 0.84f, h * 0.54f), strokeWidth = s * 0.9f)
            }
            DrawToolType.SHORT_POSITION -> {
                drawRect(Color(0xFFF23645).copy(alpha = 0.35f), topLeft = Offset(w * 0.18f, h * 0.18f), size = Size(w * 0.64f, h * 0.28f))
                drawRect(Color(0xFF089981).copy(alpha = 0.35f), topLeft = Offset(w * 0.18f, h * 0.46f), size = Size(w * 0.64f, h * 0.38f))
                drawLine(color, Offset(w * 0.16f, h * 0.46f), Offset(w * 0.84f, h * 0.46f), strokeWidth = s * 0.9f)
            }
            DrawToolType.PRICE_RANGE, DrawToolType.DATE_RANGE, DrawToolType.DATE_PRICE_RANGE, DrawToolType.MEASURE -> {
                drawRect(color.copy(alpha = 0.22f), topLeft = Offset(w * 0.18f, h * 0.20f), size = Size(w * 0.64f, h * 0.60f))
                drawLine(color, Offset(w * 0.5f, h * 0.22f), Offset(w * 0.5f, h * 0.78f), strokeWidth = s * 0.85f)
                drawLine(color, Offset(w * 0.22f, h * 0.5f), Offset(w * 0.78f, h * 0.5f), strokeWidth = s * 0.85f)
            }
            DrawToolType.RECTANGLE -> {
                drawRect(color, topLeft = Offset(w * 0.16f, h * 0.24f), size = Size(w * 0.68f, h * 0.52f), style = Stroke(width = s))
            }
            DrawToolType.CIRCLE -> {
                drawCircle(color, radius = w * 0.33f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = s))
            }
            DrawToolType.ELLIPSE -> {
                drawOval(color, topLeft = Offset(w * 0.14f, h * 0.28f), size = Size(w * 0.72f, h * 0.44f), style = Stroke(width = s))
            }
            DrawToolType.ARROW -> {
                drawLine(color, Offset(w * 0.18f, h * 0.80f), Offset(w * 0.80f, h * 0.20f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.80f, h * 0.20f), Offset(w * 0.52f, h * 0.22f), strokeWidth = s, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.80f, h * 0.20f), Offset(w * 0.78f, h * 0.48f), strokeWidth = s, cap = StrokeCap.Round)
            }
            DrawToolType.BRUSH, DrawToolType.HIGHLIGHTER -> {
                val p = Path().apply {
                    moveTo(w * 0.16f, h * 0.70f)
                    cubicTo(w * 0.36f, h * 0.18f, w * 0.60f, h * 0.82f, w * 0.84f, h * 0.30f)
                }
                drawPath(p, color, style = Stroke(width = if (tool == DrawToolType.HIGHLIGHTER) s * 2.0f else s, cap = StrokeCap.Round))
            }
            DrawToolType.TEXT, DrawToolType.CALLOUT, DrawToolType.PRICE_LABEL -> {
                drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.24f), strokeWidth = s * 1.1f, cap = StrokeCap.Round)
                drawLine(color, Offset(w * 0.50f, h * 0.24f), Offset(w * 0.50f, h * 0.80f), strokeWidth = s * 1.1f, cap = StrokeCap.Round)
            }
        }
    }
}

