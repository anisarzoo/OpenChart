package app.degenview.android.ui.main

import androidx.compose.ui.geometry.Offset
import app.degenview.android.data.Candle
import app.degenview.android.data.ChartDrawing
import app.degenview.android.data.ChartPoint
import app.degenview.android.data.DrawToolType
import app.degenview.android.data.IndicatorSettings
import app.degenview.android.data.MagnetMode
import app.degenview.android.data.SymbolMeta
import app.degenview.android.ui.chart.ChartViewportMath
import app.degenview.android.ui.chart.DrawingGeometry
import app.degenview.android.ui.chart.DrawingHit
import app.degenview.android.ui.chart.DrawingMath
import app.degenview.android.ui.chart.Formatters
import app.degenview.android.ui.chart.PositionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainScreenViewModelTest {
    @Test
    fun formatters_respectDecimalsUnitsAndCountdown() {
        val forexMeta = SymbolMeta(
            sourceSlug = "OANDA",
            sourceName = "Oanda",
            symbol = "EUR_USD",
            shortName = "EUR/USD",
            baseAsset = "EUR",
            quoteAsset = "USD",
            decimals = 5,
            quotedInUnits = false,
            isPrediction = false,
            timeframe = "4h",
            timeframeMs = 14_400_000L,
            streamsLive = false,
        )
        assertEquals("1.08420", Formatters.formatPrice(1.0842, forexMeta))

        val capMeta = forexMeta.copy(sourceSlug = "CRYPTOCAP", quotedInUnits = true, decimals = null)
        assertEquals("2.45T", Formatters.formatPrice(2.45e12, capMeta))

        assertEquals("45.20M", Formatters.formatVolume(45_200_000.0))
        assertEquals("01:02:03", Formatters.formatCountdown(3_723_000L, 0L))
        assertNull(Formatters.formatCountdown(1000L, 2000L))
    }

    @Test
    fun candleAndDefaultIndicatorSettingsAreConsistent() {
        val up = Candle(0L, 1000L, 10.0, 12.0, 9.5, 11.5, 500.0)
        assertTrue(up.isUp)
        val defaults = IndicatorSettings()
        assertTrue(defaults.showOrderBlocks)
        assertTrue(defaults.showRsiMulti)
        assertTrue(defaults.showConsensusSignals)
        assertTrue(defaults.showPatterns)
    }

    @Test
    fun viewportPanFollowsFingerAndPinchZoomKeepsAnchor() {
        // Dragging finger RIGHT (+60px) pulls older history rightwards (decreases rightMarginBars).
        val afterRightDrag = ChartViewportMath.panHorizontal(
            rightMarginBars = 4.5f,
            panX = 60f,
            barWidthPx = 30f,
            plotWidthPx = 900f,
            candleCount = 300,
        )
        assertEquals(2.5f, afterRightDrag, 0.001f)

        // Pinch zooming in around focal x = 450px preserves the bar index at x = 450px.
        val plotW = 900f
        val count = 300
        val oldW = 30f
        val oldMargin = 4.5f
        val oldLeft = ((count - 1) + oldMargin) - (plotW / oldW)
        val expectedAnchor = (450f / oldW) + oldLeft

        val (newW, newMargin) = ChartViewportMath.zoomBarsAround(
            barWidthPx = oldW,
            rightMarginBars = oldMargin,
            zoomFactor = 1.5f,
            focusX = 450f,
            plotWidthPx = plotW,
            candleCount = count,
            minBarWidthPx = 6f,
            defaultBarWidthPx = 30f,
            maxBarWidthPx = 150f,
        )
        val newLeft = ((count - 1) + newMargin) - (plotW / newW)
        val actualAnchor = (450f / newW) + newLeft
        assertEquals(45f, newW, 0.001f)
        assertEquals(expectedAnchor, actualAnchor, 0.01f)

        // Dragging down on side numbers widens price span (zooms out Y); dragging up narrows it.
        val (wideTop, wideBot) = ChartViewportMath.zoomPriceRange(50000.0, 40000.0, dragDeltaY = 100f, autoSpan = 10000.0)
        assertTrue((wideTop - wideBot) > 10000.0)
        val (tightTop, tightBot) = ChartViewportMath.zoomPriceRange(50000.0, 40000.0, dragDeltaY = -100f, autoSpan = 10000.0)
        assertTrue((tightTop - tightBot) < 10000.0)
    }

    @Test
    fun drawingMath_roundTripsInsideAndBeyondCandles() {
        val tf = 3_600_000L
        val candles = List(5) { i ->
            val t = 1_000_000_000L + i * tf
            Candle(t, t + tf, 100.0 + i, 105.0 + i, 99.0 + i, 102.0 + i, 10.0)
        }
        val insideBar = 2.5f
        val insideMs = DrawingMath.barFloatToTimeMs(insideBar, candles, tf)
        assertEquals(insideBar, DrawingMath.timeToBarFloat(insideMs, candles, tf), 0.001f)

        val futureBar = 6.25f
        val futureMs = DrawingMath.barFloatToTimeMs(futureBar, candles, tf)
        assertEquals(futureBar, DrawingMath.timeToBarFloat(futureMs, candles, tf), 0.001f)

        val pastBar = -1.5f
        val pastMs = DrawingMath.barFloatToTimeMs(pastBar, candles, tf)
        assertEquals(pastBar, DrawingMath.timeToBarFloat(pastMs, candles, tf), 0.001f)
    }

    @Test
    fun drawingGeometry_clipLineSnapPositionAndHitTest() {
        // 1. Liang-Barsky clipping for Ray & Extended Line (including steep angle)
        val rayClip = DrawingGeometry.clipLineToRect(
            p1 = Offset(100f, 100f),
            p2 = Offset(150f, 101f),
            left = 0f,
            top = 0f,
            right = 500f,
            bottom = 400f,
            extendStart = false,
            extendEnd = true,
        )
        assertTrue(rayClip != null)
        assertEquals(100f, rayClip!!.first.x, 0.1f)
        assertEquals(500f, rayClip.second.x, 0.1f)

        val extClip = DrawingGeometry.clipLineToRect(
            p1 = Offset(200f, 100f),
            p2 = Offset(200f, 200f),
            left = 0f,
            top = 0f,
            right = 500f,
            bottom = 400f,
            extendStart = true,
            extendEnd = true,
        )
        assertEquals(0f, extClip!!.first.y, 0.1f)
        assertEquals(400f, extClip.second.y, 0.1f)

        // 2. Magnet snapping (weak radius vs strong OHLC)
        val tf = 3_600_000L
        val candles = listOf(
            Candle(1_000_000_000L, 1_000_000_000L + tf, 100.0, 120.0, 90.0, 110.0, 10.0),
            Candle(1_000_000_000L + tf, 1_000_000_000L + 2 * tf, 110.0, 130.0, 105.0, 125.0, 12.0),
        )
        val weakFar = DrawingGeometry.snapPoint(
            pointer = Offset(10f, 40f),
            tappedBarFloat = 0.05f,
            rawPoint = ChartPoint(candles[0].openTime, 112.0),
            candles = candles,
            magnetMode = MagnetMode.WEAK,
            barCenterX = { idx -> idx * 100f + 50f },
            priceToY = { p -> (140.0 - p).toFloat() * 5f },
            weakRadiusPx = 15f,
        )
        assertEquals(112.0, weakFar.point.price, 0.001)

        val strongNear = DrawingGeometry.snapPoint(
            pointer = Offset(60f, 98f), // high=120 -> y=(140-120)*5 = 100
            tappedBarFloat = 0.1f,
            rawPoint = ChartPoint(candles[0].openTime, 120.4),
            candles = candles,
            magnetMode = MagnetMode.STRONG,
            barCenterX = { idx -> idx * 100f + 50f },
            priceToY = { p -> (140.0 - p).toFloat() * 5f },
            weakRadiusPx = 15f,
        )
        assertEquals(120.0, strongNear.point.price, 0.001)
        assertEquals(0, strongNear.snappedBarIdx)

        // 3. Long position stats & outcomes (cautious stop on entry bar vs target hit when SL holds)
        val posStoppedOnEntry = ChartDrawing(
            id = "pos-stop",
            tool = DrawToolType.LONG_POSITION,
            points = listOf(
                ChartPoint(candles[0].openTime, 100.0),
                ChartPoint(candles[1].openTime, 128.0),
                ChartPoint(candles[1].openTime, 92.0),
            ),
        )
        val stopStats = DrawingGeometry.computePositionStats(posStoppedOnEntry, candles)!!
        assertEquals(3.5, stopStats.riskRewardRatio!!, 0.01)
        assertEquals(PositionStatus.STOP_HIT, stopStats.status)

        val posTarget = ChartDrawing(
            id = "pos-tp",
            tool = DrawToolType.LONG_POSITION,
            points = listOf(
                ChartPoint(candles[0].openTime, 100.0),
                ChartPoint(candles[1].openTime, 128.0),
                ChartPoint(candles[1].openTime, 88.0), // low=90 never breaches SL=88
            ),
        )
        val tpStats = DrawingGeometry.computePositionStats(posTarget, candles)!!
        assertEquals(PositionStatus.TARGET_HIT, tpStats.status)

        // 4. Handle priority hit-test over body hit-test
        val trend = ChartDrawing(
            id = "trend-1",
            tool = DrawToolType.TREND_LINE,
            points = listOf(ChartPoint(candles[0].openTime, 100.0), ChartPoint(candles[1].openTime, 120.0)),
        )
        val toScreen: (ChartPoint) -> Offset = { pt ->
            val bf = DrawingMath.timeToBarFloat(pt.timeMs, candles, tf)
            Offset(bf * 100f + 50f, (140.0 - pt.price).toFloat() * 5f)
        }
        val hitHandle = DrawingGeometry.hitTest(
            pointer = Offset(52f, 202f), // very close to P0 (50, 200)
            drawings = listOf(trend),
            selectedId = "trend-1",
            toScreen = toScreen,
            plotWidth = 500f,
            mainHeight = 400f,
            priceToY = { p -> (140.0 - p).toFloat() * 5f },
            handleRadiusPx = 28f,
            strokeRadiusPx = 20f,
        )
        assertTrue(hitHandle is DrawingHit.Handle && hitHandle.index == 0)
    }

    @Test
    fun drawingGeometry_simplifiesCollinearStroke() {
        val raw = listOf(
            ChartPoint(1_000L, 10.0),
            ChartPoint(2_000L, 10.0),
            ChartPoint(3_000L, 10.0),
            ChartPoint(4_000L, 50.0),
            ChartPoint(5_000L, 50.0),
        )
        val toScreen: (ChartPoint) -> Offset = { Offset((it.timeMs / 10L).toFloat(), it.price.toFloat()) }
        val simplified = DrawingGeometry.simplifyStroke(raw, toScreen, epsilonPx = 1.5f)
        assertEquals(4, simplified.size) // keeps start, both step corners, and end; drops middle flat point
    }
}
