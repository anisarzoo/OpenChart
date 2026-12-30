package app.openchart.android.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import app.openchart.android.data.IndicatorParams
import app.openchart.android.data.IndicatorSettings
import app.openchart.android.ui.components.CompactToggle
import app.openchart.android.ui.components.FlatSheet
import app.openchart.android.ui.components.SettingsGearIcon
import app.openchart.android.ui.components.SheetHeader
import app.openchart.android.ui.components.SheetSectionLabel
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import kotlin.math.roundToInt

private val IndicatorTabularMono = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

@Composable
fun IndicatorsSheet(
    settings: IndicatorSettings,
    onSettingsChange: (IndicatorSettings) -> Unit,
    onApplyParams: (IndicatorParams) -> Unit = { p -> onSettingsChange(settings.copy(params = p)) },
    onOpenConsensus: () -> Unit,
    onOpenPriceAlert: () -> Unit,
    compareSymbol: String? = null,
    onOpenCompare: () -> Unit = {},
    onClearCompare: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    var editingSection by remember { mutableStateOf<String?>(null) }
    var draftParams by remember(settings.params) { mutableStateOf(settings.params) }
    val p = settings.params

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
        ) {
            SheetHeader(title = "Indicators", onAction = onDismiss)
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                SheetSectionLabel("OVERLAYS")

                ToggleRow(
                    title = "Order Blocks (${p.obSwingLength}·${p.obBullLimit}·${p.obBearLimit} ${if (p.obUseBody) "Close" else "Wick"})",
                    subtitle = "Supply & demand zones",
                    checked = settings.showOrderBlocks,
                    onGearClick = { editingSection = if (editingSection == "ob") null else "ob" },
                ) { onSettingsChange(settings.copy(showOrderBlocks = it)) }
                if (editingSection == "ob") {
                    ParamEditorPanel(
                        onApply = { onApplyParams(draftParams); editingSection = null },
                        onReset = { draftParams = draftParams.copy(obSwingLength = 5, obBullLimit = 3, obBearLimit = 3, obUseBody = false, showMitigatedObs = false) },
                    ) {
                        IntStepper("Swing Length", draftParams.obSwingLength, 2, 20) { draftParams = draftParams.copy(obSwingLength = it) }
                        IntStepper("Bullish Limit", draftParams.obBullLimit, 1, 10) { draftParams = draftParams.copy(obBullLimit = it) }
                        IntStepper("Bearish Limit", draftParams.obBearLimit, 1, 10) { draftParams = draftParams.copy(obBearLimit = it) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { draftParams = draftParams.copy(showMitigatedObs = !draftParams.showMitigatedObs) },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Show Mitigated (S/R flip)", color = DvColors.TextSecondary, fontSize = 12.sp)
                            CompactToggle(checked = draftParams.showMitigatedObs) { draftParams = draftParams.copy(showMitigatedObs = it) }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(DvColors.BgSurface)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            listOf(false to "Wick", true to "Close").forEach { (useBody, lbl) ->
                                val sel = draftParams.obUseBody == useBody
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 38.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (sel) DvColors.BgHover else Color.Transparent)
                                        .clickable { draftParams = draftParams.copy(obUseBody = useBody) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = lbl,
                                        color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

                ToggleRow(
                    title = "Major Patterns",
                    subtitle = "Double Top/Bottom, Triangles, Wedges",
                    checked = settings.showPatterns,
                ) { onSettingsChange(settings.copy(showPatterns = it)) }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

                ToggleRow(
                    title = "EMA ${p.emaFast} / ${p.emaMid} / ${p.emaSlow}",
                    subtitle = "Moving average trend ribbon",
                    checked = settings.showEmas,
                    onGearClick = { editingSection = if (editingSection == "ema") null else "ema" },
                ) { onSettingsChange(settings.copy(showEmas = it)) }
                if (editingSection == "ema") {
                    ParamEditorPanel(
                        onApply = { onApplyParams(draftParams); editingSection = null },
                        onReset = { draftParams = draftParams.copy(emaFast = 20, emaMid = 50, emaSlow = 200) },
                    ) {
                        IntStepper("Fast", draftParams.emaFast, 2, 100) { draftParams = draftParams.copy(emaFast = it) }
                        IntStepper("Mid", draftParams.emaMid, 5, 200) { draftParams = draftParams.copy(emaMid = it) }
                        IntStepper("Slow", draftParams.emaSlow, 20, 400) { draftParams = draftParams.copy(emaSlow = it) }
                    }
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

                ToggleRow(
                    title = "Supertrend (${p.supertrendPeriod}, ${p.supertrendMult})",
                    subtitle = "ATR trailing stop line",
                    checked = settings.showSupertrend,
                    onGearClick = { editingSection = if (editingSection == "st") null else "st" },
                ) { onSettingsChange(settings.copy(showSupertrend = it)) }
                if (editingSection == "st") {
                    ParamEditorPanel(
                        onApply = { onApplyParams(draftParams); editingSection = null },
                        onReset = { draftParams = draftParams.copy(supertrendPeriod = 10, supertrendMult = 3.0) },
                    ) {
                        IntStepper("ATR Period", draftParams.supertrendPeriod, 2, 50) { draftParams = draftParams.copy(supertrendPeriod = it) }
                        DoubleStepper("Multiplier", draftParams.supertrendMult, 0.5, 10.0, 0.5) { draftParams = draftParams.copy(supertrendMult = it) }
                    }
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

                ToggleRow(
                    title = "Bollinger Bands (20, 2.0)",
                    subtitle = "SMA basis & 2σ volatility envelope",
                    checked = settings.showBollinger,
                ) { onSettingsChange(settings.copy(showBollinger = it)) }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

                ToggleRow(
                    title = "VWAP (Session)",
                    subtitle = "UTC-day anchored volume-weighted price",
                    checked = settings.showVwap,
                ) { onSettingsChange(settings.copy(showVwap = it)) }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

                ToggleRow(
                    title = "Volume",
                    subtitle = "Lower bar histogram",
                    checked = settings.showVolume,
                ) { onSettingsChange(settings.copy(showVolume = it)) }

                SheetSectionLabel("PANES & SIGNALS")

                ToggleRow(
                    title = "RSI Multi (${p.rsiLength}·${p.rsiSteps}·${p.rsiOverbought.toInt()}·${p.rsiOversold.toInt()})",
                    subtitle = "Multi-period oscillator & OB/OS shading",
                    checked = settings.showRsiMulti,
                    onGearClick = { editingSection = if (editingSection == "rsi") null else "rsi" },
                ) { onSettingsChange(settings.copy(showRsiMulti = it)) }
                if (editingSection == "rsi") {
                    ParamEditorPanel(
                        onApply = { onApplyParams(draftParams); editingSection = null },
                        onReset = { draftParams = draftParams.copy(rsiLength = 21, rsiSteps = 7, rsiOverbought = 80.0, rsiOversold = 20.0) },
                    ) {
                        IntStepper("Length", draftParams.rsiLength, 2, 100) { draftParams = draftParams.copy(rsiLength = it) }
                        IntStepper("Steps", draftParams.rsiSteps, 2, 20) { draftParams = draftParams.copy(rsiSteps = it) }
                        IntStepper("Overbought", draftParams.rsiOverbought.toInt(), 55, 95) { draftParams = draftParams.copy(rsiOverbought = it.toDouble()) }
                        IntStepper("Oversold", draftParams.rsiOversold.toInt(), 5, 45) { draftParams = draftParams.copy(rsiOversold = it.toDouble()) }
                    }
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

                ToggleRow(
                    title = "MACD (12, 26, 9)",
                    subtitle = "Momentum line, signal & histogram pane",
                    checked = settings.showMacd,
                ) { onSettingsChange(settings.copy(showMacd = it)) }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

                ToggleRow(
                    title = "16-Indicator Consensus",
                    subtitle = "Signals & header status dot",
                    checked = settings.showConsensusSignals,
                ) { onSettingsChange(settings.copy(showConsensusSignals = it)) }

                if (settings.showConsensusSignals) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        listOf("balanced" to "Balanced", "trend" to "Trend", "reversal" to "Reversal").forEach { (key, lbl) ->
                            val sel = p.consensusMode.equals(key, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) DvColors.BgSurface else Color.Transparent)
                                    .clickable {
                                        if (!sel) onApplyParams(p.copy(consensusMode = key))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable {
                                onDismiss()
                                onOpenConsensus()
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Open consensus breakdown", color = DvColors.TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        Text("View →", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                SheetSectionLabel("QUICK ACTIONS")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable {
                                if (compareSymbol != null) {
                                    onClearCompare()
                                } else {
                                    onDismiss()
                                    onOpenCompare()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (compareSymbol != null) "vs $compareSymbol" else "Compare",
                            color = DvColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (compareSymbol != null) "Clear" else "+ Add",
                            color = if (compareSymbol != null) DvColors.Bear else DvColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable {
                                onDismiss()
                                onOpenPriceAlert()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "Price Alert", color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(text = "+ Add", color = DvColors.OrangeFast, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onGearClick: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, color = DvColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = DvColors.TextSecondary, fontSize = 11.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (onGearClick != null) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onGearClick),
                    contentAlignment = Alignment.Center,
                ) {
                    SettingsGearIcon(color = DvColors.TextSecondary, size = 16.dp)
                }
            }
            CompactToggle(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun ParamEditorPanel(
    onApply: () -> Unit,
    onReset: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DvColors.BgElevated)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        content()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface)
                    .clickable(onClick = onReset)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "Reset", color = DvColors.TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.TextPrimary)
                    .clickable(onClick = onApply),
                contentAlignment = Alignment.Center,
            ) {
                Text("Apply", color = DvColors.BgCanvas, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun IntStepper(label: String, value: Int, minVal: Int, maxVal: Int, onChange: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = DvColors.TextSecondary, fontSize = 12.5.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 40.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface)
                    .clickable { if (value > minVal) onChange(value - 1) },
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "−", color = if (value > minVal) DvColors.TextPrimary else DvColors.TextMuted, fontSize = 16.sp)
            }
            Text(
                text = value.toString(),
                color = DvColors.TextPrimary,
                style = IndicatorTabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.sizeIn(minWidth = 34.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 40.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface)
                    .clickable { if (value < maxVal) onChange(value + 1) },
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "+", color = if (value < maxVal) DvColors.TextPrimary else DvColors.TextMuted, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun DoubleStepper(label: String, value: Double, minVal: Double, maxVal: Double, step: Double, onChange: (Double) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = DvColors.TextSecondary, fontSize = 12.5.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 40.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface)
                    .clickable {
                        val next = ((value - step) * 10.0).roundToInt() / 10.0
                        if (next >= minVal) onChange(next)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "−", color = if (value > minVal + 1e-6) DvColors.TextPrimary else DvColors.TextMuted, fontSize = 16.sp)
            }
            Text(
                text = String.format(java.util.Locale.US, "%.1f", value),
                color = DvColors.TextPrimary,
                style = IndicatorTabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.sizeIn(minWidth = 34.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 40.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface)
                    .clickable {
                        val next = ((value + step) * 10.0).roundToInt() / 10.0
                        if (next <= maxVal) onChange(next)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "+", color = if (value < maxVal - 1e-6) DvColors.TextPrimary else DvColors.TextMuted, fontSize = 16.sp)
            }
        }
    }
}

