package app.openchart.android.ui.main

import androidx.compose.ui.geometry.Offset
import app.openchart.android.data.ActivePosition
import app.openchart.android.data.AppTab
import app.openchart.android.data.Candle
import app.openchart.android.data.ChartAnalysis
import app.openchart.android.data.ChartDrawing
import app.openchart.android.data.ChartPattern
import app.openchart.android.data.ChartPoint
import app.openchart.android.data.ChartSeriesMath
import app.openchart.android.data.ChartType
import app.openchart.android.data.ConsensusSignal
import app.openchart.android.data.ConsensusSummary
import app.openchart.android.data.CustomMaType
import app.openchart.android.data.DrawToolType
import app.openchart.android.data.IndicatorBundle
import app.openchart.android.data.IndicatorSettings
import app.openchart.android.data.MagnetMode
import app.openchart.android.data.NotificationPrefs
import app.openchart.android.data.OrderBlockBox
import app.openchart.android.data.OrderBlockSet
import app.openchart.android.data.PriceAlert
import app.openchart.android.data.PriceAlertEvaluator
import app.openchart.android.data.PriceScaleMode
import app.openchart.android.data.PriceScaleTransform
import app.openchart.android.data.RsiMultiResult
import app.openchart.android.data.SignalAlertType
import app.openchart.android.data.SignalNotificationEvaluator
import app.openchart.android.data.SymbolMeta
import app.openchart.android.data.TabBackStack
import app.openchart.android.data.WatchlistEntry
import app.openchart.android.data.WatchlistQuote
import app.openchart.android.data.WatchlistSort
import app.openchart.android.data.WatchlistSorter
import app.openchart.android.ui.chart.ChartViewportMath
import app.openchart.android.ui.chart.DrawingGeometry
import app.openchart.android.ui.chart.DrawingHit
import app.openchart.android.ui.chart.DrawingMath
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.chart.PositionStatus
import app.openchart.android.ui.components.TickerLogoCache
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
        assertEquals("45,746.80", Formatters.formatPrice(45746.8))
        assertEquals("-1,234.50", Formatters.formatPrice(-1234.5))
        assertEquals("0.0001234", Formatters.formatPrice(0.0001234))
        assertEquals("01:02:03", Formatters.formatCountdown(3_723_000L, 0L))
        assertNull(Formatters.formatCountdown(1000L, 2000L))
    }

    @Test
    fun tabBackStack_handlesNestedTabsRevisitsAndMarketJump() {
        // Root chart exits on back
        assertNull(TabBackStack.popBack(AppTab.CHART, emptyList()))

        // Chart -> Watchlist -> Explore -> Profile -> Back chain
        var (cur, stack) = TabBackStack.pushTab(AppTab.CHART, emptyList(), AppTab.WATCHLIST)
        assertEquals(AppTab.WATCHLIST, cur)
        assertEquals(listOf(AppTab.CHART), stack)

        TabBackStack.pushTab(cur, stack, AppTab.EXPLORE).let { cur = it.first; stack = it.second }
        assertEquals(AppTab.EXPLORE, cur)
        assertEquals(listOf(AppTab.CHART, AppTab.WATCHLIST), stack)

        TabBackStack.pushTab(cur, stack, AppTab.PROFILE).let { cur = it.first; stack = it.second }
        assertEquals(AppTab.PROFILE, cur)
        assertEquals(listOf(AppTab.CHART, AppTab.WATCHLIST, AppTab.EXPLORE), stack)

        // Revisiting an earlier tab slices the stack back cleanly (no duplicate cycle)
        TabBackStack.pushTab(cur, stack, AppTab.WATCHLIST).let { cur = it.first; stack = it.second }
        assertEquals(AppTab.WATCHLIST, cur)
        assertEquals(listOf(AppTab.CHART), stack)

        // Re-push Explore -> Profile, then pop all the way to root Chart -> null
        TabBackStack.pushTab(cur, stack, AppTab.EXPLORE).let { cur = it.first; stack = it.second }
        TabBackStack.pushTab(cur, stack, AppTab.PROFILE).let { cur = it.first; stack = it.second }
        TabBackStack.popBack(cur, stack)!!.let { cur = it.first; stack = it.second }
        assertEquals(AppTab.EXPLORE, cur)
        TabBackStack.popBack(cur, stack)!!.let { cur = it.first; stack = it.second }
        assertEquals(AppTab.WATCHLIST, cur)
        TabBackStack.popBack(cur, stack)!!.let { cur = it.first; stack = it.second }
        assertEquals(AppTab.CHART, cur)
        assertNull(TabBackStack.popBack(cur, stack))

        // Selecting a market from Watchlist opens Chart with Watchlist on back stack
        TabBackStack.navigateToMarket(AppTab.WATCHLIST, listOf(AppTab.CHART)).let { cur = it.first; stack = it.second }
        assertEquals(AppTab.CHART, cur)
        assertEquals(listOf(AppTab.WATCHLIST), stack)
        TabBackStack.popBack(cur, stack)!!.let { cur = it.first; stack = it.second }
        assertEquals(AppTab.WATCHLIST, cur)
        assertEquals(emptyList<AppTab>(), stack)
        // Popping from Watchlist with empty stack falls back to root Chart
        TabBackStack.popBack(cur, stack)!!.let { cur = it.first; stack = it.second }
        assertEquals(AppTab.CHART, cur)
        assertNull(TabBackStack.popBack(cur, stack))
    }

    @Test
    fun candleAndDefaultIndicatorSettingsAreConsistent() {
        val up = Candle(0L, 1000L, 10.0, 12.0, 9.5, 11.5, 500.0)
        assertTrue(up.isUp)
        val defaults = IndicatorSettings()
        assertTrue(defaults.showOrderBlocks)
        assertTrue(defaults.showRsiMulti)
        assertTrue(!defaults.showConsensusSignals) // optional: top-bar dot only appears when enabled
        assertTrue(defaults.showPatterns)
        assertEquals(0.25f, defaults.style.rsiHeightFraction, 0.001f)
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

    @Test
    fun heikinAshi_computesSmoothedOhlc() {
        val raw = listOf(
            Candle(0L, 1000L, 10.0, 14.0, 9.0, 12.0, 100.0),
            Candle(1000L, 2000L, 12.0, 18.0, 11.0, 16.0, 120.0),
        )
        val ha = ChartSeriesMath.computeHeikinAshi(raw)
        assertEquals(2, ha.size)
        // Bar 0: haOpen = (10+12)/2 = 11, haClose = (10+14+9+12)/4 = 11.25
        assertEquals(11.0, ha[0].open, 0.0001)
        assertEquals(11.25, ha[0].close, 0.0001)
        assertEquals(14.0, ha[0].high, 0.0001)
        assertEquals(9.0, ha[0].low, 0.0001)
        // Bar 1: haOpen = (11+11.25)/2 = 11.125, haClose = (12+18+11+16)/4 = 14.25
        assertEquals(11.125, ha[1].open, 0.0001)
        assertEquals(14.25, ha[1].close, 0.0001)
        assertEquals(18.0, ha[1].high, 0.0001)
        assertEquals(11.0, ha[1].low, 0.0001)
        assertEquals(ChartType.CANDLES, IndicatorSettings().chartType)
    }

    @Test
    fun priceAlertEvaluator_triggersOnceForAboveAndBelow() {
        val alerts = listOf(
            PriceAlert("a1", "BINANCE", "BTCUSDT", targetPrice = 50000.0, above = true),
            PriceAlert("a2", "BINANCE", "ETHUSDT", targetPrice = 2000.0, above = false),
            PriceAlert("a3", "BINANCE", "SOLUSDT", targetPrice = 150.0, above = true),
        )
        val (updated, fired) = PriceAlertEvaluator.evaluate(
            alerts = alerts,
            pricesByKey = mapOf(
                "BINANCE:BTCUSDT" to 50100.0,
                "BINANCE:ETHUSDT" to 1995.0,
                "BINANCE:SOLUSDT" to 140.0,
            ),
            nowMs = 999L,
        )
        assertEquals(listOf("a1", "a2"), fired.map { it.id })
        assertTrue(updated[0].triggered && updated[0].triggeredAtMs == 999L)
        assertTrue(updated[1].triggered && updated[1].triggeredAtMs == 999L)
        assertTrue(!updated[2].triggered)

        // Second evaluation does not re-fire already triggered alerts
        val (_, firedAgain) = PriceAlertEvaluator.evaluate(
            alerts = updated,
            pricesByKey = mapOf("BINANCE:BTCUSDT" to 51000.0, "BINANCE:ETHUSDT" to 1900.0),
            nowMs = 1000L,
        )
        assertTrue(firedAgain.isEmpty())
    }

    @Test
    fun watchlistSorter_ordersCustomSymbolPriceAndChange() {
        val items = listOf(
            WatchlistEntry("YAHOO", "Yahoo", "^GSPC", "^GSPC"),
            WatchlistEntry("BINANCE", "Binance", "BTCUSDT", "BTCUSDT"),
            WatchlistEntry("BINANCE", "Binance", "AVAXUSDT", "AVAXUSDT"),
        )
        val quotes = mapOf(
            "YAHOO:^GSPC" to WatchlistQuote("YAHOO", "^GSPC", 5200.0, 5150.0, 50.0, 0.97, 2, false, false),
            "BINANCE:BTCUSDT" to WatchlistQuote("BINANCE", "BTCUSDT", 45000.0, 44000.0, 1000.0, 2.27, 2, false, false),
            "BINANCE:AVAXUSDT" to WatchlistQuote("BINANCE", "AVAXUSDT", 6.0, 6.5, -0.5, -7.69, 3, false, false),
        )
        assertEquals(listOf("^GSPC", "BTCUSDT", "AVAXUSDT"), WatchlistSorter.sort(items, quotes, WatchlistSort.CUSTOM).map { it.symbol })
        assertEquals(listOf("AVAXUSDT", "BTCUSDT", "^GSPC"), WatchlistSorter.sort(items, quotes, WatchlistSort.SYMBOL).map { it.symbol })
        assertEquals(listOf("BTCUSDT", "^GSPC", "AVAXUSDT"), WatchlistSorter.sort(items, quotes, WatchlistSort.PRICE).map { it.symbol })
        assertEquals(listOf("BTCUSDT", "^GSPC", "AVAXUSDT"), WatchlistSorter.sort(items, quotes, WatchlistSort.CHANGE_PCT).map { it.symbol })
    }

    @Test
    fun tickerLogoCache_resolvesCryptoAndStockUrlsSafely() {
        assertEquals("BTC", TickerLogoCache.extractCryptoBase("BTCUSDT.P"))
        assertEquals("AVAX", TickerLogoCache.extractCryptoBase("AVAXUSDT"))
        assertEquals("PEPE", TickerLogoCache.extractCryptoBase("1000PEPEUSDT.P"))
        assertTrue(TickerLogoCache.candidateUrls("BINANCE", "SOLUSDT.P").first().endsWith("/sol.png"))
        assertTrue(TickerLogoCache.candidateUrls("YAHOO", "AAPL").first().endsWith("/AAPL.png"))
        assertTrue(TickerLogoCache.candidateUrls("YAHOO", "^GSPC").isEmpty())
        assertTrue(TickerLogoCache.candidateUrls("CRYPTOCAP", "TOTAL").isEmpty())
    }

    @Test
    fun priceScaleTransform_formatsPercentAndIndexed100() {
        assertEquals("+10.0%", PriceScaleTransform.formatTick(110.0, 100.0, PriceScaleMode.PERCENT) { "$it" })
        assertEquals("-5.0%", PriceScaleTransform.formatTick(95.0, 100.0, PriceScaleMode.PERCENT) { "$it" })
        assertEquals("110.0", PriceScaleTransform.formatTick(110.0, 100.0, PriceScaleMode.INDEXED_100) { "$it" })
        assertEquals("95.0", PriceScaleTransform.formatTick(95.0, 100.0, PriceScaleMode.INDEXED_100) { "$it" })
        assertEquals("110.00", PriceScaleTransform.formatTick(110.0, 100.0, PriceScaleMode.REGULAR) { Formatters.formatPrice(it) })
        assertEquals(PriceScaleMode.LOG, IndicatorSettings(logarithmic = true).effectiveScaleMode)
    }

    @Test
    fun formatters_handlesNonFiniteAndZeroEdgeCases() {
        assertEquals("-", Formatters.formatPrice(Double.NaN))
        assertEquals("-", Formatters.formatPrice(Double.POSITIVE_INFINITY))
        assertEquals("0.00", Formatters.formatPrice(-0.0))
        assertEquals("0", Formatters.formatVolume(0.0))
        assertEquals("0", Formatters.formatVolume(Double.NaN))
        assertEquals("0.00%", Formatters.formatChangePct(0.0, 10.0))
        assertEquals("+10.00%", Formatters.formatChangePct(100.0, 110.0))
        assertEquals("-10.00%", Formatters.formatChangePct(100.0, 90.0))
    }

    @Test
    fun priceAlertEvaluator_ignoresNonFinitePrices() {
        val alerts = listOf(PriceAlert("a1", "BINANCE", "BTCUSDT", targetPrice = 50000.0, above = true))
        val (updated, fired) = PriceAlertEvaluator.evaluate(
            alerts = alerts,
            pricesByKey = mapOf("BINANCE:BTCUSDT" to Double.NaN),
            nowMs = 123L,
        )
        assertTrue(fired.isEmpty())
        assertTrue(!updated[0].triggered)
    }

    @Test
    fun watchlistSorter_placesMissingQuotesLast() {
        val items = listOf(
            WatchlistEntry("BINANCE", "Binance", "NOQUOTE", "NOQUOTE"),
            WatchlistEntry("BINANCE", "Binance", "ETHUSDT", "ETHUSDT"),
        )
        val quotes = mapOf(
            "BINANCE:ETHUSDT" to WatchlistQuote("BINANCE", "ETHUSDT", 2000.0, 1950.0, 50.0, 2.56, 2, false, false),
        )
        assertEquals(listOf("ETHUSDT", "NOQUOTE"), WatchlistSorter.sort(items, quotes, WatchlistSort.PRICE).map { it.symbol })
        assertEquals(listOf("ETHUSDT", "NOQUOTE"), WatchlistSorter.sort(items, quotes, WatchlistSort.CHANGE_PCT).map { it.symbol })
    }

    private fun sampleAnalysis(
        candles: List<Candle>,
        signals: List<ConsensusSignal> = emptyList(),
        rsiMean: List<Double?> = List(candles.size) { 50.0 },
        bullObs: List<OrderBlockBox> = emptyList(),
        patterns: List<ChartPattern> = emptyList(),
    ): ChartAnalysis {
        val meta = SymbolMeta(
            sourceSlug = "BINANCE",
            sourceName = "Binance",
            symbol = "BTCUSDT.P",
            shortName = "BTCUSDT.P",
            baseAsset = "BTC",
            quoteAsset = "USDT",
            decimals = 2,
            quotedInUnits = false,
            isPrediction = false,
            timeframe = "1h",
            timeframeMs = 3_600_000L,
            streamsLive = true,
        )
        return ChartAnalysis(
            meta = meta,
            candles = candles,
            indicators = IndicatorBundle(
                ema20 = List(candles.size) { null },
                ema50 = List(candles.size) { null },
                ema200 = List(candles.size) { null },
                supertrend = emptyList(),
                orderBlocks = OrderBlockSet(5, 3, 3, "Wick", bullObs, emptyList()),
                rsiMulti = RsiMultiResult(
                    length = 21,
                    steps = 7,
                    overbought = 80.0,
                    oversold = 20.0,
                    mean = rsiMean,
                    fast = rsiMean,
                    currentMean = rsiMean.lastOrNull() ?: 50.0,
                    currentFast = rsiMean.lastOrNull() ?: 50.0,
                    overboughtPct = 0.0,
                    oversoldPct = 0.0,
                    obBars = emptySet(),
                    osBars = emptySet(),
                ),
                patterns = patterns,
                consensus = ConsensusSummary(
                    verdict = "NEUTRAL",
                    buyVotes = 0,
                    sellVotes = 0,
                    activeCount = 16,
                    winRatePct = null,
                    closedTrades = 0,
                    position = ActivePosition("FLAT", 0.0, 0.0, 0.0),
                    cells = emptyList(),
                    signals = signals,
                ),
            ),
            mode = "streaming",
        )
    }

    @Test
    fun signalEvaluator_defaultsOptInAndIgnoresFormingBar() {
        val defaults = NotificationPrefs()
        assertTrue(!defaults.anySignalEnabled)
        assertTrue(!defaults.backgroundChecksEnabled)

        val tf = 3_600_000L
        val candles = List(4) { i ->
            Candle(1_000L + i * tf, 1_000L + (i + 1) * tf, 100.0, 105.0, 95.0, 102.0, 10.0)
        }
        // Signal strictly on forming bar (lastIndex == 3) MUST be ignored.
        val formingSig = ConsensusSignal(
            index = 3, label = "STRONG BUY", bullish = true, strong = true,
            price = 102.0, buyVotes = 12, sellVotes = 1, activeCount = 16, stopLoss = 95.0, takeProfit = 115.0,
        )
        val res = SignalNotificationEvaluator.evaluate(
            analysis = sampleAnalysis(candles, signals = listOf(formingSig)),
            prefs = NotificationPrefs(enableBuySignals = true, enableSellSignals = true),
            isFlagged = true,
            dedupState = emptyMap(),
            nowMs = 10_000L,
        )
        assertTrue(res.events.isEmpty())
    }

    @Test
    fun signalEvaluator_emitsClosedBarSignalsAndRespectsFlaggedOnly() {
        val tf = 3_600_000L
        val candles = listOf(
            Candle(0L, tf, 100.0, 102.0, 98.0, 100.0, 10.0),
            Candle(tf, 2 * tf, 100.0, 103.0, 99.0, 101.0, 10.0),
            Candle(2 * tf, 3 * tf, 101.0, 106.0, 99.5, 105.0, 10.0), // closedIdx = 2
            Candle(3 * tf, 4 * tf, 105.0, 107.0, 104.0, 106.0, 5.0), // formingIdx = 3
        )
        val buySig = ConsensusSignal(
            index = 2, label = "BUY", bullish = true, strong = false,
            price = 105.0, buyVotes = 10, sellVotes = 2, activeCount = 16, stopLoss = 98.0, takeProfit = 115.0,
        )
        val ob = OrderBlockBox(bullish = true, startIdx = 0, endIdx = 2, top = 100.5, bottom = 98.0, avg = 99.25, mitigated = false, volume = 10.0)
        val pat = ChartPattern(name = "Falling Wedge", bias = "bullish", anchorIdx = 1, anchorPrice = 101.0, segments = emptyList(), confirmed = true)
        val analysis = sampleAnalysis(
            candles = candles,
            signals = listOf(buySig),
            rsiMean = listOf(50.0, 78.0, 82.5, 83.0), // crossed above 80 at closedIdx = 2
            bullObs = listOf(ob),
            patterns = listOf(pat),
        )
        val allOn = NotificationPrefs(
            enableBuySignals = true,
            enableSellSignals = true,
            enableRsiExtreme = true,
            enableOrderBlockTap = true,
            enablePatternBreakout = true,
            flaggedOnly = true,
            cooldownMinutes = 60,
        )

        // Suppressed when unflagged
        assertTrue(SignalNotificationEvaluator.evaluate(analysis, allOn, isFlagged = false, emptyMap(), 100_000L).events.isEmpty())

        // Emits all 4 confirmed events when flagged
        val first = SignalNotificationEvaluator.evaluate(analysis, allOn, isFlagged = true, emptyMap(), 100_000L)
        assertEquals(
            setOf(
                SignalAlertType.CONSENSUS_BUY,
                SignalAlertType.RSI_OVERBOUGHT,
                SignalAlertType.ORDER_BLOCK_TAP,
                SignalAlertType.PATTERN_BREAKOUT,
            ),
            first.events.map { it.type }.toSet(),
        )

        // Re-evaluating same closed bar emits nothing (dedup)
        val second = SignalNotificationEvaluator.evaluate(analysis, allOn, isFlagged = true, first.updatedDedup, 120_000L)
        assertTrue(second.events.isEmpty())

        // Prepending an older candle shifts indices, but openTime-anchored pattern dedup still prevents re-fire!
        val shiftedCandles = listOf(Candle(-tf, 0L, 99.0, 100.0, 98.0, 100.0, 8.0)) + candles
        val shiftedPat = pat.copy(anchorIdx = 2)
        val shiftedAnalysis = sampleAnalysis(
            candles = shiftedCandles,
            patterns = listOf(shiftedPat),
        )
        val afterShift = SignalNotificationEvaluator.evaluate(
            analysis = shiftedAnalysis,
            prefs = NotificationPrefs(enablePatternBreakout = true, cooldownMinutes = 0),
            isFlagged = true,
            dedupState = first.updatedDedup,
            nowMs = 200_000L,
        )
        assertTrue(afterShift.events.isEmpty())
    }

    @Test
    fun signalEvaluator_honorsCooldownAndAllowsAfterExpiry() {
        val tf = 3_600_000L
        val candlesA = List(4) { i ->
            Candle(i * tf, (i + 1) * tf, 100.0, 102.0, 98.0, 100.0, 10.0)
        }
        val rsiOversold = listOf(35.0, 22.0, 18.0, 19.0)
        val prefs = NotificationPrefs(enableRsiExtreme = true, cooldownMinutes = 60)

        val r1 = SignalNotificationEvaluator.evaluate(sampleAnalysis(candlesA, rsiMean = rsiOversold), prefs, true, emptyMap(), 1_000_000L)
        assertEquals(listOf(SignalAlertType.RSI_OVERSOLD), r1.events.map { it.type })

        // New closed bar 30 minutes later: blocked by 60-min cooldown
        val candlesB = List(4) { i ->
            Candle((i + 10) * tf, (i + 11) * tf, 100.0, 102.0, 98.0, 100.0, 10.0)
        }
        val r2 = SignalNotificationEvaluator.evaluate(sampleAnalysis(candlesB, rsiMean = rsiOversold), prefs, true, r1.updatedDedup, 1_000_000L + 30 * 60_000L)
        assertTrue(r2.events.isEmpty())

        // Same new bar 61 minutes later: allowed
        val r3 = SignalNotificationEvaluator.evaluate(sampleAnalysis(candlesB, rsiMean = rsiOversold), prefs, true, r1.updatedDedup, 1_000_000L + 61 * 60_000L)
        assertEquals(listOf(SignalAlertType.RSI_OVERSOLD), r3.events.map { it.type })
    }

    @Test
    fun indicatorV3Models_preserveDefaultsForLegacyPayloads() {
        val ob = OrderBlockBox(bullish = true, startIdx = 0, endIdx = 2, top = 10.0, bottom = 9.0, avg = 9.5, mitigated = false, volume = 100.0)
        assertEquals(0, ob.touches)
        assertEquals(1.0, ob.strength, 0.001)

        val rsi = RsiMultiResult(
            length = 21, steps = 7, overbought = 80.0, oversold = 20.0,
            mean = emptyList(), fast = emptyList(),
            currentMean = 50.0, currentFast = 50.0,
            overboughtPct = 0.0, oversoldPct = 0.0,
            obBars = emptySet(), osBars = emptySet(),
        )
        assertTrue(rsi.divergences.isEmpty())

        val defaults = IndicatorSettings()
        assertTrue(!defaults.params.showMitigatedObs)
        assertEquals("balanced", defaults.params.consensusMode)
        assertTrue(!defaults.showBollinger)
        assertTrue(!defaults.showVwap)
        assertTrue(!defaults.showMacd)
        assertTrue(!defaults.showIchimoku)
        assertTrue(!defaults.showKeltner)
        assertTrue(!defaults.showDonchian)
        assertTrue(!defaults.showStochRsi)
        assertTrue(!defaults.showAtr)
        assertTrue(!defaults.showObv)
        assertTrue(defaults.customMas.isEmpty())
        assertTrue(defaults.favoriteIndicators.isEmpty())

        val closes = listOf(10.0, 12.0, 14.0, 16.0, 18.0)
        val sma3 = ChartSeriesMath.computeMa(closes, CustomMaType.SMA, 3)
        assertNull(sma3[1])
        assertEquals(12.0, sma3[2]!!, 1e-9)
        assertEquals(16.0, sma3[4]!!, 1e-9)
        val ema3 = ChartSeriesMath.computeMa(closes, CustomMaType.EMA, 3)
        assertEquals(12.0, ema3[2]!!, 1e-9)
        assertEquals(14.0, ema3[3]!!, 1e-9)
        val wma3 = ChartSeriesMath.computeMa(closes, CustomMaType.WMA, 3)
        assertEquals((10.0 * 1 + 12.0 * 2 + 14.0 * 3) / 6.0, wma3[2]!!, 1e-9)

        val bundle = IndicatorBundle(
            ema20 = emptyList(),
            ema50 = emptyList(),
            ema200 = emptyList(),
            supertrend = emptyList(),
            orderBlocks = OrderBlockSet(5, 3, 3, "wick", emptyList(), emptyList()),
            rsiMulti = rsi,
            patterns = emptyList(),
            consensus = ConsensusSummary("NEUTRAL", "Balanced", 0, 0, 0, null, 0, ActivePosition("FLAT", 0.0, 0.0, 0.0), emptyList(), emptyList()),
        )
        assertTrue(bundle.bollinger.upper.isEmpty())
        assertTrue(bundle.vwap.isEmpty())
        assertTrue(bundle.macd.macd.isEmpty())
    }
}
