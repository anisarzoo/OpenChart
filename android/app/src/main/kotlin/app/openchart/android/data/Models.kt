package app.openchart.android.data

import androidx.compose.runtime.Immutable

val DEFAULT_FIB_LEVELS = listOf(0.0, 0.236, 0.382, 0.5, 0.618, 0.786, 1.0)
val EXTENDED_FIB_LEVELS = listOf(0.0, 0.236, 0.382, 0.5, 0.618, 0.786, 1.0, 1.272, 1.618)

val DEFAULT_FAVORITE_TOOLS = listOf(
    DrawToolType.HORIZONTAL_RAY,
    DrawToolType.TREND_LINE,
    DrawToolType.HORIZONTAL_LINE,
    DrawToolType.FIB_RETRACEMENT,
    DrawToolType.LONG_POSITION,
    DrawToolType.SHORT_POSITION,
    DrawToolType.RECTANGLE,
    DrawToolType.PRICE_RANGE,
)

enum class AppTab(val label: String) {
    WATCHLIST("Watchlist"),
    CHART("Chart"),
    EXPLORE("Explore"),
    PROFILE("Profile"),
}

object TabBackStack {
    fun pushTab(current: AppTab, stack: List<AppTab>, target: AppTab): Pair<AppTab, List<AppTab>> {
        if (target == current) return current to stack
        if (target == AppTab.CHART) return AppTab.CHART to emptyList()
        val existingIdx = stack.indexOf(target)
        if (existingIdx >= 0) {
            return target to stack.take(existingIdx)
        }
        val nextStack = (listOf(AppTab.CHART) + stack.filter { it != AppTab.CHART && it != target } +
            if (current != AppTab.CHART) listOf(current) else emptyList()).distinct()
        return target to nextStack
    }

    fun navigateToMarket(current: AppTab, stack: List<AppTab>): Pair<AppTab, List<AppTab>> {
        return if (current == AppTab.CHART) {
            AppTab.CHART to stack
        } else {
            AppTab.CHART to listOf(current)
        }
    }

    fun popBack(current: AppTab, stack: List<AppTab>): Pair<AppTab, List<AppTab>>? {
        if (stack.isNotEmpty()) {
            return stack.last() to stack.dropLast(1)
        }
        return if (current != AppTab.CHART) AppTab.CHART to emptyList() else null
    }
}

enum class DrawCategory(val label: String) {
    TREND("Trend"),
    FIB("Fib & Gann"),
    FORECAST("Forecast"),
    SHAPES("Shapes"),
    ANNOTATIONS("Text & Notes"),
}

enum class MagnetMode(val label: String) {
    OFF("Magnet Off"),
    WEAK("Weak Magnet"),
    STRONG("Strong Magnet"),
}

enum class LinePattern(val label: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    DOTTED("Dotted"),
}

