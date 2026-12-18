package app.degenview.android.ui.chart

import androidx.compose.ui.geometry.Offset
import app.degenview.android.data.Candle
import app.degenview.android.data.ChartDrawing
import app.degenview.android.data.ChartPoint
import app.degenview.android.data.DrawToolType
import app.degenview.android.data.MagnetMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class SnapResult(
    val point: ChartPoint,
    val snappedBarIdx: Int?,
    val snappedOffset: Offset?,
)

sealed interface DrawingHit {
    val drawingId: String

    data class Handle(override val drawingId: String, val index: Int) : DrawingHit
    data class Body(override val drawingId: String) : DrawingHit
}

enum class PositionStatus { PENDING, OPEN, TARGET_HIT, STOP_HIT }

data class PositionStats(
    val isLong: Boolean,
    val entryPrice: Double,
    val tpPrice: Double,
    val slPrice: Double,
    val rewardDelta: Double,
    val riskDelta: Double,
    val rewardPct: Double,
    val riskPct: Double,
    val riskRewardRatio: Double?,
    val status: PositionStatus,
    val openPnlPct: Double?,
    val entryBarIdx: Int?,
    val outcomeBarIdx: Int?,
)

object DrawingGeometry {
    /**
     * Exact Liang-Barsky clip of the line through [p1] and [p2] against the plot rectangle.
     * Supports bounded segments, rays ([extendEnd]), reverse rays ([extendStart]), and full extended lines.
     */
    fun clipLineToRect(
        p1: Offset,
        p2: Offset,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        extendStart: Boolean,
        extendEnd: Boolean,
    ): Pair<Offset, Offset>? {
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        if (abs(dx) < 1e-4f && abs(dy) < 1e-4f) {
            return if (p1.x in left..right && p1.y in top..bottom) p1 to p2 else null
        }

        var t0 = if (extendStart) -1e6f else 0f
        var t1 = if (extendEnd) 1e6f else 1f

        val pVals = floatArrayOf(-dx, dx, -dy, dy)
        val qVals = floatArrayOf(p1.x - left, right - p1.x, p1.y - top, bottom - p1.y)

        for (i in 0 until 4) {
            val p = pVals[i]
            val q = qVals[i]
            if (abs(p) < 1e-6f) {
                if (q < 0f) return null
            } else {
                val r = q / p
                if (p < 0f) {
                    if (r > t1) return null
                    if (r > t0) t0 = r
                } else {
                    if (r < t0) return null
                    if (r < t1) t1 = r
                }
            }
        }
        if (t0 > t1) return null
        return Offset(p1.x + t0 * dx, p1.y + t0 * dy) to Offset(p1.x + t1 * dx, p1.y + t1 * dy)
    }

    /**
     * OHLC Magnet snap mirroring DegenView desktop (`snap.rs`).
     */
    fun snapPoint(
        pointer: Offset,
        tappedBarFloat: Float,
        rawPoint: ChartPoint,
        candles: List<Candle>,
        magnetMode: MagnetMode,
        barCenterX: (Int) -> Float,
        priceToY: (Double) -> Float,
        weakRadiusPx: Float,
    ): SnapResult {
        if (magnetMode == MagnetMode.OFF || candles.isEmpty() || !tappedBarFloat.isFinite()) {
            return SnapResult(rawPoint, null, null)
        }
        val barIdx = tappedBarFloat.roundToInt()
        if (barIdx !in candles.indices) {
            return SnapResult(rawPoint, null, null)
        }
        val bar = candles[barIdx]
        val bx = barCenterX(barIdx)
        val candidates = doubleArrayOf(bar.open, bar.high, bar.low, bar.close)
        var bestPrice = candidates[0]
        var bestY = Float.NaN
        var bestDist = Float.POSITIVE_INFINITY
        for (p in candidates) {
            if (!p.isFinite()) continue
            val py = priceToY(p)
            if (!py.isFinite()) continue
            val d = abs(py - pointer.y)
            if (d < bestDist) {
                bestDist = d
                bestY = py
                bestPrice = p
            }
        }
        if (!bestY.isFinite()) return SnapResult(rawPoint, null, null)
        if (magnetMode == MagnetMode.WEAK && hypot(bx - pointer.x, bestY - pointer.y) > weakRadiusPx) {
            return SnapResult(rawPoint, null, null)
        }
        return SnapResult(
            point = ChartPoint(timeMs = bar.openTime, price = bestPrice),
            snappedBarIdx = barIdx,
            snappedOffset = Offset(bx, bestY),
        )
    }

