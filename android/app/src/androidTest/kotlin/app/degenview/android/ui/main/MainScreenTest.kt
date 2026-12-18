package app.degenview.android.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import app.degenview.android.data.ActivePosition
import app.degenview.android.data.Candle
import app.degenview.android.data.ChartAnalysis
import app.degenview.android.data.ChartDrawing
import app.degenview.android.data.ChartPoint
import app.degenview.android.data.ConsensusCell
import app.degenview.android.data.ConsensusSummary
import app.degenview.android.data.DrawToolType
import app.degenview.android.data.DrawingPreferences
import app.degenview.android.data.IndicatorBundle
import app.degenview.android.data.IndicatorSettings
import app.degenview.android.data.OrderBlockSet
import app.degenview.android.data.RsiMultiResult
import app.degenview.android.data.SymbolMeta
import app.degenview.android.ui.chart.ChartCanvas
import app.degenview.android.ui.theme.DegenViewTheme
import org.junit.Rule
import org.junit.Test

class MainScreenTest {
    @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun chartCanvas_displaysConsensusHud() {
        val candles = listOf(
            Candle(1_700_000_000_000L, 1_700_003_599_999L, 100.0, 105.0, 99.0, 104.0, 1200.0),
            Candle(1_700_003_600_000L, 1_700_007_199_999L, 104.0, 108.0, 103.0, 107.0, 1400.0),
        )
        val analysis = ChartAnalysis(
            meta = SymbolMeta(
                sourceSlug = "BINANCE",
                sourceName = "Binance",
                symbol = "BTCUSDT",
                shortName = "BTC",
                baseAsset = "BTC",
                quoteAsset = "USDT",
                decimals = 2,
                quotedInUnits = false,
                isPrediction = false,
                timeframe = "1h",
                timeframeMs = 3_600_000L,
                streamsLive = true,
            ),
            candles = candles,
            indicators = IndicatorBundle(
                ema20 = listOf(null, null),
                ema50 = listOf(null, null),
                ema200 = listOf(null, null),
                supertrend = emptyList(),
                orderBlocks = OrderBlockSet(5, 3, 3, "Wick", emptyList(), emptyList()),
                rsiMulti = RsiMultiResult(21, 7, 80.0, 20.0, listOf(50.0, 54.0), listOf(52.0, 58.0), 54.0, 58.0, 0.0, 0.0, emptySet(), emptySet()),
                patterns = emptyList(),
                consensus = ConsensusSummary(
                    verdict = "BUY",
                    buyVotes = 10,
                    sellVotes = 2,
                    activeCount = 16,
                    winRatePct = 62.5,
                    closedTrades = 8,
                    position = ActivePosition("LONG", 107.0, 103.0, 115.0),
                    cells = listOf(ConsensusCell("EMA20/50", "Trend", 1, "Up")),
                    signals = emptyList(),
                ),
            ),
            mode = "streaming",
        )
        val sampleDrawings = listOf(
            ChartDrawing(
                id = "ray-1",
                tool = DrawToolType.HORIZONTAL_RAY,
                points = listOf(ChartPoint(1_700_000_000_000L, 104.0)),
                labelText = "Support",
            ),
            ChartDrawing(
                id = "pos-1",
                tool = DrawToolType.LONG_POSITION,
                points = listOf(
                    ChartPoint(1_700_000_000_000L, 103.5),
                    ChartPoint(1_700_003_600_000L, 108.0),
                    ChartPoint(1_700_003_600_000L, 101.0),
                ),
            ),
        )
        composeTestRule.setContent {
            DegenViewTheme {
                ChartCanvas(
                    analysis = analysis,
                    settings = IndicatorSettings(),
                    drawings = sampleDrawings,
                    selectedDrawingId = "pos-1",
                    activeTool = DrawToolType.NONE,
                    activeDrawColor = 0xFFE8ECF2L,
                    drawingPrefs = DrawingPreferences(),
                    pendingPoints = emptyList(),
                    crosshairLocked = false,
                    onToggleLegendCollapse = {},
                    onCrosshairToggle = {},
                    onOpenConsensus = {},
                )
            }
        }
        composeTestRule.onNodeWithText("16-Ind: BUY (10B/2S)").assertExists()
    }
}
