package app.degenview.android.ui.chart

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.android.data.ChartAnalysis
import app.degenview.android.data.ChartDrawing
import app.degenview.android.data.ChartPoint
import app.degenview.android.data.DrawToolType
import app.degenview.android.data.DrawingPreferences
import app.degenview.android.data.IndicatorSettings
import app.degenview.android.data.MagnetMode
import app.degenview.android.data.PriceMark
import app.degenview.android.data.RustBridge
import app.degenview.android.data.TimeLabel
import app.degenview.android.ui.theme.DvColors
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
    selectedDrawingId: String? = null,
    activeTool: DrawToolType = DrawToolType.NONE,
    activeDrawColor: Long = 0xFFE8ECF2L,
    drawingPrefs: DrawingPreferences = DrawingPreferences(),
    pendingPoints: List<ChartPoint> = emptyList(),
    crosshairLocked: Boolean,
    zoomInCount: Int = 0,
    zoomOutCount: Int = 0,
    onSelectDrawing: (String?) -> Unit = {},
    onEraseDrawing: (String) -> Unit = {},
    onCommitNewDrawing: (DrawToolType, List<ChartPoint>) -> Unit = { _, _ -> },
    onUpdatePendingPoints: (List<ChartPoint>) -> Unit = {},
    onUpdateDrawingLive: (String, List<ChartPoint>, Boolean) -> Unit = { _, _, _ -> },
    onToggleLegendCollapse: () -> Unit,
    onCrosshairToggle: () -> Unit,
    onOpenConsensus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val candles = analysis.candles
    if (candles.isEmpty()) return

    val density = LocalDensity.current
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
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var liveDraftPoint by remember { mutableStateOf<ChartPoint?>(null) }
    var liveDragAnchorStart by remember { mutableStateOf<ChartPoint?>(null) }
    var liveSnapOffset by remember { mutableStateOf<Offset?>(null) }
    var freehandStroke by remember { mutableStateOf<List<ChartPoint>>(emptyList()) }
    var measurePoints by remember { mutableStateOf<Pair<ChartPoint, ChartPoint>?>(null) }

    LaunchedEffect(analysis.meta.symbol, analysis.meta.timeframe) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Reset viewport and transient draft state cleanly on market/timeframe switch
    LaunchedEffect(analysis.meta.sourceSlug, analysis.meta.symbol, analysis.meta.timeframe) {
        rightMarginBars = 4.5f
        barWidthPx = defaultBarWidthPx
        yAutoScale = true
        crosshairIndex = -1
        liveDraftPoint = null
        liveDragAnchorStart = null
        liveSnapOffset = null
        freehandStroke = emptyList()
        measurePoints = null
    }

    LaunchedEffect(activeTool) {
        liveDraftPoint = null
        liveDragAnchorStart = null
        liveSnapOffset = null
        freehandStroke = emptyList()
    }

    val axisRightWidthPx = with(density) { axisRightDp.toPx() }
    val timeAxisHeightPx = with(density) { timeAxisDp.toPx() }
    val plotWidthPx = (canvasSize.width - axisRightWidthPx).coerceAtLeast(100f)
    val totalPlotHeightPx = (canvasSize.height - timeAxisHeightPx).coerceAtLeast(120f)

    val showRsi = settings.showRsiMulti
    val rsiHeightPx = if (showRsi) totalPlotHeightPx * 0.27f else 0f
    val mainHeightPx = (totalPlotHeightPx - rsiHeightPx).coerceAtLeast(80f)

    val visibleBarsFloat = plotWidthPx / barWidthPx
    val rightEdgeBarFloat = (candles.size - 1) + rightMarginBars
    val leftEdgeBarFloat = rightEdgeBarFloat - visibleBarsFloat

    val firstVisibleIdx = floor(leftEdgeBarFloat).toInt().coerceIn(0, candles.lastIndex)
    val lastVisibleIdx = ceil(rightEdgeBarFloat).toInt().coerceIn(firstVisibleIdx, candles.lastIndex)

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
    val autoTopPrice = rawHigh + autoSpan * 0.10
    val autoBottomPrice = rawLow - autoSpan * 0.12

    val topPrice = if (yAutoScale || manualTopPrice <= manualBottomPrice) autoTopPrice else manualTopPrice
    val bottomPrice = if (yAutoScale || manualTopPrice <= manualBottomPrice) autoBottomPrice else manualBottomPrice

    val useLog = settings.logarithmic && topPrice > 0.0 && bottomPrice > 0.0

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

    val activeCandleIdx = if (crosshairIndex in candles.indices) crosshairIndex else candles.lastIndex
    val activeCandle = candles[activeCandleIdx]
    val prevCandle = if (activeCandleIdx > 0) candles[activeCandleIdx - 1] else activeCandle
    val consensus = analysis.indicators.consensus

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DvColors.BgCanvas)
            .onSizeChanged { canvasSize = it }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (canvasSize.width < 120 || canvasSize.height < 120 || size.width <= 0f || size.height <= 0f) return@Canvas
            val plotW = plotWidthPx
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            val dotEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 5f), 0f)

            val axisPaintRegular = Paint().apply {
                color = DvColors.TextSecondary.toArgb()
                textSize = labelFontPx
                isAntiAlias = true
                typeface = Typeface.MONOSPACE
            }
            val axisPaintBold = Paint().apply {
                color = DvColors.TextPrimary.toArgb()
                textSize = labelFontPx
                isAntiAlias = true
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val badgeTextPaint = Paint().apply {
                color = Color.White.toArgb()
                textSize = with(density) { 9.5f.sp.toPx() }
                isAntiAlias = true
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val badgeRectPaint = Paint().apply { isAntiAlias = true }

            val lastCandle = candles.last()
            val lastCol = if (lastCandle.isUp) DvColors.Bull else DvColors.Bear
            val lastY = priceToY(lastCandle.close).safeCoerceIn(14f, mainHeightPx - 14f)
            val countdown = if (!analysis.meta.isPrediction) {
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

            // 1. Horizontal grid + Price axis labels from DegenView chart-core
            val lblPad = labelFontPx * 0.55f
            for (mark in priceMarks) {
                val y = priceToY(mark.value)
                if (y in 4f..(mainHeightPx - 4f)) {
                    drawLine(
                        color = DvColors.GridLine,
                        start = Offset(0f, y),
                        end = Offset(plotW, y),
                        strokeWidth = 1f,
                    )
                    // Avoid drawing right-axis label directly underneath the live price tag
                    if (y + lblPad < tagTop || y - lblPad > tagBot) {
                        drawContext.canvas.nativeCanvas.drawText(
                            Formatters.formatPrice(mark.value, analysis.meta),
                            plotW + with(density) { 6.dp.toPx() },
                            y + labelFontPx * 0.35f,
                            if (mark.bold) axisPaintBold else axisPaintRegular,
                        )
                    }
                }
            }

            // 2. Vertical grid + Time axis labels from DegenView chart-core
            for (lbl in timeLabels) {
                val x = barCenterX(lbl.index)
                if (x in 4f..(plotW - 4f)) {
                    drawLine(
                        color = DvColors.GridLine,
                        start = Offset(x, 0f),
                        end = Offset(x, totalPlotHeightPx),
                        strokeWidth = 1f,
                    )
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
                                color = if (c.isUp) DvColors.BullSoft else DvColors.BearSoft,
                                topLeft = Offset(x, mainHeightPx - h),
                                size = Size(candleBodyW, h),
                            )
                        }
                    }
                }

                // 4. Order Block Detector Boxes (LuxAlgo 5 3 3 Wick)
                if (settings.showOrderBlocks) {
                    val allObs = analysis.indicators.orderBlocks.bullish + analysis.indicators.orderBlocks.bearish
                    for (ob in allObs) {
                        val xStart = barCenterX(ob.startIdx).coerceIn(0f, plotW)
                        val xEnd = if (ob.mitigated) barCenterX(ob.endIdx).coerceIn(0f, plotW) else plotW
                        if (xEnd <= xStart) continue
                        val yTop = priceToY(ob.top)
                        val yBot = priceToY(ob.bottom)
                        val boxH = (yBot - yTop).coerceAtLeast(2f)
                        val fillColor = if (ob.bullish) DvColors.BullSoft else DvColors.BearSoft
                        val strokeColor = if (ob.bullish) DvColors.BullMid else DvColors.BearMid
                        drawRect(
                            color = fillColor,
                            topLeft = Offset(xStart, yTop),
                            size = Size(xEnd - xStart, boxH),
                        )
                        drawLine(strokeColor, Offset(xStart, yTop), Offset(xEnd, yTop), strokeWidth = 1.4f)
                        drawLine(strokeColor, Offset(xStart, yBot), Offset(xEnd, yBot), strokeWidth = 1.4f)
                        val yAvg = priceToY(ob.avg)
                        drawLine(
                            color = strokeColor,
                            start = Offset(xStart, yAvg),
                            end = Offset(xEnd, yAvg),
                            strokeWidth = 1f,
                            pathEffect = dashEffect,
                        )
                    }
                }

                // 5. Optional EMA 20 / 50 / 200 & Supertrend
                if (settings.showEmas) {
                    drawLineSeries(analysis.indicators.ema20, DvColors.Ema20, 2.2f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::priceToY)
                    drawLineSeries(analysis.indicators.ema50, DvColors.Ema50, 2.2f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::priceToY)
                    drawLineSeries(analysis.indicators.ema200, DvColors.Ema200, 2.6f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::priceToY)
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

                // 6. Major Chart Patterns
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
                        val ax = barCenterX(pat.anchorIdx)
                        if (ax in 0f..plotW) {
                            val ay = priceToY(pat.anchorPrice).safeCoerceIn(18f, mainHeightPx - 18f)
                            drawPill(
                                text = pat.name,
                                centerX = ax,
                                centerY = (ay - with(density) { 14.dp.toPx() }).safeCoerceIn(16f, mainHeightPx - 16f),
                                plotWidth = plotW,
                                bgColor = color.copy(alpha = 0.92f),
                                rectPaint = badgeRectPaint,
                                textPaint = badgeTextPaint,
                            )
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

                // 8. Candlesticks
                if (analysis.meta.isPrediction) {
                    val linePath = Path()
                    var started = false
                    for (i in firstVisibleIdx..lastVisibleIdx) {
                        val x = barCenterX(i)
                        val y = priceToY(candles[i].close)
                        if (!started) {
                            linePath.moveTo(x, y)
                            started = true
                        } else {
                            linePath.lineTo(x, y)
                        }
                    }
                    drawPath(linePath, DvColors.Bull, style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                } else {
                    val wickW = (barWidthPx * 0.14f).coerceIn(1.0f, 2.8f)
                    val bodyW = (barWidthPx * 0.68f).coerceAtLeast(1.5f)
                    for (i in firstVisibleIdx..lastVisibleIdx) {
                        val c = candles[i]
                        val cx = barCenterX(i)
                        if (cx + bodyW < 0f || cx - bodyW > plotW) continue
                        val col = if (c.isUp) DvColors.Bull else DvColors.Bear
                        val yH = priceToY(c.high)
                        val yL = priceToY(c.low)
                        val yO = priceToY(c.open)
                        val yC = priceToY(c.close)
                        drawLine(col, Offset(cx, yH), Offset(cx, yL), strokeWidth = wickW)
                        val topB = min(yO, yC)
                        val botB = max(yO, yC)
                        drawRect(
                            color = col,
                            topLeft = Offset(cx - bodyW * 0.5f, topB),
                            size = Size(bodyW, (botB - topB).coerceAtLeast(1.8f)),
                        )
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
                tagTextPaint.typeface = Typeface.MONOSPACE
                tagTextPaint.textSize = with(density) { 9.5f.sp.toPx() }
                drawContext.canvas.nativeCanvas.drawText(
                    countdown,
                    plotW + with(density) { 6.dp.toPx() },
                    tagTop + with(density) { 25.dp.toPx() },
                    tagTextPaint,
                )
            }

            // 11. RSI Multi Length Sub-Pane
            if (showRsi && rsiHeightPx > 30f) {
                val rsi = analysis.indicators.rsiMulti
                drawLine(DvColors.Hairline, Offset(0f, mainHeightPx), Offset(size.width, mainHeightPx), strokeWidth = 2f)

                clipRect(left = 0f, top = mainHeightPx, right = plotW, bottom = totalPlotHeightPx) {
                    for (i in firstVisibleIdx..lastVisibleIdx) {
                        val cx = barCenterX(i)
                        if (i in rsi.obBars) {
                            drawRect(
                                color = DvColors.BearSoft,
                                topLeft = Offset(cx - barWidthPx * 0.5f, mainHeightPx),
                                size = Size(barWidthPx, rsiHeightPx),
                            )
                        } else if (i in rsi.osBars) {
                            drawRect(
                                color = DvColors.BullSoft,
                                topLeft = Offset(cx - barWidthPx * 0.5f, mainHeightPx),
                                size = Size(barWidthPx, rsiHeightPx),
                            )
                        }
                    }

                    val y80 = rsiToY(rsi.overbought)
                    val y50 = rsiToY(50.0)
                    val y20 = rsiToY(rsi.oversold)
                    drawLine(DvColors.Bull.copy(alpha = 0.65f), Offset(0f, y80), Offset(plotW, y80), 1.5f)
                    drawLine(DvColors.TextMuted.copy(alpha = 0.5f), Offset(0f, y50), Offset(plotW, y50), 1.2f, pathEffect = dashEffect)
                    drawLine(DvColors.Bear.copy(alpha = 0.75f), Offset(0f, y20), Offset(plotW, y20), 1.5f)

                    drawLineSeries(rsi.fast, DvColors.OrangeFast.copy(alpha = 0.8f), 2.0f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::rsiToY)
                    drawLineSeries(rsi.mean, DvColors.PurpleRsi, 2.8f, firstVisibleIdx, lastVisibleIdx, ::barCenterX, ::rsiToY)
                }

                val y80 = rsiToY(rsi.overbought)
                val y20 = rsiToY(rsi.oversold)
                val rsiLblX = plotW + with(density) { 6.dp.toPx() }
                drawContext.canvas.nativeCanvas.drawText("80.0", rsiLblX, y80 + labelFontPx * 0.35f, axisPaintRegular)
                drawContext.canvas.nativeCanvas.drawText("20.0", rsiLblX, y20 + labelFontPx * 0.35f, axisPaintRegular)

                val rsiTagH = with(density) { 17.dp.toPx() }
                val curY = rsiToY(rsi.currentMean).safeCoerceIn(mainHeightPx + rsiTagH * 0.5f + 2f, mainHeightPx + rsiHeightPx - rsiTagH * 0.5f - 2f)
                badgeRectPaint.color = DvColors.PurpleRsi.toArgb()
                drawContext.canvas.nativeCanvas.drawRoundRect(
                    plotW + 2f,
                    curY - rsiTagH * 0.5f,
                    plotW + tagW,
                    curY + rsiTagH * 0.5f,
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

            // Axis dividers
            drawLine(DvColors.Hairline, Offset(plotW, 0f), Offset(plotW, totalPlotHeightPx), strokeWidth = 1.5f)
            drawLine(DvColors.Hairline, Offset(0f, totalPlotHeightPx), Offset(size.width, totalPlotHeightPx), strokeWidth = 1.5f)

            // 12. Active Crosshair Overlay
            if (crosshairIndex in candles.indices) {
                val c = candles[crosshairIndex]
                val cx = barCenterX(crosshairIndex).coerceIn(0f, plotW)
                val cy = priceToY(c.close).safeCoerceIn(0f, mainHeightPx)
                drawLine(DvColors.TextSecondary.copy(alpha = 0.75f), Offset(cx, 0f), Offset(cx, totalPlotHeightPx), strokeWidth = 1.4f, pathEffect = dashEffect)
                drawLine(DvColors.TextSecondary.copy(alpha = 0.75f), Offset(0f, cy), Offset(plotW, cy), strokeWidth = 1.4f, pathEffect = dashEffect)
                drawCircle(DvColors.TextPrimary, radius = 6f, center = Offset(cx, cy))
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
                        val dragBodyId = if (canEditHit && hitAtDown is DrawingHit.Body && hitAtDown.drawingId == curSelectedId) {
                            hitAtDown.drawingId
                        } else null
                        val dragBodyStartScreen = if (dragBodyId != null && hitDrawing != null) {
                            hitDrawing.points.map(::toScreenCurrent)
                        } else emptyList()
                        var latestEditedPoints: List<ChartPoint>? = null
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
                        } else if (isCrosshairScrub) {
                            val leftF = currentLeftF()
                            val idx = floor(((downPos.x - barWidthPx * 0.5f) / barWidthPx) + leftF + 0.5f).toInt()
                            crosshairIndex = idx.coerceIn(0, curCandleCount - 1)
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
                                        } else if (measurePoints != null) {
                                            measurePoints = null
                                        } else if (hitAtDown != null) {
                                            onSelectDrawing(hitAtDown.drawingId)
                                            crosshairIndex = -1
                                        } else if (curSelectedId != null) {
                                            onSelectDrawing(null)
                                        } else if (!curCrosshairLocked && upTime - lastTapUpTime < 280L) {
                                            rightMarginBars = 4.5f
                                            barWidthPx = defaultBarWidthPx
                                            yAutoScale = true
                                            crosshairIndex = -1
                                            lastTapUpTime = 0L
                                        } else {
                                            if (!curCrosshairLocked && crosshairIndex >= 0) {
                                                crosshairIndex = -1
                                            }
                                            lastTapUpTime = upTime
                                        }
                                    }
                                    isCrosshairScrub && !curCrosshairLocked -> {
                                        crosshairIndex = -1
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
                                        if (curPendingPoints.isEmpty() && tool.requiredPoints >= 2 && distFromDown >= dragCommitDistPx && liveDragAnchorStart == null) {
                                            liveDragAnchorStart = downSnap?.point ?: snap.point
                                        }
                                        liveDraftPoint = snap.point
                                        liveSnapOffset = snap.snappedOffset
                                        if (change.positionChanged()) change.consume()
                                    }
                                    dragHandle != null && hitDrawing != null -> {
                                        val snap = resolveSnap(change.position, applyMagnet = true)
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
                                            val leftF = currentLeftF()
                                            val idx = floor(((change.position.x - barWidthPx * 0.5f) / barWidthPx) + leftF + 0.5f).toInt()
                                            crosshairIndex = idx.coerceIn(0, curCandleCount - 1)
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

        // Top OHLCV & Indicator Legends Overlay (FlowRow prevents single-letter vertical wrapping of Volume!)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, top = 6.dp, end = 76.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            val isBull = activeCandle.close >= prevCandle.close
            val valColor = if (isBull) DvColors.Bull else DvColors.Bear
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(DvColors.BgCanvas.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "O ${Formatters.formatPrice(activeCandle.open, analysis.meta)}  H ${Formatters.formatPrice(activeCandle.high, analysis.meta)}  L ${Formatters.formatPrice(activeCandle.low, analysis.meta)}  C ${Formatters.formatPrice(activeCandle.close, analysis.meta)}",
                    color = valColor,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false,
                )
                if (activeCandle.volume > 0.0) {
                    Text(
                        text = "V ${Formatters.formatVolume(activeCandle.volume)}",
                        color = DvColors.TextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (crosshairIndex in candles.indices) {
                Text(
                    text = formatTimestamp(activeCandle.openTime),
                    color = DvColors.TextPrimary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(DvColors.BgElevated)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(DvColors.BgCanvas.copy(alpha = 0.72f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    text = if (settings.collapseChartLegend) "▼" else "▲",
                    color = DvColors.TextSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(4.dp))
                        .clickable(onClick = onToggleLegendCollapse)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
                if (!settings.collapseChartLegend && settings.showOrderBlocks) {
                    Text(
                        text = "OB 5·3·3 Wick",
                        color = DvColors.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                    )
                }
                if (!settings.collapseChartLegend && settings.showConsensusSignals) {
                    val vCol = when {
                        consensus.verdict.contains("BUY") -> DvColors.Bull
                        consensus.verdict.contains("SELL") -> DvColors.Bear
                        else -> DvColors.TextSecondary
                    }
                    Text(
                        text = "16-Ind: ${consensus.verdict} (${consensus.buyVotes}B/${consensus.sellVotes}S)",
                        color = vCol,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(DvColors.BgElevated.copy(alpha = 0.85f))
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(4.dp))
                            .clickable(onClick = onOpenConsensus)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }

        // RSI Sub-pane header + OB/OS % pills
        if (showRsi && rsiHeightPx > 30f) {
            val topDp = with(density) { (mainHeightPx + 4f).toDp() }
            val rsi = analysis.indicators.rsiMulti
            val liveRsiIdx = if (crosshairIndex in candles.indices) crosshairIndex else candles.lastIndex
            val curMean = rsi.mean.getOrNull(liveRsiIdx) ?: rsi.currentMean
            val curFast = rsi.fast.getOrNull(liveRsiIdx) ?: rsi.currentFast
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = topDp, start = 8.dp, end = 76.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "RSI Multi 21·7",
                        color = DvColors.TextSecondary,
                        fontSize = 10.sp,
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", curMean),
                        color = DvColors.PurpleRsi,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f", curFast),
                        color = DvColors.OrangeFast,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "OB ${rsi.overboughtPct.roundToInt()}%",
                        color = if (rsi.overboughtPct > 0) DvColors.Bear else DvColors.TextMuted,
                        fontSize = 9.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(DvColors.BgElevated.copy(alpha = 0.8f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                    Text(
                        text = "OS ${rsi.oversoldPct.roundToInt()}%",
                        color = if (rsi.oversoldPct > 0) DvColors.Bull else DvColors.TextMuted,
                        fontSize = 9.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(DvColors.BgElevated.copy(alpha = 0.8f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
        }

        // Bottom-left action bar: Crosshair, Reset, and Y Auto-scale indicator
        val actionBottomPadding = with(density) { (rsiHeightPx + timeAxisHeightPx + 8f).toDp() }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = actionBottomPadding),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (crosshairLocked) "Crosshair ON" else "Crosshair",
                color = if (crosshairLocked) DvColors.TextPrimary else DvColors.TextSecondary,
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (crosshairLocked) DvColors.BgHover else DvColors.BgSurface.copy(alpha = 0.85f))
                    .border(1.dp, if (crosshairLocked) DvColors.TextSecondary else DvColors.Hairline, RoundedCornerShape(5.dp))
                    .clickable {
                        onCrosshairToggle()
                        if (crosshairLocked) crosshairIndex = -1
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
            if (abs(rightMarginBars - 4.5f) > 1.0f || abs(barWidthPx - defaultBarWidthPx) > 2f) {
                Text(
                    text = "Reset",
                    color = DvColors.TextSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(DvColors.BgSurface.copy(alpha = 0.85f))
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(5.dp))
                        .clickable {
                            rightMarginBars = 4.5f
                            barWidthPx = defaultBarWidthPx
                            yAutoScale = true
                            crosshairIndex = -1
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            if (!yAutoScale) {
                Text(
                    text = "Auto Y",
                    color = DvColors.Bull,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(DvColors.BullSoft)
                        .border(1.dp, DvColors.BullMid, RoundedCornerShape(5.dp))
                        .clickable { yAutoScale = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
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