    fun buildPositionAnchors(
        entry: ChartPoint,
        isLong: Boolean,
        candles: List<Candle>,
        timeframeMs: Long,
        topPrice: Double,
        bottomPrice: Double,
        visibleBarsFloat: Float,
    ): List<ChartPoint> {
        val span = (topPrice - bottomPrice).coerceAtLeast(abs(entry.price) * 0.02).coerceAtLeast(1e-6)
        val tpDelta = span * 0.14
        val slDelta = span * 0.07
        val tpPrice = if (isLong) entry.price + tpDelta else (entry.price - tpDelta).coerceAtLeast(1e-8)
        val slPrice = if (isLong) (entry.price - slDelta).coerceAtLeast(1e-8) else entry.price + slDelta
        val entryBar = DrawingMath.timeToBarFloat(entry.timeMs, candles, timeframeMs)
        val widthBars = max(8f, visibleBarsFloat * 0.28f)
        val rightTime = DrawingMath.barFloatToTimeMs(entryBar + widthBars, candles, timeframeMs)
        return listOf(
            entry,
            ChartPoint(rightTime, tpPrice),
            ChartPoint(rightTime, slPrice),
        )
    }

    /** Updates position anchors consistently when dragging handle 0 (entry), 1 (TP/width), or 2 (SL/width). */
    fun updatePositionHandle(points: List<ChartPoint>, handleIdx: Int, newPt: ChartPoint, isLong: Boolean): List<ChartPoint> {
        if (points.size < 3) return points
        val p0 = points[0]
        val p1 = points[1]
        val p2 = points[2]
        return when (handleIdx) {
            0 -> {
                val minT = p0.timeMs
                val widthMs = (p1.timeMs - minT).coerceAtLeast(60_000L)
                val newRightT = max(p1.timeMs, newPt.timeMs + 60_000L)
                val keepTp = if (isLong) max(p1.price, newPt.price) else min(p1.price, newPt.price)
                val keepSl = if (isLong) min(p2.price, newPt.price) else max(p2.price, newPt.price)
                val rightT = if (newPt.timeMs >= p1.timeMs) newPt.timeMs + widthMs else newRightT
                listOf(newPt, p1.copy(timeMs = rightT, price = keepTp), p2.copy(timeMs = rightT, price = keepSl))
            }
            1 -> {
                val rightT = max(newPt.timeMs, p0.timeMs + 60_000L)
                val clampedTp = if (isLong) max(newPt.price, p0.price) else min(newPt.price, p0.price)
                listOf(p0, ChartPoint(rightT, clampedTp), p2.copy(timeMs = rightT))
            }
            else -> {
                val rightT = max(newPt.timeMs, p0.timeMs + 60_000L)
                val clampedSl = if (isLong) min(newPt.price, p0.price) else max(newPt.price, p0.price)
                listOf(p0, p1.copy(timeMs = rightT), ChartPoint(rightT, clampedSl))
            }
        }
    }