enum class DrawToolType(
    val label: String,
    val requiredPoints: Int,
    val category: DrawCategory?,
    val isTemporary: Boolean = false,
    val isFreehand: Boolean = false,
) {
    NONE("Cursor", 0, null),
    ERASER("Eraser", 0, null),

    // Trend tools
    TREND_LINE("Trendline", 2, DrawCategory.TREND),
    HORIZONTAL_RAY("Horiz Ray", 1, DrawCategory.TREND),
    HORIZONTAL_LINE("Horiz Line", 1, DrawCategory.TREND),
    VERTICAL_LINE("Vertical Line", 1, DrawCategory.TREND),
    CROSS_LINE("Cross Line", 1, DrawCategory.TREND),
    RAY("Ray Line", 2, DrawCategory.TREND),
    EXTENDED_LINE("Extended Line", 2, DrawCategory.TREND),
    INFO_LINE("Info Line", 2, DrawCategory.TREND),
    PARALLEL_CHANNEL("Channel", 3, DrawCategory.TREND),

    // Gann & Fibonacci
    FIB_RETRACEMENT("Fib Retrace", 2, DrawCategory.FIB),
    FIB_EXTENSION("Fib Extension", 3, DrawCategory.FIB),

    // Forecasting & Measurement
    LONG_POSITION("Long Position", 1, DrawCategory.FORECAST),
    SHORT_POSITION("Short Position", 1, DrawCategory.FORECAST),
    PRICE_RANGE("Price Range", 2, DrawCategory.FORECAST),
    DATE_RANGE("Date Range", 2, DrawCategory.FORECAST),
    DATE_PRICE_RANGE("Date & Price", 2, DrawCategory.FORECAST),
    MEASURE("Measure", 2, DrawCategory.FORECAST, isTemporary = true),

    // Shapes & Freehand
    RECTANGLE("Rectangle", 2, DrawCategory.SHAPES),
    CIRCLE("Circle", 2, DrawCategory.SHAPES),
    ELLIPSE("Ellipse", 2, DrawCategory.SHAPES),
    ARROW("Arrow", 2, DrawCategory.SHAPES),
    BRUSH("Brush", 2, DrawCategory.SHAPES, isFreehand = true),
    HIGHLIGHTER("Highlighter", 2, DrawCategory.SHAPES, isFreehand = true),

    // Annotation tools
    TEXT("Text", 1, DrawCategory.ANNOTATIONS),
    CALLOUT("Callout", 2, DrawCategory.ANNOTATIONS),
    PRICE_LABEL("Price Label", 1, DrawCategory.ANNOTATIONS),
    ;

    val supportsText: Boolean
        get() = this == TEXT || this == CALLOUT || this == TREND_LINE || this == HORIZONTAL_LINE || this == HORIZONTAL_RAY || this == RECTANGLE
    val supportsFill: Boolean
        get() = this == RECTANGLE || this == CIRCLE || this == ELLIPSE || this == PARALLEL_CHANNEL || this == FIB_RETRACEMENT || this == FIB_EXTENSION || this == PRICE_RANGE || this == DATE_RANGE || this == DATE_PRICE_RANGE
    val supportsExtend: Boolean
        get() = this == TREND_LINE || this == PARALLEL_CHANNEL || this == RECTANGLE || this == FIB_RETRACEMENT
}

@Immutable
data class ChartPoint(
    val timeMs: Long,
    val price: Double,
)

@Immutable
data class ChartDrawing(
    val id: String,
    val tool: DrawToolType,
    val points: List<ChartPoint>,
    val colorArgb: Long = 0xFFE8ECF2L,
    val lineWidthDp: Float = 2f,
    val linePattern: LinePattern = LinePattern.SOLID,
    val extendLeft: Boolean = false,
    val extendRight: Boolean = false,
    val showFill: Boolean = true,
    val fillAlpha: Float = 0.16f,
    val locked: Boolean = false,
    val visible: Boolean = true,
    val labelText: String = "",
    val fibLevels: List<Double> = DEFAULT_FIB_LEVELS,
)

@Immutable
data class DrawingPreferences(
    val magnetMode: MagnetMode = MagnetMode.OFF,
    val keepDrawing: Boolean = false,
    val hideAllDrawings: Boolean = false,
    val lockAllDrawings: Boolean = false,
    val favorites: List<DrawToolType> = DEFAULT_FAVORITE_TOOLS,
)

@Immutable
data class VenueMeta(
    val slug: String,
    val name: String,
    val category: String,
    val streamsLive: Boolean,
    val supportsTrending: Boolean,
)

@Immutable
data class SearchHit(
    val sourceSlug: String,
    val sourceName: String,
    val symbol: String,
    val fullSymbol: String,
    val base: String?,
    val quote: String?,
    val market: String,
    val etf: Boolean,
    val price: Double?,
)

@Immutable
data class Candle(
    val openTime: Long,
    val closeTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
) {
    val isUp: Boolean get() = close >= open
}

@Immutable
data class SymbolMeta(
    val sourceSlug: String,
    val sourceName: String,
    val symbol: String,
    val shortName: String,
    val baseAsset: String,
    val quoteAsset: String?,
    val decimals: Int?,
    val quotedInUnits: Boolean,
    val isPrediction: Boolean,
    val timeframe: String,
    val timeframeMs: Long,
    val streamsLive: Boolean,
    val supportsSeconds: Boolean = true,
)

@Immutable
data class SupertrendPoint(
    val value: Double?,
    val direction: Int,
)

@Immutable
data class OrderBlockBox(
    val bullish: Boolean,
    val startIdx: Int,
    val endIdx: Int,
    val top: Double,
    val bottom: Double,
    val avg: Double,
    val mitigated: Boolean,
    val volume: Double,
    val touches: Int = 0,
    val strength: Double = 1.0,
)

