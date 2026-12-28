package app.openchart.android.ui.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartViewportMathTest {
    @Test
    fun zoomPriceRangeHandlesStaleCrossAssetBounds() {
        // Exact crash values from vivo V2503: BTC (~48,966) manual bounds dragged after switching to AVAX (span ~0.316)
        val (top, bot) = ChartViewportMath.zoomPriceRange(
            topPrice = 49_200.0,
            bottomPrice = 48_732.275,
            dragDeltaY = 18f,
            autoSpan = 0.316,
        )
        assertTrue(top.isFinite() && bot.isFinite())
        assertTrue(top > bot)
    }

    @Test
    fun zoomPriceRangeHandlesUltraFlatStablecoinMarket() {
        // autoSpan * 12 (0.00012) < abs(mid) * 0.0005 (0.0005)
        val (top, bot) = ChartViewportMath.zoomPriceRange(
            topPrice = 1.00001,
            bottomPrice = 0.99999,
            dragDeltaY = -25f,
            autoSpan = 0.00001,
        )
        assertTrue(top.isFinite() && bot.isFinite())
        assertTrue(top > bot)
    }

    @Test
    fun zoomPriceRangeHandlesInvertedAndNonFiniteInputs() {
        val (top, bot) = ChartViewportMath.zoomPriceRange(
            topPrice = Double.NaN,
            bottomPrice = 5.0,
            dragDeltaY = Float.POSITIVE_INFINITY,
            autoSpan = 0.0,
        )
        assertTrue(top.isFinite() && bot.isFinite())
        assertTrue(top > bot)

        val (invTop, invBot) = ChartViewportMath.zoomPriceRange(
            topPrice = 10.0,
            bottomPrice = 20.0,
            dragDeltaY = 0f,
            autoSpan = 10.0,
        )
        assertTrue(invTop > invBot)
        assertEquals(15.0, 0.5 * (invTop + invBot), 1e-9)
    }

    @Test
    fun zoomBarsAroundHandlesTinyPlotWidth() {
        val (w, margin) = ChartViewportMath.zoomBarsAround(
            barWidthPx = 10f,
            rightMarginBars = 4.5f,
            zoomFactor = 1.2f,
            focusX = 20f,
            plotWidthPx = 12f,
            candleCount = 100,
            minBarWidthPx = 4f,
            defaultBarWidthPx = 10f,
            maxBarWidthPx = 40f,
        )
        assertTrue(w.isFinite() && w > 0f)
        assertTrue(margin.isFinite())
    }

    @Test
    fun zoomBarsAroundFitsAll500BarsCleanly() {
        // V2503 main plot width ~891px, default min was 2.dp (~5.25px -> capped at ~169 bars).
        val plotWidth = 891f
        val (w, margin) = ChartViewportMath.zoomBarsAround(
            barWidthPx = 5.25f,
            rightMarginBars = 4.5f,
            zoomFactor = 0.1f,
            focusX = plotWidth * 0.5f,
            plotWidthPx = plotWidth,
            candleCount = 500,
            minBarWidthPx = 1.05f,
            defaultBarWidthPx = 26.25f,
            maxBarWidthPx = 147f,
        )
        val visibleBars = plotWidth / w
        assertTrue("Expected >= 500 visible bars, got $visibleBars (w=$w)", visibleBars >= 500f)
        assertTrue(margin.isFinite())
    }
}