    fun computePositionStats(drawing: ChartDrawing, candles: List<Candle>): PositionStats? {
        if (drawing.points.size < 3) return null
        val isLong = drawing.tool == DrawToolType.LONG_POSITION
        val p0 = drawing.points[0]
        val p1 = drawing.points[1]
        val p2 = drawing.points[2]
        val entry = p0.price
        val tp = p1.price
        val sl = p2.price
        val rewardDelta = if (isLong) tp - entry else entry - tp
        val riskDelta = if (isLong) entry - sl else sl - entry
        val rewardPct = if (entry != 0.0) (rewardDelta / abs(entry)) * 100.0 else 0.0
        val riskPct = if (entry != 0.0) (riskDelta / abs(entry)) * 100.0 else 0.0
        val rr = if (riskDelta > 1e-12 && rewardDelta > 0.0) rewardDelta / riskDelta else null

        val startT = min(p0.timeMs, max(p1.timeMs, p2.timeMs))
        val endT = max(p1.timeMs, p2.timeMs)
        var entryIdx: Int? = null
        var outcomeIdx: Int? = null
        var status = PositionStatus.PENDING
        var lastInsideIdx: Int? = null

        for (i in candles.indices) {
            val c = candles[i]
            if (c.openTime < startT || c.openTime > endT) continue
            lastInsideIdx = i
            if (entryIdx == null) {
                if (c.low <= entry && c.high >= entry) {
                    entryIdx = i
                    status = PositionStatus.OPEN
                } else {
                    continue
                }
            }
            if (isLong) {
                if (c.low <= sl) {
                    status = PositionStatus.STOP_HIT
                    outcomeIdx = i
                    break
                }
                if (c.high >= tp) {
                    status = PositionStatus.TARGET_HIT
                    outcomeIdx = i
                    break
                }
            } else {
                if (c.high >= sl) {
                    status = PositionStatus.STOP_HIT
                    outcomeIdx = i
                    break
                }
                if (c.low <= tp) {
                    status = PositionStatus.TARGET_HIT
                    outcomeIdx = i
                    break
                }
            }
        }

        val openPnlPct = when (status) {
            PositionStatus.PENDING -> null
            PositionStatus.TARGET_HIT -> rewardPct
            PositionStatus.STOP_HIT -> -riskPct
            PositionStatus.OPEN -> {
                val close = lastInsideIdx?.let { candles[it].close } ?: candles.lastOrNull()?.close
                if (close != null && entry != 0.0) {
                    val delta = if (isLong) close - entry else entry - close
                    (delta / abs(entry)) * 100.0
                } else null
            }
        }

        return PositionStats(
            isLong = isLong,
            entryPrice = entry,
            tpPrice = tp,
            slPrice = sl,
            rewardDelta = rewardDelta,
            riskDelta = riskDelta,
            rewardPct = rewardPct,
            riskPct = riskPct,
            riskRewardRatio = rr,
            status = status,
            openPnlPct = openPnlPct,
            entryBarIdx = entryIdx,
            outcomeBarIdx = outcomeIdx ?: lastInsideIdx,
        )
    }

    /** Computes visible control handles in screen space for a drawing. */
    fun screenHandles(
        drawing: ChartDrawing,
        toScreen: (ChartPoint) -> Offset,
        plotWidth: Float,
        mainHeight: Float,
    ): List<Offset> {
        val pts = drawing.points
        if (pts.isEmpty()) return emptyList()
        return when (drawing.tool) {
            DrawToolType.HORIZONTAL_LINE -> listOf(Offset(plotWidth * 0.5f, toScreen(pts[0]).y.coerceIn(12f, mainHeight - 12f)))
            DrawToolType.VERTICAL_LINE -> listOf(Offset(toScreen(pts[0]).x.coerceIn(12f, plotWidth - 12f), mainHeight * 0.5f))
            else -> pts.map(toScreen)
        }
    }