@Immutable
data class OrderBlockSet(
    val swingLength: Int,
    val bullLimit: Int,
    val bearLimit: Int,
    val mode: String,
    val bullish: List<OrderBlockBox>,
    val bearish: List<OrderBlockBox>,
)

@Immutable
data class RsiDivergence(
    val bullish: Boolean,
    val fromIdx: Int,
    val toIdx: Int,
    val fromPrice: Double,
    val toPrice: Double,
    val fromRsi: Double,
    val toRsi: Double,
)

@Immutable
data class RsiMultiResult(
    val length: Int,
    val steps: Int,
    val overbought: Double,
    val oversold: Double,
    val mean: List<Double?>,
    val fast: List<Double?>,
    val currentMean: Double,
    val currentFast: Double,
    val overboughtPct: Double,
    val oversoldPct: Double,
    val obBars: Set<Int>,
    val osBars: Set<Int>,
    val divergences: List<RsiDivergence> = emptyList(),
)

@Immutable
data class PatternSegment(
    val fromIdx: Int,
    val fromPrice: Double,
    val toIdx: Int,
    val toPrice: Double,
)

@Immutable
data class ChartPattern(
    val name: String,
    val bias: String,
    val anchorIdx: Int,
    val anchorPrice: Double,
    val segments: List<PatternSegment>,
    val confirmed: Boolean,
)

@Immutable
data class ConsensusCell(
    val name: String,
    val category: String,
    val vote: Int,
    val detail: String,
)

@Immutable
data class ConsensusSignal(
    val index: Int,
    val label: String,
    val bullish: Boolean,
    val strong: Boolean,
    val price: Double,
    val buyVotes: Int,
    val sellVotes: Int,
    val activeCount: Int,
    val stopLoss: Double,
    val takeProfit: Double,
)

@Immutable
data class ActivePosition(
    val side: String,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit: Double,
)

@Immutable
data class ConsensusSummary(
    val verdict: String,
    val mode: String = "Balanced",
    val buyVotes: Int,
    val sellVotes: Int,
    val activeCount: Int,
    val winRatePct: Double?,
    val closedTrades: Int,
    val position: ActivePosition,
    val cells: List<ConsensusCell>,
    val signals: List<ConsensusSignal>,
)

@Immutable
data class CompareSeries(
    val sourceSlug: String,
    val symbol: String,
    val closesByTime: Map<Long, Double>,
)

@Immutable
data class BollingerSeries(
    val upper: List<Double?> = emptyList(),
    val basis: List<Double?> = emptyList(),
    val lower: List<Double?> = emptyList(),
)

@Immutable
data class MacdResult(
    val macd: List<Double?> = emptyList(),
    val signal: List<Double?> = emptyList(),
    val histogram: List<Double?> = emptyList(),
    val currentMacd: Double = 0.0,
    val currentSignal: Double = 0.0,
    val currentHist: Double = 0.0,
)

@Immutable
data class IchimokuSeries(
    val tenkan: List<Double?> = emptyList(),
    val kijun: List<Double?> = emptyList(),
    val senkouA: List<Double?> = emptyList(),
    val senkouB: List<Double?> = emptyList(),
    val chikou: List<Double?> = emptyList(),
)

@Immutable
data class StochRsiResult(
    val k: List<Double?> = emptyList(),
    val d: List<Double?> = emptyList(),
    val currentK: Double = 50.0,
    val currentD: Double = 50.0,
)

enum class CustomMaType(val shortLabel: String, val label: String) {
    SMA("SMA", "Simple Moving Average"),
    EMA("EMA", "Exponential Moving Average"),
    WMA("WMA", "Weighted Moving Average"),
}

@Immutable
data class CustomMaConfig(
    val id: String,
    val type: CustomMaType,
    val period: Int,
    val colorArgb: Long,
) {
    val label: String get() = "${type.shortLabel} $period"
}

