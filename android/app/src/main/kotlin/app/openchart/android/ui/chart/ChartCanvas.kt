package app.openchart.android.ui.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import app.openchart.android.R
import app.openchart.android.data.ChartAnalysis
import app.openchart.android.data.ChartDrawing
import app.openchart.android.data.ChartPoint
import app.openchart.android.data.ChartSeriesMath
import app.openchart.android.data.ChartType
import app.openchart.android.data.CompareSeries
import app.openchart.android.data.CrosshairStyle
import app.openchart.android.data.DrawToolType
import app.openchart.android.data.DrawingPreferences
import app.openchart.android.data.GridMode
import app.openchart.android.data.IndicatorSettings
import app.openchart.android.data.MagnetMode
import app.openchart.android.data.PineRunOutput
import app.openchart.android.data.PriceAlert
import app.openchart.android.data.PriceMark
import app.openchart.android.data.PriceScaleMode
import app.openchart.android.data.PriceScaleTransform
import app.openchart.android.data.RustBridge
import app.openchart.android.data.TimeLabel
import app.openchart.android.ui.components.flatClickable
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ChartCanvas(
    analysis: ChartAnalysis,
    settings: IndicatorSettings,
    drawings: List<ChartDrawing>,
    alerts: List<PriceAlert> = emptyList(),
    selectedDrawingId: String? = null,
    activeTool: DrawToolType = DrawToolType.NONE,
    activeDrawColor: Long = 0xFFE8ECF2L,
    drawingPrefs: DrawingPreferences = DrawingPreferences(),
    pendingPoints: List<ChartPoint> = emptyList(),
    crosshairLocked: Boolean,
    zoomInCount: Int = 0,
    zoomOutCount: Int = 0,
    resetViewCount: Int = 0,
    loadingOlder: Boolean = false,
    hasMoreHistory: Boolean = true,
    onSelectDrawing: (String?) -> Unit = {},
    onEraseDrawing: (String) -> Unit = {},
    onCommitNewDrawing: (DrawToolType, List<ChartPoint>) -> Unit = { _, _ -> },
    onUpdatePendingPoints: (List<ChartPoint>) -> Unit = {},
    onUpdateDrawingLive: (String, List<ChartPoint>, Boolean) -> Unit = { _, _, _ -> },
    onToggleLegendCollapse: () -> Unit,
    onCrosshairToggle: () -> Unit,
    onOpenConsensus: () -> Unit,
    onUpdateSettings: (IndicatorSettings) -> Unit = {},
    onQuickHorizontalLine: (Double) -> Unit = {},
    onQuickPriceAlert: (Double) -> Unit = {},
    onUpdatePriceAlert: (String, Double) -> Unit = { _, _ -> },
    onLoadOlderHistory: () -> Unit = {},
    compareSeries: CompareSeries? = null,
    onClearCompare: () -> Unit = {},
    pineOutputs: List<PineRunOutput> = emptyList(),
    externalCrosshairTimeMs: Long? = null,
    onCrosshairTimeChanged: (Long?) -> Unit = {},
    onPaneFocused: () -> Unit = {},
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val candles = analysis.candles
    if (candles.isEmpty()) return

    val density = LocalDensity.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val flingScope = rememberCoroutineScope()
    val monoTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono_regular) }.getOrNull()
            ?: android.graphics.Typeface.MONOSPACE
    }
    val monoBoldTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono_semibold) }.getOrNull()
            ?: android.graphics.Typeface.create(monoTypeface, android.graphics.Typeface.BOLD)
    }
    val sansBoldTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.inter_semibold) }.getOrNull()
            ?: android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }
    val drawScratch = remember(monoTypeface, monoBoldTypeface, sansBoldTypeface) {
        ChartDrawScratch(monoTypeface, monoBoldTypeface, sansBoldTypeface)
    }
    val flingAnimatable = remember { Animatable(0f) }
    var flingJob by remember { mutableStateOf<Job?>(null) }
    val velocityTracker = remember { VelocityTracker() }
    val defaultBarWidthPx = with(density) { 10.dp.toPx() }
    val minBarWidthPx = with(density) { 0.4.dp.toPx().coerceAtLeast(1.0f) }
    val maxBarWidthPx = with(density) { 56.dp.toPx() }
    val axisRightDp = 72.dp
    val timeAxisDp = 26.dp

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var legendWidthPx by remember { mutableFloatStateOf(0f) }
    var legendHeightPx by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(defaultBarWidthPx) }
    var rightMarginBars by remember { mutableFloatStateOf(4.5f) }
    var yAutoScale by remember { mutableStateOf(true) }
    var manualTopPrice by remember { mutableStateOf(0.0) }
    var manualBottomPrice by remember { mutableStateOf(0.0) }
    var yDragging by remember { mutableStateOf(false) }
    var crosshairIndex by remember { mutableIntStateOf(-1) }
    var crosshairPrice by remember { mutableStateOf<Double?>(null) }
    var crosshairPinned by remember { mutableStateOf(false) }
    var showCrosshairPlusMenu by remember { mutableStateOf(false) }
    var draggingRsiFrac by remember { mutableStateOf<Float?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var liveDraftPoint by remember { mutableStateOf<ChartPoint?>(null) }
    var liveDragAnchorStart by remember { mutableStateOf<ChartPoint?>(null) }
    var liveSnapOffset by remember { mutableStateOf<Offset?>(null) }
    var freehandStroke by remember { mutableStateOf<List<ChartPoint>>(emptyList()) }
    var measurePoints by remember { mutableStateOf<Pair<ChartPoint, ChartPoint>?>(null) }
    var liveDragAlertId by remember { mutableStateOf<String?>(null) }
    var liveDragAlertPrice by remember { mutableStateOf<Double?>(null) }

    fun cancelFling() {
        flingJob?.cancel()
        flingJob = null
    }

    LaunchedEffect(analysis.meta.symbol, analysis.meta.timeframe) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Reset viewport and transient draft state cleanly on market/timeframe switch
    val curOnCrosshairTimeChanged by rememberUpdatedState(onCrosshairTimeChanged)

    LaunchedEffect(analysis.meta.sourceSlug, analysis.meta.symbol, analysis.meta.timeframe) {
        cancelFling()
        rightMarginBars = 4.5f
        barWidthPx = defaultBarWidthPx
        yAutoScale = true
        manualTopPrice = 0.0
        manualBottomPrice = 0.0
        crosshairIndex = -1
        crosshairPrice = null
        crosshairPinned = false
        showCrosshairPlusMenu = false
        liveDraftPoint = null
        liveDragAnchorStart = null
        liveSnapOffset = null
        freehandStroke = emptyList()
        measurePoints = null
        liveDragAlertId = null
        liveDragAlertPrice = null
    }

    LaunchedEffect(activeTool) {
        liveDraftPoint = null
        liveDragAnchorStart = null
        liveSnapOffset = null
        freehandStroke = emptyList()
    }

    LaunchedEffect(crosshairLocked) {
        if (!crosshairLocked) {
            if (crosshairIndex >= 0) curOnCrosshairTimeChanged(null)
            crosshairIndex = -1
            crosshairPrice = null
            crosshairPinned = false
            showCrosshairPlusMenu = false
        }
    }

    val axisRightWidthPx = with(density) { axisRightDp.toPx() }
    val timeAxisHeightPx = with(density) { timeAxisDp.toPx() }
    val plotWidthPx = (canvasSize.width - axisRightWidthPx).coerceAtLeast(100f)
    val totalPlotHeightPx = (canvasSize.height - timeAxisHeightPx).coerceAtLeast(120f)

    val showRsi = settings.showRsiMulti
    val showMacd = settings.showMacd
    val showStochRsi = settings.showStochRsi
    val showAtr = settings.showAtr
    val showObv = settings.showObv
    val style = settings.style
    val pineOverlayOutputs = remember(pineOutputs) {
        pineOutputs.filter { it.ok && (it.overlay || it.plots.any { p -> p.forceOverlay }) }
    }
    val pinePaneOutputs = remember(pineOutputs) {
        pineOutputs.filter { it.ok && !it.overlay && (it.plots.any { p -> !p.forceOverlay } || it.hlines.isNotEmpty()) }
    }
    val extraPaneIds = remember(showMacd, showStochRsi, showAtr, showObv, pinePaneOutputs) {
        buildList(8) {
            if (showMacd) add("macd")
            if (showStochRsi) add("stoch_rsi")
            if (showAtr) add("atr")
            if (showObv) add("obv")
            pinePaneOutputs.forEach { add("pine:${it.scriptId}") }
        }
    }
    val rsiCollapsedPx = with(density) { 26.dp.toPx() }
    val minExtraPx = with(density) { if (compact) 38.dp.toPx() else 46.dp.toPx() }
    val maxExtraPx = with(density) { 150.dp.toPx() }
    val extraTotalFrac = when (extraPaneIds.size) {
        0 -> 0f
        1 -> if (compact) 0.16f else if (showRsi && !style.rsiCollapsed) 0.17f else 0.21f
        2 -> if (compact) 0.26f else 0.30f
        else -> if (compact) 0.34f else 0.40f
    }
    val extraPaneHeightPx = if (extraPaneIds.isEmpty()) 0f else {
        val rawEach = (totalPlotHeightPx * extraTotalFrac) / extraPaneIds.size.toFloat()
        val maxAllowedEach = ((totalPlotHeightPx - 120f).coerceAtLeast(minExtraPx * extraPaneIds.size)) / extraPaneIds.size.toFloat()
        rawEach.safeCoerceIn(minExtraPx, min(maxExtraPx, maxAllowedEach))
    }
    val extraTotalPx = extraPaneHeightPx * extraPaneIds.size
    val rawRsiFrac = draggingRsiFrac ?: if (style.rsiMaximized) 0.72f else style.rsiHeightFraction.coerceIn(0.12f, 0.72f)
    val effRsiFrac = when {
        extraPaneIds.isNotEmpty() && draggingRsiFrac == null && !style.rsiMaximized -> rawRsiFrac.coerceIn(0.14f, 0.23f)
        compact && draggingRsiFrac == null && !style.rsiMaximized -> rawRsiFrac.coerceIn(0.15f, 0.28f)
        else -> rawRsiFrac
    }
    val rsiMinPx = with(density) { if (compact) 48.dp.toPx() else 58.dp.toPx() }
    val rsiHeightPx = when {
        !showRsi -> 0f
        style.rsiCollapsed && draggingRsiFrac == null -> rsiCollapsedPx
        else -> (totalPlotHeightPx * effRsiFrac).safeCoerceIn(rsiMinPx, (totalPlotHeightPx - extraTotalPx - 84f).coerceAtLeast(rsiMinPx))
    }
    val mainHeightPx = (totalPlotHeightPx - rsiHeightPx - extraTotalPx).coerceAtLeast(80f)
    val macdTopPx = mainHeightPx + rsiHeightPx
    val customMaSeries = remember(candles, settings.customMas) {
        if (settings.customMas.isEmpty()) emptyList()
        else {
            val closes = candles.map { it.close }
            settings.customMas.map { cfg -> cfg to ChartSeriesMath.computeMa(closes, cfg.type, cfg.period) }
        }
    }

    // Custom chart canvas background & candle palette
    val canvasBgColor = style.canvasBg.argb?.let { Color(it) } ?: DvColors.BgCanvas
    val isCanvasDark = remember(canvasBgColor) {
        (0.299f * canvasBgColor.red + 0.587f * canvasBgColor.green + 0.114f * canvasBgColor.blue) < 0.5f
    }
    val isOledBlack = remember(canvasBgColor) {
        canvasBgColor.red < 0.02f && canvasBgColor.green < 0.02f && canvasBgColor.blue < 0.02f
    }
    val bullColor = Color(style.candlePalette.upArgb)
    val bearColor = Color(style.candlePalette.downArgb)
    val bullSoft = bullColor.copy(alpha = style.volumeOpacity.coerceIn(0.05f, 0.80f))
    val bearSoft = bearColor.copy(alpha = style.volumeOpacity.coerceIn(0.05f, 0.80f))
    val obBullFill = bullColor.copy(alpha = style.obFillOpacity.coerceIn(0.05f, 0.65f))
    val obBearFill = bearColor.copy(alpha = style.obFillOpacity.coerceIn(0.05f, 0.65f))
    val bullMid = bullColor.copy(alpha = 0.55f)
    val bearMid = bearColor.copy(alpha = 0.55f)
    val ema20Color = Color(style.ema20ColorArgb)
    val ema50Color = Color(style.ema50ColorArgb)
    val ema200Color = Color(style.ema200ColorArgb)
    val rsiLineColor = Color(style.rsiColorArgb)
    val bbLineColor = if (isCanvasDark) Color(0xFFA0A8B4) else Color(0xFF5E6877)
    val bbFillColor = bbLineColor.copy(alpha = if (isCanvasDark) 0.08f else 0.07f)
    val vwapColor = Color(0xFFD4A373)
    val macdLineColor = Color(0xFFD4A373)
    val macdSignalColor = bbLineColor
    val scaleMode = settings.effectiveScaleMode
    val chartGridColor = when {
        isOledBlack -> Color(0xFF232830)
        isCanvasDark -> Color(0xFF1F2532)
        else -> Color(0xFFE2E6EC)
    }
    val chartTextPrimary = if (isCanvasDark) Color(0xFFE8ECF2) else Color(0xFF141923)
    val chartTextSecondary = when {
        isOledBlack -> Color(0xFF9BA3B0)
        isCanvasDark -> Color(0xFF949DAD)
        else -> Color(0xFF47505E)
    }
    val chartTextMuted = when {
        isOledBlack -> Color(0xFF7B8494)
        isCanvasDark -> Color(0xFF7C8594)
        else -> Color(0xFF636D7E)
    }
    val chartHairline = when {
        isOledBlack -> Color(0xFF313742)
        isCanvasDark -> Color(0xFF2C3444)
        else -> Color(0xFFC8CFD9)
    }
    val effectiveType = if (analysis.meta.isPrediction && settings.chartType == ChartType.CANDLES) {
        ChartType.LINE
    } else {
        settings.chartType
    }
    val heikinAshiCandles = remember(candles, effectiveType) {
        if (effectiveType == ChartType.HEIKIN_ASHI) ChartSeriesMath.computeHeikinAshi(candles) else emptyList()
    }
    val allOrderBlocks = remember(analysis.indicators.orderBlocks) {
        analysis.indicators.orderBlocks.bullish + analysis.indicators.orderBlocks.bearish
    }
    val showReset = abs(rightMarginBars - 4.5f) > 1.5f || abs(barWidthPx - defaultBarWidthPx) > 3.5f
    val resetReserveDp = if (showReset) (if (compact) 46.dp else 72.dp) else 0.dp

    val visibleBarsFloat = plotWidthPx / barWidthPx
    val rightEdgeBarFloat = (candles.size - 1) + rightMarginBars
    val leftEdgeBarFloat = rightEdgeBarFloat - visibleBarsFloat

    val firstVisibleIdx = floor(leftEdgeBarFloat).toInt().coerceIn(0, candles.lastIndex)
    val lastVisibleIdx = ceil(rightEdgeBarFloat).toInt().coerceIn(firstVisibleIdx, candles.lastIndex)
    val scaleRefPrice = candles.getOrNull(firstVisibleIdx)?.close?.takeIf { it > 0.0 } ?: candles.first().close

    // Infinite older-history scroll when user pans near the left edge
    LaunchedEffect(leftEdgeBarFloat, candles.size, loadingOlder, hasMoreHistory) {
        if (leftEdgeBarFloat < 8f && hasMoreHistory && !loadingOlder && candles.isNotEmpty()) {
            onLoadOlderHistory()
        }
    }

    var rawHigh = Double.NEGATIVE_INFINITY
    var rawLow = Double.POSITIVE_INFINITY
    var maxVol = 0.0
    for (i in firstVisibleIdx..lastVisibleIdx) {
        val c = candles[i]
        if (c.high > rawHigh) rawHigh = c.high
        if (c.low < rawLow) rawLow = c.low
        if (c.volume > maxVol) maxVol = c.volume
    }
    if (!rawHigh.isFinite() || !rawLow.isFinite() || rawHigh <= rawLow) {
        rawHigh = candles.last().high + 1.0
        rawLow = candles.last().low - 1.0
    }
    val autoSpan = (rawHigh - rawLow).coerceAtLeast(1e-9)
    val topHeadroom = if (compact) 0.19 else if (style.showOhlcv) 0.17 else 0.14
    val botHeadroom = if (settings.showConsensusSignals || settings.showPatterns) 0.14 else 0.12
    val autoTopPrice = rawHigh + autoSpan * topHeadroom
    val autoBottomPrice = rawLow - autoSpan * botHeadroom

    val topPrice = if (yAutoScale || manualTopPrice <= manualBottomPrice) autoTopPrice else manualTopPrice
    val bottomPrice = if (yAutoScale || manualTopPrice <= manualBottomPrice) autoBottomPrice else manualBottomPrice

    val useLog = scaleMode == PriceScaleMode.LOG && topPrice > 0.0 && bottomPrice > 0.0

    fun barCenterX(index: Int): Float =
        ((index.toFloat() - leftEdgeBarFloat) * barWidthPx) + (barWidthPx * 0.5f)

    fun priceToYWith(price: Double, top: Double, bot: Double, mainH: Float, isLog: Boolean): Float {
        return if (isLog && top > 0.0 && bot > 0.0) {
            val lt = ln(top)
            val lb = ln(bot)
            val p = ln(price.coerceAtLeast(1e-12))
            ((lt - p) / (lt - lb).coerceAtLeast(1e-12)).toFloat() * mainH
        } else {
            ((top - price) / (top - bot).coerceAtLeast(1e-12)).toFloat() * mainH
        }
    }

    fun priceToY(price: Double): Float = priceToYWith(price, topPrice, bottomPrice, mainHeightPx, useLog)

    fun yToPrice(y: Float, top: Double, bot: Double, mainH: Float, isLog: Boolean): Double {
        val ratio = (y / mainH.coerceAtLeast(1f)).toDouble().coerceIn(-3.0, 4.0)
        return if (isLog && top > 0.0 && bot > 0.0) {
            val lt = ln(top)
            val lb = ln(bot)
            exp(lt - ratio * (lt - lb))
        } else {
            top - ratio * (top - bot)
        }
    }

    fun timeX(timeMs: Long): Float {
        val barF = DrawingMath.timeToBarFloat(timeMs, candles, analysis.meta.timeframeMs)
        return ((barF - leftEdgeBarFloat) * barWidthPx) + (barWidthPx * 0.5f)
    }

    fun toScreenPt(pt: ChartPoint): Offset = Offset(timeX(pt.timeMs), priceToY(pt.price))

    val rsiHeaderPadPx = with(density) { if (style.rsiCollapsed) 4.dp.toPx() else if (compact) 18.dp.toPx() else 20.dp.toPx() }
    val macdHeaderPadPx = with(density) { if (compact) 16.dp.toPx() else 18.dp.toPx() }

    fun rsiToY(rsiVal: Double): Float {
        val top = mainHeightPx + rsiHeaderPadPx + with(density) { 4.dp.toPx() }
        val bot = mainHeightPx + rsiHeightPx - with(density) { 6.dp.toPx() }
        val clamped = rsiVal.coerceIn(0.0, 100.0)
        return (bot - (clamped / 100.0) * (bot - top).coerceAtLeast(1f)).toFloat()
    }

    // Always keep fresh layout & envelope values readable from long-lived pointerInput coroutines
    val curCrosshairLocked by rememberUpdatedState(crosshairLocked)
    val curCandleCount by rememberUpdatedState(candles.size)
    val curPlotWidthPx by rememberUpdatedState(plotWidthPx)
    val curMainHeightPx by rememberUpdatedState(mainHeightPx)
    val curAutoTopPrice by rememberUpdatedState(autoTopPrice)
    val curAutoBottomPrice by rememberUpdatedState(autoBottomPrice)
    val curAutoSpan by rememberUpdatedState(autoSpan)
    val curYAuto by rememberUpdatedState(yAutoScale)
    val curTopPrice by rememberUpdatedState(topPrice)
    val curBottomPrice by rememberUpdatedState(bottomPrice)
    val curVisibleBarsFloat by rememberUpdatedState(visibleBarsFloat)
    val curActiveTool by rememberUpdatedState(activeTool)
    val curActiveDrawColor by rememberUpdatedState(activeDrawColor)
    val curDrawings by rememberUpdatedState(drawings)
    val curSelectedId by rememberUpdatedState(selectedDrawingId)
    val curDrawingPrefs by rememberUpdatedState(drawingPrefs)
    val curPendingPoints by rememberUpdatedState(pendingPoints)
    val curCandles by rememberUpdatedState(candles)
    val curTimeframeMs by rememberUpdatedState(analysis.meta.timeframeMs)
    val curUseLog by rememberUpdatedState(useLog)
    val curTotalPlotHeightPx by rememberUpdatedState(totalPlotHeightPx)
    val curSettings by rememberUpdatedState(settings)
    val curAlerts by rememberUpdatedState(alerts)

    fun zoomBarsAround(zoomFactor: Float, focusX: Float) {
        val (newW, newMargin) = ChartViewportMath.zoomBarsAround(
            barWidthPx = barWidthPx,
            rightMarginBars = rightMarginBars,
            zoomFactor = zoomFactor,
            focusX = focusX,
            plotWidthPx = curPlotWidthPx,
            candleCount = curCandleCount,
            minBarWidthPx = minBarWidthPx,
            defaultBarWidthPx = defaultBarWidthPx,
            maxBarWidthPx = maxBarWidthPx,
        )
        barWidthPx = newW
        rightMarginBars = newMargin
    }

    LaunchedEffect(zoomInCount) {
        if (zoomInCount > 0) {
            cancelFling()
            zoomBarsAround(1.35f, curPlotWidthPx * 0.5f)
        }
    }
    LaunchedEffect(zoomOutCount) {
        if (zoomOutCount > 0) {
            cancelFling()
            zoomBarsAround(0.74f, curPlotWidthPx * 0.5f)
        }
    }
    LaunchedEffect(resetViewCount) {
        if (resetViewCount > 0) {
            cancelFling()
            rightMarginBars = 4.5f
            barWidthPx = defaultBarWidthPx
            yAutoScale = true
            if (crosshairIndex >= 0) curOnCrosshairTimeChanged(null)
            crosshairIndex = -1
            crosshairPrice = null
            crosshairPinned = false
            showCrosshairPlusMenu = false
        }
    }

    fun panHorizontal(panX: Float): Boolean {
        val prev = rightMarginBars
        val next = ChartViewportMath.panHorizontal(
            rightMarginBars = prev,
            panX = panX,
            barWidthPx = barWidthPx,
            plotWidthPx = curPlotWidthPx,
            candleCount = curCandleCount,
        )
        rightMarginBars = next
        return abs(next - prev) > 1e-4f
    }

    fun panVertical(panY: Float) {
        val mainH = curMainHeightPx
        if (yAutoScale || mainH <= 0f) return
        val priceSpan = curTopPrice - curBottomPrice
        val deltaPrice = (panY / mainH) * priceSpan
        manualTopPrice += deltaPrice
        manualBottomPrice += deltaPrice
    }

    fun zoomPriceAxis(dragDeltaY: Float) {
        val autoSpanSafe = curAutoSpan.coerceAtLeast(1e-9)
        val staleBounds = manualTopPrice <= manualBottomPrice ||
            !manualTopPrice.isFinite() ||
            !manualBottomPrice.isFinite() ||
            manualBottomPrice > curAutoTopPrice + autoSpanSafe * 20.0 ||
            manualTopPrice < curAutoBottomPrice - autoSpanSafe * 20.0
        val useAuto = curYAuto || staleBounds
        val baseTop = if (useAuto) curAutoTopPrice else manualTopPrice
        val baseBot = if (useAuto) curAutoBottomPrice else manualBottomPrice
        yAutoScale = false
        val (newTop, newBot) = ChartViewportMath.zoomPriceRange(
            topPrice = baseTop,
            bottomPrice = baseBot,
            dragDeltaY = dragDeltaY,
            autoSpan = autoSpanSafe,
        )
        manualTopPrice = newTop
        manualBottomPrice = newBot
    }

    val tzOffsetSec = remember { TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 1000 }
    val minGapPx = with(density) { 28.dp.toPx() }
    val labelFontPx = with(density) { 11.sp.toPx() }

    val priceMarks: List<PriceMark> = remember(
        topPrice.roundToBucket(),
        bottomPrice.roundToBucket(),
        mainHeightPx.roundToInt(),
        analysis.meta.decimals,
        useLog,
    ) {
        if (canvasSize.height <= 0) emptyList()
        else RustBridge.priceMarksSync(
            top = topPrice,
            bottom = bottomPrice,
            height = mainHeightPx,
            minGap = minGapPx,
            decimals = analysis.meta.decimals,
            logarithmic = useLog,
        )
    }

    val timesSecJson = remember(candles.size, candles.lastOrNull()?.openTime) {
        buildString(candles.size * 12) {
            append('[')
            for (i in candles.indices) {
                if (i > 0) append(',')
                append(candles[i].openTime / 1000L)
            }
            append(']')
        }
    }

    val timeLabels: List<TimeLabel> = remember(
        timesSecJson,
        analysis.meta.timeframe,
        firstVisibleIdx,
        lastVisibleIdx,
        barWidthPx.roundToInt(),
    ) {
        if (canvasSize.width <= 0) emptyList()
        else RustBridge.timeLabelsSync(
            timesSecJson = timesSecJson,
            timeframe = analysis.meta.timeframe,
            firstBar = firstVisibleIdx,
            lastBar = lastVisibleIdx,
            spacing = barWidthPx,
            fontSize = labelFontPx,
            tzOffsetSec = tzOffsetSec,
        )
    }

    val externalCrosshairIdx = remember(externalCrosshairTimeMs, candles) {
        val target = externalCrosshairTimeMs ?: return@remember -1
        if (candles.isEmpty()) return@remember -1
        var bestIdx = 0
        var bestDiff = abs(candles[0].openTime - target)
        for (i in 1 until candles.size) {
            val d = abs(candles[i].openTime - target)
            if (d < bestDiff) {
                bestDiff = d
                bestIdx = i
            } else if (candles[i].openTime > target) {
                break
            }
        }
        bestIdx
    }
    val activeCandleIdx = when {
        crosshairIndex in candles.indices -> crosshairIndex
        externalCrosshairIdx in candles.indices -> externalCrosshairIdx
        else -> candles.lastIndex
    }
    val activeCandle = candles[activeCandleIdx]
    val prevCandle = if (activeCandleIdx > 0) candles[activeCandleIdx - 1] else activeCandle
    val consensus = analysis.indicators.consensus

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBgColor)
            .onSizeChanged { canvasSize = it }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (canvasSize.width < 120 || canvasSize.height < 120 || size.width <= 0f || size.height <= 0f) return@Canvas
            val plotW = plotWidthPx
            val scratch = drawScratch
            scratch.resetFrame()
            val dashEffect = scratch.dashEffect
            val dotEffect = scratch.dotEffect
            val crosshairEffect = when (style.crosshairStyle) {
                CrosshairStyle.DASHED -> dashEffect
                CrosshairStyle.DOTTED -> dotEffect
                CrosshairStyle.SOLID -> null
            }

            val axisPaintRegular = scratch.axisPaintRegular.apply {
                color = chartTextSecondary.toArgb()
                textSize = labelFontPx
            }
            val axisPaintBold = scratch.axisPaintBold.apply {
                color = chartTextPrimary.toArgb()
                textSize = labelFontPx
            }
            val badgeTextPaint = scratch.badgeTextPaint.apply {
                color = Color.White.toArgb()
                textSize = with(density) { 9.5f.sp.toPx() }
            }
            val badgeRectPaint = scratch.badgeRectPaint

            // Reserve OHLCV legend & Reset button bounds so plot labels never overlap them
            if (legendWidthPx > 1f && legendHeightPx > 1f) {
                scratch.addLabelRect(0f, 0f, legendWidthPx + with(density) { 10.dp.toPx() }, legendHeightPx + with(density) { 8.dp.toPx() })
            }
            if (showReset) {
                val resetReservePx = with(density) { resetReserveDp.toPx() }
                scratch.addLabelRect((plotW - resetReservePx).coerceAtLeast(0f), 0f, plotW, with(density) { 28.dp.toPx() })
            }

            val lastCandle = candles.last()
            val lastCol = if (lastCandle.isUp) bullColor else bearColor
            val lastY = priceToY(lastCandle.close).safeCoerceIn(14f, mainHeightPx - 14f)
            val countdown = if (!analysis.meta.isPrediction && style.showCountdown) {
                Formatters.formatCountdown(lastCandle.closeTime, nowMs)
            } else null
            val tagW = (axisRightWidthPx - 4f).coerceAtLeast(16f)
            val tagH = if (countdown != null) with(density) { 29.dp.toPx() } else with(density) { 18.dp.toPx() }
            val tagTop = (lastY - tagH * 0.5f).safeCoerceIn(2f, mainHeightPx - tagH - 2f)
            val tagBot = tagTop + tagH

            // Highlight right axis subtly when manually scaling or dragging Y-axis
            if (!yAutoScale || yDragging) {
                drawRect(
                    color = if (yDragging) DvColors.BgHover.copy(alpha = 0.7f) else DvColors.BgSurface.copy(alpha = 0.5f),
                    topLeft = Offset(plotW, 0f),
                    size = Size(axisRightWidthPx, mainHeightPx),
                )
            }

            // 1. Horizontal & vertical grid lines (axis tick labels are drawn in Pass 13 after pills register bounds)
            val showHGrid = style.gridMode == GridMode.BOTH || style.gridMode == GridMode.HORIZONTAL
            val showVGrid = style.gridMode == GridMode.BOTH || style.gridMode == GridMode.VERTICAL
            if (showHGrid) {
                for (mark in priceMarks) {
                    val y = priceToY(mark.value)
                    if (y in 4f..(mainHeightPx - 4f)) {
                        drawLine(
                            color = chartGridColor,
                            start = Offset(0f, y),
                            end = Offset(plotW, y),
                            strokeWidth = 1f,
                        )
                    }
                }
            }
            if (showVGrid) {
                for (lbl in timeLabels) {
                    val x = barCenterX(lbl.index)
                    if (x in 4f..(plotW - 4f)) {
                        drawLine(
                            color = chartGridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, totalPlotHeightPx),
                            strokeWidth = 1f,
                        )
                    }
                }
            }

            // Main Plot Clipped Layers
            clipRect(left = 0f, top = 0f, right = plotW, bottom = mainHeightPx) {
                // 2.5. Optional subtle TradingView-style ticker watermark (hidden in compact split panes, scaled to plot height)
                if (style.showWatermark && !compact) {
                    val wmColor = if (isCanvasDark) Color.White.copy(alpha = 0.045f) else Color.Black.copy(alpha = 0.045f)
                    val wmTitlePx = (mainHeightPx * 0.10f).coerceIn(with(density) { 18.sp.toPx() }, with(density) { 34.sp.toPx() })
                    val wmSubPx = (wmTitlePx * 0.44f).coerceIn(with(density) { 10.sp.toPx() }, with(density) { 15.sp.toPx() })
                    val wmPaint = scratch.wmPaint.apply {
                        color = wmColor.toArgb()
                        textSize = wmTitlePx
                    }
                    val wmSubPaint = scratch.wmSubPaint.apply {
                        color = wmColor.toArgb()
                        textSize = wmSubPx
                    }
                    val wmBaseY = mainHeightPx * 0.45f
                    drawContext.canvas.nativeCanvas.drawText(analysis.meta.symbol, plotW * 0.5f, wmBaseY, wmPaint)
                    drawContext.canvas.nativeCanvas.drawText("${analysis.meta.sourceName} · ${analysis.meta.timeframe}", plotW * 0.5f, wmBaseY + wmSubPx * 1.45f, wmSubPaint)
                }

                // 3. Volume Histogram (bottom 14% of main plot)
                if (settings.showVolume && maxVol > 0.0) {
                    val volZoneH = mainHeightPx * 0.14f
                    val candleBodyW = (barWidthPx * 0.66f).coerceAtLeast(1.5f)
                    for (i in firstVisibleIdx..lastVisibleIdx) {
                        val c = candles[i]
                        if (c.volume > 0.0) {
                            val h = ((c.volume / maxVol) * volZoneH).toFloat()
                            val x = barCenterX(i) - candleBodyW * 0.5f
                            drawRect(
                                color = if (c.isUp) bullSoft else bearSoft,
                                topLeft = Offset(x, mainHeightPx - h),
                                size = Size(candleBodyW, h),
                            )
                        }
                    }
                }

                // 4. Order Block Detector Boxes (volume-pivot zones, touch badge, optional dimmed mitigated zones)
                if (settings.showOrderBlocks) {
                    val obPaint = scratch.obTagPaint.apply {
                        textSize = with(density) { (if (compact) 9.0f else 9.5f).sp.toPx() }
                    }
                    val obTagPadX = with(density) { 4.dp.toPx() }
                    val obTagH = obPaint.textSize * 1.45f
                    for (ob in allOrderBlocks) {
                        val xStart = barCenterX(ob.startIdx).coerceIn(0f, plotW)
                        val xEnd = if (ob.mitigated) barCenterX(ob.endIdx).coerceIn(0f, plotW) else plotW
                        if (xEnd <= xStart) continue
                        val yTop = priceToY(ob.top)
                        val yBot = priceToY(ob.bottom)
                        val boxH = (yBot - yTop).coerceAtLeast(2f)
                        val fillBase = if (ob.bullish) obBullFill else obBearFill
                        val strokeBase = if (ob.bullish) bullMid else bearMid
                        val fillColor = if (ob.mitigated) fillBase.copy(alpha = fillBase.alpha * 0.35f) else fillBase
                        val strokeColor = if (ob.mitigated) strokeBase.copy(alpha = strokeBase.alpha * 0.45f) else strokeBase
                        drawRect(
                            color = fillColor,
                            topLeft = Offset(xStart, yTop),
                            size = Size(xEnd - xStart, boxH),
                        )
                        val edgeEffect = if (ob.mitigated) dashEffect else null
                        drawLine(strokeColor, Offset(xStart, yTop), Offset(xEnd, yTop), strokeWidth = if (ob.mitigated) 1.0f else 1.4f, pathEffect = edgeEffect)
                        drawLine(strokeColor, Offset(xStart, yBot), Offset(xEnd, yBot), strokeWidth = if (ob.mitigated) 1.0f else 1.4f, pathEffect = edgeEffect)
                        val yAvg = priceToY(ob.avg)
                        drawLine(
                            color = strokeColor,
                            start = Offset(xStart, yAvg),
                            end = Offset(xEnd, yAvg),
                            strokeWidth = 1f,
                            pathEffect = dashEffect,
                        )
                        if (!ob.mitigated && boxH >= with(density) { 16.dp.toPx() } && xEnd - xStart >= with(density) { 52.dp.toPx() }) {
                            val label = if (ob.touches == 0) "Fresh" else "${ob.touches}×"
                            val tw = obPaint.measureText(label)
                            val tagR = xEnd - with(density) { 4.dp.toPx() }
                            val tagL = (tagR - tw - obTagPadX * 2f).coerceAtLeast(xStart + 3f)
                            val tagT = yTop + with(density) { 2.dp.toPx() }
                            val tagB = tagT + obTagH
                            if (tagB <= mainHeightPx - 2f && !scratch.overlapsLabel(tagL, tagT, tagL + tw + obTagPadX * 2f, tagB, 2f)) {
                                badgeRectPaint.color = canvasBgColor.copy(alpha = 0.72f).toArgb()
                                drawContext.canvas.nativeCanvas.drawRoundRect(
                                    tagL,
                                    tagT,
                                    tagL + tw + obTagPadX * 2f,
                                    tagB,
                                    4f,
                                    4f,
                                    badgeRectPaint,
                                )
                                obPaint.color = (if (ob.bullish) bullColor else bearColor).toArgb()
                                drawContext.canvas.nativeCanvas.drawText(
                                    label,
                                    tagL + obTagPadX,
                                    tagT + obTagH * 0.73f,
                                    obPaint,
                                )
                                scratch.addLabelRect(tagL, tagT, tagL + tw + obTagPadX * 2f, tagB)
                            }
                        }
                    }
                }

                // 4.5. Compare Overlay Series (aligned by openTime, normalized to first visible bar)
                if (compareSeries != null && compareSeries.closesByTime.isNotEmpty() && scaleRefPrice > 0.0) {
                    val refCmpTime = candles.getOrNull(firstVisibleIdx)?.openTime ?: candles.first().openTime
                    val refCmpClose = compareSeries.closesByTime[refCmpTime]
                        ?: (firstVisibleIdx..lastVisibleIdx).firstNotNullOfOrNull { idx -> compareSeries.closesByTime[candles[idx].openTime] }
                    if (refCmpClose != null && refCmpClose > 1e-12) {
                        val cmpPath = scratch.linePath
                        cmpPath.reset()
                        var active = false
                        var drawn = false
                        for (i in firstVisibleIdx..lastVisibleIdx) {
                            val cc = compareSeries.closesByTime[candles[i].openTime] ?: continue
                            val scaledPrice = scaleRefPrice * (cc / refCmpClose)
                            val cx = barCenterX(i)
                            val cy = priceToY(scaledPrice)
                            if (!active) {
                                cmpPath.moveTo(cx, cy)
                                active = true
                            } else {
                                cmpPath.lineTo(cx, cy)
                                drawn = true
                            }
                        }
                        if (drawn) {
                            drawPath(
                                path = cmpPath,
                                color = DvColors.OrangeFast.copy(alpha = 0.90f),
                                style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                }

                // 5. Optional EMA 20 / 50 / 200, Supertrend, Bollinger Bands, Keltner, Donchian, Ichimoku, Custom MAs & VWAP
                if (settings.showIchimoku) {
                    val ich = analysis.indicators.ichimoku
                    val fillPath = scratch.fillPath
                    var runStart = -1
                    var runBull = true
                    for (i in firstVisibleIdx..(lastVisibleIdx + 1)) {
                        val sa = if (i <= lastVisibleIdx) ich.senkouA.getOrNull(i) else null
                        val sb = if (i <= lastVisibleIdx) ich.senkouB.getOrNull(i) else null
                        val valid = sa != null && sb != null && sa.isFinite() && sb.isFinite()
                        val isBull = if (valid) sa >= sb else runBull
                        if (valid && (runStart < 0 || isBull != runBull)) {
                            if (runStart >= 0 && i - 1 >= runStart) {
                                fillPath.reset()
                                for (k in runStart until i) {
                                    val xk = barCenterX(k)
                                    val yk = priceToY(ich.senkouA[k]!!)
                                    if (k == runStart) fillPath.moveTo(xk, yk) else fillPath.lineTo(xk, yk)
                                }
                                for (k in (i - 1) downTo runStart) {
                                    fillPath.lineTo(barCenterX(k), priceToY(ich.senkouB[k]!!))
                                }
                                fillPath.close()
                                drawPath(fillPath, (if (runBull) bullColor else bearColor).copy(alpha = 0.11f))
                            }
                            runStart = i
                            runBull = isBull
                        } else if (!valid && runStart >= 0) {
                            if (i - 1 > runStart) {
                                fillPath.reset()
                                for (k in runStart until i) {
                                    val xk = barCenterX(k)
                                    val yk = priceToY(ich.senkouA[k]!!)
                                    if (k == runStart) fillPath.moveTo(xk, yk) else fillPath.lineTo(xk, yk)
                                }
                                for (k in (i - 1) downTo runStart) {
                                    fillPath.lineTo(barCenterX(k), priceToY(ich.senkouB[k]!!))
                                }
                                fillPath.close()
                                drawPath(fillPath, (if (runBull) bullColor else bearColor).copy(alpha = 0.11f))
                            }
                            runStart = -1
                        }
                    }
                    drawLineSeries(ich.senkouA, bullColor.copy(alpha = 0.55f), 1.2f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                    drawLineSeries(ich.senkouB, bearColor.copy(alpha = 0.55f), 1.2f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                    drawLineSeries(ich.tenkan, Color(0xFFD4A373), 1.7f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                    drawLineSeries(ich.kijun, bbLineColor, 1.7f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                    drawLineSeries(ich.chikou, Color(0xFFA78BFA).copy(alpha = 0.65f), 1.4f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                }
                if (settings.showKeltner) {
                    val kc = analysis.indicators.keltner
                    drawBandSeries(kc.upper, kc.basis, kc.lower, Color(0xFFD4A373), 0.06f, firstVisibleIdx, lastVisibleIdx, scratch.fillPath, scratch.linePath, ::barCenterX, ::priceToY)
                }
                if (settings.showDonchian) {
                    val dc = analysis.indicators.donchian
                    drawBandSeries(dc.upper, dc.basis, dc.lower, Color(0xFF8B95A5), 0.05f, firstVisibleIdx, lastVisibleIdx, scratch.fillPath, scratch.linePath, ::barCenterX, ::priceToY)
                }
                if (customMaSeries.isNotEmpty()) {
                    for ((cfg, vals) in customMaSeries) {
                        drawLineSeries(vals, Color(cfg.colorArgb), 2.0f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                    }
                }
                if (pineOverlayOutputs.isNotEmpty()) {
                    for (scriptOut in pineOverlayOutputs) {
                        if (scriptOut.overlay) {
                            for (b in scriptOut.boxes) {
                                val x1 = barCenterX(b.left.coerceIn(0, candles.lastIndex))
                                val x2 = barCenterX(b.right.coerceIn(0, candles.lastIndex))
                                val y1 = priceToY(b.top)
                                val y2 = priceToY(b.bottom)
                                val bg = Color(b.bgArgb)
                                if (bg.alpha > 0.005f) {
                                    drawRect(
                                        color = bg,
                                        topLeft = Offset(min(x1, x2), min(y1, y2)),
                                        size = Size(abs(x2 - x1).coerceAtLeast(1f), abs(y2 - y1).coerceAtLeast(1f)),
                                    )
                                }
                                val br = Color(b.borderArgb)
                                if (br.alpha > 0.005f) {
                                    drawRect(
                                        color = br,
                                        topLeft = Offset(min(x1, x2), min(y1, y2)),
                                        size = Size(abs(x2 - x1).coerceAtLeast(1f), abs(y2 - y1).coerceAtLeast(1f)),
                                        style = Stroke(width = 1.2f),
                                    )
                                }
                            }
                            for (ln in scriptOut.lines) {
                                val x1 = barCenterX(ln.x1.coerceIn(0, candles.lastIndex))
                                val x2 = barCenterX(ln.x2.coerceIn(0, candles.lastIndex))
                                drawLine(
                                    color = Color(ln.colorArgb),
                                    start = Offset(x1, priceToY(ln.y1)),
                                    end = Offset(x2, priceToY(ln.y2)),
                                    strokeWidth = ln.width.toFloat().coerceIn(1f, 4f),
                                    pathEffect = if (ln.dashed) dashEffect else null,
                                )
                            }
                            for (hl in scriptOut.hlines) {
                                val hy = priceToY(hl.value)
                                if (hy in 2f..(mainHeightPx - 2f)) {
                                    drawLine(Color(hl.colorArgb), Offset(0f, hy), Offset(plotW, hy), strokeWidth = hl.width.toFloat().coerceIn(1f, 3f), pathEffect = if (hl.dashed) dashEffect else null)
                                }
                            }
                        }
                        for (plot in scriptOut.plots) {
                            if (!scriptOut.overlay && !plot.forceOverlay) continue
                            val baseColor = Color(plot.colorArgb)
                            if (plot.style == "circles" || plot.style == "cross") {
                                for (i in firstVisibleIdx..lastVisibleIdx) {
                                    val v = plot.values.getOrNull(i) ?: continue
                                    val c = plot.colorsArgb.getOrNull(i)?.let { Color(it) } ?: baseColor
                                    drawCircle(c, radius = (plot.lineWidth + 1.2f).coerceIn(2.2f, 5f), center = Offset(barCenterX(i), priceToY(v)))
                                }
                            } else {
                                drawLineSeries(plot.values, baseColor, plot.lineWidth.toFloat().coerceIn(1.2f, 4f), firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                            }
                        }
                        if (scriptOut.overlay) {
                            for (mk in scriptOut.markers) {
                                val mCol = Color(mk.colorArgb)
                                mk.indices.forEachIndexed { pos, idx ->
                                    if (idx in firstVisibleIdx..lastVisibleIdx) {
                                        val c = candles[idx]
                                        val my = when (mk.location) {
                                            "above" -> (priceToY(c.high) - 12f * density.density).safeCoerceIn(8f, mainHeightPx - 8f)
                                            "below" -> (priceToY(c.low) + 12f * density.density).safeCoerceIn(8f, mainHeightPx - 8f)
                                            else -> mk.prices.getOrNull(pos)?.let(::priceToY) ?: priceToY(c.close)
                                        }
                                        val mx = barCenterX(idx)
                                        if (!mk.text.isNullOrBlank()) {
                                            drawPillAvoidOverlap(
                                                text = mk.text,
                                                centerX = mx,
                                                preferredY = my,
                                                dir = if (mk.location == "below") 1f else -1f,
                                                plotWidth = plotW,
                                                minY = 6f,
                                                maxY = mainHeightPx - 6f,
                                                bgColor = mCol,
                                                scratch = scratch,
                                                allowFallback = false,
                                            )
                                        } else {
                                            drawCircle(mCol, radius = 3.5f * density.density, center = Offset(mx, my))
                                        }
                                    }
                                }
                            }
                            for (lb in scriptOut.labels) {
                                if (lb.x in firstVisibleIdx..lastVisibleIdx) {
                                    drawPillAvoidOverlap(
                                        text = lb.text.take(18),
                                        centerX = barCenterX(lb.x),
                                        preferredY = priceToY(lb.y).safeCoerceIn(10f, mainHeightPx - 10f),
                                        dir = -1f,
                                        plotWidth = plotW,
                                        minY = 6f,
                                        maxY = mainHeightPx - 6f,
                                        bgColor = Color(lb.bgArgb),
                                        scratch = scratch,
                                        allowFallback = false,
                                    )
                                }
                            }
                        }
                    }
                }
                if (settings.showBollinger) {
                    val bb = analysis.indicators.bollinger
                    val fillPath = scratch.fillPath
                    var runStart = -1
                    for (i in firstVisibleIdx..(lastVisibleIdx + 1)) {
                        val u = if (i <= lastVisibleIdx) bb.upper.getOrNull(i) else null
                        val l = if (i <= lastVisibleIdx) bb.lower.getOrNull(i) else null
                        val valid = u != null && l != null && u.isFinite() && l.isFinite()
                        if (valid && runStart < 0) {
                            runStart = i
                        } else if (!valid && runStart >= 0) {
                            val runEnd = i - 1
                            if (runEnd > runStart) {
                                fillPath.reset()
                                for (k in runStart..runEnd) {
                                    val uk = bb.upper[k]!!
                                    val xk = barCenterX(k)
                                    val yk = priceToY(uk)
                                    if (k == runStart) fillPath.moveTo(xk, yk) else fillPath.lineTo(xk, yk)
                                }
                                for (k in runEnd downTo runStart) {
                                    val lk = bb.lower[k]!!
                                    fillPath.lineTo(barCenterX(k), priceToY(lk))
                                }
                                fillPath.close()
                                drawPath(path = fillPath, color = bbFillColor)
                            }
                            runStart = -1
                        }
                    }
                    drawLineSeries(bb.upper, bbLineColor.copy(alpha = 0.65f), 1.5f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                    drawLineSeries(bb.lower, bbLineColor.copy(alpha = 0.65f), 1.5f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                    drawLineSeries(bb.basis, bbLineColor.copy(alpha = 0.90f), 1.7f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                }
                if (settings.showVwap) {
                    drawLineSeries(analysis.indicators.vwap, vwapColor, 2.2f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                }
                if (settings.showEmas) {
                    drawLineSeries(analysis.indicators.ema20, ema20Color, 2.2f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                    drawLineSeries(analysis.indicators.ema50, ema50Color, 2.2f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                    drawLineSeries(analysis.indicators.ema200, ema200Color, 2.6f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::priceToY)
                }
                if (settings.showSupertrend) {
                    val st = analysis.indicators.supertrend
                    for (i in (firstVisibleIdx + 1)..lastVisibleIdx) {
                        val prev = st.getOrNull(i - 1)
                        val curr = st.getOrNull(i)
                        if (prev?.value != null && curr?.value != null && prev.direction == curr.direction) {
                            val c = if (curr.direction >= 0) DvColors.Bull else DvColors.Bear
                            drawLine(
                                color = c,
                                start = Offset(barCenterX(i - 1), priceToY(prev.value)),
                                end = Offset(barCenterX(i), priceToY(curr.value)),
                                strokeWidth = 2.6f,
                            )
                        }
                    }
                }

                // 6. Major Chart Patterns (trendlines behind candles; labels drawn in pass 8.5 above candles)
                if (settings.showPatterns) {
                    for (pat in analysis.indicators.patterns) {
                        val color = when (pat.bias) {
                            "bullish" -> DvColors.Bull
                            "bearish" -> DvColors.Bear
                            else -> DvColors.GoldPattern
                        }
                        val isNecklinePattern = pat.name == "Double Top" || pat.name == "Double Bottom" ||
                            pat.name == "Head & Shoulders" || pat.name == "Inv H&S"
                        pat.segments.forEachIndexed { segIdx, seg ->
                            val x1 = barCenterX(seg.fromIdx)
                            val x2 = barCenterX(seg.toIdx)
                            if (x2 >= 0f && x1 <= plotW) {
                                val isNeckline = isNecklinePattern && segIdx == pat.segments.lastIndex
                                drawLine(
                                    color = color.copy(alpha = if (isNeckline) 0.72f else 0.90f),
                                    start = Offset(x1, priceToY(seg.fromPrice)),
                                    end = Offset(x2, priceToY(seg.toPrice)),
                                    strokeWidth = if (isNeckline) 1.9f else 2.5f,
                                    cap = StrokeCap.Round,
                                    pathEffect = if (isNeckline) dashEffect else null,
                                )
                            }
                        }
                    }
                }

                // 7. Active SL / TP dashed lines
                if (settings.showConsensusSignals && consensus.position.side != "FLAT") {
                    val slY = priceToY(consensus.position.stopLoss)
                    val tpY = priceToY(consensus.position.takeProfit)
                    if (slY in 4f..(mainHeightPx - 4f)) {
                        drawLine(DvColors.Bear.copy(alpha = 0.7f), Offset(0f, slY), Offset(plotW, slY), strokeWidth = 1.6f, pathEffect = dashEffect)
                    }
                    if (tpY in 4f..(mainHeightPx - 4f)) {
                        drawLine(DvColors.Bull.copy(alpha = 0.7f), Offset(0f, tpY), Offset(plotW, tpY), strokeWidth = 1.6f, pathEffect = dashEffect)
                    }
                }

                // 7.5. Active Local Price Alert Lines (vertically draggable, high-contrast dark ink on amber, anti-overlap)
                for (alert in alerts) {
                    if (alert.triggered) continue
                    val isDraggingThis = alert.id == liveDragAlertId && liveDragAlertPrice != null
                    val displayPrice = if (isDraggingThis) liveDragAlertPrice!! else alert.targetPrice
                    val ay = priceToY(displayPrice)
                    if (ay in 4f..(mainHeightPx - 4f)) {
                        drawLine(
                            DvColors.OrangeFast.copy(alpha = if (isDraggingThis) 1f else 0.85f),
                            Offset(0f, ay),
                            Offset(plotW, ay),
                            strokeWidth = if (isDraggingThis) 2.2f else 1.6f,
                            pathEffect = dashEffect,
                        )
                        val alertText = if (alert.above) "▲ ${Formatters.formatPrice(displayPrice, analysis.meta)}" else "▼ ${Formatters.formatPrice(displayPrice, analysis.meta)}"
                        drawPillAvoidOverlap(
                            text = alertText,
                            centerX = plotW - with(density) { 44.dp.toPx() },
                            preferredY = ay.safeCoerceIn(12f, mainHeightPx - 12f),
                            dir = if (alert.above) -1f else 1f,
                            plotWidth = plotW,
                            minY = 6f,
                            maxY = mainHeightPx - 6f,
                            bgColor = DvColors.OrangeFast,
                            scratch = scratch,
                            allowFallback = true,
                        )
                    }
                }

                // 8. Price Series (Candles / Hollow / Heikin Ashi / Line / Area)
                when (effectiveType) {
                    ChartType.LINE, ChartType.AREA -> {
                        val linePath = scratch.linePath
                        linePath.reset()
                        var firstX = 0f
                        var lastX = 0f
                        var started = false
                        val seriesColor = if (lastCandle.close >= candles[firstVisibleIdx].open) bullColor else bearColor
                        for (i in firstVisibleIdx..lastVisibleIdx) {
                            val x = barCenterX(i)
                            val y = priceToY(candles[i].close)
                            if (!started) {
                                linePath.moveTo(x, y)
                                firstX = x
                                started = true
                            } else {
                                linePath.lineTo(x, y)
                            }
                            lastX = x
                        }
                        if (effectiveType == ChartType.AREA && started) {
                            val fillPath = scratch.fillPath
                            fillPath.reset()
                            fillPath.addPath(linePath)
                            fillPath.lineTo(lastX, mainHeightPx)
                            fillPath.lineTo(firstX, mainHeightPx)
                            fillPath.close()
                            drawPath(fillPath, seriesColor.copy(alpha = 0.14f))
                        }
                        drawPath(
                            linePath,
                            if (effectiveType == ChartType.LINE) bullColor else seriesColor,
                            style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                    ChartType.CANDLES, ChartType.HOLLOW, ChartType.HEIKIN_ASHI -> {
                        val drawCandles = if (effectiveType == ChartType.HEIKIN_ASHI) heikinAshiCandles else candles
                        val wickW = (barWidthPx * 0.14f).coerceIn(1.0f, 2.8f)
                        val bodyW = (barWidthPx * 0.68f).coerceAtLeast(1.0f)
                        for (i in firstVisibleIdx..lastVisibleIdx) {
                            val c = drawCandles[i]
                            val cx = barCenterX(i)
                            if (cx + bodyW < 0f || cx - bodyW > plotW) continue
                            val col = if (c.isUp) bullColor else bearColor
                            val yH = priceToY(c.high)
                            val yL = priceToY(c.low)
                            val yO = priceToY(c.open)
                            val yC = priceToY(c.close)
                            val topB = min(yO, yC)
                            val botB = max(yO, yC)
                            val bodyH = (botB - topB).coerceAtLeast(1.8f)
                            if (effectiveType == ChartType.HOLLOW && c.isUp) {
                                if (yH < topB) drawLine(col, Offset(cx, yH), Offset(cx, topB), strokeWidth = wickW)
                                if (yL > topB + bodyH) drawLine(col, Offset(cx, topB + bodyH), Offset(cx, yL), strokeWidth = wickW)
                                drawRect(
                                    color = col,
                                    topLeft = Offset(cx - bodyW * 0.5f, topB),
                                    size = Size(bodyW, bodyH),
                                    style = Stroke(width = wickW.coerceAtLeast(1.4f)),
                                )
                            } else {
                                drawLine(col, Offset(cx, yH), Offset(cx, yL), strokeWidth = wickW)
                                drawRect(
                                    color = col,
                                    topLeft = Offset(cx - bodyW * 0.5f, topB),
                                    size = Size(bodyW, bodyH),
                                )
                            }
                        }
                    }
                }

                // 8.5. Consensus BUY / SELL Signal Markers (drawn before pattern labels so trade signals win collisions)
                if (settings.showConsensusSignals) {
                    var lastDrawnX = -999f
                    for (sig in consensus.signals) {
                        if (sig.index !in firstVisibleIdx..lastVisibleIdx) continue
                        val sx = barCenterX(sig.index)
                        if (sx - lastDrawnX < with(density) { 42.dp.toPx() }) continue
                        val c = candles[sig.index]
                        val col = if (sig.bullish) DvColors.Bull else DvColors.Bear
                        val cy = if (sig.bullish) {
                            (priceToY(c.low) + with(density) { 16.dp.toPx() }).safeCoerceIn(14f, mainHeightPx - 14f)
                        } else {
                            (priceToY(c.high) - with(density) { 16.dp.toPx() }).safeCoerceIn(14f, mainHeightPx - 14f)
                        }
                        val placed = drawPillAvoidOverlap(
                            text = if (sig.strong) (if (sig.bullish) "▲ S.BUY" else "▼ S.SELL") else (if (sig.bullish) "▲ BUY" else "▼ SELL"),
                            centerX = sx,
                            preferredY = cy,
                            dir = if (sig.bullish) 1f else -1f,
                            plotWidth = plotW,
                            minY = 6f,
                            maxY = mainHeightPx - 6f,
                            bgColor = col,
                            scratch = scratch,
                            allowFallback = false,
                        )
                        if (placed) lastDrawnX = sx
                    }
                }

                // 9. Major Chart Pattern Labels (clamped inside edges, avoids OHLCV, BUY/SELL pills & other labels)
                if (settings.showPatterns) {
                    for (pat in analysis.indicators.patterns) {
                        val ax = barCenterX(pat.anchorIdx)
                        if (ax in 0f..plotW) {
                            val color = when (pat.bias) {
                                "bullish" -> DvColors.Bull
                                "bearish" -> DvColors.Bear
                                else -> DvColors.GoldPattern
                            }
                            val ay = priceToY(pat.anchorPrice).safeCoerceIn(18f, mainHeightPx - 18f)
                            val offsetDir = if (pat.bias == "bullish") 1f else -1f
                            drawPillAvoidOverlap(
                                text = pat.name,
                                centerX = ax,
                                preferredY = (ay + offsetDir * with(density) { 15.dp.toPx() }).safeCoerceIn(14f, mainHeightPx - 14f),
                                dir = offsetDir,
                                plotWidth = plotW,
                                minY = 6f,
                                maxY = mainHeightPx - 6f,
                                bgColor = color.copy(alpha = 0.96f),
                                scratch = scratch,
                                allowFallback = false,
                            )
                        }
                    }
                }

                // Live dotted price line
                drawLine(lastCol, Offset(0f, lastY), Offset(plotW, lastY), strokeWidth = 1.6f, pathEffect = dotEffect)

                // 9.5. User Persistent Drawings
                if (!drawingPrefs.hideAllDrawings) {
                    for (drawing in drawings) {
                        drawUserDrawing(
                            drawing = drawing,
                            selected = drawing.id == selectedDrawingId,
                            isDraft = false,
                            candles = candles,
                            meta = analysis.meta,
                            plotW = plotW,
                            mainH = mainHeightPx,
                            densityScale = density.density,
                            toScreen = ::toScreenPt,
                            priceToY = ::priceToY,
                            scratch = scratch,
                        )
                    }
                }

                // 9.6. Live Freehand or Multi-Point Draft Preview
                if (freehandStroke.size >= 2) {
                    drawUserDrawing(
                        drawing = ChartDrawing(
                            id = "_draft_free",
                            tool = activeTool,
                            points = freehandStroke,
                            colorArgb = activeDrawColor,
                        ),
                        selected = false,
                        isDraft = true,
                        candles = candles,
                        meta = analysis.meta,
                        plotW = plotW,
                        mainH = mainHeightPx,
                        densityScale = density.density,
                        toScreen = ::toScreenPt,
                        priceToY = ::priceToY,
                        scratch = scratch,
                    )
                } else if (activeTool != DrawToolType.NONE && activeTool != DrawToolType.ERASER && !activeTool.isFreehand) {
                    val previewPts = buildList {
                        if (pendingPoints.isNotEmpty()) {
                            addAll(pendingPoints)
                            liveDraftPoint?.let { add(it) }
                        } else if (liveDragAnchorStart != null && liveDraftPoint != null) {
                            add(liveDragAnchorStart!!)
                            add(liveDraftPoint!!)
                        } else if (liveDraftPoint != null) {
                            add(liveDraftPoint!!)
                        }
                    }
                    if (activeTool == DrawToolType.LONG_POSITION || activeTool == DrawToolType.SHORT_POSITION) {
                        previewPts.firstOrNull()?.let { ep ->
                            val posPts = DrawingGeometry.buildPositionAnchors(
                                entry = ep,
                                isLong = activeTool == DrawToolType.LONG_POSITION,
                                candles = candles,
                                timeframeMs = analysis.meta.timeframeMs,
                                topPrice = topPrice,
                                bottomPrice = bottomPrice,
                                visibleBarsFloat = visibleBarsFloat,
                            )
                            drawUserDrawing(
                                drawing = ChartDrawing("_draft_pos", activeTool, posPts, colorArgb = activeDrawColor),
                                selected = false,
                                isDraft = true,
                                candles = candles,
                                meta = analysis.meta,
                                plotW = plotW,
                                mainH = mainHeightPx,
                                densityScale = density.density,
                                toScreen = ::toScreenPt,
                                priceToY = ::priceToY,
                                scratch = scratch,
                            )
                        }
                    } else if (previewPts.size >= 2 || (activeTool.requiredPoints == 1 && previewPts.size == 1)) {
                        drawUserDrawing(
                            drawing = ChartDrawing("_draft_shape", activeTool, previewPts, colorArgb = activeDrawColor),
                            selected = false,
                            isDraft = true,
                            candles = candles,
                            meta = analysis.meta,
                            plotW = plotW,
                            mainH = mainHeightPx,
                            densityScale = density.density,
                            toScreen = ::toScreenPt,
                            priceToY = ::priceToY,
                            scratch = scratch,
                        )
                    } else {
                        for (pt in previewPts) {
                            val sp = toScreenPt(pt)
                            drawCircle(Color(activeDrawColor), radius = 7.5f * density.density, center = sp)
                            drawCircle(DvColors.BgCanvas, radius = 5f * density.density, center = sp)
                        }
                    }
                }

                // 9.7. Temporary Measure Ruler Box
                measurePoints?.let { (m0, m1) ->
                    drawUserDrawing(
                        drawing = ChartDrawing("_measure", DrawToolType.MEASURE, listOf(m0, m1), colorArgb = 0xFF9C6ADEL),
                        selected = true,
                        isDraft = false,
                        candles = candles,
                        meta = analysis.meta,
                        plotW = plotW,
                        mainH = mainHeightPx,
                        densityScale = density.density,
                        toScreen = ::toScreenPt,
                        priceToY = ::priceToY,
                        scratch = scratch,
                    )
                }

                // 9.8. Snap Magnet Highlight Ring
                liveSnapOffset?.let { snapPt ->
                    drawCircle(DvColors.GoldPattern.copy(alpha = 0.30f), radius = 14f * density.density, center = snapPt)
                    drawCircle(DvColors.GoldPattern, radius = 5f * density.density, center = snapPt)
                }
            }

            // Right-axis & Time-axis Highlights for Horizontal/Selected/Drafted Drawings
            if (!drawingPrefs.hideAllDrawings) {
                for (drawing in drawings) {
                    if (!drawing.visible) continue
                    val pt = drawing.points.firstOrNull() ?: continue
                    val sel = drawing.id == selectedDrawingId
                    when (drawing.tool) {
                        DrawToolType.HORIZONTAL_LINE, DrawToolType.HORIZONTAL_RAY, DrawToolType.CROSS_LINE -> {
                            val y = priceToY(pt.price)
                            if (y in 8f..(mainHeightPx - 8f)) {
                                val bg = Color(drawing.colorArgb)
                                drawAxisPricePill(
                                    price = pt.price,
                                    y = y,
                                    plotW = plotW,
                                    tagW = tagW,
                                    mainH = mainHeightPx,
                                    meta = analysis.meta,
                                    bgColor = bg,
                                    textColor = contrastInkFor(bg),
                                    densityScale = density.density,
                                    scratch = scratch,
                                )
                            }
                        }
                        DrawToolType.VERTICAL_LINE -> if (sel) {
                            val sx = timeX(pt.timeMs)
                            if (sx in 0f..plotW) {
                                drawAxisTimePill(pt.timeMs, sx, plotW, totalPlotHeightPx, timeAxisHeightPx, Color(drawing.colorArgb), density.density, scratch)
                            }
                        }
                        DrawToolType.LONG_POSITION, DrawToolType.SHORT_POSITION -> if (sel && drawing.points.size >= 3) {
                            val yE = priceToY(drawing.points[0].price)
                            val yTp = priceToY(drawing.points[1].price)
                            val ySl = priceToY(drawing.points[2].price)
                            if (yTp in 6f..(mainHeightPx - 6f)) {
                                drawAxisPricePill(drawing.points[1].price, yTp, plotW, tagW, mainHeightPx, analysis.meta, DvColors.Bull, Color.White, density.density, scratch)
                            }
                            if (ySl in 6f..(mainHeightPx - 6f)) {
                                drawAxisPricePill(drawing.points[2].price, ySl, plotW, tagW, mainHeightPx, analysis.meta, DvColors.Bear, Color.White, density.density, scratch)
                            }
                            if (yE in 6f..(mainHeightPx - 6f)) {
                                drawAxisPricePill(drawing.points[0].price, yE, plotW, tagW, mainHeightPx, analysis.meta, DvColors.BgHover, DvColors.TextPrimary, density.density, scratch)
                            }
                        }
                        else -> Unit
                    }
                    if (sel && drawing.tool != DrawToolType.HORIZONTAL_LINE && drawing.tool != DrawToolType.VERTICAL_LINE) {
                        val sp = toScreenPt(pt)
                        if (sp.y in 6f..(mainHeightPx - 6f) && drawing.tool != DrawToolType.HORIZONTAL_RAY && drawing.tool != DrawToolType.CROSS_LINE && drawing.tool != DrawToolType.LONG_POSITION && drawing.tool != DrawToolType.SHORT_POSITION) {
                            drawAxisPricePill(pt.price, sp.y, plotW, tagW, mainHeightPx, analysis.meta, DvColors.BgHover, DvColors.TextPrimary, density.density, scratch)
                        }
                        if (sp.x in 0f..plotW) {
                            drawAxisTimePill(pt.timeMs, sp.x, plotW, totalPlotHeightPx, timeAxisHeightPx, DvColors.BgHover, density.density, scratch)
                        }
                    }
                }
            }

            // Placement / Handle-Drag Live Crosshair Lines & Axis Pills
            liveDragAlertId?.let { _ ->
                liveDragAlertPrice?.let { ap ->
                    val ay = priceToY(ap).safeCoerceIn(6f, mainHeightPx - 6f)
                    drawAxisPricePill(ap, ay, plotW, tagW, mainHeightPx, analysis.meta, DvColors.OrangeFast, contrastInkFor(DvColors.OrangeFast), density.density, scratch)
                }
            }
            liveDraftPoint?.let { dp ->
                val dx = timeX(dp.timeMs).coerceIn(0f, plotW)
                val dy = priceToY(dp.price).coerceIn(0f, mainHeightPx)
                val guideColor = DvColors.GoldPattern
                drawLine(guideColor.copy(alpha = 0.85f), Offset(dx, 0f), Offset(dx, totalPlotHeightPx), strokeWidth = 1.5f, pathEffect = dashEffect)
                drawLine(guideColor.copy(alpha = 0.85f), Offset(0f, dy), Offset(plotW, dy), strokeWidth = 1.5f, pathEffect = dashEffect)
                drawCircle(guideColor, radius = 5.5f * density.density, center = Offset(dx, dy))
                drawCircle(Color.White, radius = 2.5f * density.density, center = Offset(dx, dy))
                drawAxisPricePill(dp.price, dy, plotW, tagW, mainHeightPx, analysis.meta, guideColor, contrastInkFor(guideColor), density.density, scratch)
                drawAxisTimePill(dp.timeMs, dx, plotW, totalPlotHeightPx, timeAxisHeightPx, DvColors.BgHover, density.density, scratch)
            }

            // 10. Live Price Badge + Candle Countdown
            val liveLabel = Formatters.formatPrice(lastCandle.close, analysis.meta)
            val liveInk = contrastInkFor(lastCol)
            scratch.addPriceAxisBound(tagTop - 2f, tagBot + 2f)
            badgeRectPaint.color = lastCol.toArgb()
            drawContext.canvas.nativeCanvas.drawRoundRect(
                plotW + 2f,
                tagTop,
                plotW + tagW,
                tagBot,
                6f,
                6f,
                badgeRectPaint,
            )
            val tagTextPaint = scratch.tagTextPaint.apply {
                color = liveInk.toArgb()
                textSize = with(density) { 10.5f.sp.toPx() }
            }
            drawContext.canvas.nativeCanvas.drawText(
                liveLabel,
                plotW + with(density) { 6.dp.toPx() },
                tagTop + with(density) { 13.dp.toPx() },
                tagTextPaint,
            )
            if (countdown != null) {
                val cdPaint = scratch.countdownTextPaint.apply {
                    color = liveInk.toArgb()
                    textSize = with(density) { 9.5f.sp.toPx() }
                }
                drawContext.canvas.nativeCanvas.drawText(
                    countdown,
                    plotW + with(density) { 6.dp.toPx() },
                    tagTop + with(density) { 25.dp.toPx() },
                    cdPaint,
                )
            }

            // 11. RSI Multi Length Sub-Pane (supports drag resize, maximize, minimize/collapse!)
            if (showRsi && rsiHeightPx > 12f) {
                val rsi = analysis.indicators.rsiMulti
                drawLine(chartHairline, Offset(0f, mainHeightPx), Offset(size.width, mainHeightPx), strokeWidth = 1.6f)

                if (rsiHeightPx > 46f) {
                    val divPaint = scratch.divTagPaint.apply {
                        textSize = with(density) { 9.0f.sp.toPx() }
                    }
                    val rsiContentTop = mainHeightPx + rsiHeaderPadPx
                    clipRect(left = 0f, top = mainHeightPx, right = plotW, bottom = macdTopPx) {
                        for (i in firstVisibleIdx..lastVisibleIdx) {
                            val cx = barCenterX(i)
                            if (i in rsi.obBars) {
                                drawRect(
                                    color = bearSoft,
                                    topLeft = Offset(cx - barWidthPx * 0.5f, mainHeightPx),
                                    size = Size(barWidthPx, rsiHeightPx),
                                )
                            } else if (i in rsi.osBars) {
                                drawRect(
                                    color = bullSoft,
                                    topLeft = Offset(cx - barWidthPx * 0.5f, mainHeightPx),
                                    size = Size(barWidthPx, rsiHeightPx),
                                )
                            }
                        }

                        val y80 = rsiToY(rsi.overbought)
                        val y50 = rsiToY(50.0)
                        val y20 = rsiToY(rsi.oversold)
                        drawLine(bullColor.copy(alpha = 0.55f), Offset(0f, y80), Offset(plotW, y80), 1.4f)
                        drawLine(chartTextMuted.copy(alpha = 0.45f), Offset(0f, y50), Offset(plotW, y50), 1.1f, pathEffect = dashEffect)
                        drawLine(bearColor.copy(alpha = 0.65f), Offset(0f, y20), Offset(plotW, y20), 1.4f)

                        drawLineSeries(rsi.fast, DvColors.OrangeFast.copy(alpha = 0.8f), 2.0f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::rsiToY)
                        drawLineSeries(rsi.mean, rsiLineColor, 2.6f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::rsiToY)

                        // Regular Bullish / Bearish RSI Divergence connectors
                        for (div in rsi.divergences) {
                            if (div.toIdx < firstVisibleIdx || div.fromIdx > lastVisibleIdx) continue
                            val dCol = if (div.bullish) bullColor else bearColor
                            val x1 = barCenterX(div.fromIdx)
                            val y1 = rsiToY(div.fromRsi)
                            val x2 = barCenterX(div.toIdx)
                            val y2 = rsiToY(div.toRsi)
                            drawLine(dCol, Offset(x1, y1), Offset(x2, y2), strokeWidth = 2.2f, cap = StrokeCap.Round)
                            drawCircle(dCol, radius = 3.5f, center = Offset(x1, y1))
                            drawCircle(dCol, radius = 3.5f, center = Offset(x2, y2))
                            val lbl = if (div.bullish) "Div +" else "Div −"
                            val tw = divPaint.measureText(lbl)
                            divPaint.color = dCol.toArgb()
                            drawContext.canvas.nativeCanvas.drawText(
                                lbl,
                                (x2 - tw * 0.5f).safeCoerceIn(4f, plotW - tw - 4f),
                                if (div.bullish) (y2 + with(density) { 10.dp.toPx() }).coerceAtMost(macdTopPx - 4f)
                                else (y2 - with(density) { 4.dp.toPx() }).coerceAtLeast(rsiContentTop + divPaint.textSize),
                                divPaint,
                            )
                        }

                        if (crosshairIndex in candles.indices) {
                            rsi.mean.getOrNull(crosshairIndex)?.let { rv ->
                                drawCircle(rsiLineColor, radius = 5f, center = Offset(barCenterX(crosshairIndex), rsiToY(rv)))
                            }
                        } else if (externalCrosshairIdx in candles.indices) {
                            rsi.mean.getOrNull(externalCrosshairIdx)?.let { rv ->
                                drawCircle(rsiLineColor.copy(alpha = 0.85f), radius = 4f, center = Offset(barCenterX(externalCrosshairIdx), rsiToY(rv)))
                            }
                        }
                    }

                    val y80 = rsiToY(rsi.overbought)
                    val y20 = rsiToY(rsi.oversold)
                    val rsiLblX = plotW + with(density) { 6.dp.toPx() }
                    val rsiTagH = with(density) { 17.dp.toPx() }
                    val curY = rsiToY(rsi.currentMean).safeCoerceIn(mainHeightPx + rsiTagH * 0.5f + 2f, mainHeightPx + rsiHeightPx - rsiTagH * 0.5f - 2f)
                    val rsiTagTop = curY - rsiTagH * 0.5f
                    val rsiTagBot = curY + rsiTagH * 0.5f
                    val rsiLblPad = labelFontPx * 0.65f
                    val rsiTopSafe = mainHeightPx + labelFontPx * 0.9f
                    val rsiBotSafe = mainHeightPx + rsiHeightPx - labelFontPx * 0.35f
                    val show80 = (y80 + rsiLblPad < rsiTagTop || y80 - rsiLblPad > rsiTagBot) && y80 >= rsiTopSafe && y80 <= rsiBotSafe
                    val show20 = (y20 + rsiLblPad < rsiTagTop || y20 - rsiLblPad > rsiTagBot) &&
                        y20 >= rsiTopSafe && y20 <= rsiBotSafe &&
                        (!show80 || abs(y20 - y80) >= labelFontPx * 1.25f)
                    if (show80) {
                        drawContext.canvas.nativeCanvas.drawText(String.format(Locale.US, "%.0f.0", rsi.overbought), rsiLblX, y80 + labelFontPx * 0.35f, axisPaintRegular)
                    }
                    if (show20) {
                        drawContext.canvas.nativeCanvas.drawText(String.format(Locale.US, "%.0f.0", rsi.oversold), rsiLblX, y20 + labelFontPx * 0.35f, axisPaintRegular)
                    }
                    badgeRectPaint.color = rsiLineColor.toArgb()
                    drawContext.canvas.nativeCanvas.drawRoundRect(
                        plotW + 2f,
                        rsiTagTop,
                        plotW + tagW,
                        rsiTagBot,
                        6f,
                        6f,
                        badgeRectPaint,
                    )
                    val rsiTagPaint = scratch.rsiTagPaint.apply {
                        color = contrastInkFor(rsiLineColor).toArgb()
                        textSize = labelFontPx
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        String.format(Locale.US, "%.1f", rsi.currentMean),
                        rsiLblX,
                        curY + labelFontPx * 0.35f,
                        rsiTagPaint,
                    )
                }
            }

            // 11.5. Dynamic Extra Sub-Panes (MACD, Stoch RSI, ATR, OBV)
            val chIdxAll = if (crosshairIndex in candles.indices) crosshairIndex else externalCrosshairIdx
            extraPaneIds.forEachIndexed { panePos, paneId ->
                val pTop = macdTopPx + panePos * extraPaneHeightPx
                val pBot = pTop + extraPaneHeightPx
                val pPlotTop = pTop + macdHeaderPadPx + with(density) { 4.dp.toPx() }
                val pPlotBot = pBot - with(density) { 5.dp.toPx() }
                val pSpanPx = (pPlotBot - pPlotTop).coerceAtLeast(1f)
                drawLine(chartHairline, Offset(0f, pTop), Offset(size.width, pTop), strokeWidth = 1.6f)
                val lblX = plotW + with(density) { 6.dp.toPx() }
                val pillH = with(density) { 16.dp.toPx() }

                when (paneId) {
                    "macd" -> {
                        val macd = analysis.indicators.macd
                        var maxAbs = 0.0
                        for (i in firstVisibleIdx..lastVisibleIdx) {
                            macd.macd.getOrNull(i)?.let { if (it.isFinite()) maxAbs = max(maxAbs, abs(it)) }
                            macd.signal.getOrNull(i)?.let { if (it.isFinite()) maxAbs = max(maxAbs, abs(it)) }
                            macd.histogram.getOrNull(i)?.let { if (it.isFinite()) maxAbs = max(maxAbs, abs(it)) }
                        }
                        val bound = if (maxAbs > 1e-12) maxAbs * 1.15 else 1.0
                        fun toY(v: Double): Float = (pPlotTop + ((bound - v) / (bound * 2.0)).coerceIn(0.0, 1.0) * pSpanPx).toFloat()
                        val yZero = toY(0.0)
                        clipRect(left = 0f, top = pTop, right = plotW, bottom = pBot) {
                            drawLine(chartTextMuted.copy(alpha = 0.45f), Offset(0f, yZero), Offset(plotW, yZero), strokeWidth = 1.1f, pathEffect = dashEffect)
                            val histW = (barWidthPx * 0.60f).coerceAtLeast(1.2f)
                            for (i in firstVisibleIdx..lastVisibleIdx) {
                                val h = macd.histogram.getOrNull(i)
                                if (h != null && h.isFinite()) {
                                    val yh = toY(h)
                                    drawRect(
                                        color = (if (h >= 0.0) bullColor else bearColor).copy(alpha = 0.62f),
                                        topLeft = Offset(barCenterX(i) - histW * 0.5f, min(yZero, yh)),
                                        size = Size(histW, abs(yZero - yh).coerceAtLeast(1.0f)),
                                    )
                                }
                            }
                            drawLineSeries(macd.signal, macdSignalColor, 1.7f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::toY)
                            drawLineSeries(macd.macd, macdLineColor, 2.1f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::toY)
                            if (chIdxAll in candles.indices) {
                                macd.macd.getOrNull(chIdxAll)?.let { if (it.isFinite()) drawCircle(macdLineColor, radius = 4f, center = Offset(barCenterX(chIdxAll), toY(it))) }
                            }
                        }
                        val curY = toY(macd.currentMacd).safeCoerceIn(pTop + pillH * 0.5f + 2f, pBot - pillH * 0.5f - 2f)
                        if ((yZero + labelFontPx * 0.65f < curY - pillH * 0.5f || yZero - labelFontPx * 0.65f > curY + pillH * 0.5f) &&
                            yZero in (pTop + labelFontPx)..(pBot - labelFontPx * 0.4f)
                        ) {
                            drawContext.canvas.nativeCanvas.drawText("0", lblX, yZero + labelFontPx * 0.35f, axisPaintRegular)
                        }
                        badgeRectPaint.color = macdLineColor.toArgb()
                        drawContext.canvas.nativeCanvas.drawRoundRect(plotW + 2f, curY - pillH * 0.5f, plotW + tagW, curY + pillH * 0.5f, 6f, 6f, badgeRectPaint)
                        val tp = scratch.rsiTagPaint.apply { color = contrastInkFor(macdLineColor).toArgb(); textSize = labelFontPx }
                        drawContext.canvas.nativeCanvas.drawText(formatCompactOscillator(macd.currentMacd), lblX, curY + labelFontPx * 0.35f, tp)
                    }
                    "stoch_rsi" -> {
                        val sr = analysis.indicators.stochRsi
                        fun toY(v: Double): Float = (pPlotBot - (v.coerceIn(0.0, 100.0) / 100.0) * pSpanPx).toFloat()
                        val y80 = toY(80.0)
                        val y20 = toY(20.0)
                        val kCol = Color(0xFFD4A373)
                        val dCol = bbLineColor
                        clipRect(left = 0f, top = pTop, right = plotW, bottom = pBot) {
                            drawLine(bearColor.copy(alpha = 0.45f), Offset(0f, y80), Offset(plotW, y80), 1.1f, pathEffect = dashEffect)
                            drawLine(bullColor.copy(alpha = 0.45f), Offset(0f, y20), Offset(plotW, y20), 1.1f, pathEffect = dashEffect)
                            drawLineSeries(sr.d, dCol, 1.6f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::toY)
                            drawLineSeries(sr.k, kCol, 2.0f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::toY)
                            if (chIdxAll in candles.indices) {
                                sr.k.getOrNull(chIdxAll)?.let { if (it.isFinite()) drawCircle(kCol, radius = 4f, center = Offset(barCenterX(chIdxAll), toY(it))) }
                            }
                        }
                        val curY = toY(sr.currentK).safeCoerceIn(pTop + pillH * 0.5f + 2f, pBot - pillH * 0.5f - 2f)
                        badgeRectPaint.color = kCol.toArgb()
                        drawContext.canvas.nativeCanvas.drawRoundRect(plotW + 2f, curY - pillH * 0.5f, plotW + tagW, curY + pillH * 0.5f, 6f, 6f, badgeRectPaint)
                        val tp = scratch.rsiTagPaint.apply { color = contrastInkFor(kCol).toArgb(); textSize = labelFontPx }
                        drawContext.canvas.nativeCanvas.drawText(String.format(Locale.US, "%.1f", sr.currentK), lblX, curY + labelFontPx * 0.35f, tp)
                    }
                    "atr" -> {
                        val atrVals = analysis.indicators.atr14
                        var lo = Double.POSITIVE_INFINITY
                        var hi = Double.NEGATIVE_INFINITY
                        for (i in firstVisibleIdx..lastVisibleIdx) {
                            atrVals.getOrNull(i)?.let { if (it.isFinite()) { lo = min(lo, it); hi = max(hi, it) } }
                        }
                        if (!lo.isFinite() || !hi.isFinite() || hi <= lo) { lo = 0.0; hi = 1.0 }
                        val span = (hi - lo).coerceAtLeast(1e-12)
                        fun toY(v: Double): Float = (pPlotBot - ((v - lo) / span).coerceIn(0.0, 1.0) * pSpanPx).toFloat()
                        val col = Color(0xFFA78BFA)
                        clipRect(left = 0f, top = pTop, right = plotW, bottom = pBot) {
                            drawLineSeries(atrVals, col, 2.0f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::toY)
                            if (chIdxAll in candles.indices) {
                                atrVals.getOrNull(chIdxAll)?.let { if (it.isFinite()) drawCircle(col, radius = 4f, center = Offset(barCenterX(chIdxAll), toY(it))) }
                            }
                        }
                        val curVal = atrVals.lastOrNull { it != null && it.isFinite() } ?: 0.0
                        val curY = toY(curVal).safeCoerceIn(pTop + pillH * 0.5f + 2f, pBot - pillH * 0.5f - 2f)
                        badgeRectPaint.color = col.toArgb()
                        drawContext.canvas.nativeCanvas.drawRoundRect(plotW + 2f, curY - pillH * 0.5f, plotW + tagW, curY + pillH * 0.5f, 6f, 6f, badgeRectPaint)
                        val tp = scratch.rsiTagPaint.apply { color = contrastInkFor(col).toArgb(); textSize = labelFontPx }
                        drawContext.canvas.nativeCanvas.drawText(formatCompactOscillator(curVal), lblX, curY + labelFontPx * 0.35f, tp)
                    }
                    "obv" -> {
                        val obvVals = analysis.indicators.obv
                        var lo = Double.POSITIVE_INFINITY
                        var hi = Double.NEGATIVE_INFINITY
                        for (i in firstVisibleIdx..lastVisibleIdx) {
                            obvVals.getOrNull(i)?.let { if (it.isFinite()) { lo = min(lo, it); hi = max(hi, it) } }
                        }
                        if (!lo.isFinite() || !hi.isFinite() || hi <= lo) { lo = 0.0; hi = 1.0 }
                        val span = (hi - lo).coerceAtLeast(1e-12)
                        fun toY(v: Double): Float = (pPlotBot - ((v - lo) / span).coerceIn(0.0, 1.0) * pSpanPx).toFloat()
                        val col = bullColor
                        clipRect(left = 0f, top = pTop, right = plotW, bottom = pBot) {
                            drawLineSeries(obvVals, col, 2.0f, firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::toY)
                            if (chIdxAll in candles.indices) {
                                obvVals.getOrNull(chIdxAll)?.let { if (it.isFinite()) drawCircle(col, radius = 4f, center = Offset(barCenterX(chIdxAll), toY(it))) }
                            }
                        }
                        val curVal = obvVals.lastOrNull { it != null && it.isFinite() } ?: 0.0
                        val curY = toY(curVal).safeCoerceIn(pTop + pillH * 0.5f + 2f, pBot - pillH * 0.5f - 2f)
                        badgeRectPaint.color = col.toArgb()
                        drawContext.canvas.nativeCanvas.drawRoundRect(plotW + 2f, curY - pillH * 0.5f, plotW + tagW, curY + pillH * 0.5f, 6f, 6f, badgeRectPaint)
                        val tp = scratch.rsiTagPaint.apply { color = contrastInkFor(col).toArgb(); textSize = labelFontPx }
                        drawContext.canvas.nativeCanvas.drawText(Formatters.formatVolume(curVal), lblX, curY + labelFontPx * 0.35f, tp)
                    }
                    else -> if (paneId.startsWith("pine:")) {
                        val sid = paneId.removePrefix("pine:")
                        val out = pinePaneOutputs.firstOrNull { it.scriptId == sid }
                        if (out != null) {
                            var lo = Double.POSITIVE_INFINITY
                            var hi = Double.NEGATIVE_INFINITY
                            out.hlines.forEach { hl ->
                                if (hl.value.isFinite()) { lo = min(lo, hl.value); hi = max(hi, hl.value) }
                            }
                            for (plot in out.plots) {
                                if (plot.forceOverlay) continue
                                for (i in firstVisibleIdx..lastVisibleIdx) {
                                    plot.values.getOrNull(i)?.let { v -> if (v.isFinite()) { lo = min(lo, v); hi = max(hi, v) } }
                                }
                                if (plot.style == "histogram" || plot.style == "columns") {
                                    lo = min(lo, 0.0); hi = max(hi, 0.0)
                                }
                            }
                            if (!lo.isFinite() || !hi.isFinite() || hi <= lo) { lo = 0.0; hi = 1.0 }
                            val pad = (hi - lo) * 0.08
                            val minB = lo - pad
                            val maxB = hi + pad
                            val span = (maxB - minB).coerceAtLeast(1e-12)
                            fun toY(v: Double): Float = (pPlotBot - ((v - minB) / span).coerceIn(0.0, 1.0) * pSpanPx).toFloat()
                            clipRect(left = 0f, top = pTop, right = plotW, bottom = pBot) {
                                out.hlines.forEach { hl ->
                                    val hy = toY(hl.value)
                                    drawLine(Color(hl.colorArgb), Offset(0f, hy), Offset(plotW, hy), strokeWidth = hl.width.toFloat().coerceIn(1f, 3f), pathEffect = if (hl.dashed) dashEffect else null)
                                }
                                val barW = (barWidthPx * 0.58f).coerceAtLeast(1.2f)
                                for (plot in out.plots) {
                                    if (plot.forceOverlay) continue
                                    val baseCol = Color(plot.colorArgb)
                                    when (plot.style) {
                                        "histogram", "columns" -> {
                                            val y0 = toY(0.0)
                                            for (i in firstVisibleIdx..lastVisibleIdx) {
                                                val v = plot.values.getOrNull(i) ?: continue
                                                val yv = toY(v)
                                                val c = plot.colorsArgb.getOrNull(i)?.let { Color(it) } ?: baseCol
                                                drawRect(c.copy(alpha = 0.72f), Offset(barCenterX(i) - barW * 0.5f, min(y0, yv)), Size(barW, abs(y0 - yv).coerceAtLeast(1f)))
                                            }
                                        }
                                        "circles", "cross" -> {
                                            for (i in firstVisibleIdx..lastVisibleIdx) {
                                                val v = plot.values.getOrNull(i) ?: continue
                                                val c = plot.colorsArgb.getOrNull(i)?.let { Color(it) } ?: baseCol
                                                drawCircle(c, radius = (plot.lineWidth + 1f).coerceIn(2f, 4.5f), center = Offset(barCenterX(i), toY(v)))
                                            }
                                        }
                                        else -> {
                                            drawLineSeries(plot.values, baseCol, plot.lineWidth.toFloat().coerceIn(1.3f, 3.2f), firstVisibleIdx, lastVisibleIdx, scratch.linePath, ::barCenterX, ::toY)
                                        }
                                    }
                                }
                            }
                            val primary = out.plots.firstOrNull { !it.forceOverlay }
                            val curVal = primary?.values?.lastOrNull { it != null && it.isFinite() }
                            if (primary != null && curVal != null) {
                                val pCol = Color(primary.colorArgb)
                                val curY = toY(curVal).safeCoerceIn(pTop + pillH * 0.5f + 2f, pBot - pillH * 0.5f - 2f)
                                badgeRectPaint.color = pCol.toArgb()
                                drawContext.canvas.nativeCanvas.drawRoundRect(plotW + 2f, curY - pillH * 0.5f, plotW + tagW, curY + pillH * 0.5f, 6f, 6f, badgeRectPaint)
                                val tp = scratch.rsiTagPaint.apply { color = contrastInkFor(pCol).toArgb(); textSize = labelFontPx }
                                drawContext.canvas.nativeCanvas.drawText(formatCompactOscillator(curVal), lblX, curY + labelFontPx * 0.35f, tp)
                            }
                        }
                    }
                }
            }

            // Axis dividers
            drawLine(chartHairline, Offset(plotW, 0f), Offset(plotW, totalPlotHeightPx), strokeWidth = 1.4f)
            drawLine(chartHairline, Offset(0f, totalPlotHeightPx), Offset(size.width, totalPlotHeightPx), strokeWidth = 1.4f)

            // 12. Free X/Y Crosshair Overlay (exact cursor price, NO forced snap to close!)
            val activeChPrice = crosshairPrice
            if (crosshairIndex in candles.indices && activeChPrice != null) {
                val c = candles[crosshairIndex]
                val cx = barCenterX(crosshairIndex).coerceIn(0f, plotW)
                val cy = priceToY(activeChPrice).safeCoerceIn(0f, mainHeightPx)
                val lineCol = chartTextSecondary.copy(alpha = 0.80f)
                drawLine(lineCol, Offset(cx, 0f), Offset(cx, totalPlotHeightPx), strokeWidth = 1.3f, pathEffect = crosshairEffect)
                drawLine(lineCol, Offset(0f, cy), Offset(plotW, cy), strokeWidth = 1.3f, pathEffect = crosshairEffect)
                drawCircle(chartTextPrimary, radius = 4.5f, center = Offset(cx, cy))
                val pillBg = if (isCanvasDark) Color(0xFF2B3240) else Color(0xFF1F2430)
                drawAxisPricePill(
                    price = activeChPrice,
                    y = cy,
                    plotW = plotW,
                    tagW = tagW,
                    mainH = mainHeightPx,
                    meta = analysis.meta,
                    bgColor = pillBg,
                    textColor = Color.White,
                    densityScale = density.density,
                    scratch = scratch,
                )
                drawAxisTimePill(
                    timeMs = c.openTime,
                    x = cx,
                    plotW = plotW,
                    totalPlotH = totalPlotHeightPx,
                    timeAxisH = timeAxisHeightPx,
                    bgColor = pillBg,
                    densityScale = density.density,
                    scratch = scratch,
                )
            } else if (externalCrosshairIdx in candles.indices) {
                val c = candles[externalCrosshairIdx]
                val cx = barCenterX(externalCrosshairIdx)
                if (cx in 0f..plotW) {
                    val cy = priceToY(c.close).safeCoerceIn(0f, mainHeightPx)
                    val lineCol = chartTextSecondary.copy(alpha = 0.65f)
                    drawLine(lineCol, Offset(cx, 0f), Offset(cx, totalPlotHeightPx), strokeWidth = 1.2f, pathEffect = dashEffect)
                    drawCircle(chartTextPrimary.copy(alpha = 0.85f), radius = 3.8f, center = Offset(cx, cy))
                    val pillBg = if (isCanvasDark) Color(0xFF2B3240) else Color(0xFF1F2430)
                    drawAxisTimePill(
                        timeMs = c.openTime,
                        x = cx,
                        plotW = plotW,
                        totalPlotH = totalPlotHeightPx,
                        timeAxisH = timeAxisHeightPx,
                        bgColor = pillBg,
                        densityScale = density.density,
                        scratch = scratch,
                    )
                }
            }

            // 13. Axis Tick Labels (suppressed cleanly underneath ALL axis pills — live, crosshair, alerts, drawings)
            val lblPad = labelFontPx * 0.58f
            val axisLblX = plotW + with(density) { 6.dp.toPx() }
            for (mark in priceMarks) {
                val y = priceToY(mark.value)
                if (y in (lblPad + 2f)..(mainHeightPx - lblPad - 2f)) {
                    if (!scratch.overlapsPriceAxis(y - lblPad, y + lblPad)) {
                        val tickText = PriceScaleTransform.formatTick(mark.value, scaleRefPrice, scaleMode) {
                            Formatters.formatPrice(it, analysis.meta)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            tickText,
                            axisLblX,
                            y + labelFontPx * 0.35f,
                            if (mark.bold) axisPaintBold else axisPaintRegular,
                        )
                    }
                }
            }
            var lastTimeRight = -999f
            val timeBaselineY = totalPlotHeightPx + with(density) { 17.dp.toPx() }
            val minTimeGapPx = with(density) { 8.dp.toPx() }
            for (lbl in timeLabels) {
                val x = barCenterX(lbl.index)
                if (x in 4f..(plotW - 4f)) {
                    val p = if (lbl.bold) axisPaintBold else axisPaintRegular
                    val tw = p.measureText(lbl.text)
                    val clampedX = (x - tw * 0.5f).safeCoerceIn(2f, plotW - tw - 2f)
                    val rightX = clampedX + tw
                    if (clampedX >= lastTimeRight + minTimeGapPx && !scratch.overlapsTimeAxis(clampedX, rightX)) {
                        drawContext.canvas.nativeCanvas.drawText(lbl.text, clampedX, timeBaselineY, p)
                        lastTimeRight = rightX
                    }
                }
            }
        }

        // Interactive Hitbox 1: Main Chart Area (Unified pan + 2-finger pinch zoom + long-press crosshair + double-tap reset)
        val plotW_dp = with(density) { plotWidthPx.toDp() }
        val totalPlotH_dp = with(density) { totalPlotHeightPx.toDp() }
        val mainH_dp = with(density) { mainHeightPx.toDp() }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .width(plotW_dp)
                .height(totalPlotH_dp)
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    val dragCommitDistPx = with(density) { 18.dp.toPx() }
                    val handleRadiusPx = with(density) { 28.dp.toPx() }
                    val strokeRadiusPx = with(density) { 22.dp.toPx() }
                    val weakMagnetPx = with(density) { 26.dp.toPx() }
                    val longPressMs = 380L
                    var lastTapUpTime = 0L

                    fun currentLeftF(): Float {
                        val vis = curPlotWidthPx / barWidthPx
                        return ((curCandleCount - 1) + rightMarginBars) - vis
                    }

                    fun toScreenCurrent(pt: ChartPoint): Offset {
                        val leftF = currentLeftF()
                        val barF = DrawingMath.timeToBarFloat(pt.timeMs, curCandles, curTimeframeMs)
                        val sx = ((barF - leftF) * barWidthPx) + (barWidthPx * 0.5f)
                        val sy = priceToYWith(pt.price, curTopPrice, curBottomPrice, curMainHeightPx, curUseLog)
                        return Offset(sx, sy)
                    }

                    fun resolveSnap(pos: Offset, applyMagnet: Boolean): SnapResult {
                        val leftF = currentLeftF()
                        val barF = ((pos.x - barWidthPx * 0.5f) / barWidthPx) + leftF
                        val clampedY = pos.y.coerceIn(0f, curMainHeightPx)
                        val rawTime = DrawingMath.barFloatToTimeMs(barF, curCandles, curTimeframeMs)
                        val rawPrice = yToPrice(clampedY, curTopPrice, curBottomPrice, curMainHeightPx, curUseLog)
                        val rawPt = ChartPoint(rawTime, rawPrice)
                        val prefs = curDrawingPrefs
                        return if (!applyMagnet || prefs.magnetMode == MagnetMode.OFF) {
                            SnapResult(rawPt, null, null)
                        } else {
                            DrawingGeometry.snapPoint(
                                pointer = Offset(pos.x, clampedY),
                                tappedBarFloat = barF,
                                rawPoint = rawPt,
                                candles = curCandles,
                                magnetMode = prefs.magnetMode,
                                barCenterX = { idx -> ((idx - leftF) * barWidthPx) + (barWidthPx * 0.5f) },
                                priceToY = { p -> priceToYWith(p, curTopPrice, curBottomPrice, curMainHeightPx, curUseLog) },
                                weakRadiusPx = weakMagnetPx,
                            )
                        }
                    }

                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        cancelFling()
                        onPaneFocused()
                        val downTime = System.currentTimeMillis()
                        val downPos = firstDown.position
                        velocityTracker.resetTracking()
                        velocityTracker.addPosition(firstDown.uptimeMillis, downPos)
                        val inMainPlot = downPos.y <= curMainHeightPx
                        val tool = curActiveTool
                        val prefs = curDrawingPrefs

                        var movedPastSlop = false
                        var isCrosshairScrub = curCrosshairLocked
                        var startedCrosshairScrubThisGesture = false
                        var isMultiTouch = false
                        var alertDragHapticFired = false
                        var lastCrosshairSnapOffset: Offset? = null

                        // Interactive drawing / editing modes determined at down
                        val isPlacingShape = tool != DrawToolType.NONE && tool != DrawToolType.ERASER && !tool.isFreehand && inMainPlot
                        val isFreehand = tool.isFreehand && inMainPlot
                        val isEraser = tool == DrawToolType.ERASER && inMainPlot

                        val hitAtDown = if (tool == DrawToolType.NONE && inMainPlot && !prefs.hideAllDrawings) {
                            DrawingGeometry.hitTest(
                                pointer = downPos,
                                drawings = curDrawings,
                                selectedId = curSelectedId,
                                toScreen = ::toScreenCurrent,
                                plotWidth = curPlotWidthPx,
                                mainHeight = curMainHeightPx,
                                priceToY = { p -> priceToYWith(p, curTopPrice, curBottomPrice, curMainHeightPx, curUseLog) },
                                handleRadiusPx = handleRadiusPx,
                                strokeRadiusPx = strokeRadiusPx,
                            )
                        } else null

                        val hitDrawing = hitAtDown?.let { h -> curDrawings.firstOrNull { it.id == h.drawingId } }
                        val canEditHit = hitDrawing != null && !hitDrawing.locked && !prefs.lockAllDrawings
                        val dragHandle = if (canEditHit && hitAtDown is DrawingHit.Handle) hitAtDown else null
                        val alertLineHitPx = with(density) { 14.dp.toPx() }
                        val alertPillHitPx = with(density) { 22.dp.toPx() }
                        val alertPillZoneX = curPlotWidthPx - with(density) { 96.dp.toPx() }
                        val dragAlert = if (tool == DrawToolType.NONE && inMainPlot && dragHandle == null && !isCrosshairScrub) {
                            curAlerts.filter { !it.triggered }.minByOrNull { al ->
                                abs(downPos.y - priceToYWith(al.targetPrice, curTopPrice, curBottomPrice, curMainHeightPx, curUseLog))
                            }?.takeIf { al ->
                                val ay = priceToYWith(al.targetPrice, curTopPrice, curBottomPrice, curMainHeightPx, curUseLog)
                                val tol = if (downPos.x >= alertPillZoneX) alertPillHitPx else alertLineHitPx
                                abs(downPos.y - ay) <= tol && (downPos.x >= alertPillZoneX || hitDrawing == null)
                            }
                        } else null
                        val dragBodyId = if (dragAlert == null && canEditHit && hitAtDown is DrawingHit.Body && hitAtDown.drawingId == curSelectedId) {
                            hitAtDown.drawingId
                        } else null
                        val dragBodyStartScreen = if (dragBodyId != null && hitDrawing != null) {
                            hitDrawing.points.map(::toScreenCurrent)
                        } else emptyList()
                        var latestEditedPoints: List<ChartPoint>? = null
                        var latestAlertPrice: Double? = null
                        var downSnap: SnapResult? = null

                        if (isPlacingShape) {
                            if (tool == DrawToolType.MEASURE) measurePoints = null
                            val snap = resolveSnap(downPos, applyMagnet = true)
                            downSnap = snap
                            liveDraftPoint = snap.point
                            liveSnapOffset = snap.snappedOffset
                        } else if (isFreehand) {
                            val pt = resolveSnap(downPos, applyMagnet = false).point
                            freehandStroke = listOf(pt)
                        } else if (dragHandle != null && hitDrawing != null) {
                            val pt = hitDrawing.points.getOrNull(dragHandle.index)
                            liveDraftPoint = pt
                            isCrosshairScrub = false
                        } else if (dragAlert != null) {
                            liveDragAlertId = dragAlert.id
                            liveDragAlertPrice = dragAlert.targetPrice
                            latestAlertPrice = dragAlert.targetPrice
                            isCrosshairScrub = false
                        } else if (isCrosshairScrub) {
                            val snap = resolveSnap(downPos, applyMagnet = prefs.magnetMode != MagnetMode.OFF)
                            val leftF = currentLeftF()
                            val idx = floor(((downPos.x - barWidthPx * 0.5f) / barWidthPx) + leftF + 0.5f).toInt().coerceIn(0, curCandleCount - 1)
                            crosshairIndex = idx
                            crosshairPrice = snap.point.price
                            curOnCrosshairTimeChanged(curCandles.getOrNull(idx)?.openTime)
                            showCrosshairPlusMenu = false
                        }

                        while (true) {
                            val canTriggerLongPress = !movedPastSlop &&
                                !isCrosshairScrub &&
                                !isMultiTouch &&
                                !isFreehand &&
                                !isPlacingShape &&
                                dragHandle == null &&
                                dragAlert == null &&
                                dragBodyId == null &&
                                !isEraser
                            val event = if (canTriggerLongPress) {
                                val remaining = (longPressMs - (System.currentTimeMillis() - downTime)).coerceAtLeast(1L)
                                withTimeoutOrNull(remaining) { awaitPointerEvent() }
                            } else {
                                awaitPointerEvent()
                            }
                            if (event == null) {
                                // Long-press fired while finger stayed completely still: lock TradingView-style crosshair immediately.
                                isCrosshairScrub = true
                                startedCrosshairScrubThisGesture = true
                                crosshairPinned = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val snap = resolveSnap(downPos, applyMagnet = prefs.magnetMode != MagnetMode.OFF)
                                lastCrosshairSnapOffset = snap.snappedOffset
                                val leftF = currentLeftF()
                                val idx = floor(((downPos.x - barWidthPx * 0.5f) / barWidthPx) + leftF + 0.5f).toInt().coerceIn(0, curCandleCount - 1)
                                crosshairIndex = idx
                                crosshairPrice = snap.point.price
                                curOnCrosshairTimeChanged(curCandles.getOrNull(idx)?.openTime)
                                showCrosshairPlusMenu = false
                                continue
                            }
                            val activeChanges = event.changes.filter { it.pressed }
                            if (activeChanges.isEmpty()) {
                                val upTime = System.currentTimeMillis()
                                when {
                                    isFreehand && !isMultiTouch -> {
                                        if (movedPastSlop && freehandStroke.size >= 2) {
                                            val simplified = DrawingGeometry.simplifyStroke(
                                                points = freehandStroke,
                                                toScreen = ::toScreenCurrent,
                                                epsilonPx = 2.0f,
                                            )
                                            onCommitNewDrawing(tool, simplified)
                                        }
                                        freehandStroke = emptyList()
                                    }
                                    isPlacingShape && !isMultiTouch -> {
                                        val finalPt = liveDraftPoint ?: downSnap?.point
                                        if (finalPt != null) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (tool.requiredPoints == 1) {
                                                if (tool == DrawToolType.LONG_POSITION || tool == DrawToolType.SHORT_POSITION) {
                                                    val anchors = DrawingGeometry.buildPositionAnchors(
                                                        entry = finalPt,
                                                        isLong = tool == DrawToolType.LONG_POSITION,
                                                        candles = curCandles,
                                                        timeframeMs = curTimeframeMs,
                                                        topPrice = curTopPrice,
                                                        bottomPrice = curBottomPrice,
                                                        visibleBarsFloat = curVisibleBarsFloat,
                                                    )
                                                    onCommitNewDrawing(tool, anchors)
                                                } else {
                                                    onCommitNewDrawing(tool, listOf(finalPt))
                                                }
                                            } else if (liveDragAnchorStart != null) {
                                                val p1 = liveDragAnchorStart!!
                                                if (tool == DrawToolType.MEASURE) {
                                                    measurePoints = p1 to finalPt
                                                    onUpdatePendingPoints(emptyList())
                                                } else if (tool.requiredPoints == 2) {
                                                    onCommitNewDrawing(tool, listOf(p1, finalPt))
                                                } else {
                                                    onUpdatePendingPoints(listOf(p1, finalPt))
                                                }
                                            } else {
                                                val nextPending = curPendingPoints + finalPt
                                                if (nextPending.size >= tool.requiredPoints) {
                                                    if (tool == DrawToolType.MEASURE) {
                                                        measurePoints = nextPending[0] to nextPending[1]
                                                        onUpdatePendingPoints(emptyList())
                                                    } else {
                                                        onCommitNewDrawing(tool, nextPending.take(tool.requiredPoints))
                                                    }
                                                } else {
                                                    onUpdatePendingPoints(nextPending)
                                                }
                                            }
                                        }
                                        liveDraftPoint = null
                                        liveDragAnchorStart = null
                                        liveSnapOffset = null
                                    }
                                    dragHandle != null -> {
                                        latestEditedPoints?.let { onUpdateDrawingLive(dragHandle.drawingId, it, true) }
                                        liveDraftPoint = null
                                        liveSnapOffset = null
                                    }
                                    dragAlert != null -> {
                                        if (movedPastSlop) {
                                            latestAlertPrice?.let { newP ->
                                                if (newP.isFinite() && newP > 0.0) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onUpdatePriceAlert(dragAlert.id, newP)
                                                }
                                            }
                                        }
                                        liveDragAlertId = null
                                        liveDragAlertPrice = null
                                    }
                                    dragBodyId != null && movedPastSlop -> {
                                        latestEditedPoints?.let { onUpdateDrawingLive(dragBodyId, it, true) }
                                    }
                                    startedCrosshairScrubThisGesture -> {
                                        // TradingView-style: leave crosshair pinned on finger-lift until user taps elsewhere.
                                        crosshairPinned = true
                                    }
                                    !movedPastSlop && !isMultiTouch -> {
                                        if (isEraser && !prefs.hideAllDrawings) {
                                            val eraseHit = DrawingGeometry.hitTest(
                                                pointer = downPos,
                                                drawings = curDrawings,
                                                selectedId = curSelectedId,
                                                toScreen = ::toScreenCurrent,
                                                plotWidth = curPlotWidthPx,
                                                mainHeight = curMainHeightPx,
                                                priceToY = { p -> priceToYWith(p, curTopPrice, curBottomPrice, curMainHeightPx, curUseLog) },
                                                handleRadiusPx = handleRadiusPx,
                                                strokeRadiusPx = strokeRadiusPx,
                                            )
                                            eraseHit?.let { onEraseDrawing(it.drawingId) }
                                        } else if (measurePoints != null) {
                                            measurePoints = null
                                        } else if (hitAtDown != null) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectDrawing(hitAtDown.drawingId)
                                            crosshairIndex = -1
                                            crosshairPrice = null
                                            crosshairPinned = false
                                            curOnCrosshairTimeChanged(null)
                                            showCrosshairPlusMenu = false
                                        } else if (curSelectedId != null) {
                                            onSelectDrawing(null)
                                        } else if (!curCrosshairLocked && (crosshairPinned || crosshairIndex >= 0)) {
                                            // Single tap anywhere dismisses the pinned crosshair.
                                            crosshairPinned = false
                                            crosshairIndex = -1
                                            crosshairPrice = null
                                            curOnCrosshairTimeChanged(null)
                                            showCrosshairPlusMenu = false
                                            lastTapUpTime = 0L
                                        } else if (!curCrosshairLocked && upTime - lastTapUpTime < 280L) {
                                            cancelFling()
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            rightMarginBars = 4.5f
                                            barWidthPx = defaultBarWidthPx
                                            yAutoScale = true
                                            crosshairIndex = -1
                                            crosshairPrice = null
                                            crosshairPinned = false
                                            curOnCrosshairTimeChanged(null)
                                            lastTapUpTime = 0L
                                        } else {
                                            if (curCrosshairLocked && inMainPlot) {
                                                // Tap anywhere while Crosshair mode ON places free (x, y) cursor
                                                val snap = resolveSnap(downPos, applyMagnet = prefs.magnetMode != MagnetMode.OFF)
                                                val leftF = currentLeftF()
                                                val idx = floor(((downPos.x - barWidthPx * 0.5f) / barWidthPx) + leftF + 0.5f).toInt().coerceIn(0, curCandleCount - 1)
                                                crosshairIndex = idx
                                                crosshairPrice = snap.point.price
                                                curOnCrosshairTimeChanged(curCandles.getOrNull(idx)?.openTime)
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            lastTapUpTime = upTime
                                        }
                                    }
                                    movedPastSlop && !isMultiTouch && !isCrosshairScrub && !isFreehand && !isPlacingShape -> {
                                        val minFlingVx = with(density) { 120.dp.toPx() }
                                        val maxFlingVx = with(density) { 6000.dp.toPx() }
                                        val rawVx = velocityTracker.calculateVelocity().x
                                        if (abs(rawVx) >= minFlingVx) {
                                            val startVx = rawVx.coerceIn(-maxFlingVx, maxFlingVx)
                                            flingJob = flingScope.launch {
                                                var prevX = 0f
                                                flingAnimatable.snapTo(0f)
                                                flingAnimatable.animateDecay(
                                                    initialVelocity = startVx,
                                                    animationSpec = exponentialDecay(frictionMultiplier = 1.9f),
                                                ) {
                                                    val dx = value - prevX
                                                    prevX = value
                                                    if (dx != 0f) {
                                                        val moved = panHorizontal(dx)
                                                        if (!moved) {
                                                            cancelFling()
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                break
                            }

                            if (activeChanges.size >= 2) {
                                cancelFling()
                                isMultiTouch = true
                                isCrosshairScrub = false
                                startedCrosshairScrubThisGesture = false
                                liveDraftPoint = null
                                liveDragAnchorStart = null
                                liveSnapOffset = null
                                liveDragAlertId = null
                                liveDragAlertPrice = null
                                freehandStroke = emptyList()
                                val zoom = event.calculateZoom()
                                val pan = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                if (zoom != 1f) zoomBarsAround(zoom, centroid.x)
                                if (pan.x != 0f) panHorizontal(pan.x)
                                if (pan.y != 0f && !curYAuto) panVertical(pan.y)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else {
                                val change = activeChanges[0]
                                val elapsed = System.currentTimeMillis() - downTime
                                val distFromDown = (change.position - downPos).getDistance()

                                when {
                                    isFreehand -> {
                                        if (distFromDown >= touchSlop) movedPastSlop = true
                                        val last = freehandStroke.lastOrNull()
                                        val lastScreen = last?.let(::toScreenCurrent)
                                        if (lastScreen == null || hypot(change.position.x - lastScreen.x, change.position.y - lastScreen.y) >= 4f) {
                                            freehandStroke = freehandStroke + resolveSnap(change.position, applyMagnet = false).point
                                        }
                                        if (change.positionChanged()) change.consume()
                                    }
                                    isPlacingShape -> {
                                        val snap = resolveSnap(change.position, applyMagnet = true)
                                        if (snap.snappedOffset != null && snap.snappedOffset != liveSnapOffset) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        if (curPendingPoints.isEmpty() && tool.requiredPoints >= 2 && distFromDown >= dragCommitDistPx && liveDragAnchorStart == null) {
                                            liveDragAnchorStart = downSnap?.point ?: snap.point
                                        }
                                        liveDraftPoint = snap.point
                                        liveSnapOffset = snap.snappedOffset
                                        if (change.positionChanged()) change.consume()
                                    }
                                    dragHandle != null && hitDrawing != null -> {
                                        val snap = resolveSnap(change.position, applyMagnet = true)
                                        if (snap.snappedOffset != null && snap.snappedOffset != liveSnapOffset) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        liveDraftPoint = snap.point
                                        liveSnapOffset = snap.snappedOffset
                                        val nextPts = if (hitDrawing.tool == DrawToolType.LONG_POSITION || hitDrawing.tool == DrawToolType.SHORT_POSITION) {
                                            DrawingGeometry.updatePositionHandle(
                                                points = hitDrawing.points,
                                                handleIdx = dragHandle.index,
                                                newPt = snap.point,
                                                isLong = hitDrawing.tool == DrawToolType.LONG_POSITION,
                                            )
                                        } else {
                                            hitDrawing.points.toMutableList().apply {
                                                if (dragHandle.index in indices) this[dragHandle.index] = snap.point
                                            }
                                        }
                                        latestEditedPoints = nextPts
                                        onUpdateDrawingLive(dragHandle.drawingId, nextPts, false)
                                        if (change.positionChanged()) change.consume()
                                    }
                                    dragAlert != null -> {
                                        if (distFromDown >= touchSlop) movedPastSlop = true
                                        if (movedPastSlop) {
                                            if (!alertDragHapticFired) {
                                                alertDragHapticFired = true
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            val clampedY = change.position.y.coerceIn(0f, curMainHeightPx)
                                            val newPrice = yToPrice(clampedY, curTopPrice, curBottomPrice, curMainHeightPx, curUseLog)
                                            if (newPrice.isFinite() && newPrice > 0.0) {
                                                latestAlertPrice = newPrice
                                                liveDragAlertPrice = newPrice
                                            }
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                    dragBodyId != null && dragBodyStartScreen.isNotEmpty() -> {
                                        if (distFromDown >= touchSlop) movedPastSlop = true
                                        if (movedPastSlop) {
                                            val totalDx = change.position.x - downPos.x
                                            val totalDy = change.position.y - downPos.y
                                            val leftF = currentLeftF()
                                            val shifted = dragBodyStartScreen.map { sp ->
                                                val nx = sp.x + totalDx
                                                val ny = sp.y + totalDy
                                                val barF = ((nx - barWidthPx * 0.5f) / barWidthPx) + leftF
                                                val nTime = DrawingMath.barFloatToTimeMs(barF, curCandles, curTimeframeMs)
                                                val nPrice = yToPrice(ny, curTopPrice, curBottomPrice, curMainHeightPx, curUseLog)
                                                ChartPoint(nTime, nPrice)
                                            }
                                            latestEditedPoints = shifted
                                            onUpdateDrawingLive(dragBodyId, shifted, false)
                                            if (change.positionChanged()) change.consume()
                                        }
                                    }
                                    else -> {
                                        if (!movedPastSlop && !isCrosshairScrub && !isMultiTouch && elapsed >= longPressMs && distFromDown < touchSlop && !isEraser) {
                                            isCrosshairScrub = true
                                            startedCrosshairScrubThisGesture = true
                                            crosshairPinned = true
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            showCrosshairPlusMenu = false
                                        }
                                        val delta = change.position - change.previousPosition
                                        if (isCrosshairScrub) {
                                            val snap = resolveSnap(change.position, applyMagnet = prefs.magnetMode != MagnetMode.OFF)
                                            if (snap.snappedOffset != null && snap.snappedOffset != lastCrosshairSnapOffset) {
                                                lastCrosshairSnapOffset = snap.snappedOffset
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            val leftF = currentLeftF()
                                            val idx = floor(((change.position.x - barWidthPx * 0.5f) / barWidthPx) + leftF + 0.5f).toInt().coerceIn(0, curCandleCount - 1)
                                            crosshairIndex = idx
                                            crosshairPrice = snap.point.price
                                            curOnCrosshairTimeChanged(curCandles.getOrNull(idx)?.openTime)
                                            if (change.positionChanged()) change.consume()
                                        } else {
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            if (distFromDown >= touchSlop) movedPastSlop = true
                                            if (movedPastSlop) {
                                                if (delta.x != 0f) panHorizontal(delta.x)
                                                if (delta.y != 0f && !curYAuto) panVertical(delta.y)
                                                if (change.positionChanged()) change.consume()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
        )

        // Interactive Hitbox 2: Right Price Axis ("side numbers") — drag UP/DOWN to zoom Y, double-tap to Auto
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .width(axisRightDp)
                .height(mainH_dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { yDragging = true },
                        onDragEnd = { yDragging = false },
                        onDragCancel = { yDragging = false },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            zoomPriceAxis(dragAmount)
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            yAutoScale = true
                            manualTopPrice = 0.0
                            manualBottomPrice = 0.0
                        },
                    )
                },
        )

        // Interactive Hitbox 3: Bottom Time Axis — drag LEFT/RIGHT to zoom X, double-tap to Reset X
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .width(plotW_dp)
                .height(timeAxisDp)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        cancelFling()
                        val zoomFactor = exp((dragAmount * 0.0055).coerceIn(-0.35, 0.35)).toFloat()
                        zoomBarsAround(zoomFactor, curPlotWidthPx)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            cancelFling()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rightMarginBars = 4.5f
                            barWidthPx = defaultBarWidthPx
                        },
                    )
                },
        )

        // Interactive Hitbox 4: Draggable Horizontal Splitter between Main Plot & RSI Pane
        if (showRsi) {
            val splitterCenterDp = with(density) { (mainHeightPx - 10f).toDp() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = splitterCenterDp)
                    .width(plotW_dp + axisRightDp)
                    .height(20.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                val stNow = curSettings.style
                                draggingRsiFrac = if (stNow.rsiCollapsed) 0.14f else if (stNow.rsiMaximized) 0.72f else stNow.rsiHeightFraction
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val totalH = curTotalPlotHeightPx.coerceAtLeast(120f)
                                val base = draggingRsiFrac ?: curSettings.style.rsiHeightFraction
                                val next = (base - dragAmount / totalH).coerceIn(0.12f, 0.72f)
                                draggingRsiFrac = next
                            },
                            onDragEnd = {
                                val finalFrac = draggingRsiFrac
                                draggingRsiFrac = null
                                if (finalFrac != null) {
                                    onUpdateSettings(
                                        curSettings.copy(
                                            style = curSettings.style.copy(
                                                rsiHeightFraction = finalFrac.coerceIn(0.12f, 0.72f),
                                                rsiCollapsed = false,
                                                rsiMaximized = false,
                                            ),
                                        ),
                                    )
                                }
                            },
                            onDragCancel = { draggingRsiFrac = null },
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val stNow = curSettings.style
                                onUpdateSettings(
                                    curSettings.copy(
                                        style = stNow.copy(
                                            rsiCollapsed = !stNow.rsiCollapsed,
                                            rsiMaximized = false,
                                        ),
                                    ),
                                )
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (draggingRsiFrac != null) chartTextSecondary else chartHairline.copy(alpha = 0.85f),
                        ),
                )
            }
        }

        // Floating '+' quick-action button on the Crosshair horizontal line (44dp hit target, crisp 22dp circle)
        val chPriceNow = crosshairPrice
        if (crosshairIndex in candles.indices && chPriceNow != null) {
            val chY = priceToY(chPriceNow).safeCoerceIn(22f * density.density, (mainHeightPx - 22f * density.density).coerceAtLeast(22f * density.density))
            val plusTopDp = with(density) { (chY - 22f * density.density).coerceAtLeast(0f).toDp() }
            val plusLeftDp = with(density) { (plotWidthPx - 44f * density.density).coerceAtLeast(0f).toDp() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = plusLeftDp, top = plusTopDp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showCrosshairPlusMenu = true
                        },
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isCanvasDark) Color(0xFF2B3240) else Color(0xFF1F2430))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                DropdownMenu(
                    expanded = showCrosshairPlusMenu,
                    onDismissRequest = { showCrosshairPlusMenu = false },
                    containerColor = DvColors.BgElevated,
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Horizontal Line @ ${Formatters.formatPrice(chPriceNow, analysis.meta)}",
                                color = DvColors.TextPrimary,
                                fontSize = 12.5.sp,
                            )
                        },
                        onClick = {
                            showCrosshairPlusMenu = false
                            onQuickHorizontalLine(chPriceNow)
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Price Alert @ ${Formatters.formatPrice(chPriceNow, analysis.meta)}",
                                color = DvColors.OrangeFast,
                                fontSize = 12.5.sp,
                            )
                        },
                        onClick = {
                            showCrosshairPlusMenu = false
                            onQuickPriceAlert(chPriceNow)
                        },
                    )
                }
            }
        }

        // Top OHLCV & Indicator Legends Overlay (opaque scrim, reserves Reset pill width, tabular mono)
        val monoTabularStyle = remember { TextStyle(fontFamily = OpenChartMono, fontFeatureSettings = "tnum") }
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 6.dp, top = 4.dp, end = axisRightDp + 6.dp + resetReserveDp)
                .clip(RoundedCornerShape(5.dp))
                .background(canvasBgColor.copy(alpha = 0.92f))
                .onSizeChanged {
                    legendWidthPx = it.width.toFloat()
                    legendHeightPx = it.height.toFloat()
                }
                .padding(horizontal = 5.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            if (style.showOhlcv) {
                val isBull = activeCandle.close >= prevCandle.close
                val valColor = if (isBull) bullColor else bearColor
                val delta = activeCandle.close - prevCandle.close
                val sign = if (delta >= 0.0) "+" else ""
                Text(
                    text = "O${Formatters.formatPrice(activeCandle.open, analysis.meta)}  H${Formatters.formatPrice(activeCandle.high, analysis.meta)}  L${Formatters.formatPrice(activeCandle.low, analysis.meta)}  C${Formatters.formatPrice(activeCandle.close, analysis.meta)}",
                    color = valColor,
                    style = monoTabularStyle.copy(fontSize = if (compact) 8.5.sp else 9.5.sp),
                    maxLines = 1,
                    softWrap = false,
                )
                if (!compact) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$sign${Formatters.formatPrice(delta, analysis.meta)} (${Formatters.formatChangePct(prevCandle.close, activeCandle.close)})",
                            color = valColor,
                            style = monoTabularStyle.copy(fontSize = 9.5.sp),
                            maxLines = 1,
                        )
                        if (activeCandle.volume > 0.0) {
                            Text(
                                text = "Vol ${Formatters.formatVolume(activeCandle.volume)}",
                                color = chartTextSecondary,
                                style = monoTabularStyle.copy(fontSize = 9.5.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .heightIn(min = if (compact) 24.dp else 30.dp)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleLegendCollapse()
                        }
                        .padding(horizontal = 3.dp),
                ) {
                    Text(
                        text = if (settings.collapseChartLegend) "⌄" else "⌃",
                        color = chartTextSecondary,
                        fontSize = if (compact) 11.sp else 12.sp,
                    )
                    if (!settings.collapseChartLegend) {
                        if (settings.showOrderBlocks) {
                            Text(
                                text = if (compact) "OB ${settings.params.obSwingLength}" else "OB ${settings.params.obSwingLength}·${settings.params.obBullLimit}·${settings.params.obBearLimit} ${if (settings.params.obUseBody) "Close" else "Wick"}",
                                color = chartTextSecondary,
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                        if (settings.showEmas) {
                            Text(
                                text = "EMA ${settings.params.emaFast}/${settings.params.emaMid}/${settings.params.emaSlow}",
                                color = chartTextMuted,
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                        if (settings.showSupertrend) {
                            Text(
                                text = if (compact) "ST ${settings.params.supertrendPeriod}" else "Supertrend ${settings.params.supertrendPeriod}/${settings.params.supertrendMult}",
                                color = chartTextMuted,
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                        if (settings.showBollinger) {
                            Text(
                                text = if (compact) "BB" else "BB 20·2",
                                color = bbLineColor,
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                        if (settings.showVwap) {
                            Text(
                                text = "VWAP",
                                color = vwapColor,
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                        if (settings.showIchimoku) {
                            Text(
                                text = if (compact) "ICHI" else "Ichimoku",
                                color = chartTextMuted,
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                        if (settings.showKeltner) {
                            Text(
                                text = if (compact) "KC" else "KC 20·2",
                                color = Color(0xFFD4A373),
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                        if (settings.showDonchian) {
                            Text(
                                text = if (compact) "DC" else "DC 20",
                                color = Color(0xFF8B95A5),
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                        settings.customMas.take(if (compact) 2 else 4).forEach { ma ->
                            Text(
                                text = ma.label,
                                color = Color(ma.colorArgb),
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                        pineOverlayOutputs.take(2).forEach { po ->
                            Text(
                                text = po.shortTitle.take(12),
                                color = Color(po.plots.firstOrNull()?.colorArgb ?: 0xFFD4A373L),
                                style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (!settings.collapseChartLegend && compareSeries != null) {
                    Text(
                        text = "vs ${compareSeries.symbol} ×",
                        color = DvColors.OrangeFast,
                        style = monoTabularStyle.copy(
                            fontSize = if (compact) 9.sp else 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .heightIn(min = if (compact) 24.dp else 30.dp)
                            .clickable(onClick = onClearCompare)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // RSI Sub-pane header with opaque scrim so curves/OB shading/Div labels never collide underneath
        if (showRsi && rsiHeightPx > 12f) {
            val topDp = with(density) { (mainHeightPx + 2f).toDp() }
            val rsi = analysis.indicators.rsiMulti
            val liveRsiIdx = activeCandleIdx
            val curMean = rsi.mean.getOrNull(liveRsiIdx) ?: rsi.currentMean
            val curFast = rsi.fast.getOrNull(liveRsiIdx) ?: rsi.currentFast
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = topDp, start = 6.dp, end = axisRightDp + 6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(canvasBgColor.copy(alpha = 0.90f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "RSI ${settings.params.rsiLength}·${settings.params.rsiSteps}",
                    color = chartTextSecondary,
                    style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                )
                Text(
                    text = String.format(Locale.US, "%.1f", curMean),
                    color = rsiLineColor,
                    style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = String.format(Locale.US, "%.1f", curFast),
                    color = DvColors.OrangeFast,
                    style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp),
                )
                if (!style.rsiCollapsed) {
                    Text(
                        text = "OB ${rsi.overboughtPct.roundToInt()}%",
                        color = if (rsi.overboughtPct > 0) bearColor else chartTextMuted,
                        style = monoTabularStyle.copy(fontSize = if (compact) 8.5.sp else 9.5.sp),
                    )
                    Text(
                        text = "OS ${rsi.oversoldPct.roundToInt()}%",
                        color = if (rsi.oversoldPct > 0) bullColor else chartTextMuted,
                        style = monoTabularStyle.copy(fontSize = if (compact) 8.5.sp else 9.5.sp),
                    )
                }
            }
        }

        // Dynamic Extra Sub-pane headers with opaque scrims
        extraPaneIds.forEachIndexed { panePos, paneId ->
            if (extraPaneHeightPx <= 12f) return@forEachIndexed
            val topDp = with(density) { (macdTopPx + panePos * extraPaneHeightPx + 2f).toDp() }
            val liveIdx = activeCandleIdx
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = topDp, start = 6.dp, end = axisRightDp + 6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(canvasBgColor.copy(alpha = 0.90f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (paneId) {
                    "macd" -> {
                        val macd = analysis.indicators.macd
                        val curM = macd.macd.getOrNull(liveIdx) ?: macd.currentMacd
                        val curS = macd.signal.getOrNull(liveIdx) ?: macd.currentSignal
                        val curH = macd.histogram.getOrNull(liveIdx) ?: macd.currentHist
                        Text(if (compact) "MACD" else "MACD 12·26·9", color = chartTextSecondary, style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp))
                        Text(formatCompactOscillator(curM), color = macdLineColor, style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.SemiBold))
                        Text(formatCompactOscillator(curS), color = macdSignalColor, style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp))
                        Text(formatCompactOscillator(curH), color = if (curH >= 0.0) bullColor else bearColor, style = monoTabularStyle.copy(fontSize = if (compact) 8.5.sp else 9.5.sp))
                    }
                    "stoch_rsi" -> {
                        val sr = analysis.indicators.stochRsi
                        val curK = sr.k.getOrNull(liveIdx) ?: sr.currentK
                        val curD = sr.d.getOrNull(liveIdx) ?: sr.currentD
                        Text(if (compact) "SRSI" else "StochRSI 14·14", color = chartTextSecondary, style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp))
                        Text(String.format(Locale.US, "%.1f", curK), color = Color(0xFFD4A373), style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.SemiBold))
                        Text(String.format(Locale.US, "%.1f", curD), color = bbLineColor, style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp))
                    }
                    "atr" -> {
                        val curA = analysis.indicators.atr14.getOrNull(liveIdx) ?: analysis.indicators.atr14.lastOrNull { it != null } ?: 0.0
                        Text("ATR 14", color = chartTextSecondary, style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp))
                        Text(formatCompactOscillator(curA), color = Color(0xFFA78BFA), style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.SemiBold))
                    }
                    "obv" -> {
                        val curO = analysis.indicators.obv.getOrNull(liveIdx) ?: analysis.indicators.obv.lastOrNull { it != null }
                        Text("OBV", color = chartTextSecondary, style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp))
                        Text(if (curO != null) Formatters.formatVolume(curO) else "—", color = bullColor, style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.SemiBold))
                    }
                    else -> if (paneId.startsWith("pine:")) {
                        val sid = paneId.removePrefix("pine:")
                        val out = pinePaneOutputs.firstOrNull { it.scriptId == sid }
                        if (out != null) {
                            Text(out.shortTitle.take(14), color = chartTextSecondary, style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp))
                            out.plots.filter { !it.forceOverlay }.take(3).forEach { pl ->
                                val lv = pl.values.getOrNull(liveIdx) ?: pl.values.lastOrNull { it != null }
                                if (lv != null && lv.isFinite()) {
                                    Text(formatCompactOscillator(lv), color = Color(pl.colorArgb), style = monoTabularStyle.copy(fontSize = if (compact) 9.sp else 10.sp, fontWeight = FontWeight.SemiBold))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Corner scale indicator — hidden in default Regular mode; 44dp hit box keeping badge visually crisp
        if (scaleMode != PriceScaleMode.REGULAR) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .widthIn(min = 44.dp)
                    .heightIn(min = 44.dp)
                    .flatClickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateSettings(
                            settings.copy(
                                logarithmic = false,
                                style = style.copy(scaleMode = PriceScaleMode.REGULAR),
                            ),
                        )
                    }
                    .padding(end = 6.dp, bottom = 3.dp),
                contentAlignment = Alignment.BottomEnd,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(bullSoft)
                        .border(1.dp, bullMid, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = scaleMode.shortLabel,
                        color = bullColor,
                        style = monoTabularStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }

        // Subtle older-history loading pill positioned cleanly right beneath the measured OHLCV legend
        if (loadingOlder) {
            val loadingTopDp = with(density) { (legendHeightPx + 8f * density.density).toDp() }
            Text(
                text = "Loading older bars...",
                color = chartTextSecondary,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 6.dp, top = loadingTopDp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(canvasBgColor.copy(alpha = 0.90f))
                    .border(1.dp, chartHairline, RoundedCornerShape(5.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        // Compact Reset button tucked in top-right headroom with 44dp hit target (OHLCV reserves its width!)
        if (showReset) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = axisRightDp)
                    .widthIn(min = 44.dp)
                    .heightIn(min = 44.dp)
                    .flatClickable {
                        cancelFling()
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        rightMarginBars = 4.5f
                        barWidthPx = defaultBarWidthPx
                        yAutoScale = true
                        if (crosshairIndex >= 0) curOnCrosshairTimeChanged(null)
                        crosshairIndex = -1
                        crosshairPrice = null
                        crosshairPinned = false
                        showCrosshairPlusMenu = false
                    }
                    .padding(end = 6.dp, top = 4.dp),
                contentAlignment = Alignment.TopEnd,
            ) {
                Text(
                    text = if (compact) "↺" else "↺ Reset",
                    color = chartTextSecondary,
                    fontSize = if (compact) 12.sp else 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(canvasBgColor.copy(alpha = 0.92f))
                        .border(1.dp, chartHairline, RoundedCornerShape(5.dp))
                        .padding(horizontal = if (compact) 6.dp else 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

private fun Float.safeCoerceIn(minVal: Float, maxVal: Float): Float =
    if (maxVal <= minVal) minVal else coerceIn(minVal, maxVal)

private fun Double.roundToBucket(): Long = (this * 10_000.0).roundToInt().toLong()

private fun formatCompactOscillator(value: Double): String {
    if (!value.isFinite()) return "0"
    val a = abs(value)
    return when {
        a >= 100.0 -> String.format(Locale.US, "%.1f", value)
        a >= 1.0 -> String.format(Locale.US, "%.2f", value)
        a >= 0.01 -> String.format(Locale.US, "%.4f", value)
        a == 0.0 -> "0.00"
        else -> String.format(Locale.US, "%.5f", value)
    }
}

private fun DrawScope.drawBandSeries(
    upper: List<Double?>,
    basis: List<Double?>,
    lower: List<Double?>,
    color: Color,
    fillAlpha: Float,
    firstIdx: Int,
    lastIdx: Int,
    fillPath: Path,
    linePath: Path,
    barX: (Int) -> Float,
    priceY: (Double) -> Float,
) {
    var runStart = -1
    for (i in firstIdx..(lastIdx + 1)) {
        val u = if (i <= lastIdx) upper.getOrNull(i) else null
        val l = if (i <= lastIdx) lower.getOrNull(i) else null
        val valid = u != null && l != null && u.isFinite() && l.isFinite()
        if (valid && runStart < 0) {
            runStart = i
        } else if (!valid && runStart >= 0) {
            val runEnd = i - 1
            if (runEnd > runStart) {
                fillPath.reset()
                for (k in runStart..runEnd) {
                    val xk = barX(k)
                    val yk = priceY(upper[k]!!)
                    if (k == runStart) fillPath.moveTo(xk, yk) else fillPath.lineTo(xk, yk)
                }
                for (k in runEnd downTo runStart) {
                    fillPath.lineTo(barX(k), priceY(lower[k]!!))
                }
                fillPath.close()
                drawPath(path = fillPath, color = color.copy(alpha = fillAlpha))
            }
            runStart = -1
        }
    }
    drawLineSeries(upper, color.copy(alpha = 0.65f), 1.4f, firstIdx, lastIdx, linePath, barX, priceY)
    drawLineSeries(lower, color.copy(alpha = 0.65f), 1.4f, firstIdx, lastIdx, linePath, barX, priceY)
    drawLineSeries(basis, color.copy(alpha = 0.85f), 1.6f, firstIdx, lastIdx, linePath, barX, priceY)
}

private fun DrawScope.drawLineSeries(
    values: List<Double?>,
    color: Color,
    strokeWidth: Float,
    firstIdx: Int,
    lastIdx: Int,
    path: Path,
    barX: (Int) -> Float,
    priceY: (Double) -> Float,
) {
    path.reset()
    var active = false
    var hasPoints = false
    for (i in firstIdx..lastIdx) {
        val v = values.getOrNull(i)
        if (v != null && v.isFinite()) {
            val x = barX(i)
            val y = priceY(v)
            if (!active) {
                path.moveTo(x, y)
                active = true
            } else {
                path.lineTo(x, y)
                hasPoints = true
            }
        } else {
            active = false
        }
    }
    if (hasPoints) {
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * Draws a clamped plot pill avoiding collisions with previously registered rects (OHLCV legend,
 * Reset pill, alert pills, BUY/SELL pills, pattern labels). Returns true if drawn.
 */
private fun DrawScope.drawPillAvoidOverlap(
    text: String,
    centerX: Float,
    preferredY: Float,
    dir: Float,
    plotWidth: Float,
    minY: Float,
    maxY: Float,
    bgColor: Color,
    scratch: ChartDrawScratch,
    allowFallback: Boolean,
): Boolean {
    val textPaint = scratch.badgeTextPaint
    val rectPaint = scratch.badgeRectPaint
    val tw = textPaint.measureText(text)
    val padX = textPaint.textSize * 0.45f
    val h = textPaint.textSize * 1.6f
    val halfH = h * 0.5f
    val r = textPaint.textSize * 0.35f
    val halfW = tw * 0.5f + padX
    val safeCx = centerX.safeCoerceIn(halfW + 4f, plotWidth - halfW - 4f)
    val safeMinY = minY + halfH
    val safeMaxY = (maxY - halfH).coerceAtLeast(safeMinY)
    val stepY = h + 3f

    var chosenY: Float? = null
    for (step in 0..2) {
        val cand = (preferredY + dir * step * stepY).safeCoerceIn(safeMinY, safeMaxY)
        if (!scratch.overlapsLabel(safeCx - halfW, cand - halfH, safeCx + halfW, cand + halfH, 2f)) {
            chosenY = cand
            break
        }
    }
    if (chosenY == null) {
        val opp = (preferredY - dir * stepY).safeCoerceIn(safeMinY, safeMaxY)
        if (!scratch.overlapsLabel(safeCx - halfW, opp - halfH, safeCx + halfW, opp + halfH, 2f)) {
            chosenY = opp
        }
    }
    if (chosenY == null && allowFallback) {
        chosenY = preferredY.safeCoerceIn(safeMinY, safeMaxY)
    }
    val finalY = chosenY ?: return false
    val l = safeCx - halfW
    val t = finalY - halfH
    val right = safeCx + halfW
    val b = finalY + halfH
    scratch.addLabelRect(l, t, right, b)
    rectPaint.color = bgColor.toArgb()
    drawContext.canvas.nativeCanvas.drawRoundRect(l, t, right, b, r, r, rectPaint)
    val prevCol = textPaint.color
    textPaint.color = contrastInkFor(bgColor).toArgb()
    drawContext.canvas.nativeCanvas.drawText(
        text,
        safeCx - tw * 0.5f,
        finalY + textPaint.textSize * 0.35f,
        textPaint,
    )
    textPaint.color = prevCol
    return true
}
