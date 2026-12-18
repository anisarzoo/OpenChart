package app.degenview.android.ui.sheets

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.android.data.SearchHit
import app.degenview.android.data.WatchlistEntry
import app.degenview.android.ui.chart.Formatters
import app.degenview.android.ui.theme.DvColors

private val SOURCE_FILTERS = listOf(
    "ALL" to "All",
    "CRYPTO" to "Crypto",
    "BINANCE" to "Binance",
    "BYBIT" to "Bybit",
    "OKX" to "OKX",
    "HYPERLIQUID" to "Hyperliquid",
    "STOCKS" to "Stocks",
    "FOREX" to "Forex",
    "PREDICTIONS" to "Predictions",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SymbolSearchSheet(
    query: String,
    activeFilter: String,
    hits: List<SearchHit>,
    loading: Boolean,
    watchlist: List<WatchlistEntry>,
    onQueryChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onSelectHit: (SearchHit) -> Unit,
    onToggleWatchlist: (SearchHit) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .heightIn(min = 420.dp, max = 640.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Symbol Search",
                    color = DvColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Close",
                    color = DvColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Flat dark search input
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(DvColors.BgElevated)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp),
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search crypto, perps, AAPL, ^GSPC, EURUSD, markets...",
                        color = DvColors.TextMuted,
                        fontSize = 13.sp,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(DvColors.TextPrimary),
                    textStyle = TextStyle(
                        color = DvColors.TextPrimary,
                        fontSize = 14.sp,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SOURCE_FILTERS.forEach { (key, label) ->
                    val selected = activeFilter.equals(key, ignoreCase = true)
                    Text(
                        text = label,
                        color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) DvColors.BgHover else DvColors.BgElevated)
                            .border(
                                1.dp,
                                if (selected) DvColors.TextSecondary else DvColors.Hairline,
                                RoundedCornerShape(6.dp),
                            )
                            .clickable { onFilterChange(key) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            if (loading && hits.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = DvColors.TextSecondary)
                }
            } else if (hits.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No markets matched \"$query\"",
                        color = DvColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                }
            } else {
                val watchedKeys = watchlist.mapTo(HashSet()) { it.key }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    items(hits, key = { "${it.sourceSlug}:${it.fullSymbol}:${it.symbol}" }) { hit ->
                        val isWatched = "${hit.sourceSlug}:${hit.fullSymbol.uppercase()}" in watchedKeys
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectHit(hit) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = hit.symbol,
                                        color = DvColors.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    val badge = when {
                                        hit.etf -> "ETF"
                                        hit.market == "Perpetual" -> "PERP"
                                        else -> null
                                    }
                                    if (badge != null) {
                                        Text(
                                            text = badge,
                                            color = DvColors.TextSecondary,
                                            fontSize = 10.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(DvColors.BgElevated)
                                                .border(1.dp, DvColors.Hairline, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(hit.sourceName)
                                        if (!hit.base.isNullOrBlank() && !hit.quote.isNullOrBlank()) {
                                            append(" · ${hit.base}/${hit.quote}")
                                        }
                                    },
                                    color = DvColors.TextSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (hit.price != null && hit.price.isFinite()) {
                                    Text(
                                        text = Formatters.formatPrice(hit.price),
                                        color = DvColors.TextPrimary,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                Text(
                                    text = if (isWatched) "★" else "☆",
                                    color = if (isWatched) DvColors.OrangeFast else DvColors.TextSecondary,
                                    fontSize = 18.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onToggleWatchlist(hit) }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                    }
                }
            }
        }
    }
}

