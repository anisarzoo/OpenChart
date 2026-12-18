package app.degenview.android.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.degenview.android.data.AppTab
import app.degenview.android.data.ChartDrawing
import app.degenview.android.data.ChartPoint
import app.degenview.android.data.DrawToolType
import app.degenview.android.data.LinePattern
import app.degenview.android.data.MagnetMode
import app.degenview.android.ui.chart.ChartCanvas
import app.degenview.android.ui.chart.Formatters
import app.degenview.android.ui.components.ChartNavIcon
import app.degenview.android.ui.components.ExploreNavIcon
import app.degenview.android.ui.components.EyeToggleIcon
import app.degenview.android.ui.components.LayersObjectTreeIcon
import app.degenview.android.ui.components.LockIcon
import app.degenview.android.ui.components.MagnetIcon
import app.degenview.android.ui.components.PencilToolIcon
import app.degenview.android.ui.components.RedoIcon
import app.degenview.android.ui.components.SignalsNavIcon
import app.degenview.android.ui.components.ToolGlyph
import app.degenview.android.ui.components.TrashIcon
import app.degenview.android.ui.components.UndoIcon
import app.degenview.android.ui.components.WatchlistNavIcon
import app.degenview.android.ui.screens.ExploreScreen
import app.degenview.android.ui.screens.SignalsScreen
import app.degenview.android.ui.screens.WatchlistScreen
import app.degenview.android.ui.sheets.ConsensusAndIndicatorsSheet
import app.degenview.android.ui.sheets.DRAW_COLOR_PALETTE
import app.degenview.android.ui.sheets.DrawingPropertiesSheet
import app.degenview.android.ui.sheets.DrawingToolsSheet
import app.degenview.android.ui.sheets.ObjectTreeSheet
import app.degenview.android.ui.sheets.SymbolSearchSheet
import app.degenview.android.ui.sheets.TimeframePickerSheet
import app.degenview.android.ui.theme.DvColors

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    viewModel: MainScreenViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSearchSheet by remember { mutableStateOf(false) }
    var showTimeframeSheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showObjectTreeSheet by remember { mutableStateOf(false) }
    var editingDrawingId by remember { mutableStateOf<String?>(null) }
    var showInspectorSheet by remember { mutableStateOf(false) }
    var inspectorTab by remember { mutableIntStateOf(1) }

    val activeWatchlistItems = remember(state.lists, state.selectedListId) {
        state.lists.firstOrNull { it.id == state.selectedListId }?.items
            ?: state.lists.firstOrNull()?.items.orEmpty()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(DvColors.BgCanvas)
            .safeDrawingPadding(),
        containerColor = DvColors.BgCanvas,
        bottomBar = {
            DegenBottomNavBar(
                activeTab = state.activeTab,
                onSelectTab = viewModel::selectTab,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (state.activeTab) {
                AppTab.WATCHLIST -> {
                    WatchlistScreen(
                        lists = state.lists,
                        selectedListId = state.selectedListId,
                        activeMarketKey = state.activeMarketKey,
                        quotes = state.quotes,
                        quotesRefreshing = state.quotesRefreshing,
                        onSelectList = viewModel::selectWatchlistCategory,
                        onSelectMarket = { entry -> viewModel.selectMarket(entry.sourceSlug, entry.symbol) },
                        onToggleFlag = viewModel::toggleEntryFlag,
                        onCreateList = viewModel::createWatchlist,
                        onRenameList = viewModel::renameWatchlist,
                        onDeleteList = viewModel::deleteWatchlist,
                        onAddEntryToList = viewModel::addEntryToList,
                        onRemoveEntryFromList = viewModel::removeEntryFromList,
                        onRefreshQuotes = viewModel::refreshQuotes,
                        onOpenSearch = {
                            viewModel.openSearchSheet()
                            showSearchSheet = true
                        },
                    )
                }
                AppTab.CHART -> {
                    ChartTabView(
                        state = state,
                        onOpenSearch = {
                            viewModel.openSearchSheet()
                            showSearchSheet = true
                        },
                        onOpenTimeframe = { showTimeframeSheet = true },
                        onOpenTools = { showToolsSheet = true },
                        onOpenObjectTree = { showObjectTreeSheet = true },
                        onOpenDrawingProperties = { editingDrawingId = it },
                        onOpenIndicators = {
                            inspectorTab = 1
                            showInspectorSheet = true
                        },
                        onOpenConsensus = { viewModel.selectTab(AppTab.SIGNALS) },
                        onSelectDrawing = viewModel::selectDrawing,
                        onEraseDrawing = viewModel::deleteDrawing,
                        onCommitNewDrawing = viewModel::commitNewDrawing,
                        onUpdatePendingPoints = viewModel::updatePendingPoints,
                        onUpdateDrawingLive = viewModel::updateDrawingPointsLive,
                        onUpdateDrawing = viewModel::updateDrawing,
                        onDeleteDrawing = viewModel::deleteDrawing,
                        onToggleDrawingLock = viewModel::toggleDrawingLock,
                        onCycleMagnet = viewModel::cycleMagnetMode,
                        onToggleKeepDrawing = viewModel::toggleKeepDrawing,
                        onToggleHideAll = viewModel::toggleHideAllDrawings,
                        onCancelDrawing = { viewModel.selectDrawingTool(DrawToolType.NONE) },
                        onUndoDrawing = viewModel::undoDrawing,
                        onRedoDrawing = viewModel::redoDrawing,
                        onToggleLegendCollapse = viewModel::toggleLegendCollapse,
                        onCrosshairToggle = viewModel::toggleCrosshair,
                        onRetry = viewModel::retry,
                    )
                }
                AppTab.SIGNALS -> {
                    SignalsScreen(analysis = state.analysis)
                }
                AppTab.EXPLORE -> {
                    ExploreScreen(
                        query = state.searchQuery,
                        activeFilter = state.searchFilter,
                        hits = state.searchHits,
                        loading = state.searchLoading,
                        lists = state.lists,
                        selectedListId = state.selectedListId,
                        onAppear = viewModel::openSearchSheet,
                        onQueryChange = viewModel::updateSearchQuery,
                        onFilterChange = viewModel::updateSearchFilter,
                        onSelectHit = { hit -> viewModel.selectMarket(hit.sourceSlug, hit.fullSymbol) },
                        onToggleHitInActiveList = viewModel::toggleHitInCurrentWatchlist,
                    )
                }
            }
        }
    }

    if (showSearchSheet) {
        SymbolSearchSheet(
            query = state.searchQuery,
            activeFilter = state.searchFilter,
            hits = state.searchHits,
            loading = state.searchLoading,
            watchlist = activeWatchlistItems,
            onQueryChange = viewModel::updateSearchQuery,
            onFilterChange = viewModel::updateSearchFilter,
            onSelectHit = { hit ->
                viewModel.selectMarket(hit.sourceSlug, hit.fullSymbol)
                showSearchSheet = false
            },
            onToggleWatchlist = viewModel::toggleHitInCurrentWatchlist,
            onDismiss = { showSearchSheet = false },
        )
    }

    if (showTimeframeSheet) {
        TimeframePickerSheet(
            currentTimeframe = state.timeframe,
            onSelect = viewModel::selectTimeframe,
            onDismiss = { showTimeframeSheet = false },
        )
    }

    if (showToolsSheet) {
        DrawingToolsSheet(
            activeTool = state.activeTool,
            activeColorArgb = state.activeDrawColor,
            drawingPrefs = state.drawingPrefs,
            drawingCount = state.drawings.size,
            canUndo = state.canUndoDrawing,
            canRedo = state.canRedoDrawing,
            onSelectTool = viewModel::selectDrawingTool,
            onSelectColor = viewModel::selectDrawingColor,
            onToggleFavorite = viewModel::toggleFavoriteTool,
            onCycleMagnet = viewModel::cycleMagnetMode,
            onToggleKeepDrawing = viewModel::toggleKeepDrawing,
            onToggleHideAll = viewModel::toggleHideAllDrawings,
            onToggleLockAll = viewModel::toggleLockAllDrawings,
            onZoomIn = viewModel::triggerZoomIn,
            onZoomOut = viewModel::triggerZoomOut,
            onOpenObjectTree = { showObjectTreeSheet = true },
            onUndo = viewModel::undoDrawing,
            onRedo = viewModel::redoDrawing,
            onClearAll = viewModel::clearDrawings,
            onDismiss = { showToolsSheet = false },
        )
    }

    if (showObjectTreeSheet) {
        ObjectTreeSheet(
            drawings = state.drawings,
            selectedId = state.selectedDrawingId,
            meta = state.analysis?.meta,
            onSelect = { id ->
                viewModel.selectDrawingTool(DrawToolType.NONE)
                viewModel.selectDrawing(id)
            },
            onToggleVisibility = viewModel::toggleDrawingVisibility,
            onToggleLock = viewModel::toggleDrawingLock,
            onDelete = viewModel::deleteDrawing,
            onClearAll = viewModel::clearDrawings,
            onDismiss = { showObjectTreeSheet = false },
        )
    }

    val editingDrawing = editingDrawingId?.let { eid -> state.drawings.firstOrNull { it.id == eid } }
    if (editingDrawing != null) {
        DrawingPropertiesSheet(
            drawing = editingDrawing,
            onUpdate = viewModel::updateDrawing,
            onClone = { viewModel.cloneDrawing(editingDrawing.id) },
            onDelete = { viewModel.deleteDrawing(editingDrawing.id) },
            onDismiss = { editingDrawingId = null },
        )
    }

    if (showInspectorSheet) {
        ConsensusAndIndicatorsSheet(
            meta = state.analysis?.meta,
            consensus = state.analysis?.indicators?.consensus,
            settings = state.settings,
            savedCmcKey = viewModel.getApiKey("cmc").first,
            savedTiingoKey = viewModel.getApiKey("tiingo").first,
            savedAlpacaKeys = viewModel.getApiKey("alpaca"),
            initialTab = inspectorTab,
            onSettingsChange = viewModel::updateIndicatorSettings,
            onSaveApiKey = viewModel::saveApiKey,
            onDismiss = { showInspectorSheet = false },
        )
    }
}

