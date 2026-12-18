package app.degenview.android.ui.chart

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import app.degenview.android.data.Candle
import app.degenview.android.data.ChartDrawing
import app.degenview.android.data.ChartPoint
import app.degenview.android.data.DrawToolType
import app.degenview.android.data.LinePattern
import app.degenview.android.data.SymbolMeta
import app.degenview.android.ui.theme.DvColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal val FIB_RATIO_COLORS = mapOf(
    0.0 to 0xFF787B86L,
    0.236 to 0xFFF23645L,
    0.382 to 0xFFF59E0BL,
    0.5 to 0xFF4CAF50L,
    0.618 to 0xFF089981L,
    0.786 to 0xFF00BCD4L,
    1.0 to 0xFF787B86L,
    1.272 to 0xFF9C6ADEL,
    1.618 to 0xFF00BCD4L,
)

internal fun LinePattern.toPathEffect(strokePx: Float): PathEffect? = when (this) {
    LinePattern.SOLID -> null
    LinePattern.DASHED -> PathEffect.dashPathEffect(floatArrayOf(strokePx * 5f, strokePx * 3.5f), 0f)
    LinePattern.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(strokePx * 1.6f, strokePx * 2.8f), 0f)
}

internal fun DrawScope.drawUserDrawing(
    drawing: ChartDrawing,
    selected: Boolean,
    isDraft: Boolean,
    candles: List<Candle>,
    meta: SymbolMeta,
    plotW: Float,
    mainH: Float,
    densityScale: Float,
    toScreen: (ChartPoint) -> Offset,
    priceToY: (Double) -> Float,
    rectPaint: Paint,
    textPaint: Paint,
) {
    if (!drawing.visible && !isDraft) return
    val pts = drawing.points
    if (pts.isEmpty()) return

    val col = Color(drawing.colorArgb)
    val baseStrokePx = (drawing.lineWidthDp * densityScale).coerceIn(1.5f, 18f)
    val dash = drawing.linePattern.toPathEffect(baseStrokePx)
    val strokeW = if (selected) baseStrokePx + 1.0f else baseStrokePx

    when (drawing.tool) {
        DrawToolType.HORIZONTAL_LINE -> {
            val y = priceToY(pts[0].price)
            if (y in -20f..(mainH + 20f)) {
                drawLine(col, Offset(0f, y), Offset(plotW, y), strokeWidth = strokeW, pathEffect = dash)
                if (drawing.labelText.isNotBlank()) {
                    drawInlineLabel(drawing.labelText, 12f, y - 10f, col, textPaint)
                }
            }
        }

        DrawToolType.HORIZONTAL_RAY -> {
            val s = toScreen(pts[0])
            if (s.y in -20f..(mainH + 20f)) {
                val xStart = s.x.coerceIn(0f, plotW)
                drawLine(col, Offset(xStart, s.y), Offset(plotW, s.y), strokeWidth = strokeW, pathEffect = dash)
                if (drawing.labelText.isNotBlank()) {
                    drawInlineLabel(drawing.labelText, xStart + 8f, s.y - 10f, col, textPaint)
                }
            }
        }

        DrawToolType.VERTICAL_LINE -> {
            val s = toScreen(pts[0])
            if (s.x in -10f..(plotW + 10f)) {
                drawLine(col, Offset(s.x, 0f), Offset(s.x, mainH), strokeWidth = strokeW, pathEffect = dash)
            }
        }

        DrawToolType.CROSS_LINE -> {
            val s = toScreen(pts[0])
            if (s.y in -10f..(mainH + 10f)) {
                drawLine(col, Offset(0f, s.y), Offset(plotW, s.y), strokeWidth = strokeW, pathEffect = dash)
            }
            if (s.x in -10f..(plotW + 10f)) {
                drawLine(col, Offset(s.x, 0f), Offset(s.x, mainH), strokeWidth = strokeW, pathEffect = dash)
            }
        }

        DrawToolType.TREND_LINE -> {
            if (pts.size < 2) return
            val s0 = toScreen(pts[0])
            val s1 = toScreen(pts[1])
            val clipped = DrawingGeometry.clipLineToRect(s0, s1, 0f, 0f, plotW, mainH, drawing.extendLeft, drawing.extendRight)
            if (clipped != null) {
                drawLine(col, clipped.first, clipped.second, strokeWidth = strokeW, cap = StrokeCap.Round, pathEffect = dash)
                if (drawing.labelText.isNotBlank()) {
                    drawInlineLabel(
                        drawing.labelText,
                        (s0.x + s1.x) * 0.5f,
                        (s0.y + s1.y) * 0.5f - 10f,
                        col,
                        textPaint,
                    )
                }
            }
        }

        DrawToolType.RAY -> {
            if (pts.size < 2) return
            val clipped = DrawingGeometry.clipLineToRect(
                toScreen(pts[0]),
                toScreen(pts[1]),
                0f, 0f, plotW, mainH,
                extendStart = false,
                extendEnd = true,
            ) ?: return
            drawLine(col, clipped.first, clipped.second, strokeWidth = strokeW, cap = StrokeCap.Round, pathEffect = dash)
        }

        DrawToolType.EXTENDED_LINE -> {
            if (pts.size < 2) return
            val clipped = DrawingGeometry.clipLineToRect(
                toScreen(pts[0]),
                toScreen(pts[1]),
                0f, 0f, plotW, mainH,
                extendStart = true,
                extendEnd = true,
            ) ?: return
            drawLine(col, clipped.first, clipped.second, strokeWidth = strokeW, cap = StrokeCap.Round, pathEffect = dash)
        }

        DrawToolType.INFO_LINE -> {
            if (pts.size < 2) return
            val s0 = toScreen(pts[0])
            val s1 = toScreen(pts[1])
            val clipped = DrawingGeometry.clipLineToRect(s0, s1, 0f, 0f, plotW, mainH, drawing.extendLeft, drawing.extendRight)
            if (clipped != null) {
                drawLine(col, clipped.first, clipped.second, strokeWidth = strokeW, cap = StrokeCap.Round, pathEffect = dash)
            }
            val pDelta = pts[1].price - pts[0].price
            val bars = DrawingGeometry.barsBetween(pts[0], pts[1], candles, meta.timeframeMs)
            val dur = DrawingGeometry.formatDuration(pts[1].timeMs - pts[0].timeMs)
            val angleDeg = Math.toDegrees(atan2((s0.y - s1.y).toDouble(), (s1.x - s0.x).toDouble()))
            val signedDelta = (if (pDelta >= 0) "+" else "") + Formatters.formatPrice(pDelta, meta)
            val infoStr = "$signedDelta (${DrawingGeometry.formatSignedPct(pDelta, pts[0].price)}) · ${bars}b $dur · ${String.format(Locale.US, "%.0f°", angleDeg)}"
            drawBadgePill(
                text = infoStr,
                centerX = (s0.x + s1.x) * 0.5f,
                centerY = ((s0.y + s1.y) * 0.5f - 18f * densityScale).coerceIn(18f, mainH - 18f),
                plotWidth = plotW,
                bgColor = DvColors.BgElevated.copy(alpha = 0.94f),
                borderColor = col,
                rectPaint = rectPaint,
                textPaint = textPaint,
                textColor = DvColors.TextPrimary,
            )
        }

        DrawToolType.PARALLEL_CHANNEL -> {
            if (pts.size < 2) return
            val s0 = toScreen(pts[0])
            val s1 = toScreen(pts[1])
            val offsetY = if (pts.size >= 3) toScreen(pts[2]).y - s0.y else 48f * densityScale
            val s2 = Offset(s0.x, s0.y + offsetY)
            val s3 = Offset(s1.x, s1.y + offsetY)
            if (drawing.showFill) {
                val fillPath = Path().apply {
                    moveTo(s0.x, s0.y)
                    lineTo(s1.x, s1.y)
                    lineTo(s3.x, s3.y)
                    lineTo(s2.x, s2.y)
                    close()
                }
                drawPath(fillPath, col.copy(alpha = drawing.fillAlpha))
            }
            val topEdge = DrawingGeometry.clipLineToRect(s0, s1, 0f, 0f, plotW, mainH, drawing.extendLeft, drawing.extendRight)
            val botEdge = DrawingGeometry.clipLineToRect(s2, s3, 0f, 0f, plotW, mainH, drawing.extendLeft, drawing.extendRight)
            val midEdge = DrawingGeometry.clipLineToRect(
                Offset(s0.x, s0.y + offsetY * 0.5f),
                Offset(s1.x, s1.y + offsetY * 0.5f),
                0f, 0f, plotW, mainH, drawing.extendLeft, drawing.extendRight,
            )
            topEdge?.let { drawLine(col, it.first, it.second, strokeWidth = strokeW, pathEffect = dash) }
            botEdge?.let { drawLine(col, it.first, it.second, strokeWidth = strokeW, pathEffect = dash) }
            midEdge?.let {
                drawLine(
                    col.copy(alpha = 0.65f),
                    it.first,
                    it.second,
                    strokeWidth = max(1.2f, strokeW * 0.7f),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                )
            }
        }

        DrawToolType.FIB_RETRACEMENT -> {
            if (pts.size < 2) return
            val s0 = toScreen(pts[0])
            val s1 = toScreen(pts[1])
            val xL = if (drawing.extendLeft) 0f else min(s0.x, s1.x)
            val xR = if (drawing.extendRight) plotW else max(s0.x, s1.x).coerceAtLeast(xL + 28f * densityScale)
            val clippedX0 = xL.coerceIn(-40f, plotW + 40f)
            val clippedX1 = xR.coerceIn(-40f, plotW + 40f)

            // Diagonal anchor guide
            drawLine(
                DvColors.TextMuted.copy(alpha = 0.75f),
                s0,
                s1,
                strokeWidth = 1.4f * densityScale,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
            )

            val span = pts[1].price - pts[0].price
            val sortedLevels = drawing.fibLevels.sorted()
            if (clippedX1 > clippedX0 && sortedLevels.size >= 2 && drawing.showFill) {
                for (i in 0 until sortedLevels.lastIndex) {
                    val l0 = sortedLevels[i]
                    val l1 = sortedLevels[i + 1]
                    val y0 = priceToY(pts[1].price - span * l0)
                    val y1 = priceToY(pts[1].price - span * l1)
                    val bandCol = Color(FIB_RATIO_COLORS[l1] ?: drawing.colorArgb)
                    drawRect(
                        color = bandCol.copy(alpha = drawing.fillAlpha * 0.7f),
                        topLeft = Offset(clippedX0, min(y0, y1)),
                        size = Size(clippedX1 - clippedX0, abs(y1 - y0)),
                    )
                }
            }
            for (lvl in sortedLevels) {
                val pLvl = pts[1].price - span * lvl
                val y = priceToY(pLvl)
                val lvlCol = Color(FIB_RATIO_COLORS[lvl] ?: drawing.colorArgb)
                drawLine(lvlCol, Offset(clippedX0, y), Offset(clippedX1, y), strokeWidth = strokeW, pathEffect = dash)
                if (clippedX1 > 0f && clippedX0 < plotW && y in 12f..(mainH - 4f)) {
                    val txt = "${String.format(Locale.US, "%.3f", lvl)} (${Formatters.formatPrice(pLvl, meta)})"
                    drawInlineLabel(txt, clippedX0.coerceAtLeast(4f) + 6f, y - 4f * densityScale, lvlCol, textPaint)
                }
            }
        }

        DrawToolType.FIB_EXTENSION -> {
            if (pts.size < 2) return
            val s0 = toScreen(pts[0])
            val s1 = toScreen(pts[1])
            drawLine(
                DvColors.TextMuted.copy(alpha = 0.75f),
                s0, s1,
                strokeWidth = 1.4f * densityScale,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
            )
            if (pts.size >= 3) {
                val s2 = toScreen(pts[2])
                drawLine(
                    DvColors.TextMuted.copy(alpha = 0.75f),
                    s1, s2,
                    strokeWidth = 1.4f * densityScale,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                )
                val move = pts[1].price - pts[0].price
                val xL = min(s0.x, min(s1.x, s2.x)).coerceIn(0f, plotW)
                val xR = if (drawing.extendRight) plotW else max(s1.x, s2.x).coerceAtLeast(xL + 40f * densityScale).coerceAtMost(plotW)
                for (lvl in drawing.fibLevels.sorted()) {
                    val pLvl = pts[2].price + move * lvl
                    val y = priceToY(pLvl)
                    val lvlCol = Color(FIB_RATIO_COLORS[lvl] ?: drawing.colorArgb)
                    drawLine(lvlCol, Offset(xL, y), Offset(xR, y), strokeWidth = strokeW, pathEffect = dash)
                    if (y in 12f..(mainH - 4f)) {
                        val txt = "${String.format(Locale.US, "%.3f", lvl)} (${Formatters.formatPrice(pLvl, meta)})"
                        drawInlineLabel(txt, xL + 6f, y - 4f * densityScale, lvlCol, textPaint)
                    }
                }
            }
        }

        DrawToolType.LONG_POSITION, DrawToolType.SHORT_POSITION -> {
            if (pts.size < 3) return
            val s0 = toScreen(pts[0])
            val s1 = toScreen(pts[1])
            val s2 = toScreen(pts[2])
            val xL = min(s0.x, max(s1.x, s2.x))
            val xR = max(s0.x, max(s1.x, s2.x)).coerceAtLeast(xL + 24f * densityScale)
            val yEntry = s0.y
            val yTp = s1.y
            val ySl = s2.y
            val w = xR - xL

            // Profit zone
            drawRect(
                color = DvColors.Bull.copy(alpha = 0.22f),
                topLeft = Offset(xL, min(yEntry, yTp)),
                size = Size(w, abs(yTp - yEntry).coerceAtLeast(2f)),
            )
            // Loss / Stop zone
            drawRect(
                color = DvColors.Bear.copy(alpha = 0.22f),
                topLeft = Offset(xL, min(yEntry, ySl)),
                size = Size(w, abs(ySl - yEntry).coerceAtLeast(2f)),
            )
            // Borders & Entry divider
            drawLine(DvColors.Bull, Offset(xL, yTp), Offset(xR, yTp), strokeWidth = strokeW, pathEffect = dash)
            drawLine(DvColors.Bear, Offset(xL, ySl), Offset(xR, ySl), strokeWidth = strokeW, pathEffect = dash)
            drawLine(DvColors.TextPrimary.copy(alpha = 0.9f), Offset(xL, yEntry), Offset(xR, yEntry), strokeWidth = strokeW, pathEffect = dash)

            // Stats computation
            val stats = DrawingGeometry.computePositionStats(drawing, candles)
            if (stats != null) {
                val labelCenterX = max((xL + xR) * 0.5f, xL + 46f * densityScale)
                val rrTxt = stats.riskRewardRatio?.let { String.format(Locale.US, "R:R %.2f", it) } ?: "R:R —"
                val tpTxt = "TP ${String.format(Locale.US, "%+.2f%%", stats.rewardPct)}"
                val slTxt = "SL ${String.format(Locale.US, "-%.2f%%", stats.riskPct)}"

                if (abs(yTp - yEntry) > 20f * densityScale) {
                    drawBadgePill(
                        text = tpTxt,
                        centerX = labelCenterX,
                        centerY = ((yEntry + yTp) * 0.5f).coerceIn(14f, mainH - 14f),
                        plotWidth = plotW,
                        bgColor = DvColors.Bull.copy(alpha = 0.88f),
                        borderColor = null,
                        rectPaint = rectPaint,
                        textPaint = textPaint,
                    )
                }
                if (abs(ySl - yEntry) > 20f * densityScale) {
                    drawBadgePill(
                        text = slTxt,
                        centerX = labelCenterX,
                        centerY = ((yEntry + ySl) * 0.5f).coerceIn(14f, mainH - 14f),
                        plotWidth = plotW,
                        bgColor = DvColors.Bear.copy(alpha = 0.88f),
                        borderColor = null,
                        rectPaint = rectPaint,
                        textPaint = textPaint,
                    )
                }
                val midStatus = when (stats.status) {
                    PositionStatus.TARGET_HIT -> "Closed"
                    PositionStatus.STOP_HIT -> "Stopped"
                    PositionStatus.OPEN -> stats.openPnlPct?.let { String.format(Locale.US, "%+.1f%%", it) } ?: "Open"
                    PositionStatus.PENDING -> ""
                }
                val entryLabel = if (w < 130f * densityScale) {
                    if (midStatus.isNotEmpty()) "$rrTxt · $midStatus" else rrTxt
                } else {
                    val sideTag = if (stats.isLong) "LONG" else "SHORT"
                    if (midStatus.isNotEmpty()) "$sideTag · $rrTxt · $midStatus" else "$sideTag · $rrTxt"
                }
                drawBadgePill(
                    text = entryLabel,
                    centerX = max(labelCenterX, xL + 58f * densityScale),
                    centerY = yEntry.coerceIn(14f, mainH - 14f),
                    plotWidth = plotW,
                    bgColor = DvColors.BgSurface.copy(alpha = 0.94f),
                    borderColor = DvColors.TextSecondary,
                    rectPaint = rectPaint,
                    textPaint = textPaint,
                    textColor = DvColors.TextPrimary,
                )
            }
        }

        DrawToolType.RECTANGLE -> {
            if (pts.size < 2) return
            val s0 = toScreen(pts[0])
            val s1 = toScreen(pts[1])
            val left = if (drawing.extendLeft) 0f else min(s0.x, s1.x)
            val right = if (drawing.extendRight) plotW else max(s0.x, s1.x)
            val top = min(s0.y, s1.y)
            val w = (right - left).coerceAtLeast(4f)
            val h = abs(s1.y - s0.y).coerceAtLeast(4f)
            if (drawing.showFill) {
                drawRect(col.copy(alpha = drawing.fillAlpha), topLeft = Offset(left, top), size = Size(w, h))
            }
            drawRect(col, topLeft = Offset(left, top), size = Size(w, h), style = Stroke(width = strokeW, pathEffect = dash))
            if (drawing.labelText.isNotBlank()) {
                drawInlineLabel(drawing.labelText, left + 8f, top + 16f * densityScale, col, textPaint)
            }
        }

        DrawToolType.CIRCLE -> {
            if (pts.size < 2) return
            val center = toScreen(pts[0])
            val rim = toScreen(pts[1])
            val r = hypot(rim.x - center.x, rim.y - center.y).coerceAtLeast(6f)
            if (drawing.showFill) {
                drawCircle(col.copy(alpha = drawing.fillAlpha), radius = r, center = center)
            }
            drawCircle(col, radius = r, center = center, style = Stroke(width = strokeW, pathEffect = dash))
        }

        DrawToolType.ELLIPSE -> {
            if (pts.size < 2) return
            val s0 = toScreen(pts[0])
            val s1 = toScreen(pts[1])
            val left = min(s0.x, s1.x)
            val top = min(s0.y, s1.y)
            val w = abs(s1.x - s0.x).coerceAtLeast(8f)
            val h = abs(s1.y - s0.y).coerceAtLeast(8f)
            if (drawing.showFill) {
                drawOval(col.copy(alpha = drawing.fillAlpha), topLeft = Offset(left, top), size = Size(w, h))
            }
            drawOval(col, topLeft = Offset(left, top), size = Size(w, h), style = Stroke(width = strokeW, pathEffect = dash))
        }

        DrawToolType.ARROW -> {
            if (pts.size < 2) return
            val s0 = toScreen(pts[0])
            val s1 = toScreen(pts[1])
            drawLine(col, s0, s1, strokeWidth = strokeW, cap = StrokeCap.Round, pathEffect = dash)
            val angle = atan2((s1.y - s0.y).toDouble(), (s1.x - s0.x).toDouble())
            val headLen = (11f * densityScale).coerceAtLeast(10f)
            val spread = Math.toRadians(28.0)
            val pA = Offset((s1.x - headLen * cos(angle - spread)).toFloat(), (s1.y - headLen * sin(angle - spread)).toFloat())
            val pB = Offset((s1.x - headLen * cos(angle + spread)).toFloat(), (s1.y - headLen * sin(angle + spread)).toFloat())
            drawLine(col, s1, pA, strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(col, s1, pB, strokeWidth = strokeW, cap = StrokeCap.Round)
        }

        DrawToolType.BRUSH, DrawToolType.HIGHLIGHTER -> {
            if (pts.size < 2) return
            val path = Path()
            val first = toScreen(pts[0])
            path.moveTo(first.x, first.y)
            for (i in 1 until pts.size) {
                val sp = toScreen(pts[i])
                path.lineTo(sp.x, sp.y)
            }
            val isHighlighter = drawing.tool == DrawToolType.HIGHLIGHTER
            val width = if (isHighlighter) 16f * densityScale else strokeW
            val strokeCol = if (isHighlighter) col.copy(alpha = 0.28f) else col
            drawPath(
                path = path,
                color = strokeCol,
                style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        DrawToolType.PRICE_RANGE -> {
            if (pts.size < 2) return
            drawRangeBox(pts[0], pts[1], plotW, mainH, densityScale, candles, meta, toScreen, rectPaint, textPaint, mode = RangeBoxMode.PRICE)
        }

        DrawToolType.DATE_RANGE -> {
            if (pts.size < 2) return
            drawRangeBox(pts[0], pts[1], plotW, mainH, densityScale, candles, meta, toScreen, rectPaint, textPaint, mode = RangeBoxMode.DATE)
        }

        DrawToolType.DATE_PRICE_RANGE, DrawToolType.MEASURE -> {
            if (pts.size < 2) return
            drawRangeBox(pts[0], pts[1], plotW, mainH, densityScale, candles, meta, toScreen, rectPaint, textPaint, mode = RangeBoxMode.BOTH)
        }

        DrawToolType.TEXT -> {
            val s = toScreen(pts[0])
            val txt = drawing.labelText.ifBlank { "Note" }
            drawBadgePill(
                text = txt,
                centerX = s.x,
                centerY = s.y.coerceIn(14f, mainH - 14f),
                plotWidth = plotW,
                bgColor = DvColors.BgSurface.copy(alpha = 0.90f),
                borderColor = col,
                rectPaint = rectPaint,
                textPaint = textPaint,
                textColor = col,
            )
        }

        DrawToolType.CALLOUT -> {
            val tip = toScreen(pts[0])
            val boxPt = if (pts.size >= 2) toScreen(pts[1]) else Offset(tip.x + 56f * densityScale, tip.y - 36f * densityScale)
            drawLine(col, tip, boxPt, strokeWidth = strokeW)
            drawCircle(col, radius = 3.5f * densityScale, center = tip)
            val txt = drawing.labelText.ifBlank { "Callout" }
            drawBadgePill(
                text = txt,
                centerX = boxPt.x,
                centerY = boxPt.y.coerceIn(14f, mainH - 14f),
                plotWidth = plotW,
                bgColor = col.copy(alpha = 0.92f),
                borderColor = null,
                rectPaint = rectPaint,
                textPaint = textPaint,
                textColor = if (drawing.colorArgb == 0xFFE8ECF2L) Color.Black else Color.White,
            )
        }

        DrawToolType.PRICE_LABEL -> {
            val tip = toScreen(pts[0])
            val labelX = (tip.x + 48f * densityScale).coerceAtMost(plotW - 40f)
            val labelY = (tip.y - 20f * densityScale).coerceIn(14f, mainH - 14f)
            drawLine(col, tip, Offset(labelX, labelY), strokeWidth = strokeW)
            drawCircle(col, radius = 3.5f * densityScale, center = tip)
            drawBadgePill(
                text = Formatters.formatPrice(pts[0].price, meta),
                centerX = labelX,
                centerY = labelY,
                plotWidth = plotW,
                bgColor = col,
                borderColor = null,
                rectPaint = rectPaint,
                textPaint = textPaint,
                textColor = if (drawing.colorArgb == 0xFFE8ECF2L) Color.Black else Color.White,
            )
        }

        DrawToolType.NONE, DrawToolType.ERASER -> Unit
    }

    // Draw prominent circular TradingView-style control handles ONLY for the selected or active draft drawing
    if (selected || isDraft) {
        val handles = DrawingGeometry.screenHandles(drawing, toScreen, plotW, mainH)
        val outerR = 7.5f * densityScale
        val innerR = 5.5f * densityScale
        for (h in handles) {
            if (h.x in -30f..(plotW + 30f) && h.y in -30f..(mainH + 30f)) {
                drawCircle(col, radius = outerR, center = h)
                drawCircle(DvColors.BgCanvas, radius = innerR, center = h)
            }
        }
    }
}

private enum class RangeBoxMode { PRICE, DATE, BOTH }

private fun DrawScope.drawRangeBox(
    p0: ChartPoint,
    p1: ChartPoint,
    plotW: Float,
    mainH: Float,
    densityScale: Float,
    candles: List<Candle>,
    meta: SymbolMeta,
    toScreen: (ChartPoint) -> Offset,
    rectPaint: Paint,
    textPaint: Paint,
    mode: RangeBoxMode,
) {
    val s0 = toScreen(p0)
    val s1 = toScreen(p1)
    val left = min(s0.x, s1.x)
    val right = max(s0.x, s1.x)
    val top = if (mode == RangeBoxMode.DATE) 0f else min(s0.y, s1.y)
    val bot = if (mode == RangeBoxMode.DATE) mainH else max(s0.y, s1.y)
    val w = (right - left).coerceAtLeast(4f)
    val h = (bot - top).coerceAtLeast(4f)

    val gain = p1.price - p0.price
    val col = when {
        mode == RangeBoxMode.DATE -> Color(0xFF9C6ADEL)
        gain >= 0.0 -> DvColors.Bull
        else -> DvColors.Bear
    }
    drawRect(col.copy(alpha = 0.16f), topLeft = Offset(left, top), size = Size(w, h))
    drawRect(col, topLeft = Offset(left, top), size = Size(w, h), style = Stroke(width = 1.6f * densityScale))

    // Directional guide arrow
    if (mode != RangeBoxMode.DATE) {
        val midX = (left + right) * 0.5f
        drawLine(col, Offset(midX, s0.y), Offset(midX, s1.y), strokeWidth = 1.5f * densityScale)
    }
    if (mode != RangeBoxMode.PRICE) {
        val midY = if (mode == RangeBoxMode.DATE) mainH * 0.5f else (top + bot) * 0.5f
        drawLine(col, Offset(s0.x, midY), Offset(s1.x, midY), strokeWidth = 1.5f * densityScale)
    }

    val bars = DrawingGeometry.barsBetween(p0, p1, candles, meta.timeframeMs)
    val dur = DrawingGeometry.formatDuration(p1.timeMs - p0.timeMs)
    val signedDelta = (if (gain >= 0) "+" else "") + Formatters.formatPrice(gain, meta)
    val label = when (mode) {
        RangeBoxMode.PRICE -> "$signedDelta (${DrawingGeometry.formatSignedPct(gain, p0.price)})"
        RangeBoxMode.DATE -> "${bars} bars · $dur"
        RangeBoxMode.BOTH -> "$signedDelta (${DrawingGeometry.formatSignedPct(gain, p0.price)}) · ${bars}b $dur"
    }
    val pillY = if (mode == RangeBoxMode.DATE) mainH * 0.5f else ((top + bot) * 0.5f).coerceIn(16f, mainH - 16f)
    drawBadgePill(
        text = label,
        centerX = (left + right) * 0.5f,
        centerY = pillY,
        plotWidth = plotW,
        bgColor = col,
        borderColor = null,
        rectPaint = rectPaint,
        textPaint = textPaint,
    )
}

internal fun DrawScope.drawAxisPricePill(
    price: Double,
    y: Float,
    plotW: Float,
    tagW: Float,
    mainH: Float,
    meta: SymbolMeta,
    bgColor: Color,
    textColor: Color,
    densityScale: Float,
    rectPaint: Paint,
    baseTextPaint: Paint,
) {
    val h = 17f * densityScale
    val top = (y - h * 0.5f).coerceIn(2f, (mainH - h - 2f).coerceAtLeast(2f))
    rectPaint.color = bgColor.toArgb()
    drawContext.canvas.nativeCanvas.drawRoundRect(
        plotW + 2f,
        top,
        plotW + tagW,
        top + h,
        5f,
        5f,
        rectPaint,
    )
    val pPaint = Paint(baseTextPaint).apply {
        color = textColor.toArgb()
        textSize = 10f * densityScale
    }
    drawContext.canvas.nativeCanvas.drawText(
        Formatters.formatPrice(price, meta),
        plotW + 6f * densityScale,
        top + 12f * densityScale,
        pPaint,
    )
}

internal fun DrawScope.drawAxisTimePill(
    timeMs: Long,
    x: Float,
    plotW: Float,
    totalPlotH: Float,
    timeAxisH: Float,
    bgColor: Color,
    densityScale: Float,
    rectPaint: Paint,
    baseTextPaint: Paint,
) {
    val sdf = SimpleDateFormat("dd MMM HH:mm", Locale.US)
    val text = sdf.format(Date(timeMs))
    val pPaint = Paint(baseTextPaint).apply {
        color = Color.White.toArgb()
        textSize = 10f * densityScale
    }
    val tw = pPaint.measureText(text)
    val pad = 8f * densityScale
    val w = tw + pad * 2f
    val cx = x.coerceIn(w * 0.5f + 2f, (plotW - w * 0.5f - 2f).coerceAtLeast(w * 0.5f + 2f))
    val top = totalPlotH + 2f
    val bot = totalPlotH + (timeAxisH - 3f).coerceAtLeast(16f)
    rectPaint.color = bgColor.toArgb()
    drawContext.canvas.nativeCanvas.drawRoundRect(
        cx - w * 0.5f,
        top,
        cx + w * 0.5f,
        bot,
        5f,
        5f,
        rectPaint,
    )
    drawContext.canvas.nativeCanvas.drawText(
        text,
        cx - tw * 0.5f,
        top + (bot - top) * 0.68f,
        pPaint,
    )
}

private fun DrawScope.drawInlineLabel(
    text: String,
    x: Float,
    baselineY: Float,
    color: Color,
    textPaint: Paint,
) {
    val prevCol = textPaint.color
    textPaint.color = color.toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, x, baselineY, textPaint)
    textPaint.color = prevCol
}

internal fun DrawScope.drawBadgePill(
    text: String,
    centerX: Float,
    centerY: Float,
    plotWidth: Float,
    bgColor: Color,
    borderColor: Color?,
    rectPaint: Paint,
    textPaint: Paint,
    textColor: Color = Color.White,
) {
    val prevColor = textPaint.color
    textPaint.color = textColor.toArgb()
    val tw = textPaint.measureText(text)
    val padX = textPaint.textSize * 0.45f
    val h = textPaint.textSize * 1.6f
    val r = textPaint.textSize * 0.35f
    val halfW = tw * 0.5f + padX
    val maxCx = (plotWidth - halfW - 4f).coerceAtLeast(halfW + 4f)
    val safeCx = centerX.coerceIn(halfW + 4f, maxCx)

    rectPaint.color = bgColor.toArgb()
    drawContext.canvas.nativeCanvas.drawRoundRect(
        safeCx - halfW,
        centerY - h * 0.5f,
        safeCx + halfW,
        centerY + h * 0.5f,
        r,
        r,
        rectPaint,
    )
    if (borderColor != null) {
        val strokeP = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = borderColor.toArgb()
        }
        drawContext.canvas.nativeCanvas.drawRoundRect(
            safeCx - halfW,
            centerY - h * 0.5f,
            safeCx + halfW,
            centerY + h * 0.5f,
            r,
            r,
            strokeP,
        )
    }
    drawContext.canvas.nativeCanvas.drawText(
        text,
        safeCx - tw * 0.5f,
        centerY + textPaint.textSize * 0.35f,
        textPaint,
    )
    textPaint.color = prevColor
}
