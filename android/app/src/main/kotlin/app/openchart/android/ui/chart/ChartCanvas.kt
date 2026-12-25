package app.openchart.android.ui.chart

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.res.ResourcesCompat
import app.openchart.android.R
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import app.openchart.android.data.PriceAlert
import app.openchart.android.data.PriceMark
import app.openchart.android.data.PriceScaleMode
import app.openchart.android.data.PriceScaleTransform
import app.openchart.android.data.RustBridge
import app.openchart.android.data.TimeLabel
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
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

@OptIn(ExperimentalLayoutApi::class)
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
    val monoTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono_regular) }.getOrNull() ?: Typeface.MONOSPACE
    }
    val monoBoldTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono_semibold) }.getOrNull()
            ?: Typeface.create(monoTypeface, Typeface.BOLD)
    }
    val defaultBarWidthPx = with(density) { 10.dp.toPx() }
    val minBarWidthPx = with(density) { 2.dp.toPx() }
    val maxBarWidthPx = with(density) { 56.dp.toPx() }
    val axisRightDp = 72.dp
    val timeAxisDp = 26.dp

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var barWidthPx by remember { mutableFloatStateOf(defaultBarWidthPx) }
    var rightMarginBars by remember { mutableFloatStateOf(4.5f) }
    var yAutoScale by remember { mutableStateOf(true) }
    var manualTopPrice by remember { mutableStateOf(0.0) }
    var manualBottomPrice by remember { mutableStateOf(0.0) }
    var yDragging by remember { mutableStateOf(false) }
    var crosshairIndex by remember { mutableIntStateOf(-1) }
    var crosshairPrice by remember { mutableStateOf<Double?>(null) }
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

    LaunchedEffect(analysis.meta.symbol, analysis.meta.timeframe) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Reset viewport and transient draft state cleanly on market/timeframe switch
    val curOnCrosshairTimeChanged by rememberUpdatedState(onCrosshairTimeChanged)

    LaunchedEffect(analysis.meta.sourceSlug, analysis.meta.symbol, analysis.meta.timeframe) {
        rightMarginBars = 4.5f
        barWidthPx = defaultBarWidthPx
        yAutoScale = true
        crosshairIndex = -1
        crosshairPrice = null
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
            showCrosshairPlusMenu = false
        }
    }

    val axisRightWidthPx = with(density) { axisRightDp.toPx() }
    val timeAxisHeightPx = with(density) { timeAxisDp.toPx() }
    val plotWidthPx = (canvasSize.width - axisRightWidthPx).coerceAtLeast(100f)
    val totalPlotHeightPx = (canvasSize.height - timeAxisHeightPx).coerceAtLeast(120f)

    val showRsi = settings.showRsiMulti
    val style = settings.style
    val rsiCollapsedPx = with(density) { 26.dp.toPx() }
    val rawRsiFrac = draggingRsiFrac ?: if (style.rsiMaximized) 0.72f else style.rsiHeightFraction.coerceIn(0.12f, 0.72f)
    val effRsiFrac = if (compact && draggingRsiFrac == null && !style.rsiMaximized) rawRsiFrac.coerceIn(0.15f, 0.28f) else rawRsiFrac
    val rsiMinPx = with(density) { if (compact) 52.dp.toPx() else 64.dp.toPx() }
    val rsiHeightPx = when {
        !showRsi -> 0f
        style.rsiCollapsed && draggingRsiFrac == null -> rsiCollapsedPx
        else -> (totalPlotHeightPx * effRsiFrac).safeCoerceIn(rsiMinPx, (totalPlotHeightPx - 84f).coerceAtLeast(rsiMinPx))
    }
    val mainHeightPx = (totalPlotHeightPx - rsiHeightPx).coerceAtLeast(80f)

    // Custom chart canvas background & candle palette
    val canvasBgColor = style.canvasBg.argb?.let { Color(it) } ?: DvColors.BgCanvas
    val isCanvasDark = remember(canvasBgColor) {
        (0.299f * canvasBgColor.red + 0.587f * canvasBgColor.green + 0.114f * canvasBgColor.blue) < 0.5f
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
    val scaleMode = settings.effectiveScaleMode
    val chartGridColor = if (isCanvasDark) Color(0xFF1E2430) else Color(0xFFE6EAF0)
    val chartTextPrimary = if (isCanvasDark) Color(0xFFE8ECF2) else Color(0xFF141923)
    val chartTextSecondary = if (isCanvasDark) Color(0xFF8C96A6) else Color(0xFF4F5969)
    val chartTextMuted = if (isCanvasDark) Color(0xFF5D6675) else Color(0xFF8A94A6)
    val chartHairline = if (isCanvasDark) Color(0xFF262D3B) else Color(0xFFD5DCE6)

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
    val autoTopPrice = rawHigh + autoSpan * (if (compact) 0.17 else 0.14)
    val autoBottomPrice = rawLow - autoSpan * 0.12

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

    fun rsiToY(rsiVal: Double): Float {
        val top = mainHeightPx + with(density) { 10.dp.toPx() }
        val bot = mainHeightPx + rsiHeightPx - with(density) { 8.dp.toPx() }
        val clamped = rsiVal.coerceIn(0.0, 100.0)
        return (bot - (clamped / 100.0) * (bot - top)).toFloat()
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
        if (zoomInCount > 0) zoomBarsAround(1.35f, curPlotWidthPx * 0.5f)
    }
    LaunchedEffect(zoomOutCount) {
        if (zoomOutCount > 0) zoomBarsAround(0.74f, curPlotWidthPx * 0.5f)
    }
    LaunchedEffect(resetViewCount) {
        if (resetViewCount > 0) {
            rightMarginBars = 4.5f
            barWidthPx = defaultBarWidthPx
            yAutoScale = true
            if (crosshairIndex >= 0) curOnCrosshairTimeChanged(null)
            crosshairIndex = -1
            crosshairPrice = null
            showCrosshairPlusMenu = false
        }
    }

    fun panHorizontal(panX: Float) {
        rightMarginBars = ChartViewportMath.panHorizontal(
            rightMarginBars = rightMarginBars,
            panX = panX,
            barWidthPx = barWidthPx,
            plotWidthPx = curPlotWidthPx,
            candleCount = curCandleCount,
        )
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
        val baseTop = if (yAutoScale) curAutoTopPrice else manualTopPrice
        val baseBot = if (yAutoScale) curAutoBottomPrice else manualBottomPrice
        yAutoScale = false
        val (newTop, newBot) = ChartViewportMath.zoomPriceRange(
            topPrice = baseTop,
            bottomPrice = baseBot,
            dragDeltaY = dragDeltaY,
            autoSpan = curAutoSpan,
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
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            val dotEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f), 0f)
            val crosshairEffect = when (style.crosshairStyle) {
                CrosshairStyle.DASHED -> dashEffect
                CrosshairStyle.DOTTED -> dotEffect
                CrosshairStyle.SOLID -> null
            }

            val axisPaintRegular = Paint().apply {
                color = chartTextSecondary.toArgb()
                textSize = labelFontPx
                isAntiAlias = true
                typeface = monoTypeface
            }
            val axisPaintBold = Paint().apply {
                color = chartTextPrimary.toArgb()
                textSize = labelFontPx
                isAntiAlias = true
                typeface = monoBoldTypeface
            }
            val badgeTextPaint = Paint().apply {
                color = Color.White.toArgb()
                textSize = with(density) { 9.5f.sp.toPx() }
                isAntiAlias = true
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val badgeRectPaint = Paint().apply { isAntiAlias = true }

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

            // 1. Horizontal grid + Price axis labels from chart-core
            val showHGrid = style.gridMode == GridMode.BOTH || style.gridMode == GridMode.HORIZONTAL
            val showVGrid = style.gridMode == GridMode.BOTH || style.gridMode == GridMode.VERTICAL
            val lblPad = labelFontPx * 0.55f
            for (mark in priceMarks) {
                val y = priceToY(mark.value)
                if (y in 4f..(mainHeightPx - 4f)) {
                    if (showHGrid) {
                        drawLine(
                            color = chartGridColor,
                            start = Offset(0f, y),
                            end = Offset(plotW, y),
                            strokeWidth = 1f,
                        )
                    }
                    // Avoid drawing right-axis label directly underneath the live price tag
                    if (y + lblPad < tagTop || y - lblPad > tagBot) {
                        val tickText = PriceScaleTransform.formatTick(mark.value, scaleRefPrice, scaleMode) {
                            Formatters.formatPrice(it, analysis.meta)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            tickText,
                            plotW + with(density) { 6.dp.toPx() },
                            y + labelFontPx * 0.35f,
                            if (mark.bold) axisPaintBold else axisPaintRegular,
                        )
                    }
                }
            }

            // 2. Vertical grid + Time axis labels from chart-core
            for (lbl in timeLabels) {
                val x = barCenterX(lbl.index)
                if (x in 4f..(plotW - 4f)) {
                    if (showVGrid) {
                        drawLine(
                            color = chartGridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, totalPlotHeightPx),
                            strokeWidth = 1f,
                        )
                    }
                    val p = if (lbl.bold) axisPaintBold else axisPaintRegular
                    val tw = p.measureText(lbl.text)
                    val clampedX = (x - tw * 0.5f).safeCoerceIn(2f, plotW - tw - 2f)
                    drawContext.canvas.nativeCanvas.drawText(
                        lbl.text,
                        clampedX,
                        totalPlotHeightPx + with(density) { 17.dp.toPx() },
                        p,
                    )
                }
            }

            // Main Plot Clipped Layers
            clipRect(left = 0f, top = 0f, right = plotW, bottom = mainHeightPx) {
                // 2.5. Optional subtle TradingView-style ticker watermark (hidden in compact split panes, scaled to plot height)
                if (style.showWatermark && !compact) {
                    val wmColor = if (isCanvasDark) Color.White.copy(alpha = 0.045f) else Color.Black.copy(alpha = 0.045f)
                    val wmTitlePx = (mainHeightPx * 0.10f).coerceIn(with(density) { 18.sp.toPx() }, with(density) { 34.sp.toPx() })
                    val wmSubPx = (wmTitlePx * 0.44f).coerceIn(with(density) { 10.sp.toPx() }, with(density) { 15.sp.toPx() })
                    val wmPaint = Paint().apply {
                        color = wmColor.toArgb()
                        textSize = wmTitlePx
                        isAntiAlias = true
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val wmSubPaint = Paint().apply {
                        color = wmColor.toArgb()
                        textSize = wmSubPx
                        isAntiAlias = true
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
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

                // 4. Order Block Detector Boxes (LuxAlgo + displacement, touch badge, optional dimmed mitigated zones)
                if (settings.showOrderBlocks) {
                    val allObs = analysis.indicators.orderBlocks.bullish + analysis.indicators.orderBlocks.bearish
                    for (ob in allObs) {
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
                        if (!ob.mitigated && boxH >= with(density) { 14.dp.toPx() } && xEnd - xStart >= with(density) { 48.dp.toPx() }) {
                            val label = if (ob.touches == 0) "Fresh" else "${ob.touches}×"
                            val smallPaint = Paint(badgeTextPaint).apply {
                                color = (if (ob.bullish) bullColor else bearColor).copy(alpha = 0.85f).toArgb()
                                textSize = with(density) { 8.5f.sp.toPx() }
                            }
                            drawContext.canvas.nativeCanvas.drawText(
                                label,
                                (xEnd - smallPaint.measureText(label) - with(density) { 6.dp.toPx() }).coerceAtLeast(xStart + 4f),
                                yTop + with(density) { 10.dp.toPx() },
                                smallPaint,
                            )
                        }
                    }
                }

                // 4.5. Compare Overlay Series (aligned by openTime, normalized to first visible bar)
                if (compareSeries != null && compareSeries.closesByTime.isNotEmpty() && scaleRefPrice > 0.0) {
                    val refCmpTime = candles.getOrNull(firstVisibleIdx)?.openTime ?: candles.first().openTime
                    val refCmpClose = compareSeries.closesByTime[refCmpTime]
                        ?: (firstVisibleIdx..lastVisibleIdx).firstNotNullOfOrNull { idx -> compareSeries.closesByTime[candles[idx].openTime] }
                    if (refCmpClose != null && refCmpClose > 1e-12) {
                        val cmpPath = Path()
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

                // 5. Optional EMA 20 / 50 / 200 & Supertrend
                if (settings.showEmas) {
                    drawLineSeries(analysis.indicators.ema20, ema20Color, 2.2f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::priceToY)
                    drawLineSeries(analysis.indicators.ema50, ema50Color, 2.2f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::priceToY)
                    drawLineSeries(analysis.indicators.ema200, ema200Color, 2.6f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::priceToY)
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
                        for (seg in pat.segments) {
                            val x1 = barCenterX(seg.fromIdx)
                            val x2 = barCenterX(seg.toIdx)
                            if (x2 >= 0f && x1 <= plotW) {
                                drawLine(
                                    color = color.copy(alpha = 0.9f),
                                    start = Offset(x1, priceToY(seg.fromPrice)),
                                    end = Offset(x2, priceToY(seg.toPrice)),
                                    strokeWidth = 2.6f,
                                    cap = StrokeCap.Round,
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

                // 7.5. Active Local Price Alert Lines (vertically draggable to adjust target)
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
                        drawPill(
                            text = if (alert.above) "▲ ${Formatters.formatPrice(displayPrice, analysis.meta)}" else "▼ ${Formatters.formatPrice(displayPrice, analysis.meta)}",
                            centerX = plotW - with(density) { 40.dp.toPx() },
                            centerY = ay.safeCoerceIn(12f, mainHeightPx - 12f),
                            plotWidth = plotW,
                            bgColor = DvColors.OrangeFast,
                            rectPaint = badgeRectPaint,
                            textPaint = badgeTextPaint,
                        )
                    }
                }

                // 8. Price Series (Candles / Hollow / Heikin Ashi / Line / Area)
                val effectiveType = if (analysis.meta.isPrediction && settings.chartType == ChartType.CANDLES) {
                    ChartType.LINE
                } else {
                    settings.chartType
                }
                when (effectiveType) {
                    ChartType.LINE, ChartType.AREA -> {
                        val linePath = Path()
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
                            val fillPath = Path().apply {
                                addPath(linePath)
                                lineTo(lastX, mainHeightPx)
                                lineTo(firstX, mainHeightPx)
                                close()
                            }
                            drawPath(fillPath, seriesColor.copy(alpha = 0.14f))
                        }
                        drawPath(
                            linePath,
                            if (effectiveType == ChartType.LINE) bullColor else seriesColor,
                            style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                    ChartType.CANDLES, ChartType.HOLLOW, ChartType.HEIKIN_ASHI -> {
                        val drawCandles = if (effectiveType == ChartType.HEIKIN_ASHI) {
                            ChartSeriesMath.computeHeikinAshi(candles)
                        } else {
                            candles
                        }
                        val wickW = (barWidthPx * 0.14f).coerceIn(1.0f, 2.8f)
                        val bodyW = (barWidthPx * 0.68f).coerceAtLeast(1.5f)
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
                                // Hollow body: split wick above & below so interior stays clean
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

                // 8.5. Major Chart Pattern Labels (drawn after candles so wicks/bodies never slice text)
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
                            drawPill(
                                text = pat.name,
                                centerX = ax,
                                centerY = (ay + offsetDir * with(density) { 14.dp.toPx() }).safeCoerceIn(16f, mainHeightPx - 16f),
                                plotWidth = plotW,
                                bgColor = color.copy(alpha = 0.96f),
                                rectPaint = badgeRectPaint,
                                textPaint = badgeTextPaint,
                            )
                        }
                    }
                }

                // 9. Consensus BUY / SELL Signal Markers
                if (settings.showConsensusSignals) {
                    var lastDrawnX = -999f
                    for (sig in consensus.signals) {
                        if (sig.index !in firstVisibleIdx..lastVisibleIdx) continue
                        val sx = barCenterX(sig.index)
                        if (sx - lastDrawnX < with(density) { 42.dp.toPx() }) continue
                        lastDrawnX = sx
                        val c = candles[sig.index]
                        val col = if (sig.bullish) DvColors.Bull else DvColors.Bear
                        val cy = if (sig.bullish) {
                            (priceToY(c.low) + with(density) { 16.dp.toPx() }).safeCoerceIn(14f, mainHeightPx - 14f)
                        } else {
                            (priceToY(c.high) - with(density) { 16.dp.toPx() }).safeCoerceIn(14f, mainHeightPx - 14f)
                        }
                        drawPill(
                            text = if (sig.strong) (if (sig.bullish) "▲ S.BUY" else "▼ S.SELL") else (if (sig.bullish) "▲ BUY" else "▼ SELL"),
                            centerX = sx,
                            centerY = cy,
                            plotWidth = plotW,
                            bgColor = col,
                            rectPaint = badgeRectPaint,
                            textPaint = badgeTextPaint,
                        )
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
                            rectPaint = badgeRectPaint,
                            textPaint = badgeTextPaint,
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
                        rectPaint = badgeRectPaint,
                        textPaint = badgeTextPaint,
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
                                rectPaint = badgeRectPaint,
                                textPaint = badgeTextPaint,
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
                            rectPaint = badgeRectPaint,
                            textPaint = badgeTextPaint,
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
                        rectPaint = badgeRectPaint,
                        textPaint = badgeTextPaint,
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
                                drawAxisPricePill(
                                    price = pt.price,
                                    y = y,
                                    plotW = plotW,
                                    tagW = tagW,
                                    mainH = mainHeightPx,
                                    meta = analysis.meta,
                                    bgColor = Color(drawing.colorArgb),
                                    textColor = if (drawing.colorArgb == 0xFFE8ECF2L) Color.Black else Color.White,
                                    densityScale = density.density,
                                    rectPaint = badgeRectPaint,
                                    baseTextPaint = axisPaintBold,
                                )
                            }
                        }
                        DrawToolType.VERTICAL_LINE -> if (sel) {
                            val sx = timeX(pt.timeMs)
                            if (sx in 0f..plotW) {
                                drawAxisTimePill(pt.timeMs, sx, plotW, totalPlotHeightPx, timeAxisHeightPx, Color(drawing.colorArgb), density.density, badgeRectPaint, axisPaintBold)
                            }
                        }
                        DrawToolType.LONG_POSITION, DrawToolType.SHORT_POSITION -> if (sel && drawing.points.size >= 3) {
                            val yE = priceToY(drawing.points[0].price)
                            val yTp = priceToY(drawing.points[1].price)
                            val ySl = priceToY(drawing.points[2].price)
                            if (yTp in 6f..(mainHeightPx - 6f)) {
                                drawAxisPricePill(drawing.points[1].price, yTp, plotW, tagW, mainHeightPx, analysis.meta, DvColors.Bull, Color.White, density.density, badgeRectPaint, axisPaintBold)
                            }
                            if (ySl in 6f..(mainHeightPx - 6f)) {
                                drawAxisPricePill(drawing.points[2].price, ySl, plotW, tagW, mainHeightPx, analysis.meta, DvColors.Bear, Color.White, density.density, badgeRectPaint, axisPaintBold)
                            }
                            if (yE in 6f..(mainHeightPx - 6f)) {
                                drawAxisPricePill(drawing.points[0].price, yE, plotW, tagW, mainHeightPx, analysis.meta, DvColors.BgHover, DvColors.TextPrimary, density.density, badgeRectPaint, axisPaintBold)
                            }
                        }
                        else -> Unit
                    }
                    if (sel && drawing.tool != DrawToolType.HORIZONTAL_LINE && drawing.tool != DrawToolType.VERTICAL_LINE) {
                        val sp = toScreenPt(pt)
                        if (sp.y in 6f..(mainHeightPx - 6f) && drawing.tool != DrawToolType.HORIZONTAL_RAY && drawing.tool != DrawToolType.CROSS_LINE && drawing.tool != DrawToolType.LONG_POSITION && drawing.tool != DrawToolType.SHORT_POSITION) {
                            drawAxisPricePill(pt.price, sp.y, plotW, tagW, mainHeightPx, analysis.meta, DvColors.BgHover, DvColors.TextPrimary, density.density, badgeRectPaint, axisPaintBold)
                        }
                        if (sp.x in 0f..plotW) {
                            drawAxisTimePill(pt.timeMs, sp.x, plotW, totalPlotHeightPx, timeAxisHeightPx, DvColors.BgHover, density.density, badgeRectPaint, axisPaintBold)
                        }
                    }
                }
            }

            // Placement / Handle-Drag Live Crosshair Lines & Axis Pills
            liveDragAlertId?.let { _ ->
                liveDragAlertPrice?.let { ap ->
                    val ay = priceToY(ap).safeCoerceIn(6f, mainHeightPx - 6f)
                    drawAxisPricePill(ap, ay, plotW, tagW, mainHeightPx, analysis.meta, DvColors.OrangeFast, Color.Black, density.density, badgeRectPaint, axisPaintBold)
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
                drawAxisPricePill(dp.price, dy, plotW, tagW, mainHeightPx, analysis.meta, guideColor, Color.Black, density.density, badgeRectPaint, axisPaintBold)
                drawAxisTimePill(dp.timeMs, dx, plotW, totalPlotHeightPx, timeAxisHeightPx, DvColors.BgHover, density.density, badgeRectPaint, axisPaintBold)
            }

            // 10. Live Price Badge + Candle Countdown
            val liveLabel = Formatters.formatPrice(lastCandle.close, analysis.meta)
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
            val tagTextPaint = Paint(axisPaintBold).apply {
                color = Color.White.toArgb()
                textSize = with(density) { 10.5f.sp.toPx() }
            }
            drawContext.canvas.nativeCanvas.drawText(
                liveLabel,
                plotW + with(density) { 6.dp.toPx() },
                tagTop + with(density) { 13.dp.toPx() },
                tagTextPaint,
            )
            if (countdown != null) {
                tagTextPaint.typeface = monoTypeface
                tagTextPaint.textSize = with(density) { 9.5f.sp.toPx() }
                drawContext.canvas.nativeCanvas.drawText(
                    countdown,
                    plotW + with(density) { 6.dp.toPx() },
                    tagTop + with(density) { 25.dp.toPx() },
                    tagTextPaint,
                )
            }

            // 11. RSI Multi Length Sub-Pane (supports drag resize, maximize, minimize/collapse!)
            if (showRsi && rsiHeightPx > 12f) {
                val rsi = analysis.indicators.rsiMulti
                drawLine(chartHairline, Offset(0f, mainHeightPx), Offset(size.width, mainHeightPx), strokeWidth = 1.6f)

                if (rsiHeightPx > 46f) {
                    clipRect(left = 0f, top = mainHeightPx, right = plotW, bottom = totalPlotHeightPx) {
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

                        drawLineSeries(rsi.fast, DvColors.OrangeFast.copy(alpha = 0.8f), 2.0f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::rsiToY)
                        drawLineSeries(rsi.mean, rsiLineColor, 2.6f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::rsiToY)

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
                            val dp = Paint(badgeTextPaint).apply {
                                color = dCol.toArgb()
                                textSize = with(density) { 8.5f.sp.toPx() }
                            }
                            drawContext.canvas.nativeCanvas.drawText(
                                lbl,
                                (x2 - dp.measureText(lbl) * 0.5f).safeCoerceIn(4f, plotW - dp.measureText(lbl) - 4f),
                                if (div.bullish) (y2 + with(density) { 10.dp.toPx() }).coerceAtMost(totalPlotHeightPx - 4f)
                                else (y2 - with(density) { 4.dp.toPx() }).coerceAtLeast(mainHeightPx + 12f),
                                dp,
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
                    val rsiLblPad = labelFontPx * 0.6f
                    if (y80 + rsiLblPad < rsiTagTop || y80 - rsiLblPad > rsiTagBot) {
                        drawContext.canvas.nativeCanvas.drawText(String.format(Locale.US, "%.0f.0", rsi.overbought), rsiLblX, y80 + labelFontPx * 0.35f, axisPaintRegular)
                    }
                    if (y20 + rsiLblPad < rsiTagTop || y20 - rsiLblPad > rsiTagBot) {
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
                    drawContext.canvas.nativeCanvas.drawText(
                        String.format(Locale.US, "%.1f", rsi.currentMean),
                        rsiLblX,
                        curY + labelFontPx * 0.35f,
                        tagTextPaint.apply { textSize = labelFontPx },
                    )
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
                    rectPaint = badgeRectPaint,
                    baseTextPaint = axisPaintBold,
                )
                drawAxisTimePill(
                    timeMs = c.openTime,
                    x = cx,
                    plotW = plotW,
                    totalPlotH = totalPlotHeightPx,
                    timeAxisH = timeAxisHeightPx,
                    bgColor = pillBg,
                    densityScale = density.density,
                    rectPaint = badgeRectPaint,
                    baseTextPaint = axisPaintBold,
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
                        rectPaint = badgeRectPaint,
                        baseTextPaint = axisPaintBold,
                    )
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
                        onPaneFocused()
                        val downTime = System.currentTimeMillis()
                        val downPos = firstDown.position
                        val inMainPlot = downPos.y <= curMainHeightPx
                        val tool = curActiveTool
                        val prefs = curDrawingPrefs

                        var movedPastSlop = false
                        var isCrosshairScrub = curCrosshairLocked
                        var isMultiTouch = false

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
                        val alertPillHitPx = with(density) { 20.dp.toPx() }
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
                            val event = awaitPointerEvent()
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
                                        } else if (isCrosshairScrub && !curCrosshairLocked) {
                                            crosshairIndex = -1
                                            crosshairPrice = null
                                            curOnCrosshairTimeChanged(null)
                                            showCrosshairPlusMenu = false
                                        } else if (measurePoints != null) {
                                            measurePoints = null
                                        } else if (hitAtDown != null) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectDrawing(hitAtDown.drawingId)
                                            crosshairIndex = -1
                                            crosshairPrice = null
                                            curOnCrosshairTimeChanged(null)
                                        } else if (curSelectedId != null) {
                                            onSelectDrawing(null)
                                        } else if (!curCrosshairLocked && upTime - lastTapUpTime < 280L) {
                                            rightMarginBars = 4.5f
                                            barWidthPx = defaultBarWidthPx
                                            yAutoScale = true
                                            crosshairIndex = -1
                                            crosshairPrice = null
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
                                            } else if (!curCrosshairLocked && crosshairIndex >= 0) {
                                                crosshairIndex = -1
                                                crosshairPrice = null
                                                curOnCrosshairTimeChanged(null)
                                                showCrosshairPlusMenu = false
                                            }
                                            lastTapUpTime = upTime
                                        }
                                    }
                                    isCrosshairScrub && !curCrosshairLocked -> {
                                        crosshairIndex = -1
                                        crosshairPrice = null
                                        curOnCrosshairTimeChanged(null)
                                        showCrosshairPlusMenu = false
                                    }
                                }
                                break
                            }

                            if (activeChanges.size >= 2) {
                                isMultiTouch = true
                                isCrosshairScrub = false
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
                                        }
                                        val delta = change.position - change.previousPosition
                                        if (isCrosshairScrub) {
                                            val snap = resolveSnap(change.position, applyMagnet = prefs.magnetMode != MagnetMode.OFF)
                                            val leftF = currentLeftF()
                                            val idx = floor(((change.position.x - barWidthPx * 0.5f) / barWidthPx) + leftF + 0.5f).toInt().coerceIn(0, curCandleCount - 1)
                                            crosshairIndex = idx
                                            crosshairPrice = snap.point.price
                                            curOnCrosshairTimeChanged(curCandles.getOrNull(idx)?.openTime)
                                            if (change.positionChanged()) change.consume()
                                        } else {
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
                            yAutoScale = true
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
                        val zoomFactor = exp((dragAmount * 0.0055).coerceIn(-0.35, 0.35)).toFloat()
                        zoomBarsAround(zoomFactor, curPlotWidthPx)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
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

        // Floating '+' quick-action button on the Crosshair horizontal line right next to the price axis
        val chPriceNow = crosshairPrice
        if (crosshairIndex in candles.indices && chPriceNow != null) {
            val chY = priceToY(chPriceNow).safeCoerceIn(16f, mainHeightPx - 16f)
            val plusTopDp = with(density) { (chY - 12f * density.density).toDp() }
            val plusLeftDp = with(density) { (plotWidthPx - 28f * density.density).coerceAtLeast(4f).toDp() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = plusLeftDp, top = plusTopDp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isCanvasDark) Color(0xFF2B3240) else Color(0xFF1F2430))
                        .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showCrosshairPlusMenu = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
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

        // Top OHLCV & Indicator Legends Overlay (opaque enough scrim keeps text crisp even when candles reach high)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 6.dp, top = 4.dp, end = 78.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(canvasBgColor.copy(alpha = 0.88f))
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
                    fontSize = if (compact) 8.5.sp else 9.5.sp,
                    fontFamily = OpenChartMono,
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
                            fontSize = 9.5.sp,
                            fontFamily = OpenChartMono,
                            maxLines = 1,
                        )
                        if (activeCandle.volume > 0.0) {
                            Text(
                                text = "Vol ${Formatters.formatVolume(activeCandle.volume)}",
                                color = chartTextSecondary,
                                fontSize = 9.5.sp,
                                fontFamily = OpenChartMono,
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
                Text(
                    text = if (settings.collapseChartLegend) "⌄" else "⌃",
                    color = chartTextSecondary,
                    fontSize = if (compact) 10.sp else 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onToggleLegendCollapse)
                        .padding(horizontal = 3.dp, vertical = 0.dp),
                )
                if (!settings.collapseChartLegend) {
                    if (settings.showOrderBlocks) {
                        Text(
                            text = if (compact) "OB ${settings.params.obSwingLength}" else "OB ${settings.params.obSwingLength}·${settings.params.obBullLimit}·${settings.params.obBearLimit} ${if (settings.params.obUseBody) "Body" else "Wick"}",
                            color = chartTextSecondary,
                            fontSize = if (compact) 9.sp else 10.sp,
                            maxLines = 1,
                        )
                    }
                    if (settings.showEmas) {
                        Text(text = "EMA ${settings.params.emaFast}/${settings.params.emaMid}/${settings.params.emaSlow}", color = chartTextMuted, fontSize = if (compact) 9.sp else 10.sp, maxLines = 1)
                    }
                    if (settings.showSupertrend) {
                        Text(text = if (compact) "ST ${settings.params.supertrendPeriod}" else "Supertrend ${settings.params.supertrendPeriod}/${settings.params.supertrendMult}", color = chartTextMuted, fontSize = if (compact) 9.sp else 10.sp, maxLines = 1)
                    }
                    if (compareSeries != null) {
                        Text(
                            text = "vs ${compareSeries.symbol} ×",
                            color = DvColors.OrangeFast,
                            fontSize = if (compact) 9.sp else 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onClearCompare)
                                .padding(horizontal = 3.dp),
                        )
                    }
                }
            }
        }

        // RSI Sub-pane header (clean, no min/max buttons — drag splitter to resize, double-tap splitter to collapse!)
        if (showRsi && rsiHeightPx > 12f) {
            val topDp = with(density) { (mainHeightPx + 4f).toDp() }
            val rsi = analysis.indicators.rsiMulti
            val liveRsiIdx = activeCandleIdx
            val curMean = rsi.mean.getOrNull(liveRsiIdx) ?: rsi.currentMean
            val curFast = rsi.fast.getOrNull(liveRsiIdx) ?: rsi.currentFast
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topDp, start = 8.dp, end = 8.dp),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "RSI ${settings.params.rsiLength}·${settings.params.rsiSteps}",
                        color = chartTextSecondary,
                        fontSize = 10.sp,
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", curMean),
                        color = rsiLineColor,
                        fontSize = 10.sp,
                        fontFamily = OpenChartMono,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", curFast),
                        color = DvColors.OrangeFast,
                        fontSize = 10.sp,
                        fontFamily = OpenChartMono,
                    )
                    if (!style.rsiCollapsed) {
                        Text(
                            text = "OB ${rsi.overboughtPct.roundToInt()}%",
                            color = if (rsi.overboughtPct > 0) bearColor else chartTextMuted,
                            fontSize = 9.5.sp,
                        )
                        Text(
                            text = "OS ${rsi.oversoldPct.roundToInt()}%",
                            color = if (rsi.oversoldPct > 0) bullColor else chartTextMuted,
                            fontSize = 9.5.sp,
                        )
                    }
                }
            }
        }

        // Corner scale indicator — hidden in default Regular mode; only shown when user selects Log / % / 100
        if (scaleMode != PriceScaleMode.REGULAR) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(bullSoft)
                    .border(1.dp, bullMid, RoundedCornerShape(4.dp))
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUpdateSettings(
                            settings.copy(
                                logarithmic = false,
                                style = style.copy(scaleMode = PriceScaleMode.REGULAR),
                            ),
                        )
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = scaleMode.shortLabel,
                    color = bullColor,
                    fontSize = 9.5.sp,
                    fontFamily = OpenChartMono,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Subtle older-history loading pill at top-left edge when paginating backward
        if (loadingOlder) {
            Text(
                text = "Loading older bars...",
                color = chartTextSecondary,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 8.dp, top = 56.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(canvasBgColor.copy(alpha = 0.85f))
                    .border(1.dp, chartHairline, RoundedCornerShape(5.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        // Compact Reset button tucked in top-right headroom clear of candles and volume (double-tap price axis resets Y auto-scale!)
        val showReset = abs(rightMarginBars - 4.5f) > 1.5f || abs(barWidthPx - defaultBarWidthPx) > 3.5f
        if (showReset) {
            Text(
                text = if (compact) "↺" else "↺ Reset",
                color = chartTextSecondary,
                fontSize = if (compact) 12.sp else 10.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = axisRightDp + 6.dp, top = 4.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(canvasBgColor.copy(alpha = 0.90f))
                    .border(1.dp, chartHairline, RoundedCornerShape(5.dp))
                    .clickable {
                        rightMarginBars = 4.5f
                        barWidthPx = defaultBarWidthPx
                        yAutoScale = true
                        if (crosshairIndex >= 0) curOnCrosshairTimeChanged(null)
                        crosshairIndex = -1
                        crosshairPrice = null
                    }
                    .padding(horizontal = if (compact) 6.dp else 7.dp, vertical = 2.dp),
            )
        }
    }
}

private fun Float.safeCoerceIn(minVal: Float, maxVal: Float): Float =
    if (maxVal <= minVal) minVal else coerceIn(minVal, maxVal)

private fun Double.roundToBucket(): Long = (this * 10_000.0).roundToInt().toLong()

private fun formatTimestamp(epochMs: Long): String {
    val sdf = SimpleDateFormat("dd MMM yy HH:mm", Locale.US)
    return sdf.format(Date(epochMs))
}

private fun DrawScope.drawLineSeries(
    values: List<Double?>,
    color: Color,
    strokeWidth: Float,
    firstIdx: Int,
    lastIdx: Int,
    barX: (Int) -> Float,
    priceY: (Double) -> Float,
) {
    val path = Path()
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

private fun DrawScope.drawPill(
    text: String,
    centerX: Float,
    centerY: Float,
    plotWidth: Float,
    bgColor: Color,
    rectPaint: Paint,
    textPaint: Paint,
) {
    val tw = textPaint.measureText(text)
    val padX = textPaint.textSize * 0.45f
    val h = textPaint.textSize * 1.6f
    val r = textPaint.textSize * 0.35f
    val halfW = tw * 0.5f + padX
    val safeCx = centerX.safeCoerceIn(halfW + 4f, plotWidth - halfW - 4f)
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
    drawContext.canvas.nativeCanvas.drawText(
        text,
        safeCx - tw * 0.5f,
        centerY + textPaint.textSize * 0.35f,
        textPaint,
    )
}