@Composable
private fun ChartTabView(
    state: MainUiState,
    onOpenSearch: () -> Unit,
    onOpenTimeframe: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenObjectTree: () -> Unit,
    onOpenDrawingProperties: (String) -> Unit,
    onOpenIndicators: () -> Unit,
    onOpenConsensus: () -> Unit,
    onSelectDrawing: (String?) -> Unit,
    onEraseDrawing: (String) -> Unit,
    onCommitNewDrawing: (DrawToolType, List<ChartPoint>) -> Unit,
    onUpdatePendingPoints: (List<ChartPoint>) -> Unit,
    onUpdateDrawingLive: (String, List<ChartPoint>, Boolean) -> Unit,
    onUpdateDrawing: (ChartDrawing) -> Unit,
    onDeleteDrawing: (String) -> Unit,
    onToggleDrawingLock: (String) -> Unit,
    onCycleMagnet: () -> Unit,
    onToggleKeepDrawing: () -> Unit,
    onToggleHideAll: () -> Unit,
    onCancelDrawing: () -> Unit,
    onUndoDrawing: () -> Unit,
    onRedoDrawing: () -> Unit,
    onToggleLegendCollapse: () -> Unit,
    onCrosshairToggle: () -> Unit,
    onRetry: () -> Unit,
) {
    val analysis = state.analysis
    val candles = analysis?.candles.orEmpty()
    val lastCandle = candles.lastOrNull()
    val prevCandle = if (candles.size >= 2) candles[candles.size - 2] else lastCandle
    val selectedDrawing = state.selectedDrawingId?.let { sid -> state.drawings.firstOrNull { it.id == sid } }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Clean Symmetric Chart Header (uncluttered, matches screenshot #2 top style)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenSearch),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            when (state.liveMode) {
                                "streaming" -> DvColors.Bull
                                "polling" -> DvColors.OrangeFast
                                else -> DvColors.TextMuted
                            },
                        ),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = analysis?.meta?.symbol ?: state.symbol,
                        color = DvColors.TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${analysis?.meta?.sourceName ?: state.sourceSlug} · ${state.timeframe}",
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
                if (lastCandle != null && prevCandle != null) {
                    val up = lastCandle.close >= prevCandle.close
                    val col = if (up) DvColors.Bull else DvColors.Bear
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.formatPrice(lastCandle.close, analysis?.meta),
                            color = col,
                            fontSize = 14.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = Formatters.formatChangePct(prevCandle.close, lastCandle.close),
                            color = col,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
                val cons = analysis?.indicators?.consensus
                val badgeText = when (cons?.verdict) {
                    "STRONG BUY" -> "S.BUY"
                    "BUY" -> "BUY"
                    "STRONG SELL" -> "S.SELL"
                    "SELL" -> "SELL"
                    else -> "16-IND"
                }
                val badgeCol = when {
                    cons?.verdict?.contains("BUY") == true -> DvColors.Bull
                    cons?.verdict?.contains("SELL") == true -> DvColors.Bear
                    else -> DvColors.TextSecondary
                }
                Text(
                    text = badgeText,
                    color = badgeCol,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenConsensus)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
        }

        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

        if (state.loading && analysis != null) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = DvColors.TextSecondary,
                trackColor = DvColors.BgSurface,
            )
        }

        // Active Drawing Tool Mode Banner
        if (state.activeTool != DrawToolType.NONE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgElevated)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val hint = when {
                    state.activeTool == DrawToolType.ERASER -> "Eraser: tap a drawing to delete"
                    state.activeTool.isFreehand -> "${state.activeTool.label}: drag on chart to draw"
                    state.activeTool.requiredPoints == 1 -> "${state.activeTool.label}: drag cursor to position"
                    state.pendingPoints.isEmpty() -> "${state.activeTool.label}: tap point 1 or drag line"
                    state.activeTool.requiredPoints == 3 && state.pendingPoints.size == 2 -> "${state.activeTool.label}: tap or drag 3rd point"
                    else -> "${state.activeTool.label}: tap or drag end point"
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(state.activeDrawColor)),
                    )
                    Text(
                        text = hint,
                        color = DvColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = if (state.drawingPrefs.keepDrawing) "Done" else "Cancel",
                    color = if (state.drawingPrefs.keepDrawing) DvColors.TextPrimary else DvColors.Bear,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .clickable(onClick = onCancelDrawing)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
        }

        // 2. Full-Height Chart Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                analysis != null -> {
                    ChartCanvas(
                        analysis = analysis,
                        settings = state.settings,
                        drawings = state.drawings,
                        selectedDrawingId = state.selectedDrawingId,
                        activeTool = state.activeTool,
                        activeDrawColor = state.activeDrawColor,
                        drawingPrefs = state.drawingPrefs,
                        pendingPoints = state.pendingPoints,
                        crosshairLocked = state.crosshairLocked,
                        zoomInCount = state.zoomInCount,
                        zoomOutCount = state.zoomOutCount,
                        onSelectDrawing = onSelectDrawing,
                        onEraseDrawing = onEraseDrawing,
                        onCommitNewDrawing = onCommitNewDrawing,
                        onUpdatePendingPoints = onUpdatePendingPoints,
                        onUpdateDrawingLive = onUpdateDrawingLive,
                        onToggleLegendCollapse = onToggleLegendCollapse,
                        onCrosshairToggle = onCrosshairToggle,
                        onOpenConsensus = onOpenConsensus,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (selectedDrawing != null && state.activeTool == DrawToolType.NONE) {
                        SelectedDrawingFloatingBar(
                            drawing = selectedDrawing,
                            onUpdate = onUpdateDrawing,
                            onToggleLock = { onToggleDrawingLock(selectedDrawing.id) },
                            onDelete = { onDeleteDrawing(selectedDrawing.id) },
                            onOpenProperties = { onOpenDrawingProperties(selectedDrawing.id) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 34.dp, end = 64.dp),
                        )
                    }
                }
                state.loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = DvColors.TextSecondary)
                        Text(
                            text = "Loading ${state.sourceSlug}:${state.symbol} (${state.timeframe})...",
                            color = DvColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
                state.error != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(DvColors.BgSurface)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(10.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "${state.sourceSlug}:${state.symbol} unavailable",
                            color = DvColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = state.error,
                            color = DvColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                        Text(
                            text = "Retry",
                            color = DvColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(DvColors.BgElevated)
                                .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        // 3. Morphing TradingView-style Bottom Chart Bar (Browse Mode vs Drawing/Selection Mode)
        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
        val inDrawingOrSelectMode = state.activeTool != DrawToolType.NONE || selectedDrawing != null
        if (inDrawingOrSelectMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgSurface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Active tool button or Exit Selection
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val toolForGlyph = if (state.activeTool != DrawToolType.NONE) state.activeTool else (selectedDrawing?.tool ?: DrawToolType.TREND_LINE)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                            .clickable(onClick = onOpenTools)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        ToolGlyph(toolForGlyph, Color(state.activeDrawColor), 17.dp)
                        Text("Tools", color = DvColors.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Text(
                        text = "Done",
                        color = DvColors.TextSecondary,
                        fontSize = 11.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                onCancelDrawing()
                                onSelectDrawing(null)
                            }
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                    )
                }

                // Quick toggles: Magnet, Keep Drawing, Hide All, Object Tree, Undo, Redo
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (state.drawingPrefs.magnetMode != MagnetMode.OFF) DvColors.BgHover else Color.Transparent)
                            .clickable(onClick = onCycleMagnet)
                            .padding(6.dp),
                    ) {
                        MagnetIcon(
                            mode = state.drawingPrefs.magnetMode,
                            color = if (state.drawingPrefs.magnetMode != MagnetMode.OFF) DvColors.GoldPattern else DvColors.TextSecondary,
                            size = 18.dp,
                        )
                    }
                    Text(
                        text = "Keep",
                        color = if (state.drawingPrefs.keepDrawing) DvColors.Bull else DvColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (state.drawingPrefs.keepDrawing) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (state.drawingPrefs.keepDrawing) DvColors.BullSoft else DvColors.BgElevated)
                            .border(
                                1.dp,
                                if (state.drawingPrefs.keepDrawing) DvColors.BullMid else DvColors.Hairline,
                                RoundedCornerShape(6.dp),
                            )
                            .clickable(onClick = onToggleKeepDrawing)
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (state.drawingPrefs.hideAllDrawings) DvColors.BgHover else Color.Transparent)
                            .clickable(onClick = onToggleHideAll)
                            .padding(6.dp),
                    ) {
                        EyeToggleIcon(
                            hidden = state.drawingPrefs.hideAllDrawings,
                            color = if (state.drawingPrefs.hideAllDrawings) DvColors.Bear else DvColors.TextSecondary,
                            size = 18.dp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenObjectTree)
                            .padding(6.dp),
                    ) {
                        LayersObjectTreeIcon(DvColors.TextPrimary, 18.dp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = state.canUndoDrawing, onClick = onUndoDrawing)
                            .padding(5.dp),
                    ) {
                        UndoIcon(if (state.canUndoDrawing) DvColors.TextPrimary else DvColors.TextMuted, 17.dp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = state.canRedoDrawing, onClick = onRedoDrawing)
                            .padding(5.dp),
                    ) {
                        RedoIcon(if (state.canRedoDrawing) DvColors.TextPrimary else DvColors.TextMuted, 17.dp)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgSurface)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = state.symbol,
                        color = DvColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenSearch)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                    )
                    Text(
                        text = "${state.timeframe} ▾",
                        color = DvColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenTimeframe)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenTools)
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                    ) {
                        PencilToolIcon(color = DvColors.TextPrimary, size = 18.dp)
                    }

                    Text(
                        text = "fx",
                        color = DvColors.TextPrimary,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenIndicators)
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = state.canUndoDrawing, onClick = onUndoDrawing)
                            .padding(6.dp),
                    ) {
                        UndoIcon(
                            color = if (state.canUndoDrawing) DvColors.TextPrimary else DvColors.TextMuted,
                            size = 18.dp,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = state.canRedoDrawing, onClick = onRedoDrawing)
                            .padding(6.dp),
                    ) {
                        RedoIcon(
                            color = if (state.canRedoDrawing) DvColors.TextPrimary else DvColors.TextMuted,
                            size = 18.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedDrawingFloatingBar(
    drawing: ChartDrawing,
    onUpdate: (ChartDrawing) -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit,
    onOpenProperties: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expandColors by remember(drawing.id) { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (expandColors) {
            Row(
                modifier = Modifier
                    .shadow(6.dp, RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(DvColors.BgSurface.copy(alpha = 0.96f))
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DRAW_COLOR_PALETTE.forEach { argb ->
                    val sel = drawing.colorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(if (sel) 2.dp else 1.dp, if (sel) DvColors.TextPrimary else DvColors.Hairline, CircleShape)
                            .clickable {
                                onUpdate(drawing.copy(colorArgb = argb))
                                expandColors = false
                            },
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .shadow(6.dp, RoundedCornerShape(9.dp))
                .clip(RoundedCornerShape(9.dp))
                .background(DvColors.BgSurface.copy(alpha = 0.96f))
                .border(1.dp, DvColors.Hairline, RoundedCornerShape(9.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Color swatch
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(drawing.colorArgb))
                    .border(1.5.dp, DvColors.TextPrimary, CircleShape)
                    .clickable { expandColors = !expandColors },
            )

            // Cycle thickness
            Text(
                text = "${drawing.lineWidthDp.toInt()}px",
                color = DvColors.TextPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(DvColors.BgElevated)
                    .clickable {
                        val nextW = when (drawing.lineWidthDp.toInt()) {
                            1 -> 2f
                            2 -> 3f
                            3 -> 4f
                            else -> 1f
                        }
                        onUpdate(drawing.copy(lineWidthDp = nextW))
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )

            // Cycle line pattern
            Text(
                text = when (drawing.linePattern) {
                    LinePattern.SOLID -> "━━"
                    LinePattern.DASHED -> "╌╌"
                    LinePattern.DOTTED -> "···"
                },
                color = DvColors.TextPrimary,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(DvColors.BgElevated)
                    .clickable {
                        val nextPat = when (drawing.linePattern) {
                            LinePattern.SOLID -> LinePattern.DASHED
                            LinePattern.DASHED -> LinePattern.DOTTED
                            LinePattern.DOTTED -> LinePattern.SOLID
                        }
                        onUpdate(drawing.copy(linePattern = nextPat))
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )

            Box(modifier = Modifier.clickable(onClick = onToggleLock).padding(3.dp)) {
                LockIcon(drawing.locked, if (drawing.locked) DvColors.GoldPattern else DvColors.TextPrimary, 16.dp)
            }

            Box(modifier = Modifier.clickable(onClick = onDelete).padding(3.dp)) {
                TrashIcon(DvColors.Bear, 16.dp)
            }

            Text(
                text = "···",
                color = DvColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .clickable(onClick = onOpenProperties)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun DegenBottomNavBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().background(DvColors.BgSurface)) {
        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val tint = if (selected) DvColors.TextPrimary else DvColors.TextMuted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    when (tab) {
                        AppTab.WATCHLIST -> WatchlistNavIcon(color = tint, size = 20.dp)
                        AppTab.CHART -> ChartNavIcon(color = tint, size = 20.dp)
                        AppTab.SIGNALS -> SignalsNavIcon(color = tint, size = 20.dp)
                        AppTab.EXPLORE -> ExploreNavIcon(color = tint, size = 20.dp)
                    }
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}