@Immutable
data class IndicatorBundle(
    val ema20: List<Double?>,
    val ema50: List<Double?>,
    val ema200: List<Double?>,
    val supertrend: List<SupertrendPoint>,
    val orderBlocks: OrderBlockSet,
    val rsiMulti: RsiMultiResult,
    val patterns: List<ChartPattern>,
    val consensus: ConsensusSummary,
    val bollinger: BollingerSeries = BollingerSeries(),
    val vwap: List<Double?> = emptyList(),
    val macd: MacdResult = MacdResult(),
    val ichimoku: IchimokuSeries = IchimokuSeries(),
    val keltner: BollingerSeries = BollingerSeries(),
    val donchian: BollingerSeries = BollingerSeries(),
    val stochRsi: StochRsiResult = StochRsiResult(),
    val atr14: List<Double?> = emptyList(),
    val obv: List<Double?> = emptyList(),
)

@Immutable
data class ChartAnalysis(
    val meta: SymbolMeta,
    val candles: List<Candle>,
    val indicators: IndicatorBundle,
    val mode: String,
)

@Immutable
data class LivePollResult(
    val changed: Boolean,
    val mode: String,
    val status: String,
    val candles: List<Candle>?,
    val indicators: IndicatorBundle?,
    val sourceSlug: String? = null,
    val symbol: String? = null,
    val timeframe: String? = null,
)

@Immutable
data class PriceMark(
    val value: Double,
    val bold: Boolean,
)

@Immutable
data class TimeLabel(
    val index: Int,
    val text: String,
    val bold: Boolean,
)

enum class ChartType(val label: String) {
    CANDLES("Candles"),
    HOLLOW("Hollow"),
    HEIKIN_ASHI("Heikin Ashi"),
    LINE("Line"),
    AREA("Area"),
}

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
}

enum class WatchlistSort(val label: String) {
    CUSTOM("Custom"),
    SYMBOL("A–Z"),
    PRICE("Price"),
    CHANGE_PCT("% Chg"),
}

enum class GridMode(val label: String) {
    BOTH("Both"),
    HORIZONTAL("Horiz"),
    VERTICAL("Vert"),
    NONE("None"),
}

enum class CrosshairStyle(val label: String) {
    DASHED("Dashed"),
    DOTTED("Dotted"),
    SOLID("Solid"),
}

enum class CandlePalette(
    val label: String,
    val upArgb: Long,
    val downArgb: Long,
) {
    CLASSIC("Classic", 0xFF089981L, 0xFFF23645L),
    NEON("Teal/Coral", 0xFF00B894L, 0xFFFF4D6DL),
    AMBER_VIOLET("Amber/Violet", 0xFFF59E0BL, 0xFF8B5CF6L),
    MONOCHROME("Mono", 0xFFD1D5DBL, 0xFF6B7280L),
}

enum class CanvasBgPreset(val label: String, val argb: Long?) {
    THEME("Theme", null),
    OLED("OLED Black", 0xFF000000L),
    MIDNIGHT("Midnight", 0xFF0B0E14L),
    SLATE("Slate", 0xFF161A25L),
    PAPER("Warm Paper", 0xFFFAF8F3L),
}

enum class PriceScaleMode(val label: String, val shortLabel: String) {
    REGULAR("Regular", "Reg"),
    LOG("Logarithmic", "Log"),
    PERCENT("Percent", "%"),
    INDEXED_100("Indexed 100", "100"),
}

@Immutable
data class IndicatorParams(
    val obSwingLength: Int = 5,
    val obBullLimit: Int = 3,
    val obBearLimit: Int = 3,
    val obUseBody: Boolean = false,
    val rsiLength: Int = 21,
    val rsiSteps: Int = 7,
    val rsiOverbought: Double = 80.0,
    val rsiOversold: Double = 20.0,
    val emaFast: Int = 20,
    val emaMid: Int = 50,
    val emaSlow: Int = 200,
    val supertrendPeriod: Int = 10,
    val supertrendMult: Double = 3.0,
    val showMitigatedObs: Boolean = false,
    val consensusMode: String = "balanced",
)

@Immutable
data class DrawingStylePreset(
    val colorArgb: Long,
    val lineWidthDp: Float,
    val linePattern: LinePattern,
)

@Immutable
data class OlderBarsResult(
    val addedCount: Int,
    val hasMore: Boolean,
    val candles: List<Candle>,
    val indicators: IndicatorBundle,
)

