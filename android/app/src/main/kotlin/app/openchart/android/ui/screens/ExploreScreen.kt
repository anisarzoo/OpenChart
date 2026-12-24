package app.openchart.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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

@Composable
fun ExploreScreen(
    query: String,
    activeFilter: String,
    hits: List<SearchHit>,
    loading: Boolean,
    error: String?,
    lists: List<WatchlistList>,
    selectedListId: String,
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
        // Balanced Header with clickable target-list dropdown
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Explore Markets",
                color = DvColors.TextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            if (activeList != null) {
                Box {
                    Text(
                        text = "List: ${activeList.name} ▾",
                        color = DvColors.TextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                            .clickable { showTargetMenu = true }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                    DropdownMenu(
                        expanded = showTargetMenu,
                        onDismissRequest = { showTargetMenu = false },
                        containerColor = DvColors.BgElevated,
                    ) {
                        lists.forEach { list ->
                            val isSel = list.id == activeList.id
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${list.name} (${list.items.size})",
                                        color = if (isSel) DvColors.TextPrimary else DvColors.TextSecondary,
                                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 13.sp,
                                    )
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
                .padding(horizontal = 14.dp)
                .padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                            text = "Search crypto, perps, AAPL, ^GSPC, EURUSD, Polymarket...",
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EXPLORE_FILTERS.forEach { (key, label) ->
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
        }

        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

        when {
            loading && hits.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = DvColors.TextSecondary)
                }
            }
            error != null && hits.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Market search failed",
                            color = DvColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = error,
                            color = DvColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Text(
                                text = "API Keys",
                                color = DvColors.TextSecondary,
                                fontSize = 12.5.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(DvColors.BgSurface)
                                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                                    .clickable(onClick = onOpenProfile)
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
            hits.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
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
                        .weight(1f),
                ) {
                    items(hits, key = { "${it.sourceSlug}:${it.fullSymbol}:${it.symbol}" }) { hit ->
                        val key = "${hit.sourceSlug}:${hit.fullSymbol.uppercase()}"
                        val isWatched = key in watchedKeys
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectHit(hit) }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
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
                                    size = 30.dp,
                                )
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
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            if (activeList != null) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleHitInList(hit, activeList.id)
                                            }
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