    /** Hit-tests selected drawing's handles first, then top-most matching drawing body. */
    fun hitTest(
        pointer: Offset,
        drawings: List<ChartDrawing>,
        selectedId: String?,
        toScreen: (ChartPoint) -> Offset,
        plotWidth: Float,
        mainHeight: Float,
        priceToY: (Double) -> Float,
        handleRadiusPx: Float,
        strokeRadiusPx: Float,
    ): DrawingHit? {
        if (pointer.x < 0f || pointer.x > plotWidth || pointer.y < 0f || pointer.y > mainHeight) return null

        // 1. Handles of currently selected drawing win over everything
        val sel = selectedId?.let { id -> drawings.firstOrNull { it.id == id && it.visible } }
        if (sel != null) {
            val handles = screenHandles(sel, toScreen, plotWidth, mainHeight)
            var bestIdx = -1
            var bestDist = handleRadiusPx
            for (i in handles.indices) {
                val d = hypot(pointer.x - handles[i].x, pointer.y - handles[i].y)
                if (d <= bestDist) {
                    bestDist = d
                    bestIdx = i
                }
            }
            if (bestIdx >= 0) return DrawingHit.Handle(sel.id, bestIdx)
        }

        // 2. Reverse paint order (top-most drawn shapes checked first)
        for (i in drawings.indices.reversed()) {
            val d = drawings[i]
            if (!d.visible) continue
            if (hitTestBody(pointer, d, toScreen, plotWidth, mainHeight, priceToY, strokeRadiusPx)) {
                return DrawingHit.Body(d.id)
            }
        }
        return null
    }

