package app.openchart.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import app.openchart.android.data.WatchlistList
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.CloseIcon
import app.openchart.android.ui.components.StarIcon
import app.openchart.android.ui.components.TickerLogo
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono

private val ExploreTabularMono = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

private val EXPLORE_FILTERS = listOf(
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

private val POPULAR_CHIPS = listOf("BTC", "ETH", "SOL", "AAPL", "NVDA", "EURUSD", "^GSPC")

@Composable
fun ExploreScreen(
    query: String,
    activeFilter: String,
    hits: List<SearchHit>,
    loading: Boolean,
    error: String?,
    lists: List<WatchlistList>,
    selectedListId: String,
    recentSearches: List<String> = emptyList(),
    onRemoveRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onSelectRecentSearch: (String) -> Unit = {},
    onAppear: () -> Unit,
    onQueryChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenProfile: () -> Unit,
    onSelectHit: (SearchHit) -> Unit,
    onToggleHitInList: (SearchHit, targetListId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) { onAppear() }

    var showTargetMenu by remember { mutableStateOf(false) }
    var targetListChoice by remember(selectedListId, lists) {
        mutableStateOf(
            lists.firstOrNull { it.id == selectedListId }?.id ?: lists.firstOrNull()?.id.orEmpty(),
        )
    }
    val activeList = lists.firstOrNull { it.id == targetListChoice } ?: lists.firstOrNull()
    val watchedKeys = activeList?.items?.mapTo(HashSet()) { it.key } ?: emptySet()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DvColors.BgCanvas),
    ) {
        // Clean borderless header matching Watchlist
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(start = 16.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Explore",
                color = DvColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            if (activeList != null) {
                Box {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable { showTargetMenu = true }
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${activeList.name} ▾",
                            color = DvColors.TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(DvColors.BgElevated)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = showTargetMenu,
                        onDismissRequest = { showTargetMenu = false },
                        containerColor = DvColors.BgElevated,
                    ) {
                        lists.forEach { list ->
                            val isSel = list.id == activeList.id
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = list.name,
                                            color = if (isSel) DvColors.TextPrimary else DvColors.TextSecondary,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 13.sp,
                                        )
                                        Text(
                                            text = list.items.size.toString(),
                                            color = DvColors.TextMuted,
                                            style = ExploreTabularMono.copy(fontSize = 11.5.sp),
                                        )
                                    }
                                },
                                onClick = {
                                    targetListChoice = list.id
                                    showTargetMenu = false
                                },
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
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
                            text = "Search crypto, stocks, forex, Polymarket",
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
                EXPLORE_FILTERS.forEach { (key, label) ->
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
        }

        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
        if (query.isBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgCanvas)
                    .padding(top = 8.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (recentSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "RECENT",
                            color = DvColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.7.sp,
                        )
                        Box(
                            modifier = Modifier
                                .heightIn(min = 28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onClearRecentSearches)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Clear",
                                color = DvColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        recentSearches.forEach { term ->
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DvColors.BgSurface)
                                    .clickable {
                                        focusManager.clearFocus()
                                        onSelectRecentSearch(term)
                                    }
                                    .padding(start = 10.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = term,
                                    color = DvColors.TextPrimary,
                                    style = ExploreTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onRemoveRecentSearch(term) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CloseIcon(color = DvColors.TextMuted, size = 10.dp)
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "POPULAR",
                    color = DvColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp,
                    modifier = Modifier.padding(start = 14.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    POPULAR_CHIPS.forEach { chip ->
                        Box(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(DvColors.BgElevated)
                                .clickable {
                                    focusManager.clearFocus()
                                    onSelectRecentSearch(chip)
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = chip,
                                color = DvColors.TextSecondary,
                                style = ExploreTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
        }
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
            loading && hits.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            color = DvColors.TextSecondary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(26.dp),
                        )
                        Text(
                            text = "Searching markets...",
                            color = DvColors.TextSecondary,
                            fontSize = 12.5.sp,
                        )
                    }
                }
            }
            error != null && hits.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Market search failed",
                            color = DvColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = error,
                            color = DvColors.TextSecondary,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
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
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DvColors.BgSurface)
                                    .clickable(onClick = onOpenProfile)
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "API Keys",
                                    color = DvColors.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
            hits.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (query.isBlank()) "Search global markets" else "No markets matched \"$query\"",
                            color = DvColors.TextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (query.isBlank()) "Try BTC, ETH, SOL, AAPL, ^GSPC, or EURUSD" else "Check spelling or try another venue filter.",
                            color = DvColors.TextSecondary,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                        )
                        if (query.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DvColors.BgElevated)
                                    .clickable { onQueryChange("") }
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Clear search",
                                    color = DvColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    items(hits, key = { "${it.sourceSlug}:${it.fullSymbol}:${it.symbol}" }) { hit ->
                        val key = "${hit.sourceSlug}:${hit.fullSymbol.uppercase()}"
                        val isWatched = key in watchedKeys
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectHit(hit) }
                                .padding(start = 14.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TickerLogo(
                                    sourceSlug = hit.sourceSlug,
                                    symbol = hit.fullSymbol,
                                    size = 32.dp,
                                )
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
                                        style = ExploreTabularMono.copy(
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
                                            if (activeList != null) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleHitInList(hit, activeList.id)
                                            }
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
