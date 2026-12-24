package app.openchart.android.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.data.WatchlistEntry
import app.openchart.android.data.WatchlistList
import app.openchart.android.data.WatchlistQuote
import app.openchart.android.data.WatchlistSort
import app.openchart.android.data.WatchlistSorter
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.ExploreNavIcon
import app.openchart.android.ui.components.FlagBookmarkIcon
import app.openchart.android.ui.components.ListsMenuIcon
import app.openchart.android.ui.components.MoreVertIcon
import app.openchart.android.ui.components.RefreshIcon
import app.openchart.android.ui.components.TickerLogo
import app.openchart.android.ui.sheets.EntryActionsSheet
import app.openchart.android.ui.sheets.ManageListsSheet
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun WatchlistScreen(
    lists: List<WatchlistList>,
    selectedListId: String,
    activeMarketKey: String,
    quotes: Map<String, WatchlistQuote>,
    sparklines: Map<String, List<Double>> = emptyMap(),
    quotesRefreshing: Boolean,
    isStreaming: Boolean = false,
    sortMode: WatchlistSort,
    onSelectList: (String) -> Unit,
    onSortChange: (WatchlistSort) -> Unit,
    onSelectMarket: (WatchlistEntry) -> Unit,
    onToggleFlag: (WatchlistEntry) -> Unit,
    onMoveEntry: (WatchlistEntry, listId: String, delta: Int) -> Unit,
    onOpenPriceAlert: (WatchlistEntry, currentPrice: Double?) -> Unit,
    onCreateList: (String) -> Unit,
    onRenameList: (id: String, name: String) -> Unit,
    onDeleteList: (String) -> Unit,
    onAddEntryToList: (WatchlistEntry, targetListId: String) -> Unit,
    onRemoveEntryFromList: (WatchlistEntry, listId: String) -> Unit,
    onRefreshQuotes: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var showManageLists by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var menuEntry by remember { mutableStateOf<WatchlistEntry?>(null) }

    val rawItems: List<WatchlistEntry> = remember(lists, selectedListId) {
        if (selectedListId == "FLAGGED") {
            lists.flatMap { it.items }.filter { it.flagged }.distinctBy { it.key }
        } else {
            lists.firstOrNull { it.id == selectedListId }?.items ?: lists.firstOrNull()?.items.orEmpty()
        }
    }
    val displayedItems: List<WatchlistEntry> = remember(rawItems, quotes, sortMode) {
        WatchlistSorter.sort(rawItems, quotes, sortMode)
    }
    val currentTitle = if (selectedListId == "FLAGGED") {
        "Flagged"
    } else {
        lists.firstOrNull { it.id == selectedListId }?.name ?: "Watchlist"
    }

    val spinAngle = if (quotesRefreshing) {
        val transition = rememberInfiniteTransition(label = "refreshSpin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "angle",
        ).value
    } else 0f

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DvColors.BgCanvas),
    ) {
        // 1. Clean TradingView-style Header (zero boxy button borders)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showManageLists = true }
                    .padding(6.dp),
            ) {
                ListsMenuIcon(color = DvColors.TextPrimary, size = 20.dp)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(horizontal = 8.dp)
                    .clickable { showManageLists = true },
            ) {
                Text(
                    text = currentTitle,
                    color = DvColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isStreaming) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(DvColors.Bull),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(enabled = !quotesRefreshing, onClick = onRefreshQuotes)
                        .padding(6.dp),
                ) {
                    Box(modifier = Modifier.graphicsLayer { rotationZ = spinAngle }) {
                        RefreshIcon(
                            color = if (quotesRefreshing) DvColors.TextMuted else DvColors.TextSecondary,
                            size = 18.dp,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenSearch)
                        .padding(5.dp),
                ) {
                    ExploreNavIcon(color = DvColors.TextPrimary, size = 20.dp, contentDescription = "Search markets")
                }
            }
        }

        // 2. Borderless TradingView-style Category Strip (soft fill ONLY on active tab)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val flagSelected = selectedListId == "FLAGGED"
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (flagSelected) DvColors.BgHover else Color.Transparent)
                    .clickable { onSelectList("FLAGGED") }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                FlagBookmarkIcon(filled = true, color = DvColors.Bear, size = 15.dp, contentDescription = "Flagged symbols")
            }

            lists.forEach { list ->
                val selected = selectedListId == list.id
                Text(
                    text = list.name,
                    color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) DvColors.BgHover else Color.Transparent)
                        .clickable { onSelectList(list.id) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Text(
                text = "+",
                color = DvColors.TextMuted,
                fontSize = 17.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showManageLists = true }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )

            Box {
                Text(
                    text = if (sortMode == WatchlistSort.CUSTOM) "Sort ▾" else "${sortMode.label} ▾",
                    color = if (sortMode != WatchlistSort.CUSTOM) DvColors.TextPrimary else DvColors.TextMuted,
                    fontSize = 12.5.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sortMode != WatchlistSort.CUSTOM) DvColors.BgHover else Color.Transparent)
                        .clickable { showSortMenu = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                    containerColor = DvColors.BgElevated,
                ) {
                    WatchlistSort.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = mode.label,
                                    color = if (mode == sortMode) DvColors.TextPrimary else DvColors.TextSecondary,
                                    fontWeight = if (mode == sortMode) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 13.sp,
                                )
                            },
                            onClick = {
                                onSortChange(mode)
                                showSortMenu = false
                            },
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
        if (quotesRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = DvColors.TextSecondary,
                trackColor = DvColors.BgSurface,
            )
        }

        // 3. Symbol Rows List with Pull-to-Refresh
        PullToRefreshBox(
            isRefreshing = quotesRefreshing,
            onRefresh = onRefreshQuotes,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            if (displayedItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (selectedListId == "FLAGGED") "No flagged symbols yet" else "This list is empty",
                            color = DvColors.TextSecondary,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = "+ Add Markets",
                            color = DvColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(DvColors.BgElevated)
                                .clickable(onClick = onOpenSearch)
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        )
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(displayedItems, key = { it.key }) { entry ->
                        val quote = quotes[entry.key]
                        val spark = sparklines[entry.key]
                        val isActive = entry.key == activeMarketKey
                        val dismissState = rememberSwipeToDismissBoxState()

                        // Subtle animated green/red price-tick flash when live price updates
                        var prevSeenPrice by remember(entry.key) { mutableStateOf(quote?.price) }
                        var tickFlashDir by remember(entry.key) { mutableStateOf(0) }
                        LaunchedEffect(quote?.price) {
                            val nowP = quote?.price
                            val oldP = prevSeenPrice
                            if (nowP != null && oldP != null && nowP != oldP) {
                                tickFlashDir = if (nowP > oldP) 1 else -1
                                prevSeenPrice = nowP
                                delay(420L)
                                tickFlashDir = 0
                            } else if (nowP != null && oldP == null) {
                                prevSeenPrice = nowP
                            }
                        }
                        val rowBaseBg = if (isActive) DvColors.BgSurface else DvColors.BgCanvas
                        val animatedRowBg by animateColorAsState(
                            targetValue = when (tickFlashDir) {
                                1 -> DvColors.Bull.copy(alpha = 0.14f)
                                -1 -> DvColors.Bear.copy(alpha = 0.14f)
                                else -> rowBaseBg
                            },
                            animationSpec = tween(durationMillis = if (tickFlashDir != 0) 90 else 360),
                            label = "tickFlash",
                        )

                        LaunchedEffect(dismissState.currentValue) {
                            when (dismissState.currentValue) {
                                SwipeToDismissBoxValue.StartToEnd -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleFlag(entry)
                                    dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                                }
                                SwipeToDismissBoxValue.EndToStart -> {
                                    if (selectedListId != "FLAGGED") {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onRemoveEntryFromList(entry, selectedListId)
                                    } else {
                                        dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                                    }
                                }
                                SwipeToDismissBoxValue.Settled -> Unit
                            }
                        }

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromEndToStart = selectedListId != "FLAGGED",
                            backgroundContent = {
                                val isFlag = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd
                                val bg = when (dismissState.targetValue) {
                                    SwipeToDismissBoxValue.StartToEnd -> DvColors.BullSoft
                                    SwipeToDismissBoxValue.EndToStart -> DvColors.BearSoft
                                    else -> DvColors.BgCanvas
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(bg)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = if (isFlag) Alignment.CenterStart else Alignment.CenterEnd,
                                ) {
                                    if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
                                        Text(
                                            text = if (isFlag) (if (entry.flagged) "Unflag" else "Flag") else "Remove",
                                            color = if (isFlag) DvColors.Bull else DvColors.Bear,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            },
                        ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(animatedRowBg)
                                .combinedClickable(
                                    onClick = { onSelectMarket(entry) },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        menuEntry = entry
                                    },
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(11.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                TickerLogo(
                                    sourceSlug = entry.sourceSlug,
                                    symbol = entry.symbol,
                                    size = 34.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = entry.symbol,
                                            color = DvColors.TextPrimary,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (entry.flagged) {
                                            FlagBookmarkIcon(
                                                filled = true,
                                                color = DvColors.Bear,
                                                size = 11.dp,
                                                contentDescription = "Flagged",
                                            )
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            if (entry.subtitle.isNotBlank()) {
                                                append(entry.subtitle)
                                                append(" · ")
                                            }
                                            append(entry.sourceName)
                                        },
                                        color = DvColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (!spark.isNullOrEmpty() && spark.size >= 4) {
                                SparklineMini(
                                    values = spark,
                                    positive = (quote?.change ?: (spark.last() - spark.first())) >= 0.0,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .width(50.dp)
                                        .height(22.dp),
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(horizontalAlignment = Alignment.End) {
                                    if (quote != null) {
                                        val chg = quote.change ?: 0.0
                                        val pct = quote.changePct ?: 0.0
                                        val col = if (chg >= 0.0) DvColors.Bull else DvColors.Bear
                                        Text(
                                            text = Formatters.formatPrice(quote.price, quote.decimals, quote.quotedInUnits),
                                            color = DvColors.TextPrimary,
                                            fontSize = 14.sp,
                                            fontFamily = OpenChartMono,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (quote.changePct != null) {
                                            val sign = if (chg >= 0.0) "+" else ""
                                            Text(
                                                text = String.format(
                                                    Locale.US,
                                                    "%s%s  %s%.2f%%",
                                                    sign,
                                                    Formatters.formatPrice(chg, quote.decimals, quote.quotedInUnits),
                                                    sign,
                                                    pct,
                                                ),
                                                color = col,
                                                fontSize = 10.5.sp,
                                                fontFamily = OpenChartMono,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "...",
                                            color = DvColors.TextMuted,
                                            fontSize = 13.sp,
                                            fontFamily = OpenChartMono,
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { menuEntry = entry }
                                        .padding(6.dp),
                                ) {
                                    MoreVertIcon(color = DvColors.TextMuted, size = 16.dp)
                                }
                            }
                        }
                        }
                        HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                    }
                }
            }
        }
    }

    if (showManageLists) {
        ManageListsSheet(
            lists = lists,
            selectedListId = selectedListId,
            onSelectList = onSelectList,
            onCreateList = onCreateList,
            onRenameList = onRenameList,
            onDeleteList = onDeleteList,
            onDismiss = { showManageLists = false },
        )
    }

    menuEntry?.let { entry ->
        val rawIdx = rawItems.indexOfFirst { it.key == entry.key }
        val allowReorder = selectedListId != "FLAGGED" && sortMode == WatchlistSort.CUSTOM && rawIdx >= 0
        EntryActionsSheet(
            entry = entry,
            currentListId = selectedListId,
            allLists = lists,
            canMoveUp = allowReorder && rawIdx > 0,
            canMoveDown = allowReorder && rawIdx < rawItems.lastIndex,
            onToggleFlag = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleFlag(entry)
            },
            onMoveUp = { onMoveEntry(entry, selectedListId, -1) },
            onMoveDown = { onMoveEntry(entry, selectedListId, 1) },
            onOpenPriceAlert = { onOpenPriceAlert(entry, quotes[entry.key]?.price) },
            onAddToList = { targetId -> onAddEntryToList(entry, targetId) },
            onRemoveFromCurrent = { onRemoveEntryFromList(entry, selectedListId) },
            onDismiss = { menuEntry = null },
        )
    }
}

@Composable
private fun SparklineMini(
    values: List<Double>,
    positive: Boolean,
    modifier: Modifier = Modifier,
) {
    val lineCol = if (positive) DvColors.Bull else DvColors.Bear
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minV = values.min()
        val maxV = values.max()
        val span = (maxV - minV).takeIf { it > 1e-12 } ?: 1.0
        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (values.size - 1)) * size.width
            val y = size.height - (((v - minV) / span).toFloat() * (size.height - 2f)) - 1f
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, lineCol, style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