@Immutable
data class ChartStyleConfig(
    val gridMode: GridMode = GridMode.BOTH,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.DASHED,
    val candlePalette: CandlePalette = CandlePalette.CLASSIC,
    val canvasBg: CanvasBgPreset = CanvasBgPreset.THEME,
    val showCountdown: Boolean = true,
    val showOhlcv: Boolean = true,
    val showWatermark: Boolean = true,
    val rsiHeightFraction: Float = 0.25f,
    val rsiCollapsed: Boolean = false,
    val rsiMaximized: Boolean = false,
    val volumeOpacity: Float = 0.22f,
    val obFillOpacity: Float = 0.20f,
    val ema20ColorArgb: Long = 0xFFF59E0BL,
    val ema50ColorArgb: Long = 0xFFA78BFAL,
    val ema200ColorArgb: Long = 0xFFE2E8F0L,
    val rsiColorArgb: Long = 0xFF9C6ADEL,
    val scaleMode: PriceScaleMode = PriceScaleMode.REGULAR,
)

@Immutable
data class IndicatorSettings(
    val showOrderBlocks: Boolean = true,
    val showRsiMulti: Boolean = true,
    val showConsensusSignals: Boolean = false,
    val showPatterns: Boolean = true,
    val showEmas: Boolean = false,
    val showSupertrend: Boolean = false,
    val showVolume: Boolean = true,
    val showBollinger: Boolean = false,
    val showVwap: Boolean = false,
    val showMacd: Boolean = false,
    val showIchimoku: Boolean = false,
    val showKeltner: Boolean = false,
    val showDonchian: Boolean = false,
    val showStochRsi: Boolean = false,
    val showAtr: Boolean = false,
    val showObv: Boolean = false,
    val customMas: List<CustomMaConfig> = emptyList(),
    val favoriteIndicators: Set<String> = emptySet(),
    val logarithmic: Boolean = false,
    val collapseChartLegend: Boolean = false,
    val chartType: ChartType = ChartType.CANDLES,
    val style: ChartStyleConfig = ChartStyleConfig(),
    val params: IndicatorParams = IndicatorParams(),
) {
    val effectiveScaleMode: PriceScaleMode
        get() = if (logarithmic && style.scaleMode == PriceScaleMode.REGULAR) PriceScaleMode.LOG else style.scaleMode
}

object PriceScaleTransform {
    fun displayValue(rawPrice: Double, refPrice: Double, mode: PriceScaleMode): Double = when (mode) {
        PriceScaleMode.REGULAR, PriceScaleMode.LOG -> rawPrice
        PriceScaleMode.PERCENT -> if (refPrice != 0.0 && refPrice.isFinite()) ((rawPrice - refPrice) / refPrice) * 100.0 else 0.0
        PriceScaleMode.INDEXED_100 -> if (refPrice != 0.0 && refPrice.isFinite()) (rawPrice / refPrice) * 100.0 else 100.0
    }

    fun formatTick(rawPrice: Double, refPrice: Double, mode: PriceScaleMode, formatRegular: (Double) -> String): String = when (mode) {
        PriceScaleMode.REGULAR, PriceScaleMode.LOG -> formatRegular(rawPrice)
        PriceScaleMode.PERCENT -> {
            val pct = displayValue(rawPrice, refPrice, mode)
            val sign = if (pct > 0.0) "+" else ""
            String.format(java.util.Locale.US, "%s%.1f%%", sign, pct)
        }
        PriceScaleMode.INDEXED_100 -> String.format(java.util.Locale.US, "%.1f", displayValue(rawPrice, refPrice, mode))
    }
}

@Immutable
data class PriceAlert(
    val id: String,
    val sourceSlug: String,
    val symbol: String,
    val targetPrice: Double,
    val above: Boolean,
    val triggered: Boolean = false,
    val triggeredAtMs: Long? = null,
    val createdAtMs: Long = 0L,
) {
    val marketKey: String get() = "$sourceSlug:${symbol.uppercase()}"
}

enum class SignalAlertType(val label: String) {
    PRICE("Price Alert"),
    CONSENSUS_BUY("Buy Signal"),
    CONSENSUS_SELL("Sell Signal"),
    RSI_OVERBOUGHT("RSI Overbought"),
    RSI_OVERSOLD("RSI Oversold"),
    ORDER_BLOCK_TAP("Order Block Tap"),
    PATTERN_BREAKOUT("Pattern Breakout"),
}