    private fun hitTestBody(
        p: Offset,
        d: ChartDrawing,
        toScreen: (ChartPoint) -> Offset,
        plotW: Float,
        mainH: Float,
        priceToY: (Double) -> Float,
        tol: Float,
    ): Boolean {
        val pts = d.points
        if (pts.isEmpty()) return false
        return when (d.tool) {
            DrawToolType.HORIZONTAL_LINE -> abs(p.y - toScreen(pts[0]).y) <= tol
            DrawToolType.HORIZONTAL_RAY -> {
                val s = toScreen(pts[0])
                p.x >= s.x - tol && abs(p.y - s.y) <= tol
            }
            DrawToolType.VERTICAL_LINE -> abs(p.x - toScreen(pts[0]).x) <= tol
            DrawToolType.CROSS_LINE -> {
                val s = toScreen(pts[0])
                abs(p.x - s.x) <= tol || abs(p.y - s.y) <= tol
            }
            DrawToolType.TREND_LINE, DrawToolType.INFO_LINE, DrawToolType.ARROW -> {
                if (pts.size < 2) return false
                val clipped = clipLineToRect(
                    toScreen(pts[0]), toScreen(pts[1]),
                    0f, 0f, plotW, mainH, d.extendLeft, d.extendRight,
                ) ?: return false
                distToSegment(p, clipped.first, clipped.second) <= tol
            }
            DrawToolType.RAY -> {
                if (pts.size < 2) return false
                val clipped = clipLineToRect(
                    toScreen(pts[0]), toScreen(pts[1]),
                    0f, 0f, plotW, mainH, extendStart = false, extendEnd = true,
                ) ?: return false
                distToSegment(p, clipped.first, clipped.second) <= tol
            }
            DrawToolType.EXTENDED_LINE -> {
                if (pts.size < 2) return false
                val clipped = clipLineToRect(
                    toScreen(pts[0]), toScreen(pts[1]),
                    0f, 0f, plotW, mainH, extendStart = true, extendEnd = true,
                ) ?: return false
                distToSegment(p, clipped.first, clipped.second) <= tol
            }
            DrawToolType.PARALLEL_CHANNEL -> {
                if (pts.size < 3) return false
                val s0 = toScreen(pts[0])
                val s1 = toScreen(pts[1])
                val s2 = toScreen(pts[2])
                val offsetY = s2.y - s0.y
                val topClip = clipLineToRect(s0, s1, 0f, 0f, plotW, mainH, d.extendLeft, d.extendRight)
                val botClip = clipLineToRect(
                    Offset(s0.x, s0.y + offsetY),
                    Offset(s1.x, s1.y + offsetY),
                    0f, 0f, plotW, mainH, d.extendLeft, d.extendRight,
                )
                (topClip != null && distToSegment(p, topClip.first, topClip.second) <= tol) ||
                    (botClip != null && distToSegment(p, botClip.first, botClip.second) <= tol) ||
                    pointInParallelogram(p, s0, s1, offsetY)
            }
            DrawToolType.RECTANGLE, DrawToolType.PRICE_RANGE, DrawToolType.DATE_PRICE_RANGE, DrawToolType.MEASURE -> {
                if (pts.size < 2) return false
                val s0 = toScreen(pts[0])
                val s1 = toScreen(pts[1])
                val l = if (d.extendLeft) 0f else min(s0.x, s1.x) - tol * 0.5f
                val r = if (d.extendRight) plotW else max(s0.x, s1.x) + tol * 0.5f
                val t = min(s0.y, s1.y) - tol * 0.5f
                val b = max(s0.y, s1.y) + tol * 0.5f
                p.x in l..r && p.y in t..b
            }
            DrawToolType.DATE_RANGE -> {
                if (pts.size < 2) return false
                val x0 = toScreen(pts[0]).x
                val x1 = toScreen(pts[1]).x
                p.x in (min(x0, x1) - tol * 0.5f)..(max(x0, x1) + tol * 0.5f)
            }
            DrawToolType.CIRCLE -> {
                if (pts.size < 2) return false
                val c = toScreen(pts[0])
                val rim = toScreen(pts[1])
                val rad = hypot(rim.x - c.x, rim.y - c.y).coerceAtLeast(4f)
                val dist = hypot(p.x - c.x, p.y - c.y)
                dist <= rad + tol
            }
            DrawToolType.ELLIPSE -> {
                if (pts.size < 2) return false
                val s0 = toScreen(pts[0])
                val s1 = toScreen(pts[1])
                val cx = (s0.x + s1.x) * 0.5f
                val cy = (s0.y + s1.y) * 0.5f
                val rx = (abs(s1.x - s0.x) * 0.5f).coerceAtLeast(8f) + tol * 0.5f
                val ry = (abs(s1.y - s0.y) * 0.5f).coerceAtLeast(8f) + tol * 0.5f
                val nx = (p.x - cx) / rx
                val ny = (p.y - cy) / ry
                nx * nx + ny * ny <= 1.05f
            }
            DrawToolType.FIB_RETRACEMENT -> {
                if (pts.size < 2) return false
                val s0 = toScreen(pts[0])
                val s1 = toScreen(pts[1])
                val xL = if (d.extendLeft) 0f else min(s0.x, s1.x)
                val xR = if (d.extendRight) plotW else max(s0.x, s1.x).coerceAtLeast(xL + 24f)
                if (p.x in (xL - tol)..(xR + tol)) {
                    val span = pts[1].price - pts[0].price
                    if (d.fibLevels.any { lvl -> abs(p.y - priceToY(pts[1].price - span * lvl)) <= tol }) {
                        return true
                    }
                }
                distToSegment(p, s0, s1) <= tol
            }
            DrawToolType.FIB_EXTENSION -> {
                if (pts.size < 3) return false
                val s0 = toScreen(pts[0])
                val s1 = toScreen(pts[1])
                val s2 = toScreen(pts[2])
                val xL = min(s0.x, min(s1.x, s2.x))
                val xR = max(s0.x, max(s1.x, s2.x)).coerceAtLeast(xL + 36f)
                if (p.x in (xL - tol)..(xR + tol)) {
                    val move = pts[1].price - pts[0].price
                    if (d.fibLevels.any { lvl -> abs(p.y - priceToY(pts[2].price + move * lvl)) <= tol }) {
                        return true
                    }
                }
                distToSegment(p, s0, s1) <= tol || distToSegment(p, s1, s2) <= tol
            }
            DrawToolType.LONG_POSITION, DrawToolType.SHORT_POSITION -> {
                if (pts.size < 3) return false
                val s0 = toScreen(pts[0])
                val s1 = toScreen(pts[1])
                val s2 = toScreen(pts[2])
                val l = min(s0.x, max(s1.x, s2.x)) - tol * 0.4f
                val r = max(s0.x, max(s1.x, s2.x)) + tol * 0.4f
                val t = min(s0.y, min(s1.y, s2.y)) - tol * 0.4f
                val b = max(s0.y, max(s1.y, s2.y)) + tol * 0.4f
                p.x in l..r && p.y in t..b
            }
            DrawToolType.BRUSH, DrawToolType.HIGHLIGHTER -> {
                if (pts.size < 2) return false
                var prev = toScreen(pts[0])
                for (j in 1 until pts.size) {
                    val cur = toScreen(pts[j])
                    if (distToSegment(p, prev, cur) <= tol) return true
                    prev = cur
                }
                false
            }
            DrawToolType.TEXT, DrawToolType.PRICE_LABEL -> {
                val c = toScreen(pts[0])
                abs(p.x - c.x) <= tol * 3.2f && abs(p.y - c.y) <= tol * 1.4f
            }
            DrawToolType.CALLOUT -> {
                if (pts.size < 2) return false
                val tip = toScreen(pts[0])
                val box = toScreen(pts[1])
                distToSegment(p, tip, box) <= tol ||
                    (abs(p.x - box.x) <= tol * 3.0f && abs(p.y - box.y) <= tol * 1.4f)
            }
            DrawToolType.NONE, DrawToolType.ERASER -> false
        }
    }

