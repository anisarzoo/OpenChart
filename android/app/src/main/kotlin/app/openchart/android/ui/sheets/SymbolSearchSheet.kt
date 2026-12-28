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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.data.SearchHit
import app.openchart.android.data.WatchlistEntry
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.CloseIcon
import app.openchart.android.ui.components.FlatSheet
import app.openchart.android.ui.components.SheetHeader
import app.openchart.android.ui.components.StarIcon
import app.openchart.android.ui.components.TickerLogo
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono

private val SearchTabularMono = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

private val SEARCH_FILTERS = listOf(
    "ALL" to "All",
    "BINANCE" to "Binance",
    "BYBIT" to "Bybit",
    "OKX" to "OKX",
    "COINBASE" to "Coinbase",
    "HYPERLIQUID" to "Hyperliquid",
    "STOCKS" to "Stocks",
    "CRYPTOCAP" to "Indices",
    "FOREX" to "Forex",
    "PREDICTIONS" to "Predictions",
)

@Composable
fun SymbolSearchSheet(
    title: String = "Search Markets",
    query: String,
    activeFilter: String,
    hits: List<SearchHit>,
    loading: Boolean,
    error: String? = null,
    watchlist: List<WatchlistEntry>,
    allWatchlistItems: List<WatchlistEntry> = watchlist,
    onSelectWatchlistEntry: ((WatchlistEntry) -> Unit)? = null,
    onQueryChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onRetry: () -> Unit = {},
    onSelectHit: (SearchHit) -> Unit,
    onToggleWatchlist: (SearchHit) -> Unit,
    onDismiss: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val watchedKeys = watchlist.mapTo(HashSet()) { it.key }
    val matchingWatchlist = remember(allWatchlistItems, query, activeFilter) {
        val q = query.trim().lowercase()
        allWatchlistItems.filter { entry ->
            val filterOk = activeFilter.equals("ALL", ignoreCase = true) ||
                entry.sourceSlug.equals(activeFilter, ignoreCase = true) ||
                (activeFilter.equals("STOCKS", ignoreCase = true) && entry.sourceSlug == "YAHOO") ||
                (activeFilter.equals("PREDICTIONS", ignoreCase = true) && entry.sourceSlug in listOf("POLYMARKET", "KALSHI"))
            val queryOk = q.isEmpty() ||
                entry.symbol.lowercase().contains(q) ||
                entry.shortName.lowercase().contains(q) ||
                entry.subtitle.lowercase().contains(q) ||
                entry.sourceName.lowercase().contains(q)
            filterOk && queryOk
        }.take(if (q.isEmpty()) 8 else 12)
    }

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        ) {
            SheetHeader(title = title, actionLabel = "Done", onAction = onDismiss)
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DvColors.BgElevated)
                    .padding(start = 13.dp, end = if (query.isNotEmpty()) 0.dp else 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "BTC, ETH, SOL, AAPL, ^GSPC, EURUSD",
                            color = DvColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                onRetry()
                            },
                        ),
                        cursorBrush = SolidColor(DvColors.TextPrimary),
                        textStyle = TextStyle(color = DvColors.TextPrimary, fontSize = 14.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onQueryChange("") },
                        contentAlignment = Alignment.Center,
                    ) {
                        CloseIcon(color = DvColors.TextSecondary, size = 14.dp)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SEARCH_FILTERS.forEach { (key, label) ->
                    val selected = activeFilter.equals(key, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable { onFilterChange(key) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) DvColors.BgHover else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
            if (loading && hits.isNotEmpty()) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = DvColors.TextSecondary,
                    trackColor = DvColors.BgSurface,
                )
            }

            when {
                loading && hits.isEmpty() && matchingWatchlist.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = DvColors.TextSecondary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
                error != null && hits.isEmpty() && matchingWatchlist.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 200.dp)
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(text = "Search failed", color = DvColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = error, color = DvColors.TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DvColors.BgElevated)
                                    .clickable(onClick = onRetry)
                                    .padding(horizontal = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Retry",
                                    color = DvColors.TextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
                hits.isEmpty() && matchingWatchlist.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp, max = 160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (query.isBlank()) "Type a symbol to search markets" else "No markets matched \"$query\"",
                            color = DvColors.TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                    ) {
                        if (matchingWatchlist.isNotEmpty() && onSelectWatchlistEntry != null) {
                            item(key = "_hdr_wl") {
                                Text(
                                    text = "WATCHLIST",
                                    color = DvColors.TextMuted,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.6.sp,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp, start = 2.dp),
                                )
                            }
                            items(matchingWatchlist, key = { "wl:${it.key}" }) { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { onSelectWatchlistEntry(entry) }
                                        .padding(vertical = 6.dp, horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        TickerLogo(sourceSlug = entry.sourceSlug, symbol = entry.symbol, size = 30.dp)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = entry.shortName,
                                                color = DvColors.TextPrimary,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = if (entry.subtitle.isNotBlank()) "${entry.subtitle} · ${entry.sourceName}" else entry.sourceName,
                                                color = DvColors.TextSecondary,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Saved",
                                        color = DvColors.TextMuted,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(end = 6.dp),
                                    )
                                }
                            }
                        }
                        if (hits.isNotEmpty() || loading) {
                            item(key = "_hdr_markets") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp, bottom = 4.dp, start = 2.dp, end = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (query.isBlank()) "TRENDING" else "SEARCH RESULTS",
                                        color = DvColors.TextMuted,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.6.sp,
                                    )
                                    if (loading) {
                                        CircularProgressIndicator(
                                            color = DvColors.TextSecondary,
                                            strokeWidth = 1.6.dp,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }
                        }
                        items(hits, key = { "${it.sourceSlug}:${it.fullSymbol}:${it.symbol}" }) { hit ->
                            val key = "${hit.sourceSlug}:${hit.fullSymbol.uppercase()}"
                            val isWatched = key in watchedKeys
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectHit(hit) }
                                    .padding(vertical = 7.dp, horizontal = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TickerLogo(sourceSlug = hit.sourceSlug, symbol = hit.fullSymbol, size = 32.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = hit.symbol,
                                                color = DvColors.TextPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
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
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = 0.4.sp,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(4.dp))
                                                        .background(DvColors.BgElevated)
                                                        .padding(horizontal = 5.dp, vertical = 2.dp),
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
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (hit.price != null && hit.price.isFinite()) {
                                        Text(
                                            text = Formatters.formatPrice(hit.price),
                                            color = DvColors.TextPrimary,
                                            style = SearchTabularMono.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleWatchlist(hit)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        StarIcon(
                                            filled = isWatched,
                                            color = if (isWatched) DvColors.OrangeFast else DvColors.TextSecondary,
                                            size = 18.dp,
                                            contentDescription = if (isWatched) "Remove from watchlist" else "Add to watchlist",
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                        }
                    }
                }
            }
        }
    }
}