@Immutable
data class NotificationPrefs(
    val enableBuySignals: Boolean = false,
    val enableSellSignals: Boolean = false,
    val enableRsiExtreme: Boolean = false,
    val enableOrderBlockTap: Boolean = false,
    val enablePatternBreakout: Boolean = false,
    val flaggedOnly: Boolean = false,
    val cooldownMinutes: Int = 60,
    val backgroundChecksEnabled: Boolean = false,
) {
    val anySignalEnabled: Boolean
        get() = enableBuySignals || enableSellSignals || enableRsiExtreme || enableOrderBlockTap || enablePatternBreakout

    val enabledRuleCount: Int
        get() = listOf(enableBuySignals, enableSellSignals, enableRsiExtreme, enableOrderBlockTap, enablePatternBreakout).count { it }
}

@Immutable
data class AlertHistoryEntry(
    val id: String,
    val type: SignalAlertType,
    val sourceSlug: String,
    val symbol: String,
    val timeframe: String,
    val title: String,
    val message: String,
    val price: Double?,
    val timestampMs: Long,
)

@Immutable
data class ChartOpenTarget(
    val sourceSlug: String,
    val symbol: String,
    val timeframe: String?,
    val nonce: Long = System.nanoTime(),
)

/**
 * Evaluates closed candles ONLY (never mid-candle flickers) against opt-in signal rules,
 * honoring per-event deduplication keys and cooldown windows.
 */
object SignalNotificationEvaluator {
    data class Result(
        val events: List<AlertHistoryEntry>,
        val updatedDedup: Map<String, Long>,
    )

