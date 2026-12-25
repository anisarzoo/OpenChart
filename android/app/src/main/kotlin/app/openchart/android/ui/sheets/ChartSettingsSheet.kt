package app.openchart.android.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import app.openchart.android.data.CandlePalette
import app.openchart.android.data.CanvasBgPreset
import app.openchart.android.data.ChartAnalysis
import app.openchart.android.data.ChartType
import app.openchart.android.data.CrosshairStyle
import app.openchart.android.data.GridMode
import app.openchart.android.data.IndicatorSettings
import app.openchart.android.data.MagnetMode
import app.openchart.android.data.PriceScaleMode
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.CompactToggle
import app.openchart.android.ui.components.FlatSheet
import app.openchart.android.ui.components.FlatSlider
import app.openchart.android.ui.components.SheetHeader
import app.openchart.android.ui.components.SheetSectionLabel
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SheetTabularMono = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

@Composable
fun ChartSettingsSheet(
    settings: IndicatorSettings,
    magnetMode: MagnetMode,
    onSettingsChange: (IndicatorSettings) -> Unit,
    onMagnetModeChange: (MagnetMode) -> Unit,
    onOpenPriceAlert: () -> Unit,
    onToggleFullscreen: () -> Unit = {},
    isFullscreen: Boolean = false,
    splitViewEnabled: Boolean = false,
    onToggleSplitView: () -> Unit = {},
    onStartReplay: () -> Unit = {},
    onShareSnapshot: () -> Unit = {},
    onResetView: () -> Unit,
    onDismiss: () -> Unit,
) {
    val st = settings.style

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
        ) {
            SheetHeader(title = "Chart Settings", onAction = onDismiss)
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                SheetSectionLabel("SERIES & SCALE")

                ChipSection(
                    title = "Chart Type",
                    items = ChartType.entries.map { it to it.label },
                    selected = settings.chartType,
                    onSelect = { onSettingsChange(settings.copy(chartType = it)) },
                )
                Spacer(modifier = Modifier.height(12.dp))

                ChipSection(
                    title = "Price Scale",
                    items = PriceScaleMode.entries.map { it to it.label },
                    selected = settings.effectiveScaleMode,
                    onSelect = {
                        onSettingsChange(settings.copy(logarithmic = it == PriceScaleMode.LOG, style = st.copy(scaleMode = it)))
                    },
                )

                SheetSectionLabel("APPEARANCE")

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("Candle Colors", color = DvColors.TextSecondary, fontSize = 12.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CandlePalette.entries.forEach { pal ->
                            val sel = st.candlePalette == pal
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clickable { onSettingsChange(settings.copy(style = st.copy(candlePalette = pal))) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) DvColors.BgHover else DvColors.BgElevated)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(pal.upArgb)))
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(pal.downArgb)))
                                    Text(
                                        text = pal.label,
                                        color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                ChipSection(
                    title = "Background",
                    items = CanvasBgPreset.entries.map { it to it.label },
                    selected = st.canvasBg,
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(canvasBg = it))) },
                )
                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Volume opacity", color = DvColors.TextSecondary, fontSize = 12.sp)
                        Text("${(st.volumeOpacity * 100).toInt()}%", color = DvColors.TextPrimary, style = SheetTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium))
                    }
                    FlatSlider(
                        value = st.volumeOpacity,
                        valueRange = 0.05f..0.75f,
                        onValueChange = { onSettingsChange(settings.copy(style = st.copy(volumeOpacity = it))) },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Order block fill", color = DvColors.TextSecondary, fontSize = 12.sp)
                        Text("${(st.obFillOpacity * 100).toInt()}%", color = DvColors.TextPrimary, style = SheetTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium))
                    }
                    FlatSlider(
                        value = st.obFillOpacity,
                        valueRange = 0.05f..0.60f,
                        onValueChange = { onSettingsChange(settings.copy(style = st.copy(obFillOpacity = it))) },
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                ColorSwatchRow(
                    title = "RSI Line Color",
                    selectedArgb = st.rsiColorArgb,
                    palette = listOf(0xFF9C6ADEL, 0xFFF59E0BL, 0xFF089981L, 0xFFF43F5EL, 0xFFD4A373L, 0xFFE8ECF2L),
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(rsiColorArgb = it))) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ColorSwatchRow(
                    title = "Fast EMA Color",
                    selectedArgb = st.ema20ColorArgb,
                    palette = listOf(0xFFF59E0BL, 0xFF089981L, 0xFFA78BFAL, 0xFFF23645L, 0xFF9CA3AFL, 0xFFE8ECF2L),
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(ema20ColorArgb = it))) },
                )

                SheetSectionLabel("GRID & CURSOR")

                ChipSection(
                    title = "Gridlines",
                    items = GridMode.entries.map { it to it.label },
                    selected = st.gridMode,
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(gridMode = it))) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChipSection(
                    title = "Crosshair Line",
                    items = CrosshairStyle.entries.map { it to it.label },
                    selected = st.crosshairStyle,
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(crosshairStyle = it))) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ChipSection(
                    title = "OHLC Magnet",
                    items = MagnetMode.entries.map { it to it.label.removePrefix("Magnet ") },
                    selected = magnetMode,
                    onSelect = onMagnetModeChange,
                )

                SheetSectionLabel("DISPLAY")

                StyleToggle("Candle countdown", st.showCountdown) {
                    onSettingsChange(settings.copy(style = st.copy(showCountdown = it)))
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                StyleToggle("OHLCV line", st.showOhlcv) {
                    onSettingsChange(settings.copy(style = st.copy(showOhlcv = it)))
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                StyleToggle("Watermark", st.showWatermark) {
                    onSettingsChange(settings.copy(style = st.copy(showWatermark = it)))
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                StyleToggle("Volume histogram", settings.showVolume) {
                    onSettingsChange(settings.copy(showVolume = it))
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (splitViewEnabled) DvColors.BgHover else DvColors.BgElevated)
                            .clickable {
                                onDismiss()
                                onToggleSplitView()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (splitViewEnabled) "Close Split" else "Split View",
                            color = DvColors.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable {
                                onDismiss()
                                onShareSnapshot()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Share PNG", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable {
                                onDismiss()
                                onStartReplay()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Bar Replay", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable {
                                onDismiss()
                                onOpenPriceAlert()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+ Alert", color = DvColors.OrangeFast, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable {
                                onDismiss()
                                onToggleFullscreen()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (isFullscreen) "Exit Full" else "Fullscreen", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable {
                                onDismiss()
                                onResetView()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Reset View", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
fun MarketStatusSheet(
    analysis: ChartAnalysis?,
    symbol: String,
    sourceSlug: String,
    timeframe: String,
    liveMode: String,
    onDismiss: () -> Unit,
) {
    val last = analysis?.candles?.lastOrNull()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val countdown = last?.let { Formatters.formatCountdown(it.closeTime, nowMs) }
    val progress = if (last != null && last.closeTime > last.openTime) {
        ((nowMs - last.openTime).toFloat() / (last.closeTime - last.openTime).toFloat()).coerceIn(0f, 1f)
    } else 0f
    val statusColor = when (liveMode) {
        "streaming" -> DvColors.Bull
        "polling" -> DvColors.OrangeFast
        else -> DvColors.TextMuted
    }
    val statusLabel = when (liveMode) {
        "streaming" -> "Market open · Live stream"
        "polling" -> "Connected · Polling feed"
        else -> "Connecting..."
    }
    val utcFormatter = remember {
        SimpleDateFormat("EEE, HH:mm:ss 'UTC'", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
    }
    val nowUtc = utcFormatter.format(Date(nowMs))

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetHeader(title = analysis?.meta?.symbol ?: symbol, onAction = onDismiss)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Text(
                    text = statusLabel,
                    color = statusColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${analysis?.meta?.sourceName ?: sourceSlug} · $timeframe",
                    color = DvColors.TextPrimary,
                    fontSize = 13.5.sp,
                )
                if (countdown != null) {
                    Text(
                        text = "Current bar closes in $countdown",
                        color = DvColors.TextPrimary,
                        style = SheetTabularMono.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = DvColors.Bull,
                        trackColor = DvColors.BgElevated,
                    )
                }
            }
            Text(
                text = "Feed time: $nowUtc",
                color = DvColors.TextSecondary,
                style = SheetTabularMono.copy(fontSize = 12.sp),
            )
        }
    }
}

@Composable
private fun <T> ChipSection(
    title: String,
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(text = title, color = DvColors.TextSecondary, fontSize = 12.sp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEach { (value, label) ->
                val sel = value == selected
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clickable { onSelect(value) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) DvColors.BgHover else DvColors.BgElevated)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleToggle(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, color = DvColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        CompactToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    selectedArgb: Long,
    palette: List<Long>,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = title, color = DvColors.TextSecondary, fontSize = 12.sp)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            palette.forEach { argb ->
                val sel = selectedArgb == argb
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(argb) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (sel) 28.dp else 22.dp)
                            .clip(CircleShape)
                            .background(if (sel) DvColors.TextPrimary else Color.Transparent)
                            .padding(if (sel) 2.5.dp else 0.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(argb)),
                        )
                    }
                }
            }
        }
    }
}


