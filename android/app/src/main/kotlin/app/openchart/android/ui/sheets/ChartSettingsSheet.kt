package app.openchart.android.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartSettingsSheet(
    settings: IndicatorSettings,
    magnetMode: MagnetMode,
    onSettingsChange: (IndicatorSettings) -> Unit,
    onMagnetModeChange: (MagnetMode) -> Unit,
    onOpenPriceAlert: () -> Unit,
    onToggleFullscreen: () -> Unit = {},
    isFullscreen: Boolean = false,
    onResetView: () -> Unit,
    onDismiss: () -> Unit,
) {
    val st = settings.style

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Chart Appearance & Settings",
                    color = DvColors.TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Done",
                    color = DvColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Chart Type
                ChipSection(
                    title = "Chart Type",
                    items = ChartType.entries.map { it to it.label },
                    selected = settings.chartType,
                    onSelect = { onSettingsChange(settings.copy(chartType = it)) },
                )

                // Candle Color Palette
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Candle Colors", color = DvColors.TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CandlePalette.entries.forEach { pal ->
                            val sel = st.candlePalette == pal
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (sel) DvColors.BgHover else DvColors.BgElevated)
                                    .border(1.dp, if (sel) DvColors.TextPrimary else DvColors.Hairline, RoundedCornerShape(7.dp))
                                    .clickable { onSettingsChange(settings.copy(style = st.copy(candlePalette = pal))) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(Color(pal.upArgb)))
                                Box(Modifier.size(8.dp).clip(CircleShape).background(Color(pal.downArgb)))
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

                // Canvas Background
                ChipSection(
                    title = "Canvas Background",
                    items = CanvasBgPreset.entries.map { it to it.label },
                    selected = st.canvasBg,
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(canvasBg = it))) },
                )

                // Price Scale Mode
                ChipSection(
                    title = "Price Scale Mode",
                    items = PriceScaleMode.entries.map { it to it.label },
                    selected = settings.effectiveScaleMode,
                    onSelect = {
                        onSettingsChange(settings.copy(logarithmic = it == PriceScaleMode.LOG, style = st.copy(scaleMode = it)))
                    },
                )

                // Volume & Order Block Opacity Sliders
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Volume Opacity", color = DvColors.TextSecondary, fontSize = 11.5.sp)
                        Text("${(st.volumeOpacity * 100).toInt()}%", color = DvColors.TextPrimary, fontSize = 11.5.sp)
                    }
                    Slider(
                        value = st.volumeOpacity,
                        onValueChange = { onSettingsChange(settings.copy(style = st.copy(volumeOpacity = it))) },
                        valueRange = 0.05f..0.75f,
                        colors = SliderDefaults.colors(thumbColor = DvColors.TextPrimary, activeTrackColor = DvColors.Bull, inactiveTrackColor = DvColors.Hairline),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Order Block Fill Opacity", color = DvColors.TextSecondary, fontSize = 11.5.sp)
                        Text("${(st.obFillOpacity * 100).toInt()}%", color = DvColors.TextPrimary, fontSize = 11.5.sp)
                    }
                    Slider(
                        value = st.obFillOpacity,
                        onValueChange = { onSettingsChange(settings.copy(style = st.copy(obFillOpacity = it))) },
                        valueRange = 0.05f..0.60f,
                        colors = SliderDefaults.colors(thumbColor = DvColors.TextPrimary, activeTrackColor = DvColors.Bull, inactiveTrackColor = DvColors.Hairline),
                    )
                }

                // Indicator Color Presets
                ColorSwatchRow(
                    title = "RSI Line Color",
                    selectedArgb = st.rsiColorArgb,
                    palette = listOf(0xFF9C6ADEL, 0xFF38BDF8L, 0xFFF59E0BL, 0xFF089981L, 0xFFF43F5EL, 0xFFE8ECF2L),
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(rsiColorArgb = it))) },
                )
                ColorSwatchRow(
                    title = "Fast EMA Color",
                    selectedArgb = st.ema20ColorArgb,
                    palette = listOf(0xFFF59E0BL, 0xFF089981L, 0xFF38BDF8L, 0xFFA78BFAL, 0xFFF23645L, 0xFFE8ECF2L),
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(ema20ColorArgb = it))) },
                )

                // Gridlines
                ChipSection(
                    title = "Gridlines",
                    items = GridMode.entries.map { it to it.label },
                    selected = st.gridMode,
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(gridMode = it))) },
                )

                // Crosshair Style & Optional Magnet
                ChipSection(
                    title = "Crosshair Line",
                    items = CrosshairStyle.entries.map { it to it.label },
                    selected = st.crosshairStyle,
                    onSelect = { onSettingsChange(settings.copy(style = st.copy(crosshairStyle = it))) },
                )

                ChipSection(
                    title = "OHLC Magnet (optional snap)",
                    items = MagnetMode.entries.map { it to it.label.removePrefix("Magnet ") },
                    selected = magnetMode,
                    onSelect = onMagnetModeChange,
                )

                HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

                // Display Toggles
                StyleToggle("Candle Countdown", st.showCountdown) {
                    onSettingsChange(settings.copy(style = st.copy(showCountdown = it)))
                }
                StyleToggle("OHLCV Header Line", st.showOhlcv) {
                    onSettingsChange(settings.copy(style = st.copy(showOhlcv = it)))
                }
                StyleToggle("Ticker Watermark", st.showWatermark) {
                    onSettingsChange(settings.copy(style = st.copy(showWatermark = it)))
                }
                StyleToggle("Volume Histogram", settings.showVolume) {
                    onSettingsChange(settings.copy(showVolume = it))
                }
                StyleToggle("Logarithmic Price Scale", settings.logarithmic) {
                    onSettingsChange(settings.copy(logarithmic = it))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                            .clickable {
                                onDismiss()
                                onOpenPriceAlert()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+ Price Alert", color = DvColors.OrangeFast, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                            .clickable {
                                onDismiss()
                                onToggleFullscreen()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (isFullscreen) "Exit Full" else "Fullscreen", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                            .clickable {
                                onDismiss()
                                onResetView()
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Reset View", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val nowMs = System.currentTimeMillis()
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
    val nowUtc = SimpleDateFormat("EEE, HH:mm 'UTC'", Locale.US).apply {
        timeZone = java.util.TimeZone.getTimeZone("UTC")
    }.format(Date(nowMs))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = analysis?.meta?.symbol ?: symbol,
                color = DvColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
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
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = OpenChartMono,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = DvColors.Bull,
                        trackColor = DvColors.BgElevated,
                    )
                }
            }
            Text(
                text = "Feed time: $nowUtc",
                color = DvColors.TextSecondary,
                fontSize = 12.sp,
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
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = title, color = DvColors.TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEach { (value, label) ->
                val sel = value == selected
                Text(
                    text = label,
                    color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (sel) DvColors.BgHover else DvColors.BgElevated)
                        .border(1.dp, if (sel) DvColors.TextPrimary else DvColors.Hairline, RoundedCornerShape(7.dp))
                        .clickable { onSelect(value) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                )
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
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, color = DvColors.TextPrimary, fontSize = 13.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DvColors.BgCanvas,
                checkedTrackColor = DvColors.Bull,
                uncheckedThumbColor = DvColors.TextSecondary,
                uncheckedTrackColor = DvColors.BgElevated,
                uncheckedBorderColor = DvColors.Hairline,
            ),
        )
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    selectedArgb: Long,
    palette: List<Long>,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = title, color = DvColors.TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            palette.forEach { argb ->
                val sel = selectedArgb == argb
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(if (sel) 2.5.dp else 1.dp, if (sel) DvColors.TextPrimary else DvColors.Hairline, CircleShape)
                        .clickable { onSelect(argb) },
                )
            }
        }
    }
}