    fun evaluate(
        analysis: ChartAnalysis,
        prefs: NotificationPrefs,
        isFlagged: Boolean,
        dedupState: Map<String, Long>,
        nowMs: Long,
    ): Result {
        if (!prefs.anySignalEnabled) return Result(emptyList(), dedupState)
        if (prefs.flaggedOnly && !isFlagged) return Result(emptyList(), dedupState)
        val candles = analysis.candles
        if (candles.size < 3) return Result(emptyList(), dedupState)

        // Evaluate strictly on the newest CLOSED bar so live forming candles never spam.
        val closedIdx = candles.lastIndex - 1
        val prevIdx = closedIdx - 1
        val bar = candles[closedIdx]
        val src = analysis.meta.sourceSlug
        val sym = analysis.meta.symbol
        val tf = analysis.meta.timeframe
        val cooldownMs = prefs.cooldownMinutes.coerceAtLeast(0) * 60_000L

        val nextDedup = dedupState.toMutableMap()
        val emitted = mutableListOf<AlertHistoryEntry>()

        fun tryEmit(
            type: SignalAlertType,
            eventKeySuffix: String,
            title: String,
            message: String,
        ) {
            val barKey = "bar:${type.name}:$src:$sym:$tf:$eventKeySuffix"
            val coolKey = "cool:${type.name}:$src:$sym:$tf"
            if (nextDedup.containsKey(barKey)) return
            val lastFiredAt = nextDedup[coolKey]
            if (lastFiredAt != null && cooldownMs > 0L && nowMs - lastFiredAt < cooldownMs) return
            nextDedup[barKey] = nowMs
            nextDedup[coolKey] = nowMs
            emitted.add(
                AlertHistoryEntry(
                    id = "${type.name}_${sym}_${tf}_${bar.openTime}_$eventKeySuffix",
                    type = type,
                    sourceSlug = src,
                    symbol = sym,
                    timeframe = tf,
                    title = title,
                    message = message,
                    price = bar.close,
                    timestampMs = nowMs,
                ),
            )
        }

        // 1. Confirmed Buy / Sell Consensus signal on closed bar
        if (prefs.enableBuySignals || prefs.enableSellSignals) {
            val sig = analysis.indicators.consensus.signals.lastOrNull { it.index == closedIdx }
            if (sig != null) {
                if (sig.bullish && prefs.enableBuySignals) {
                    tryEmit(
                        type = SignalAlertType.CONSENSUS_BUY,
                        eventKeySuffix = bar.openTime.toString(),
                        title = "$sym · ${sig.label} ($tf)",
                        message = "${sig.buyVotes}/${sig.activeCount} indicators bullish at close",
                    )
                } else if (!sig.bullish && prefs.enableSellSignals) {
                    tryEmit(
                        type = SignalAlertType.CONSENSUS_SELL,
                        eventKeySuffix = bar.openTime.toString(),
                        title = "$sym · ${sig.label} ($tf)",
                        message = "${sig.sellVotes}/${sig.activeCount} indicators bearish at close",
                    )
                }
            }
        }

        // 2. RSI Multi crossing into Overbought / Oversold on closed bar
        if (prefs.enableRsiExtreme) {
            val rsi = analysis.indicators.rsiMulti
            val cur = rsi.mean.getOrNull(closedIdx)
            val prev = rsi.mean.getOrNull(prevIdx)
            if (cur != null && prev != null && cur.isFinite() && prev.isFinite()) {
                if (cur >= rsi.overbought && prev < rsi.overbought) {
                    tryEmit(
                        type = SignalAlertType.RSI_OVERBOUGHT,
                        eventKeySuffix = bar.openTime.toString(),
                        title = "$sym · RSI Overbought ($tf)",
                        message = String.format(java.util.Locale.US, "RSI crossed %.1f (above %.0f)", cur, rsi.overbought),
                    )
                } else if (cur <= rsi.oversold && prev > rsi.oversold) {
                    tryEmit(
                        type = SignalAlertType.RSI_OVERSOLD,
                        eventKeySuffix = bar.openTime.toString(),
                        title = "$sym · RSI Oversold ($tf)",
                        message = String.format(java.util.Locale.US, "RSI crossed %.1f (below %.0f)", cur, rsi.oversold),
                    )
                }
            }
        }

        // 3. Price tapping an unmitigated Order Block zone on closed bar
        if (prefs.enableOrderBlockTap) {
            val obs = analysis.indicators.orderBlocks.bullish + analysis.indicators.orderBlocks.bearish
            val tapped = obs.firstOrNull { ob ->
                !ob.mitigated && ob.startIdx < closedIdx && bar.low <= ob.top && bar.high >= ob.bottom
            }
            if (tapped != null) {
                val side = if (tapped.bullish) "Bullish OB" else "Bearish OB"
                val obAnchorTime = candles.getOrNull(tapped.startIdx)?.openTime ?: tapped.startIdx.toLong()
                tryEmit(
                    type = SignalAlertType.ORDER_BLOCK_TAP,
                    eventKeySuffix = "${obAnchorTime}_${bar.openTime}",
                    title = "$sym · $side Tapped ($tf)",
                    message = "Closed bar touched active $side zone",
                )
            }
        }

        // 4. Confirmed Major Chart Pattern Breakout
        if (prefs.enablePatternBreakout) {
            val confirmed = analysis.indicators.patterns.firstOrNull { it.confirmed }
            if (confirmed != null) {
                val patAnchorTime = candles.getOrNull(confirmed.anchorIdx)?.openTime ?: confirmed.anchorIdx.toLong()
                tryEmit(
                    type = SignalAlertType.PATTERN_BREAKOUT,
                    eventKeySuffix = "${confirmed.name}_$patAnchorTime",
                    title = "$sym · ${confirmed.name} Breakout ($tf)",
                    message = "Breakout confirmed (${confirmed.bias})",
                )
            }
        }

        // Bound dedup table to keep SharedPreferences tiny.
        val pruned = if (nextDedup.size > 400) {
            nextDedup.entries.sortedByDescending { it.value }.take(300).associate { it.key to it.value }
        } else {
            nextDedup
        }
        return Result(emitted, pruned)
    }
}

object ChartSeriesMath {
    fun computeHeikinAshi(candles: List<Candle>): List<Candle> {
        if (candles.isEmpty()) return emptyList()
        val out = ArrayList<Candle>(candles.size)
        var prevHaOpen = (candles[0].open + candles[0].close) * 0.5
        var prevHaClose = (candles[0].open + candles[0].high + candles[0].low + candles[0].close) * 0.25
        for (i in candles.indices) {
            val c = candles[i]
            val haClose = (c.open + c.high + c.low + c.close) * 0.25
            val haOpen = if (i == 0) prevHaOpen else (prevHaOpen + prevHaClose) * 0.5
            val haHigh = maxOf(c.high, haOpen, haClose)
            val haLow = minOf(c.low, haOpen, haClose)
            out.add(c.copy(open = haOpen, high = haHigh, low = haLow, close = haClose))
            prevHaOpen = haOpen
            prevHaClose = haClose
        }
        return out
    }

