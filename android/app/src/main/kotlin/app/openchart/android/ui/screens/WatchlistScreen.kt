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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

private val TabularMonoStyle = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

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
    onMoveEntryToEdge: (WatchlistEntry, listId: String, toTop: Boolean) -> Unit = { _, _, _ -> },
    onMoveEntryToList: (WatchlistEntry, fromListId: String, targetListId: String) -> Unit = { _, _, _ -> },
    onReorderEntry: (listId: String, fromKey: String, toKey: String) -> Unit = { _, _, _ -> },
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
    var reorderMode by remember(selectedListId, sortMode) { mutableStateOf(false) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }
    var rowHeightPx by remember { mutableFloatStateOf(0f) }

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
    val canReorder = selectedListId != "FLAGGED" && sortMode == WatchlistSort.CUSTOM && displayedItems.size >= 2
    LaunchedEffect(canReorder) {
        if (!canReorder && reorderMode) {
            reorderMode = false
            draggingKey = null
            draggingOffsetY = 0f
        }
    }
    val latestDisplayedItems by rememberUpdatedState(displayedItems)
    val latestOnReorderEntry by rememberUpdatedState(onReorderEntry)
    val latestSelectedListId by rememberUpdatedState(selectedListId)
    val quotesMissing = displayedItems.isNotEmpty() && displayedItems.none { quotes.containsKey(it.key) } && !quotesRefreshing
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
        // 1. Clean TradingView-style Header (zero boxy button borders, >=44dp touch targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showManageLists = true },
                contentAlignment = Alignment.Center,
            ) {
                ListsMenuIcon(color = DvColors.TextPrimary, size = 20.dp)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showManageLists = true }
                    .padding(horizontal = 10.dp),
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
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = !quotesRefreshing, onClick = onRefreshQuotes),
                    contentAlignment = Alignment.Center,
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
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenSearch),
                    contentAlignment = Alignment.Center,
                ) {
                    ExploreNavIcon(color = DvColors.TextPrimary, size = 20.dp, contentDescription = "Search markets")
                }
            }
        }

        // 2. Borderless Category Strip with pinned '+' New List button so creating categories is always reachable
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 10.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val flagSelected = selectedListId == "FLAGGED"
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                        .clickable { onSelectList("FLAGGED") },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (flagSelected) DvColors.BgHover else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        FlagBookmarkIcon(filled = true, color = DvColors.Bear, size = 14.dp, contentDescription = "Flagged symbols")
                    }
                }

                lists.forEach { list ->
                    val selected = selectedListId == list.id
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable { onSelectList(list.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = list.name,
                            color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 13.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) DvColors.BgHover else Color.Transparent)
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        )
                    }
                }

                Box {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable { showSortMenu = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (sortMode == WatchlistSort.CUSTOM) "Sort ▾" else "${sortMode.label} ▾",
                            color = if (sortMode != WatchlistSort.CUSTOM) DvColors.TextPrimary else DvColors.TextMuted,
                            fontSize = 12.5.sp,
                            fontWeight = if (sortMode != WatchlistSort.CUSTOM) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sortMode != WatchlistSort.CUSTOM) DvColors.BgHover else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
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
            if (canReorder) {
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            reorderMode = !reorderMode
                            draggingKey = null
                            draggingOffsetY = 0f
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (reorderMode) DvColors.BgHover else Color.Transparent)
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        DragGripGlyph(
                            color = if (reorderMode) DvColors.TextPrimary else DvColors.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(DvColors.Hairline),
            )
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                    .clickable { showManageLists = true },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    color = DvColors.TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
        if (reorderMode && canReorder) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgElevated)
                    .padding(start = 14.dp, end = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Drag handles to reorder",
                    color = DvColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            reorderMode = false
                            draggingKey = null
                            draggingOffsetY = 0f
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Done",
                        color = DvColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
        }
        if (quotesRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = DvColors.TextSecondary,
                trackColor = DvColors.BgSurface,
            )
        } else if (quotesMissing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgElevated)
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Quotes unavailable · Pull or tap retry",
                    color = DvColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onRefreshQuotes)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Retry",
                        color = DvColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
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
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (selectedListId == "FLAGGED") "No flagged symbols yet" else "This list is empty",
                            color = DvColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (selectedListId == "FLAGGED") {
                                "Swipe right on any market row to flag it for quick access."
                            } else {
                                "Add crypto, stocks, forex, or prediction markets to track live quotes."
                            },
                            color = DvColors.TextSecondary,
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DvColors.BgElevated)
                                    .clickable(onClick = onOpenSearch)
                                    .padding(horizontal = 18.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "+ Add Markets",
                                    color = DvColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (selectedListId != "FLAGGED") {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(DvColors.BgSurface)
                                        .clickable(onClick = onRefreshQuotes)
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Refresh",
                                        color = DvColors.TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(displayedItems, key = { it.key }) { entry ->
                        val quote = quotes[entry.key]
                        val spark = sparklines[entry.key]
                        val isActive = entry.key == activeMarketKey
                        val isDraggingThis = reorderMode && draggingKey == entry.key

                        if (reorderMode && canReorder) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDraggingThis) 1f else 0f)
                                    .graphicsLayer {
                                        translationY = if (isDraggingThis) draggingOffsetY else 0f
                                    }
                                    .onSizeChanged { if (it.height > 0) rowHeightPx = it.height.toFloat() }
                                    .background(if (isDraggingThis) DvColors.BgElevated else DvColors.BgCanvas)
                                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    TickerLogo(
                                        sourceSlug = entry.sourceSlug,
                                        symbol = entry.symbol,
                                        size = 32.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = entry.symbol,
                                            color = DvColors.TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = entry.sourceName,
                                            color = DvColors.TextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .pointerInput(entry.key) {
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    draggingKey = entry.key
                                                    draggingOffsetY = 0f
                                                },
                                                onDragEnd = {
                                                    draggingKey = null
                                                    draggingOffsetY = 0f
                                                },
                                                onDragCancel = {
                                                    draggingKey = null
                                                    draggingOffsetY = 0f
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    draggingOffsetY += dragAmount
                                                    val step = rowHeightPx.coerceAtLeast(48f)
                                                    val itemsNow = latestDisplayedItems
                                                    val curIdx = itemsNow.indexOfFirst { it.key == entry.key }
                                                    if (curIdx >= 0) {
                                                        if (draggingOffsetY > step * 0.55f && curIdx < itemsNow.lastIndex) {
                                                            val targetKey = itemsNow[curIdx + 1].key
                                                            draggingOffsetY -= step
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            latestOnReorderEntry(latestSelectedListId, entry.key, targetKey)
                                                        } else if (draggingOffsetY < -step * 0.55f && curIdx > 0) {
                                                            val targetKey = itemsNow[curIdx - 1].key
                                                            draggingOffsetY += step
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            latestOnReorderEntry(latestSelectedListId, entry.key, targetKey)
                                                        }
                                                    }
                                                },
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    DragGripGlyph(
                                        color = if (isDraggingThis) DvColors.TextPrimary else DvColors.TextSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                            return@items
                        }

                        val dismissState = rememberSwipeToDismissBoxState()

                        // Refined subtle tick flash (smooth decay, never garish)
                        var prevSeenPrice by remember(entry.key) { mutableStateOf(quote?.price) }
                        var tickFlashDir by remember(entry.key) { mutableStateOf(0) }
                        LaunchedEffect(quote?.price) {
                            val nowP = quote?.price
                            val oldP = prevSeenPrice
                            if (nowP != null && oldP != null && nowP != oldP) {
                                tickFlashDir = if (nowP > oldP) 1 else -1
                                prevSeenPrice = nowP
                                delay(260L)
                                tickFlashDir = 0
                            } else if (nowP != null && oldP == null) {
                                prevSeenPrice = nowP
                            }
                        }
                        val rowBaseBg = if (isActive) DvColors.BgSurface else DvColors.BgCanvas
                        val animatedRowBg by animateColorAsState(
                            targetValue = when (tickFlashDir) {
                                1 -> DvColors.Bull.copy(alpha = 0.065f)
                                -1 -> DvColors.Bear.copy(alpha = 0.065f)
                                else -> rowBaseBg
                            },
                            animationSpec = tween(durationMillis = if (tickFlashDir != 0) 70 else 480),
                            label = "tickFlash",
                        )
                        val animatedPriceColor by animateColorAsState(
                            targetValue = when (tickFlashDir) {
                                1 -> DvColors.Bull
                                -1 -> DvColors.Bear
                                else -> DvColors.TextPrimary
                            },
                            animationSpec = tween(durationMillis = if (tickFlashDir != 0) 70 else 420),
                            label = "tickPrice",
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
                                .padding(start = 14.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                TickerLogo(
                                    sourceSlug = entry.sourceSlug,
                                    symbol = entry.symbol,
                                    size = 32.dp,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            text = entry.symbol,
                                            color = DvColors.TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (entry.flagged) {
                                            FlagBookmarkIcon(
                                                filled = true,
                                                color = DvColors.Bear,
                                                size = 10.dp,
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
                                        .width(46.dp)
                                        .height(22.dp),
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(0.dp),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.widthIn(min = 84.dp),
                                ) {
                                    if (quote != null) {
                                        val chg = quote.change ?: 0.0
                                        val pct = quote.changePct ?: 0.0
                                        val col = if (chg >= 0.0) DvColors.Bull else DvColors.Bear
                                        Text(
                                            text = Formatters.formatPrice(quote.price, quote.decimals, quote.quotedInUnits),
                                            color = animatedPriceColor,
                                            style = TabularMonoStyle.copy(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            maxLines = 1,
                                        )
                                        if (quote.changePct != null) {
                                            val sign = if (chg >= 0.0) "+" else ""
                                            Text(
                                                text = String.format(
                                                    Locale.US,
                                                    "%s%.2f%%",
                                                    sign,
                                                    pct,
                                                ),
                                                color = col,
                                                style = TabularMonoStyle.copy(
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                                maxLines = 1,
                                            )
                                        } else {
                                            Text(
                                                text = "—",
                                                color = DvColors.TextMuted,
                                                style = TabularMonoStyle.copy(fontSize = 10.5.sp),
                                            )
                                        }
                                    } else {
                                        // Flat tonal placeholder bars while quote loads
                                        Box(
                                            modifier = Modifier
                                                .width(64.dp)
                                                .height(12.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(DvColors.BgElevated),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(40.dp)
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(DvColors.BgElevated),
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { menuEntry = entry },
                                    contentAlignment = Alignment.Center,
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
            onMoveToTop = { onMoveEntryToEdge(entry, selectedListId, true) },
            onMoveToBottom = { onMoveEntryToEdge(entry, selectedListId, false) },
            onOpenPriceAlert = { onOpenPriceAlert(entry, quotes[entry.key]?.price) },
            onAddToList = { targetId -> onAddEntryToList(entry, targetId) },
            onMoveToList = { targetId -> onMoveEntryToList(entry, selectedListId, targetId) },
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
    val baseCol = DvColors.TextMuted.copy(alpha = 0.28f)
    val path = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) }

    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minV = values.min()
        val maxV = values.max()
        val span = (maxV - minV).takeIf { it > 1e-12 } ?: 1.0
        val padPx = 1.5.dp.toPx()
        val usableH = (size.height - padPx * 2f).coerceAtLeast(1f)

        val baseY = size.height - (((values.first() - minV) / span).toFloat() * usableH) - padPx
        drawLine(
            color = baseCol,
            start = Offset(0f, baseY),
            end = Offset(size.width, baseY),
            strokeWidth = 0.75.dp.toPx(),
            pathEffect = dashEffect,
        )

        path.reset()
        values.forEachIndexed { idx, v ->
            val x = (idx.toFloat() / (values.size - 1)) * size.width
            val y = size.height - (((v - minV) / span).toFloat() * usableH) - padPx
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineCol,
            style = Stroke(width = 1.35.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun DragGripGlyph(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val left = size.width * 0.14f
        val right = size.width * 0.86f
        for (frac in listOf(0.28f, 0.50f, 0.72f)) {
            val y = size.height * frac
            drawLine(
                color = color,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
