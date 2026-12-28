package app.openchart.android.ui.chart

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

/** Pure viewport math for chart pan, anchored X zoom, and Y price-axis scaling. */
object ChartViewportMath {
    fun panHorizontal(
        rightMarginBars: Float,
        panX: Float,
        barWidthPx: Float,
        plotWidthPx: Float,
        candleCount: Int,
    ): Float {
        if (barWidthPx <= 0f || candleCount <= 0) return rightMarginBars
        val visibleBars = plotWidthPx / barWidthPx
        val deltaBars = panX / barWidthPx
        val maxMargin = (visibleBars * 0.72f).coerceAtLeast(6f)
        val minMargin = -(candleCount - 4).coerceAtLeast(0).toFloat()
        return safeCoerceIn(rightMarginBars - deltaBars, minMargin, maxMargin)
    }

    fun zoomBarsAround(
        barWidthPx: Float,
        rightMarginBars: Float,
        zoomFactor: Float,
        focusX: Float,
        plotWidthPx: Float,
        candleCount: Int,
        minBarWidthPx: Float,
        defaultBarWidthPx: Float,
        maxBarWidthPx: Float,
    ): Pair<Float, Float> {
        if (!zoomFactor.isFinite() || zoomFactor <= 0f || barWidthPx <= 0f || candleCount <= 0) {
            return barWidthPx to rightMarginBars
        }
        val fitAllFloor = min(minBarWidthPx, 0.75f)
        val fitAllMin = safeCoerceIn(
            (plotWidthPx * 0.94f) / candleCount.coerceAtLeast(12),
            fitAllFloor,
            defaultBarWidthPx,
        )
        val effectiveMin = min(minBarWidthPx, fitAllMin)
        val newW = safeCoerceIn(barWidthPx * zoomFactor, effectiveMin, maxBarWidthPx)
        if (abs(newW - barWidthPx) < 0.005f) return barWidthPx to rightMarginBars

        val oldVisible = plotWidthPx / barWidthPx
        val oldLeft = ((candleCount - 1) + rightMarginBars) - oldVisible
        val anchorBar = (focusX / barWidthPx) + oldLeft

        val newVisible = plotWidthPx / newW
        val newLeft = anchorBar - (focusX / newW)
        val maxMargin = (newVisible * 0.72f).coerceAtLeast(6f)
        val minMargin = -(candleCount - 4).coerceAtLeast(0).toFloat()
        val newMargin = safeCoerceIn((newLeft + newVisible) - (candleCount - 1), minMargin, maxMargin)
        return newW to newMargin
    }

    fun zoomPriceRange(
        topPrice: Double,
        bottomPrice: Double,
        dragDeltaY: Float,
        autoSpan: Double,
    ): Pair<Double, Double> {
        val safeAuto = if (autoSpan.isFinite() && autoSpan > 0.0) autoSpan else 1.0
        val safeTop = if (topPrice.isFinite()) topPrice else safeAuto
        val safeBot = if (bottomPrice.isFinite()) bottomPrice else 0.0
        val hi = maxOf(safeTop, safeBot)
        val lo = minOf(safeTop, safeBot)
        val mid = 0.5 * (hi + lo)
        val halfSpan = (0.5 * (hi - lo)).coerceAtLeast(1e-9)
        // Drag DOWN (+dy) zooms OUT (widens price span); drag UP (-dy) zooms IN (narrows span)
        val factor = if (dragDeltaY.isFinite()) exp((dragDeltaY * 0.006).coerceIn(-0.4, 0.4)) else 1.0
        val minHalf = (abs(mid) * 0.0005).coerceAtLeast(1e-7)
        val maxHalf = maxOf(safeAuto * 12.0, minHalf * 4.0)
        val newHalf = (halfSpan * factor).coerceIn(minHalf, maxHalf)
        return (mid + newHalf) to (mid - newHalf)
    }

    private fun safeCoerceIn(value: Float, minVal: Float, maxVal: Float): Float =
        if (maxVal <= minVal) minVal else value.coerceIn(minVal, maxVal)
}

