package app.openchart.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

private val SignalsTabularMono = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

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
                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    BackArrowIcon(color = DvColors.TextPrimary, size = 20.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Consensus",
                        color = DvColors.TextPrimary,
                        fontSize = 16.sp,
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
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clickable(onClick = onOpenTimeframe),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$timeframe ▾",
                        color = DvColors.TextPrimary,
                        style = SignalsTabularMono.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                if (analysis != null) {
                    val rsi = analysis.indicators.rsiMulti
                    Text(
                        text = String.format(Locale.US, "RSI %.1f", rsi.currentMean),
                        color = DvColors.PurpleRsi,
                        style = SignalsTabularMono.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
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
        val bullCount = remember(consensus.cells) { consensus.cells.count { it.vote > 0 } }
        val bearCount = remember(consensus.cells) { consensus.cells.count { it.vote < 0 } }
        val neutCount = remember(consensus.cells) { consensus.cells.count { it.vote == 0 } }
        val totalVotes = (bullCount + bearCount + neutCount).coerceAtLeast(1)
        val categoryBreakdown = remember(consensus.cells) {
            consensus.cells
                .groupBy { it.category.ifBlank { "General" } }
                .entries
                .map { (cat, list) ->
                    Triple(
                        cat,
                        list.count { it.vote > 0 },
                        list.count { it.vote < 0 } to list.size,
                    )
                }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            // 1. Hero Conviction Summary (full-bleed flat editorial card, zero pill squeeze)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgSurface)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "CONVICTION",
                            color = DvColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                        )
                        Text(
                            text = consensus.verdict,
                            color = verdictColor,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = consensus.winRatePct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—",
                            color = DvColors.TextPrimary,
                            style = SignalsTabularMono.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = consensus.winRatePct?.let { "${consensus.closedTrades} closed trades" } ?: "Quorum ${consensus.activeCount} signals",
                            color = DvColors.TextSecondary,
                            style = SignalsTabularMono.copy(fontSize = 11.sp),
                        )
                    }
                }

                // Balanced stacked conviction bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(DvColors.BgElevated),
                ) {
                    if (bullCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(bullCount.toFloat() / totalVotes)
                                .fillMaxHeight()
                                .background(DvColors.Bull),
                        )
                    }
                    if (neutCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(neutCount.toFloat() / totalVotes)
                                .fillMaxHeight()
                                .background(DvColors.TextMuted.copy(alpha = 0.25f)),
                        )
                    }
                    if (bearCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(bearCount.toFloat() / totalVotes)
                                .fillMaxHeight()
                                .background(DvColors.Bear),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Buy ${consensus.buyVotes}/${consensus.activeCount}",
                        color = DvColors.Bull,
                        style = SignalsTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = "Neutral $neutCount",
                        color = DvColors.TextSecondary,
                        style = SignalsTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    )
                    Text(
                        text = "Sell ${consensus.sellVotes}/${consensus.activeCount}",
                        color = DvColors.Bear,
                        style = SignalsTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

            // 2. Active Position & SL/TP with R:R and % distance
            val pos = consensus.position
            if (pos.side != "FLAT" && pos.entryPrice > 0.0) {
                val risk = abs(pos.entryPrice - pos.stopLoss)
                val reward = abs(pos.takeProfit - pos.entryPrice)
                val rrText = if (risk > 1e-9) String.format(Locale.US, "R:R 1:%.2f", reward / risk) else null
                val slPct = (risk / pos.entryPrice) * 100.0
                val tpPct = (reward / pos.entryPrice) * 100.0

                SignalsSectionLabel("ACTIVE SIGNAL")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DvColors.BgSurface)
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pos.side,
                            color = if (pos.side == "LONG") DvColors.Bull else DvColors.Bear,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (rrText != null) {
                            Text(
                                text = rrText,
                                color = DvColors.TextPrimary,
                                style = SignalsTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(DvColors.BgElevated)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("ENTRY", color = DvColors.TextMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
                            Text(
                                text = Formatters.formatPrice(pos.entryPrice, analysis.meta),
                                color = DvColors.TextPrimary,
                                style = SignalsTabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = String.format(Locale.US, "SL %s  −%.2f%%", Formatters.formatPrice(pos.stopLoss, analysis.meta), slPct),
                                color = DvColors.Bear,
                                style = SignalsTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = String.format(Locale.US, "TP %s  +%.2f%%", Formatters.formatPrice(pos.takeProfit, analysis.meta), tpPct),
                                color = DvColors.Bull,
                                style = SignalsTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            )
                        }
                    }
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
            }

            // 3. Balanced Category Meters (zero nested borders)
            if (categoryBreakdown.size > 1) {
                SignalsSectionLabel("CATEGORY BALANCE")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DvColors.BgSurface),
                ) {
                    categoryBreakdown.forEachIndexed { idx, (cat, bulls, bearAndTotal) ->
                        val (bears, total) = bearAndTotal
                        val neut = (total - bulls - bears).coerceAtLeast(0)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = cat,
                                color = DvColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(0.36f),
                            )
                            Row(
                                modifier = Modifier
                                    .weight(0.44f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(DvColors.BgElevated),
                            ) {
                                if (bulls > 0) {
                                    Box(Modifier.weight(bulls.toFloat() / total.coerceAtLeast(1)).fillMaxHeight().background(DvColors.Bull))
                                }
                                if (neut > 0) {
                                    Box(Modifier.weight(neut.toFloat() / total.coerceAtLeast(1)).fillMaxHeight().background(DvColors.TextMuted.copy(alpha = 0.25f)))
                                }
                                if (bears > 0) {
                                    Box(Modifier.weight(bears.toFloat() / total.coerceAtLeast(1)).fillMaxHeight().background(DvColors.Bear))
                                }
                            }
                            Text(
                                text = "$bulls / $bears",
                                color = DvColors.TextSecondary,
                                style = SignalsTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                                modifier = Modifier.weight(0.20f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            )
                        }
                        if (idx < categoryBreakdown.lastIndex) {
                            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
            }

            // 4. 16-Indicator Vote Breakdown (clean borderless flat tiles)
            SignalsSectionLabel("INDICATOR VOTES (${consensus.cells.size})")
            val filteredCells = remember(consensus.cells, voteFilter) {
                when (voteFilter) {
                    VoteFilter.ALL -> consensus.cells
                    VoteFilter.BULL -> consensus.cells.filter { it.vote > 0 }
                    VoteFilter.BEAR -> consensus.cells.filter { it.vote < 0 }
                    VoteFilter.NEUTRAL -> consensus.cells.filter { it.vote == 0 }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable { voteFilter = f },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${f.label} $count",
                            color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                            style = SignalsTabularMono.copy(
                                fontSize = 11.5.sp,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) DvColors.BgHover else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

            if (filteredCells.isEmpty()) {
                Text(
                    text = "No indicators in ${voteFilter.label.lowercase()} state.",
                    color = DvColors.TextSecondary,
                    fontSize = 12.5.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DvColors.BgSurface)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DvColors.BgSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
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
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isExpanded) DvColors.BgHover else bg)
                                        .clickable {
                                            expandedCellName = if (isExpanded) null else cell.name
                                        }
                                        .padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = cell.name,
                                            color = fg,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 4.dp),
                                        )
                                        Text(
                                            text = glyph,
                                            color = fg,
                                            fontSize = 10.sp,
                                        )
                                    }
                                    Text(
                                        text = if (isExpanded) "${cell.category} · ${cell.detail}" else cell.category,
                                        color = DvColors.TextSecondary,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        maxLines = if (isExpanded) 5 else 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

            // 5. Active Order Blocks (clean grouped list, zero nested box clutter)
            val obs = analysis.indicators.orderBlocks
            val patterns = analysis.indicators.patterns
            if (obs.bullish.isNotEmpty() || obs.bearish.isNotEmpty()) {
                SignalsSectionLabel("ORDER BLOCKS (${obs.swingLength}/${obs.bullLimit}/${obs.bearLimit} ${obs.mode.uppercase()})")
                val allObs = obs.bullish + obs.bearish
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DvColors.BgSurface),
                ) {
                    allObs.forEachIndexed { idx, ob ->
                        val col = if (ob.bullish) DvColors.Bull else DvColors.Bear
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Mid ${Formatters.formatPrice(ob.avg, analysis.meta)}",
                                    color = DvColors.TextSecondary,
                                    style = SignalsTabularMono.copy(fontSize = 11.sp),
                                )
                            }
                            Text(
                                text = "${Formatters.formatPrice(ob.bottom, analysis.meta)} – ${Formatters.formatPrice(ob.top, analysis.meta)}",
                                color = DvColors.TextPrimary,
                                style = SignalsTabularMono.copy(fontSize = 11.5.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (idx < allObs.lastIndex) {
                            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
            }

            if (patterns.isNotEmpty()) {
                SignalsSectionLabel("MAJOR CHART PATTERNS")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DvColors.BgSurface),
                ) {
                    patterns.forEachIndexed { idx, pat ->
                        val col = when (pat.bias) {
                            "bullish" -> DvColors.Bull
                            "bearish" -> DvColors.Bear
                            else -> DvColors.GoldPattern
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = pat.name,
                                color = col,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (pat.confirmed) "Confirmed" else "Forming",
                                color = DvColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        if (idx < patterns.lastIndex) {
                            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
            }

            val divs = analysis.indicators.rsiMulti.divergences
            if (divs.isNotEmpty()) {
                SignalsSectionLabel("RSI DIVERGENCES")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DvColors.BgSurface),
                ) {
                    divs.forEachIndexed { idx, d ->
                        val col = if (d.bullish) DvColors.Bull else DvColors.Bear
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (d.bullish) "Regular Bullish Divergence" else "Regular Bearish Divergence",
                                color = col,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = String.format(Locale.US, "RSI %.0f → %.0f", d.fromRsi, d.toRsi),
                                color = DvColors.TextSecondary,
                                style = SignalsTabularMono.copy(fontSize = 11.sp),
                            )
                        }
                        if (idx < divs.lastIndex) {
                            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 16.dp))
                        }
                    }
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
            }
        }
    }
}

@Composable
private fun SignalsSectionLabel(title: String) {
    Text(
        text = title,
        color = DvColors.TextMuted,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp),
    )
}
