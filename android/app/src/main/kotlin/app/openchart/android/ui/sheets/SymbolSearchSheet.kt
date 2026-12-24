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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.BottomSheetDefaults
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.data.SearchHit
import app.openchart.android.data.WatchlistEntry
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.CloseIcon
import app.openchart.android.ui.components.StarIcon
import app.openchart.android.ui.components.TickerLogo
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SymbolSearchSheet(
    query: String,
    activeFilter: String,
    hits: List<SearchHit>,
    loading: Boolean,
    error: String? = null,
    watchlist: List<WatchlistEntry>,
    onQueryChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onRetry: () -> Unit = {},
    onSelectHit: (SearchHit) -> Unit,
    onToggleWatchlist: (SearchHit) -> Unit,
    onDismiss: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val watchedKeys = watchlist.mapTo(HashSet()) { it.key }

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
                .heightIn(min = 380.dp, max = 640.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Search Markets",
                    color = DvColors.TextPrimary,
                    fontSize = 15.5.sp,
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(DvColors.BgElevated)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "BTC, ETH, SOL, AAPL, ^GSPC, EURUSD...",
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
                            .clip(RoundedCornerShape(5.dp))
                            .clickable { onQueryChange("") }
                            .padding(3.dp),
                    ) {
                        CloseIcon(color = DvColors.TextSecondary, size = 14.dp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SEARCH_FILTERS.forEach { (key, label) ->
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

            when {
                loading && hits.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = DvColors.TextSecondary)
                    }
                }
                error != null && hits.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(text = "Search failed", color = DvColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = error, color = DvColors.TextSecondary, fontSize = 12.sp)
                            Text(
                                text = "Retry",
                                color = DvColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(DvColors.BgElevated)
                                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                                    .clickable(onClick = onRetry)
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                hits.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (query.isBlank()) "Type a symbol to search markets" else "No markets matched \"$query\"",
                            color = DvColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp),
                    ) {
                        items(hits, key = { "${it.sourceSlug}:${it.fullSymbol}:${it.symbol}" }) { hit ->
                            val key = "${hit.sourceSlug}:${hit.fullSymbol.uppercase()}"
                            val isWatched = key in watchedKeys
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectHit(hit) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TickerLogo(sourceSlug = hit.sourceSlug, symbol = hit.fullSymbol, size = 30.dp)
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
                                            fontFamily = OpenChartMono,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleWatchlist(hit)
                                            }
                                            .padding(6.dp),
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
