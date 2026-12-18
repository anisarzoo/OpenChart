package app.degenview.android.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.android.data.ConsensusSummary
import app.degenview.android.data.IndicatorSettings
import app.degenview.android.data.SymbolMeta
import app.degenview.android.ui.chart.Formatters
import app.degenview.android.ui.theme.DvColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsensusAndIndicatorsSheet(
    meta: SymbolMeta?,
    consensus: ConsensusSummary?,
    settings: IndicatorSettings,
    savedCmcKey: String,
    savedTiingoKey: String,
    savedAlpacaKeys: Pair<String, String>,
    initialTab: Int,
    onSettingsChange: (IndicatorSettings) -> Unit,
    onSaveApiKey: (provider: String, keyA: String, keyB: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 660.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("16-Ind Consensus", "Indicators & Keys").forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Text(
                            text = label,
                            color = if (active) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) DvColors.BgHover else DvColors.BgElevated)
                                .border(
                                    1.dp,
                                    if (active) DvColors.TextSecondary else DvColors.Hairline,
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable { selectedTab = idx }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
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

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (selectedTab == 0) {
                    if (consensus == null) {
                        Text(
                            text = "Load a chart to inspect all 16 indicators.",
                            color = DvColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    } else {
                        ConsensusMatrixContent(meta = meta, consensus = consensus)
                    }
                } else {
                    IndicatorTogglesContent(settings = settings, onSettingsChange = onSettingsChange)
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
                    ApiKeysSection(
                        savedCmcKey = savedCmcKey,
                        savedTiingoKey = savedTiingoKey,
                        savedAlpacaKeys = savedAlpacaKeys,
                        onSaveApiKey = onSaveApiKey,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsensusMatrixContent(
    meta: SymbolMeta?,
    consensus: ConsensusSummary,
) {
    val verdictColor = when {
        consensus.verdict.contains("BUY") -> DvColors.Bull
        consensus.verdict.contains("SELL") -> DvColors.Bear
        else -> DvColors.TextPrimary
    }

    // Header summary strip matching screenshot #5 structure
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(DvColors.BgElevated)
            .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = consensus.verdict,
                color = verdictColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            val wrText = consensus.winRatePct?.let {
                String.format(Locale.US, "Win Rate: %.1f%% (%d trades)", it, consensus.closedTrades)
            } ?: "Conservative quorum: ${consensus.activeCount} active"
            Text(
                text = wrText,
                color = DvColors.TextSecondary,
                fontSize = 11.sp,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Buy ${consensus.buyVotes}/${consensus.activeCount}",
                color = DvColors.Bull,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(DvColors.BullSoft)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
            Text(
                text = "Sell ${consensus.sellVotes}/${consensus.activeCount}",
                color = DvColors.Bear,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(DvColors.BearSoft)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }

    // Active SL / TP card
    val pos = consensus.position
    if (pos.side != "FLAT") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(DvColors.BgElevated)
                .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Active ${pos.side}: ${Formatters.formatPrice(pos.entryPrice, meta)}",
                color = DvColors.TextPrimary,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = "SL ${Formatters.formatPrice(pos.stopLoss, meta)}  TP ${Formatters.formatPrice(pos.takeProfit, meta)}",
                color = DvColors.TextSecondary,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }

    // 4x2 Status Matrix Grid
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        consensus.cells.chunked(2).forEach { rowCells ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rowCells.forEach { cell ->
                    val (bg, fg, glyph) = when {
                        cell.vote > 0 -> Triple(DvColors.BullSoft, DvColors.Bull, "▲")
                        cell.vote < 0 -> Triple(DvColors.BearSoft, DvColors.Bear, "▼")
                        else -> Triple(DvColors.BgElevated, DvColors.TextSecondary, "•")
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(bg)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "${cell.name} $glyph",
                            color = fg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "${cell.category} · ${cell.detail}",
                            color = DvColors.TextSecondary,
                            fontSize = 10.sp,
                        )
                    }
                }
                if (rowCells.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun IndicatorTogglesContent(
    settings: IndicatorSettings,
    onSettingsChange: (IndicatorSettings) -> Unit,
) {
    Text(
        text = "Chart Layers & Indicators",
        color = DvColors.TextPrimary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
    )
    ToggleRow("Order Block Detector (5·3·3 Wick)", "Bullish green & bearish red institutional zones", settings.showOrderBlocks) {
        onSettingsChange(settings.copy(showOrderBlocks = it))
    }
    ToggleRow("RSI Multi Length (21·7·80·20)", "Lower oscillator pane + OB/OS extreme shading", settings.showRsiMulti) {
        onSettingsChange(settings.copy(showRsiMulti = it))
    }
    ToggleRow("16-Indicator Consensus Signals", "Buy/Sell badges + ATR Stop Loss & Take Profit", settings.showConsensusSignals) {
        onSettingsChange(settings.copy(showConsensusSignals = it))
    }
    ToggleRow("Major Chart Patterns", "Double Top/Bottom, Triangles, Falling/Rising Wedges", settings.showPatterns) {
        onSettingsChange(settings.copy(showPatterns = it))
    }
    ToggleRow("EMA 20 / 50 / 200", "Trend moving averages overlay", settings.showEmas) {
        onSettingsChange(settings.copy(showEmas = it))
    }
    ToggleRow("Supertrend (10, 3.0)", "ATR trend trailing line", settings.showSupertrend) {
        onSettingsChange(settings.copy(showSupertrend = it))
    }
    ToggleRow("Volume Histogram", "Bottom bar volume profile", settings.showVolume) {
        onSettingsChange(settings.copy(showVolume = it))
    }
    ToggleRow("Logarithmic Scale", "Switch Y-axis to log scale", settings.logarithmic) {
        onSettingsChange(settings.copy(logarithmic = it))
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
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
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = title, color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = DvColors.TextSecondary, fontSize = 11.sp)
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

@Composable
private fun ApiKeysSection(
    savedCmcKey: String,
    savedTiingoKey: String,
    savedAlpacaKeys: Pair<String, String>,
    onSaveApiKey: (provider: String, keyA: String, keyB: String) -> Unit,
) {
    var cmc by remember(savedCmcKey) { mutableStateOf(savedCmcKey) }
    var tiingo by remember(savedTiingoKey) { mutableStateOf(savedTiingoKey) }
    var alpacaId by remember(savedAlpacaKeys) { mutableStateOf(savedAlpacaKeys.first) }
    var alpacaSecret by remember(savedAlpacaKeys) { mutableStateOf(savedAlpacaKeys.second) }

    Text(
        text = "Optional Data Provider Keys",
        color = DvColors.TextPrimary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = "Crypto (Binance, Bybit, OKX, Hyperliquid), Yahoo Finance & Polymarket work without keys. Keys are saved locally.",
        color = DvColors.TextSecondary,
        fontSize = 11.sp,
    )
    FlatKeyInput("CoinMarketCap API Key", cmc) {
        cmc = it
        onSaveApiKey("cmc", it, "")
    }
    FlatKeyInput("Tiingo API Token", tiingo) {
        tiingo = it
        onSaveApiKey("tiingo", it, "")
    }
    FlatKeyInput("Alpaca API Key ID", alpacaId) {
        alpacaId = it
        onSaveApiKey("alpaca", alpacaId, alpacaSecret)
    }
    FlatKeyInput("Alpaca Secret Key", alpacaSecret) {
        alpacaSecret = it
        onSaveApiKey("alpaca", alpacaId, alpacaSecret)
    }
}

@Composable
private fun FlatKeyInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, color = DvColors.TextSecondary, fontSize = 11.sp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(DvColors.BgElevated)
                .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 9.dp),
        ) {
            if (value.isEmpty()) {
                Text(text = "Paste key...", color = DvColors.TextMuted, fontSize = 12.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(DvColors.TextPrimary),
                textStyle = TextStyle(color = DvColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
