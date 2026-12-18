package app.degenview.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.android.data.ChartAnalysis
import app.degenview.android.ui.chart.Formatters
import app.degenview.android.ui.theme.DvColors
import java.util.Locale

@Composable
fun SignalsScreen(
    analysis: ChartAnalysis?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DvColors.BgCanvas),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "16-Indicator Consensus",
                    color = DvColors.TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (analysis != null) {
                    Text(
                        text = "${analysis.meta.symbol} · ${analysis.meta.timeframe} · ${analysis.meta.sourceName}",
                        color = DvColors.TextSecondary,
                        fontSize = 11.5.sp,
                    )
                }
            }
            if (analysis != null) {
                val rsi = analysis.indicators.rsiMulti
                Text(
                    text = String.format(Locale.US, "RSI %.1f", rsi.currentMean),
                    color = DvColors.PurpleRsi,
                    fontSize = 12.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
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
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(9.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DvColors.BullSoft)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                    Text(
                        text = "Sell ${consensus.sellVotes}/${consensus.activeCount}",
                        color = DvColors.Bear,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DvColors.BearSoft)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }

            // Active Position & SL/TP
            val pos = consensus.position
            if (pos.side != "FLAT") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(9.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Active ${pos.side}",
                            color = if (pos.side == "LONG") DvColors.Bull else DvColors.Bear,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Entry ${Formatters.formatPrice(pos.entryPrice, analysis.meta)}",
                            color = DvColors.TextPrimary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "SL ${Formatters.formatPrice(pos.stopLoss, analysis.meta)}",
                            color = DvColors.Bear,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            text = "TP ${Formatters.formatPrice(pos.takeProfit, analysis.meta)}",
                            color = DvColors.Bull,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }

            // 16-Indicator Status Grid (2-column flat cards)
            Text(
                text = "All 16 Indicators",
                color = DvColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                consensus.cells.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        pair.forEach { cell ->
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
                                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "${cell.name} $glyph",
                                    color = fg,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = "${cell.category} · ${cell.detail}",
                                    color = DvColors.TextSecondary,
                                    fontSize = 10.5.sp,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Active Order Blocks & Detected Patterns Summary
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (ob.bullish) "Bullish OB" else "Bearish OB",
                            color = col,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "${Formatters.formatPrice(ob.bottom, analysis.meta)} – ${Formatters.formatPrice(ob.top, analysis.meta)} (Mid ${Formatters.formatPrice(ob.avg, analysis.meta)})",
                            color = DvColors.TextPrimary,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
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
                            .clip(RoundedCornerShape(7.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = pat.name,
                            color = col,
                            fontSize = 12.sp,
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
        }
    }
}

