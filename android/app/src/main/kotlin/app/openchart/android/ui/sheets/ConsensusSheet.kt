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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.data.ChartType
import app.openchart.android.data.IndicatorParams
import app.openchart.android.data.IndicatorSettings
import app.openchart.android.ui.components.SettingsGearIcon
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndicatorsSheet(
    settings: IndicatorSettings,
    onSettingsChange: (IndicatorSettings) -> Unit,
    onApplyParams: (IndicatorParams) -> Unit = { p -> onSettingsChange(settings.copy(params = p)) },
    onOpenConsensus: () -> Unit,
    onOpenPriceAlert: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingSection by remember { mutableStateOf<String?>(null) }
    var draftParams by remember(settings.params) { mutableStateOf(settings.params) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                .heightIn(max = 650.dp)
                .padding(horizontal = 14.dp)
                .padding(bottom = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Indicators & Scale",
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
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Chart Type",
                    color = DvColors.TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ChartType.entries.forEach { ct ->
                        val active = settings.chartType == ct
                        Text(
                            text = ct.label,
                            color = if (active) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) DvColors.BgHover else DvColors.BgElevated)
                                .border(
                                    1.dp,
                                    if (active) DvColors.TextPrimary else DvColors.Hairline,
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable { onSettingsChange(settings.copy(chartType = ct)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                        .clickable {
                            onDismiss()
                            onOpenPriceAlert()
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(text = "Set Price Alert", color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(text = "Notify when price crosses above or below a target", color = DvColors.TextSecondary, fontSize = 11.sp)
                    }
                    Text(text = "+ Add", color = DvColors.OrangeFast, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

                // Order Blocks + Gear
                val p = settings.params
                ToggleRow(
                    title = "Order Block Detector (${p.obSwingLength}·${p.obBullLimit}·${p.obBearLimit} ${if (p.obUseBody) "Body" else "Wick"})",
                    subtitle = "Bullish & bearish institutional zones",
                    checked = settings.showOrderBlocks,
                    onGearClick = { editingSection = if (editingSection == "ob") null else "ob" },
                ) { onSettingsChange(settings.copy(showOrderBlocks = it)) }
                if (editingSection == "ob") {
                    ParamEditorCard(
                        onApply = { onApplyParams(draftParams); editingSection = null },
                        onReset = { draftParams = draftParams.copy(obSwingLength = 5, obBullLimit = 3, obBearLimit = 3, obUseBody = false) },
                    ) {
                        IntStepper("Swing Length", draftParams.obSwingLength, 2, 20) { draftParams = draftParams.copy(obSwingLength = it) }
                        IntStepper("Bull OB Limit", draftParams.obBullLimit, 1, 10) { draftParams = draftParams.copy(obBullLimit = it) }
                        IntStepper("Bear OB Limit", draftParams.obBearLimit, 1, 10) { draftParams = draftParams.copy(obBearLimit = it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(false to "Wick", true to "Body").forEach { (useBody, lbl) ->
                                val sel = draftParams.obUseBody == useBody
                                Text(
                                    text = "Mode: $lbl",
                                    color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (sel) DvColors.BgHover else DvColors.BgSurface)
                                        .border(1.dp, if (sel) DvColors.TextPrimary else DvColors.Hairline, RoundedCornerShape(6.dp))
                                        .clickable { draftParams = draftParams.copy(obUseBody = useBody) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }

                // RSI Multi + Gear
                ToggleRow(
                    title = "RSI Multi Length (${p.rsiLength}·${p.rsiSteps}·${p.rsiOverbought.toInt()}·${p.rsiOversold.toInt()})",
                    subtitle = "Lower oscillator pane + OB/OS extreme shading",
                    checked = settings.showRsiMulti,
                    onGearClick = { editingSection = if (editingSection == "rsi") null else "rsi" },
                ) { onSettingsChange(settings.copy(showRsiMulti = it)) }
                if (editingSection == "rsi") {
                    ParamEditorCard(
                        onApply = { onApplyParams(draftParams); editingSection = null },
                        onReset = { draftParams = draftParams.copy(rsiLength = 21, rsiSteps = 7, rsiOverbought = 80.0, rsiOversold = 20.0) },
                    ) {
                        IntStepper("Length", draftParams.rsiLength, 2, 100) { draftParams = draftParams.copy(rsiLength = it) }
                        IntStepper("Steps", draftParams.rsiSteps, 2, 20) { draftParams = draftParams.copy(rsiSteps = it) }
                        IntStepper("Overbought", draftParams.rsiOverbought.toInt(), 55, 95) { draftParams = draftParams.copy(rsiOverbought = it.toDouble()) }
                        IntStepper("Oversold", draftParams.rsiOversold.toInt(), 5, 45) { draftParams = draftParams.copy(rsiOversold = it.toDouble()) }
                    }
                }

                ToggleRow(
                    title = "16-Indicator Consensus Dot",
                    subtitle = "Adds a small color dot to the chart header when enabled",
                    checked = settings.showConsensusSignals,
                ) { onSettingsChange(settings.copy(showConsensusSignals = it)) }

                ToggleRow(
                    title = "Major Chart Patterns",
                    subtitle = "Double Top/Bottom, Triangles, Wedges",
                    checked = settings.showPatterns,
                ) { onSettingsChange(settings.copy(showPatterns = it)) }

                // EMA + Gear
                ToggleRow(
                    title = "EMA ${p.emaFast} / ${p.emaMid} / ${p.emaSlow}",
                    subtitle = "Trend moving averages overlay",
                    checked = settings.showEmas,
                    onGearClick = { editingSection = if (editingSection == "ema") null else "ema" },
                ) { onSettingsChange(settings.copy(showEmas = it)) }
                if (editingSection == "ema") {
                    ParamEditorCard(
                        onApply = { onApplyParams(draftParams); editingSection = null },
                        onReset = { draftParams = draftParams.copy(emaFast = 20, emaMid = 50, emaSlow = 200) },
                    ) {
                        IntStepper("Fast EMA", draftParams.emaFast, 2, 100) { draftParams = draftParams.copy(emaFast = it) }
                        IntStepper("Mid EMA", draftParams.emaMid, 5, 200) { draftParams = draftParams.copy(emaMid = it) }
                        IntStepper("Slow EMA", draftParams.emaSlow, 20, 400) { draftParams = draftParams.copy(emaSlow = it) }
                    }
                }

                // Supertrend + Gear
                ToggleRow(
                    title = "Supertrend (${p.supertrendPeriod}, ${p.supertrendMult})",
                    subtitle = "ATR trend trailing line",
                    checked = settings.showSupertrend,
                    onGearClick = { editingSection = if (editingSection == "st") null else "st" },
                ) { onSettingsChange(settings.copy(showSupertrend = it)) }
                if (editingSection == "st") {
                    ParamEditorCard(
                        onApply = { onApplyParams(draftParams); editingSection = null },
                        onReset = { draftParams = draftParams.copy(supertrendPeriod = 10, supertrendMult = 3.0) },
                    ) {
                        IntStepper("ATR Period", draftParams.supertrendPeriod, 2, 50) { draftParams = draftParams.copy(supertrendPeriod = it) }
                        DoubleStepper("Multiplier", draftParams.supertrendMult, 0.5, 10.0, 0.5) { draftParams = draftParams.copy(supertrendMult = it) }
                    }
                }

                ToggleRow("Volume Histogram", "Bottom bar volume profile", settings.showVolume) {
                    onSettingsChange(settings.copy(showVolume = it))
                }
                ToggleRow("Logarithmic Scale", "Switch Y-axis to log scale", settings.logarithmic) {
                    onSettingsChange(settings.copy(logarithmic = it))
                }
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
            .clip(RoundedCornerShape(8.dp))
            .background(DvColors.BgElevated)
            .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
            Text(text = title, color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = DvColors.TextSecondary, fontSize = 11.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (onGearClick != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onGearClick)
                        .padding(6.dp),
                ) {
                    SettingsGearIcon(color = DvColors.TextSecondary, size = 16.dp)
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = DvColors.BgCanvas,
                    checkedTrackColor = DvColors.Bull,
                    uncheckedThumbColor = DvColors.TextSecondary,
                    uncheckedTrackColor = DvColors.BgCanvas,
                    uncheckedBorderColor = DvColors.Hairline,
                ),
            )
        }
    }
}

@Composable
private fun ParamEditorCard(
    onApply: () -> Unit,
    onReset: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(DvColors.BgCanvas)
            .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Reset",
                color = DvColors.TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(DvColors.BgElevated)
                    .clickable(onClick = onReset)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(DvColors.BgHover)
                    .border(1.dp, DvColors.TextSecondary, RoundedCornerShape(6.dp))
                    .clickable(onClick = onApply)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Apply to Chart", color = DvColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun IntStepper(label: String, value: Int, minVal: Int, maxVal: Int, onChange: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = DvColors.TextSecondary, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "−",
                color = DvColors.TextPrimary,
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(DvColors.BgElevated)
                    .clickable { if (value > minVal) onChange(value - 1) }
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            )
            Text(text = value.toString(), color = DvColors.TextPrimary, fontSize = 12.5.sp, fontFamily = OpenChartMono)
            Text(
                text = "+",
                color = DvColors.TextPrimary,
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(DvColors.BgElevated)
                    .clickable { if (value < maxVal) onChange(value + 1) }
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun DoubleStepper(label: String, value: Double, minVal: Double, maxVal: Double, step: Double, onChange: (Double) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = DvColors.TextSecondary, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "−",
                color = DvColors.TextPrimary,
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(DvColors.BgElevated)
                    .clickable { if (value - step >= minVal) onChange(((value - step) * 10).toInt() / 10.0) }
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            )
            Text(text = String.format(java.util.Locale.US, "%.1f", value), color = DvColors.TextPrimary, fontSize = 12.5.sp, fontFamily = OpenChartMono)
            Text(
                text = "+",
                color = DvColors.TextPrimary,
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(DvColors.BgElevated)
                    .clickable { if (value + step <= maxVal) onChange(((value + step) * 10).toInt() / 10.0) }
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            )
        }
    }
}
