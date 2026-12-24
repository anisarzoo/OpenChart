package app.openchart.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.data.ChartAnalysis
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.BackArrowIcon
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import java.util.Locale
import kotlin.math.abs

private enum class VoteFilter(val label: String) {
    ALL("All"),
    BULL("Bullish"),
    BEAR("Bearish"),
    NEUTRAL("Neutral"),
}

@Composable
fun SignalsScreen(
    analysis: ChartAnalysis?,
    timeframe: String,
    onBack: () -> Unit,
    onOpenTimeframe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var voteFilter by remember { mutableStateOf(VoteFilter.ALL) }
    var expandedCellName by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DvColors.BgCanvas),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onBack)
                        .padding(6.dp),
                ) {
                    BackArrowIcon(color = DvColors.TextPrimary, size = 20.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "16-Indicator Consensus",
                        color = DvColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (analysis != null) {
                        Text(
                            text = "${analysis.meta.symbol} · ${analysis.meta.sourceName} · ${analysis.indicators.consensus.mode}",
                            color = DvColors.TextSecondary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$timeframe ▾",
                    color = DvColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .clickable(onClick = onOpenTimeframe)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                if (analysis != null) {
                    val rsi = analysis.indicators.rsiMulti
                    Text(
                        text = String.format(Locale.US, "RSI %.1f", rsi.currentMean),
                        color = DvColors.PurpleRsi,
                        fontSize = 11.5.sp,
                        fontFamily = OpenChartMono,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

        if (analysis == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Open a market chart to run the 16-indicator engine.",
                    color = DvColors.TextSecondary,
                    fontSize = 13.sp,
                )
            }
            return
        }

        val consensus = analysis.indicators.consensus
        val verdictColor = when {
            consensus.verdict.contains("BUY") -> DvColors.Bull
            consensus.verdict.contains("SELL") -> DvColors.Bear
            else -> DvColors.TextPrimary
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Verdict Summary Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(DvColors.BgSurface)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = consensus.verdict,
                        color = verdictColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val wrText = consensus.winRatePct?.let {
                        String.format(Locale.US, "Historical Win Rate: %.1f%% (%d trades)", it, consensus.closedTrades)
                    } ?: "Conservative quorum across ${consensus.activeCount} signals"
                    Text(text = wrText, color = DvColors.TextSecondary, fontSize = 11.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Buy ${consensus.buyVotes}/${consensus.activeCount}",
                        color = DvColors.Bull,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DvColors.BullSoft)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                    Text(
                        text = "Sell ${consensus.sellVotes}/${consensus.activeCount}",
                        color = DvColors.Bear,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DvColors.BearSoft)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                }
            }

            // Active Position & SL/TP with R:R and % distance
            val pos = consensus.position
            if (pos.side != "FLAT" && pos.entryPrice > 0.0) {
                val risk = abs(pos.entryPrice - pos.stopLoss)
                val reward = abs(pos.takeProfit - pos.entryPrice)
                val rrText = if (risk > 1e-9) String.format(Locale.US, "R:R 1 : %.2f", reward / risk) else null
                val slPct = (risk / pos.entryPrice) * 100.0
                val tpPct = (reward / pos.entryPrice) * 100.0

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(DvColors.BgElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Active ${pos.side}",
                            color = if (pos.side == "LONG") DvColors.Bull else DvColors.Bear,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (rrText != null) {
                            Text(
                                text = rrText,
                                color = DvColors.TextPrimary,
                                fontSize = 11.5.sp,
                                fontFamily = OpenChartMono,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(DvColors.BgSurface)
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Entry ${Formatters.formatPrice(pos.entryPrice, analysis.meta)}",
                            color = DvColors.TextPrimary,
                            fontSize = 12.sp,
                            fontFamily = OpenChartMono,
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format(Locale.US, "SL %s (-%.2f%%)", Formatters.formatPrice(pos.stopLoss, analysis.meta), slPct),
                                color = DvColors.Bear,
                                fontSize = 11.5.sp,
                                fontFamily = OpenChartMono,
                            )
                            Text(
                                text = String.format(Locale.US, "TP %s (+%.2f%%)", Formatters.formatPrice(pos.takeProfit, analysis.meta), tpPct),
                                color = DvColors.Bull,
                                fontSize = 11.5.sp,
                                fontFamily = OpenChartMono,
                            )
                        }
                    }
                }
            }

            // Filter Pills for 16-Indicator Grid
            val filteredCells = remember(consensus.cells, voteFilter) {
                when (voteFilter) {
                    VoteFilter.ALL -> consensus.cells
                    VoteFilter.BULL -> consensus.cells.filter { it.vote > 0 }
                    VoteFilter.BEAR -> consensus.cells.filter { it.vote < 0 }
                    VoteFilter.NEUTRAL -> consensus.cells.filter { it.vote == 0 }
                }
            }
            val bullCount = remember(consensus.cells) { consensus.cells.count { it.vote > 0 } }
            val bearCount = remember(consensus.cells) { consensus.cells.count { it.vote < 0 } }
            val neutCount = remember(consensus.cells) { consensus.cells.count { it.vote == 0 } }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VoteFilter.entries.forEach { f ->
                    val count = when (f) {
                        VoteFilter.ALL -> consensus.cells.size
                        VoteFilter.BULL -> bullCount
                        VoteFilter.BEAR -> bearCount
                        VoteFilter.NEUTRAL -> neutCount
                    }
                    val sel = f == voteFilter
                    Text(
                        text = "${f.label} ($count)",
                        color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) DvColors.BgHover else DvColors.BgElevated)
                            .border(
                                1.dp,
                                if (sel) DvColors.TextSecondary else DvColors.Hairline,
                                RoundedCornerShape(6.dp),
                            )
                            .clickable { voteFilter = f }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            // 16-Indicator Status Grid (2-column flat cards with tap-to-expand detail)
            if (filteredCells.isEmpty()) {
                Text(
                    text = "No indicators in ${voteFilter.label.lowercase()} state.",
                    color = DvColors.TextSecondary,
                    fontSize = 12.sp,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredCells.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            pair.forEach { cell ->
                                val isExpanded = expandedCellName == cell.name
                                val (bg, fg, glyph) = when {
                                    cell.vote > 0 -> Triple(DvColors.BullSoft, DvColors.Bull, "▲")
                                    cell.vote < 0 -> Triple(DvColors.BearSoft, DvColors.Bear, "▼")
                                    else -> Triple(DvColors.BgElevated, DvColors.TextSecondary, "•")
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(bg)
                                        .border(
                                            1.dp,
                                            if (isExpanded) DvColors.TextSecondary else DvColors.Hairline,
                                            RoundedCornerShape(7.dp),
                                        )
                                        .clickable {
                                            expandedCellName = if (isExpanded) null else cell.name
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = "${cell.name} $glyph",
                                        color = fg,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (isExpanded) "${cell.category} · ${cell.detail}" else cell.category,
                                        color = DvColors.TextSecondary,
                                        fontSize = 10.5.sp,
                                        maxLines = if (isExpanded) 4 else 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Active Order Blocks (two-line layout avoids wrapping on sub-cent coins)
            val obs = analysis.indicators.orderBlocks
            val patterns = analysis.indicators.patterns
            if (obs.bullish.isNotEmpty() || obs.bearish.isNotEmpty()) {
                Text(
                    text = "Active Order Blocks (${obs.swingLength}/${obs.bullLimit}/${obs.bearLimit} ${obs.mode})",
                    color = DvColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                (obs.bullish + obs.bearish).forEach { ob ->
                    val col = if (ob.bullish) DvColors.Bull else DvColors.Bear
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = buildString {
                                    append(if (ob.bullish) "Bullish OB" else "Bearish OB")
                                    append(" · ")
                                    append(if (ob.mitigated) "Mitigated" else if (ob.touches == 0) "Fresh" else "${ob.touches}× tested")
                                },
                                color = col,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Mid ${Formatters.formatPrice(ob.avg, analysis.meta)}",
                                color = DvColors.TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = OpenChartMono,
                            )
                        }
                        Text(
                            text = "${Formatters.formatPrice(ob.bottom, analysis.meta)} – ${Formatters.formatPrice(ob.top, analysis.meta)}",
                            color = DvColors.TextPrimary,
                            fontSize = 11.5.sp,
                            fontFamily = OpenChartMono,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (patterns.isNotEmpty()) {
                Text(
                    text = "Detected Major Chart Patterns",
                    color = DvColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                patterns.forEach { pat ->
                    val col = when (pat.bias) {
                        "bullish" -> DvColors.Bull
                        "bearish" -> DvColors.Bear
                        else -> DvColors.GoldPattern
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = pat.name,
                            color = col,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (pat.confirmed) "Breakout Confirmed" else "Forming",
                            color = DvColors.TextSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
            }

            val divs = analysis.indicators.rsiMulti.divergences
            if (divs.isNotEmpty()) {
                Text(
                    text = "RSI Divergences",
                    color = DvColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                divs.forEach { d ->
                    val col = if (d.bullish) DvColors.Bull else DvColors.Bear
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (d.bullish) "Regular Bullish Divergence" else "Regular Bearish Divergence",
                            color = col,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = String.format(Locale.US, "RSI %.0f → %.0f", d.fromRsi, d.toRsi),
                            color = DvColors.TextSecondary,
                            fontSize = 11.sp,
                            fontFamily = OpenChartMono,
                        )
                    }
                }
            }
        }
    }
}
