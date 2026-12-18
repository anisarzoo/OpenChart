package app.degenview.android.ui.screens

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.android.data.WatchlistEntry
import app.degenview.android.data.WatchlistList
import app.degenview.android.data.WatchlistQuote
import app.degenview.android.ui.chart.Formatters
import app.degenview.android.ui.components.ExploreNavIcon
import app.degenview.android.ui.components.FlagBookmarkIcon
import app.degenview.android.ui.sheets.EntryActionsSheet
import app.degenview.android.ui.sheets.ManageListsSheet
import app.degenview.android.ui.theme.DvColors
import java.util.Locale
import kotlin.math.abs

private val BADGE_COLORS = listOf(
    Color(0xFF2D6A4F),
    Color(0xFF7B2CBF),
    Color(0xFF9E2A2B),
    Color(0xFF335C67),
    Color(0xFF6B4C35),
    Color(0xFF4A4E69),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WatchlistScreen(
    lists: List<WatchlistList>,
    selectedListId: String,
    activeMarketKey: String,
    quotes: Map<String, WatchlistQuote>,
    quotesRefreshing: Boolean,
    onSelectList: (String) -> Unit,
    onSelectMarket: (WatchlistEntry) -> Unit,
    onToggleFlag: (WatchlistEntry) -> Unit,
    onCreateList: (String) -> Unit,
    onRenameList: (id: String, name: String) -> Unit,
    onDeleteList: (String) -> Unit,
    onAddEntryToList: (WatchlistEntry, targetListId: String) -> Unit,
    onRemoveEntryFromList: (WatchlistEntry, listId: String) -> Unit,
    onRefreshQuotes: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showManageLists by remember { mutableStateOf(false) }
    var menuEntry by remember { mutableStateOf<WatchlistEntry?>(null) }

    val displayedItems: List<WatchlistEntry> = remember(lists, selectedListId) {
        if (selectedListId == "FLAGGED") {
            lists.flatMap { it.items }.filter { it.flagged }.distinctBy { it.key }
        } else {
            lists.firstOrNull { it.id == selectedListId }?.items ?: lists.firstOrNull()?.items.orEmpty()
        }
    }
    val currentTitle = if (selectedListId == "FLAGGED") {
        "Flagged"
    } else {
        lists.firstOrNull { it.id == selectedListId }?.name ?: "Watchlist"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DvColors.BgCanvas),
    ) {
        // 1. Symmetric Balanced Top Header Bar (matching TradingView mobile screenshot #1)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "≡ Lists",
                color = DvColors.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(DvColors.BgElevated)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                    .clickable { showManageLists = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Text(
                text = currentTitle,
                color = DvColors.TextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { showManageLists = true },
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "↻",
                    color = DvColors.TextSecondary,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onRefreshQuotes)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenSearch)
                        .padding(4.dp),
                ) {
                    ExploreNavIcon(color = DvColors.TextPrimary, size = 20.dp)
                }
            }
        }

        // 2. Category / List Selector Strip (Flagged + User Categories + "+ New")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val flagSelected = selectedListId == "FLAGGED"
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (flagSelected) DvColors.BgHover else DvColors.BgElevated)
                    .border(
                        1.dp,
                        if (flagSelected) DvColors.Bear else DvColors.Hairline,
                        RoundedCornerShape(7.dp),
                    )
                    .clickable { onSelectList("FLAGGED") }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                FlagBookmarkIcon(filled = true, color = DvColors.Bear, size = 14.dp)
                Text(
                    text = "Flagged",
                    color = if (flagSelected) DvColors.TextPrimary else DvColors.TextSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = if (flagSelected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }

            lists.forEach { list ->
                val selected = selectedListId == list.id
                Text(
                    text = list.name,
                    color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (selected) DvColors.BgHover else DvColors.BgElevated)
                        .border(
                            1.dp,
                            if (selected) DvColors.TextSecondary else DvColors.Hairline,
                            RoundedCornerShape(7.dp),
                        )
                        .clickable { onSelectList(list.id) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            Text(
                text = "+ List",
                color = DvColors.TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgCanvas)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                    .clickable { showManageLists = true }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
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

        // 3. Symbol Rows List
        if (displayedItems.isEmpty()) {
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
                    Text(
                        text = if (selectedListId == "FLAGGED") "No flagged symbols yet" else "This list is empty",
                        color = DvColors.TextSecondary,
                        fontSize = 14.sp,
                    )
                    Text(
                        text = "+ Add Markets",
                        color = DvColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                            .clickable(onClick = onOpenSearch)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                items(displayedItems, key = { it.key }) { entry ->
                    val quote = quotes[entry.key]
                    val isActive = entry.key == activeMarketKey
                    val badgeColor = BADGE_COLORS[abs(entry.symbol.hashCode()) % BADGE_COLORS.size]
                    val monogram = entry.symbol.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isActive) DvColors.BgSurface else DvColors.BgCanvas)
                            .combinedClickable(
                                onClick = { onSelectMarket(entry) },
                                onLongClick = { menuEntry = entry },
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
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = monogram,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = entry.symbol,
                                        color = DvColors.TextPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (entry.flagged) {
                                        FlagBookmarkIcon(
                                            filled = true,
                                            color = DvColors.Bear,
                                            size = 11.dp,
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

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.End) {
                                if (quote != null) {
                                    val chg = quote.change ?: 0.0
                                    val pct = quote.changePct ?: 0.0
                                    val col = if (chg >= 0.0) DvColors.Bull else DvColors.Bear
                                    Text(
                                        text = Formatters.formatPrice(quote.price, quote.decimals, quote.quotedInUnits),
                                        color = DvColors.TextPrimary,
                                        fontSize = 14.5.sp,
                                        fontFamily = FontFamily.Monospace,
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
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "...",
                                        color = DvColors.TextMuted,
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                            }

                            Text(
                                text = "⋮",
                                color = DvColors.TextMuted,
                                fontSize = 16.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { menuEntry = entry }
                                    .padding(horizontal = 5.dp, vertical = 4.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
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
        EntryActionsSheet(
            entry = entry,
            currentListId = selectedListId,
            allLists = lists,
            onToggleFlag = { onToggleFlag(entry) },
            onAddToList = { targetId -> onAddEntryToList(entry, targetId) },
            onRemoveFromCurrent = { onRemoveEntryFromList(entry, selectedListId) },
            onDismiss = { menuEntry = null },
        )
    }
}

