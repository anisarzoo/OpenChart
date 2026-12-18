package app.degenview.android.data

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
    SIGNALS("Consensus"),
    EXPLORE("Explore"),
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
data class IndicatorBundle(
    val ema20: List<Double?>,
    val ema50: List<Double?>,
    val ema200: List<Double?>,
    val supertrend: List<SupertrendPoint>,
    val orderBlocks: OrderBlockSet,
    val rsiMulti: RsiMultiResult,
    val patterns: List<ChartPattern>,
    val consensus: ConsensusSummary,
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

@Immutable
data class IndicatorSettings(
    val showOrderBlocks: Boolean = true,
    val showRsiMulti: Boolean = true,
    val showConsensusSignals: Boolean = true,
    val showPatterns: Boolean = true,
    val showEmas: Boolean = false,
    val showSupertrend: Boolean = false,
    val showVolume: Boolean = true,
    val logarithmic: Boolean = false,
    val collapseChartLegend: Boolean = false,
)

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