    /** Instant client-side moving average calculation for multi-instance custom MAs (SMA, EMA, WMA). */
    fun computeMa(closes: List<Double>, type: CustomMaType, period: Int): List<Double?> {
        val n = closes.size
        if (period <= 0 || n < period) return List(n) { null }
        val out = MutableList<Double?>(n) { null }
        when (type) {
            CustomMaType.SMA -> {
                var sum = 0.0
                for (i in 0 until n) {
                    sum += closes[i]
                    if (i >= period) sum -= closes[i - period]
                    if (i + 1 >= period) out[i] = sum / period.toDouble()
                }
            }
            CustomMaType.EMA -> {
                val alpha = 2.0 / (period.toDouble() + 1.0)
                var seed = 0.0
                for (i in 0 until period) seed += closes[i]
                var prev = seed / period.toDouble()
                out[period - 1] = prev
                for (i in period until n) {
                    prev = alpha * closes[i] + (1.0 - alpha) * prev
                    out[i] = prev
                }
            }
            CustomMaType.WMA -> {
                val denom = (period * (period + 1) / 2).toDouble()
                for (i in (period - 1) until n) {
                    var weighted = 0.0
                    for (j in 0 until period) {
                        weighted += closes[i + 1 - period + j] * (j + 1).toDouble()
                    }
                    out[i] = weighted / denom
                }
            }
        }
        return out
    }
}

object WatchlistSorter {
    fun sort(
        items: List<WatchlistEntry>,
        quotes: Map<String, WatchlistQuote>,
        mode: WatchlistSort,
    ): List<WatchlistEntry> = when (mode) {
        WatchlistSort.CUSTOM -> items
        WatchlistSort.SYMBOL -> items.sortedBy { it.symbol.trimStart('^', '$', '.').uppercase() }
        WatchlistSort.PRICE -> items.sortedByDescending { quotes[it.key]?.price ?: Double.NEGATIVE_INFINITY }
        WatchlistSort.CHANGE_PCT -> items.sortedByDescending { quotes[it.key]?.changePct ?: Double.NEGATIVE_INFINITY }
    }
}

object PriceAlertEvaluator {
    fun evaluate(
        alerts: List<PriceAlert>,
        pricesByKey: Map<String, Double>,
        nowMs: Long,
    ): Pair<List<PriceAlert>, List<PriceAlert>> {
        if (alerts.isEmpty() || pricesByKey.isEmpty()) return alerts to emptyList()
        val newlyTriggered = mutableListOf<PriceAlert>()
        val updated = alerts.map { alert ->
            if (alert.triggered) {
                alert
            } else {
                val price = pricesByKey[alert.marketKey]
                val hit = price != null && price.isFinite() &&
                    if (alert.above) price >= alert.targetPrice else price <= alert.targetPrice
                if (hit) {
                    val fired = alert.copy(triggered = true, triggeredAtMs = nowMs)
                    newlyTriggered.add(fired)
                    fired
                } else {
                    alert
                }
            }
        }
        return updated to newlyTriggered
    }
}

@Immutable
data class WatchlistEntry(
    val sourceSlug: String,
    val sourceName: String,
    val symbol: String,
    val shortName: String,
    val subtitle: String = "",
    val flagged: Boolean = false,
) {
    val key: String get() = "$sourceSlug:${symbol.uppercase()}"
}

@Immutable
data class WatchlistList(
    val id: String,
    val name: String,
    val items: List<WatchlistEntry>,
)

@Immutable
data class WatchlistQuote(
    val sourceSlug: String,
    val symbol: String,
    val price: Double,
    val prevPrice: Double?,
    val change: Double?,
    val changePct: Double?,
    val decimals: Int?,
    val quotedInUnits: Boolean,
    val marketClosed: Boolean,
) {
    val key: String get() = "$sourceSlug:${symbol.uppercase()}"
}