    private fun pointInParallelogram(p: Offset, s0: Offset, s1: Offset, offsetY: Float): Boolean {
        val xL = min(s0.x, s1.x)
        val xR = max(s0.x, s1.x)
        if (p.x !in xL..xR || abs(s1.x - s0.x) < 1f) return false
        val t = (p.x - s0.x) / (s1.x - s0.x)
        val yEdge1 = s0.y + (s1.y - s0.y) * t
        val yEdge2 = yEdge1 + offsetY
        return p.y in min(yEdge1, yEdge2)..max(yEdge1, yEdge2)
    }

    fun distToSegment(p: Offset, a: Offset, b: Offset): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-4f) return hypot(p.x - a.x, p.y - a.y)
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
        val px = a.x + t * dx
        val py = a.y + t * dy
        return hypot(p.x - px, p.y - py)
    }

    /** Ramer-Douglas-Peucker simplification for freehand Brush / Highlighter strokes. */
    fun simplifyStroke(
        points: List<ChartPoint>,
        toScreen: (ChartPoint) -> Offset,
        epsilonPx: Float = 2.0f,
    ): List<ChartPoint> {
        if (points.size <= 2) return points
        val screenPts = points.map(toScreen)
        val keep = BooleanArray(points.size)
        keep[0] = true
        keep[points.lastIndex] = true

        fun rdp(start: Int, end: Int) {
            if (end - start <= 1) return
            var maxDist = 0f
            var split = -1
            val a = screenPts[start]
            val b = screenPts[end]
            for (i in (start + 1) until end) {
                val d = distToSegment(screenPts[i], a, b)
                if (d > maxDist) {
                    maxDist = d
                    split = i
                }
            }
            if (split > start && maxDist > epsilonPx) {
                keep[split] = true
                rdp(start, split)
                rdp(split, end)
            }
        }

        rdp(0, points.lastIndex)
        return points.filterIndexed { index, _ -> keep[index] }
    }

    fun formatDuration(ms: Long): String {
        val absSec = abs(ms) / 1000L
        val days = absSec / 86_400L
        val hours = (absSec % 86_400L) / 3_600L
        val mins = (absSec % 3_600L) / 60L
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h ${mins}m"
            else -> "${max(1L, mins)}m"
        }
    }

    fun barsBetween(p1: ChartPoint, p2: ChartPoint, candles: List<Candle>, timeframeMs: Long): Int {
        val b1 = DrawingMath.timeToBarFloat(p1.timeMs, candles, timeframeMs)
        val b2 = DrawingMath.timeToBarFloat(p2.timeMs, candles, timeframeMs)
        return abs(b2 - b1).roundToInt()
    }

    fun formatSignedPct(delta: Double, basePrice: Double): String {
        val pct = if (abs(basePrice) > 1e-12) (delta / abs(basePrice)) * 100.0 else 0.0
        return String.format(Locale.US, "%+.2f%%", pct)
    }
}

