package app.openchart.android.ui.main

import android.Manifest
import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import app.openchart.android.data.AlertNotifier
import app.openchart.android.data.AppTab
import app.openchart.android.data.ChartDrawing
import app.openchart.android.data.ChartOpenTarget
import app.openchart.android.data.ChartPoint
import app.openchart.android.data.DrawToolType
import app.openchart.android.data.IndicatorSettings
import app.openchart.android.data.LinePattern
import app.openchart.android.data.MagnetMode
import app.openchart.android.data.PriceAlert
import app.openchart.android.ui.chart.ChartCanvas
import app.openchart.android.ui.chart.ChartSnapshotter
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.ChartNavIcon
import app.openchart.android.ui.components.ExploreNavIcon
import app.openchart.android.ui.components.EyeToggleIcon
import app.openchart.android.ui.components.FullscreenIcon
import app.openchart.android.ui.components.IndicatorsIcon
import app.openchart.android.ui.components.LayersObjectTreeIcon
import app.openchart.android.ui.components.LockIcon
import app.openchart.android.ui.components.MagnetIcon
import app.openchart.android.ui.components.MoreHorizIcon
import app.openchart.android.ui.components.PencilToolIcon
import app.openchart.android.ui.components.ProfileNavIcon
import app.openchart.android.ui.components.RedoIcon
import app.openchart.android.ui.components.TickerLogo
import app.openchart.android.ui.components.ToolGlyph
import app.openchart.android.ui.components.TrashIcon
import app.openchart.android.ui.components.UndoIcon
import app.openchart.android.ui.components.WatchlistNavIcon
import app.openchart.android.ui.screens.ExploreScreen
import app.openchart.android.ui.screens.ProfileScreen
import app.openchart.android.ui.screens.SignalsScreen
import app.openchart.android.ui.screens.WatchlistScreen
import app.openchart.android.ui.sheets.ChartSettingsSheet
import app.openchart.android.ui.sheets.DRAW_COLOR_PALETTE
import app.openchart.android.ui.sheets.DrawingPropertiesSheet
import app.openchart.android.ui.sheets.DrawingToolsSheet
import app.openchart.android.ui.sheets.IndicatorsSheet
import app.openchart.android.ui.sheets.MarketStatusSheet
import app.openchart.android.ui.sheets.ObjectTreeSheet
import app.openchart.android.ui.sheets.PriceAlertSheet
import app.openchart.android.ui.sheets.SymbolSearchSheet
import app.openchart.android.ui.sheets.TimeframePickerSheet
import app.openchart.android.ui.theme.OpenChartMono
import app.openchart.android.ui.theme.OpenChartTheme
import app.openchart.android.ui.theme.DvColors

private data class AlertDraft(val sourceSlug: String, val symbol: String, val currentPrice: Double?)

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    deepLink: ChartOpenTarget? = null,
    onDeepLinkConsumed: () -> Unit = {},
    viewModel: MainScreenViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val hideBottomNav = state.isFullscreen || (isLandscape && state.activeTab == AppTab.CHART)
    val haptics = LocalHapticFeedback.current
    val rootView = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    var hasNotifPermission by remember { mutableStateOf(AlertNotifier.hasPermission(context)) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var searchMode by remember { mutableStateOf("primary") }
    var showTimeframeSheet by remember { mutableStateOf(false) }
    var tfTarget by remember { mutableStateOf("primary") }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showObjectTreeSheet by remember { mutableStateOf(false) }
    var editingDrawingId by remember { mutableStateOf<String?>(null) }
    var showIndicatorsSheet by remember { mutableStateOf(false) }
    var showChartSettingsSheet by remember { mutableStateOf(false) }
    var showMarketStatusSheet by remember { mutableStateOf(false) }
    var alertDraft by remember { mutableStateOf<AlertDraft?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted || AlertNotifier.hasPermission(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = AlertNotifier.hasPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(deepLink?.nonce) {
        if (deepLink != null) {
            viewModel.openFromDeepLink(deepLink)
            onDeepLinkConsumed()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.buildBackupJson().toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open destination file")
            }.onSuccess {
                viewModel.setBackupStatus("Backup exported (API keys excluded).")
            }.onFailure { err ->
                viewModel.setBackupStatus("Export failed: ${err.message ?: "Error"}")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8)
                } ?: error("Unable to read selected file")
            }.onSuccess { json ->
                viewModel.restoreBackupJson(json)
            }.onFailure { err ->
                viewModel.setBackupStatus("Import failed: ${err.message ?: "Error"}")
            }
        }
    }

    LaunchedEffect(state.activeAlertBanner) {
        if (state.activeAlertBanner != null) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    BackHandler(enabled = state.canNavigateBack) {
        viewModel.handleBackPress()
    }

    val activeWatchlistItems = remember(state.lists, state.selectedListId) {
        state.lists.firstOrNull { it.id == state.selectedListId }?.items
            ?: state.lists.firstOrNull()?.items.orEmpty()
    }

    OpenChartTheme(themeMode = state.themeMode) {
        if (state.showConsensusScreen) {
            SignalsScreen(
                analysis = state.analysis,
                timeframe = state.timeframe,
                onBack = viewModel::closeConsensusScreen,
                onOpenTimeframe = { showTimeframeSheet = true },
                modifier = modifier
                    .fillMaxSize()
                    .background(DvColors.BgCanvas)
                    .safeDrawingPadding(),
            )
        } else {
            Scaffold(
                modifier = modifier
                    .fillMaxSize()
                    .background(DvColors.BgCanvas)
                    .safeDrawingPadding(),
                containerColor = DvColors.BgCanvas,
                bottomBar = {
                    if (!hideBottomNav) {
                        DegenBottomNavBar(
                            activeTab = state.activeTab,
                            onSelectTab = viewModel::selectTab,
                        )
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (!state.isOnline) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DvColors.BgElevated)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Offline · Showing cached data",
                                color = DvColors.OrangeFast,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Text(
                                text = "Retry",
                                color = DvColors.TextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable {
                                        viewModel.retry()
                                        viewModel.refreshQuotes(silent = false)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
                    }
                    if (state.activeAlertBanner != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DvColors.OrangeFast)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = state.activeAlertBanner.orEmpty(),
                                color = Color(0xFF0F131A),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Text(
                                text = "Dismiss",
                                color = Color(0xFF0F131A),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable(onClick = viewModel::dismissAlertBanner)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        when (state.activeTab) {
                            AppTab.WATCHLIST -> {
                                WatchlistScreen(
                                    lists = state.lists,
                                    selectedListId = state.selectedListId,
                                    activeMarketKey = state.activeMarketKey,
                                    quotes = state.quotes,
                                    sparklines = state.sparklines,
                                    quotesRefreshing = state.quotesRefreshing,
                                    isStreaming = state.watchlistStreaming,
                                    sortMode = state.watchlistSort,
                                    onSelectList = viewModel::selectWatchlistCategory,
                                    onSortChange = viewModel::setWatchlistSort,
                                    onSelectMarket = { entry -> viewModel.selectMarket(entry.sourceSlug, entry.symbol) },
                                    onToggleFlag = viewModel::toggleEntryFlag,
                                    onMoveEntry = viewModel::moveEntryInList,
                                    onOpenPriceAlert = { entry, price ->
                                        alertDraft = AlertDraft(entry.sourceSlug, entry.symbol, price)
                                    },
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
                                val activeAlerts = remember(state.priceAlerts, state.activeMarketKey) {
                                    state.priceAlerts.filter { it.marketKey == state.activeMarketKey && !it.triggered }
                                }
                                ChartTabView(
                                    state = state,
                                    isLandscape = isLandscape,
                                    activeAlerts = activeAlerts,
                                    onOpenSearch = {
                                        searchMode = "primary"
                                        viewModel.openSearchSheet()
                                        showSearchSheet = true
                                    },
                                    onOpenSecondarySearch = {
                                        searchMode = "secondary"
                                        viewModel.openSearchSheet()
                                        showSearchSheet = true
                                    },
                                    onOpenTimeframe = {
                                        tfTarget = "primary"
                                        showTimeframeSheet = true
                                    },
                                    onOpenSecondaryTimeframe = {
                                        tfTarget = "secondary"
                                        showTimeframeSheet = true
                                    },
                                    onCloseSplitView = viewModel::toggleSplitView,
                                    onRetrySecondary = viewModel::retrySecondaryChart,
                                    onSelectSplitPane = viewModel::selectActiveSplitPane,
                                    onSyncedCrosshairTime = viewModel::setSyncedCrosshairTime,
                                    onOpenTools = {
                                        viewModel.selectActiveSplitPane(1)
                                        showToolsSheet = true
                                    },
                                    onOpenObjectTree = { showObjectTreeSheet = true },
                                    onOpenDrawingProperties = { editingDrawingId = it },
                                    onOpenIndicators = { showIndicatorsSheet = true },
                                    onOpenChartSettings = { showChartSettingsSheet = true },
                                    onOpenMarketStatus = { showMarketStatusSheet = true },
                                    onOpenConsensus = viewModel::openConsensusScreen,
                                    onUpdateSettings = viewModel::updateIndicatorSettings,
                                    onQuickHorizontalLine = viewModel::addQuickHorizontalLine,
                                    onLoadOlderHistory = viewModel::loadOlderHistory,
                                    onToggleFullscreen = viewModel::toggleFullscreen,
                                    hideChrome = state.isFullscreen,
                                    onQuickPriceAlert = { price ->
                                        alertDraft = AlertDraft(
                                            sourceSlug = state.analysis?.meta?.sourceSlug ?: state.sourceSlug,
                                            symbol = state.analysis?.meta?.symbol ?: state.symbol,
                                            currentPrice = price,
                                        )
                                    },
                                    onUpdatePriceAlert = viewModel::updatePriceAlertTarget,
                                    onClearCompare = viewModel::clearCompareMarket,
                                    onStepReplay = viewModel::stepReplay,
                                    onToggleReplayPlay = viewModel::toggleReplayPlay,
                                    onCycleReplaySpeed = viewModel::cycleReplaySpeed,
                                    onExitReplay = viewModel::exitReplay,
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
                            AppTab.EXPLORE -> {
                                ExploreScreen(
                                    query = state.searchQuery,
                                    activeFilter = state.searchFilter,
                                    hits = state.searchHits,
                                    loading = state.searchLoading,
                                    error = state.searchError,
                                    lists = state.lists,
                                    selectedListId = state.selectedListId,
                                    onAppear = viewModel::openSearchSheet,
                                    onQueryChange = viewModel::updateSearchQuery,
                                    onFilterChange = viewModel::updateSearchFilter,
                                    onRetry = viewModel::retrySearch,
                                    onOpenProfile = { viewModel.selectTab(AppTab.PROFILE) },
                                    onSelectHit = { hit -> viewModel.selectMarket(hit.sourceSlug, hit.fullSymbol) },
                                    onToggleHitInList = viewModel::toggleHitInList,
                                )
                            }
                            AppTab.PROFILE -> {
                                ProfileScreen(
                                    themeMode = state.themeMode,
                                    alerts = state.priceAlerts,
                                    alertHistory = state.alertHistory,
                                    notificationPrefs = state.notificationPrefs,
                                    hasNotificationPermission = hasNotifPermission,
                                    backupStatus = state.backupStatus,
                                    savedCmcKey = viewModel.getApiKey("cmc").first,
                                    savedTiingoKey = viewModel.getApiKey("tiingo").first,
                                    savedAlpacaKeys = viewModel.getApiKey("alpaca"),
                                    savedOandaKeys = viewModel.getApiKey("oanda"),
                                    onThemeModeChange = viewModel::setThemeMode,
                                    onNotificationPrefsChange = { next ->
                                        val turnedOnSomething = (!state.notificationPrefs.anySignalEnabled && next.anySignalEnabled) ||
                                            (!state.notificationPrefs.backgroundChecksEnabled && next.backgroundChecksEnabled)
                                        if (turnedOnSomething && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AlertNotifier.hasPermission(context)) {
                                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        viewModel.updateNotificationPrefs(next)
                                    },
                                    onRequestNotificationPermission = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    onRearmAlert = viewModel::rearmPriceAlert,
                                    onDeleteAlert = viewModel::deletePriceAlert,
                                    onClearAlertHistory = viewModel::clearAlertHistory,
                                    onOpenChartTarget = viewModel::openFromDeepLink,
                                    onExportBackup = { exportLauncher.launch("openchart-backup.json") },
                                    onImportBackup = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                                    onSaveApiKey = viewModel::saveApiKey,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSearchSheet) {
        val sheetTitle = when (searchMode) {
            "compare" -> "Compare Symbol"
            "secondary" -> "Second Chart Symbol"
            else -> "Search Markets"
        }
        SymbolSearchSheet(
            title = sheetTitle,
            query = state.searchQuery,
            activeFilter = state.searchFilter,
            hits = state.searchHits,
            loading = state.searchLoading,
            error = state.searchError,
            watchlist = activeWatchlistItems,
            onQueryChange = viewModel::updateSearchQuery,
            onFilterChange = viewModel::updateSearchFilter,
            onRetry = viewModel::retrySearch,
            onSelectHit = { hit ->
                when (searchMode) {
                    "compare" -> viewModel.setCompareMarket(hit.sourceSlug, hit.fullSymbol)
                    "secondary" -> viewModel.selectSecondaryMarket(hit.sourceSlug, hit.fullSymbol)
                    else -> viewModel.selectMarket(hit.sourceSlug, hit.fullSymbol)
                }
                searchMode = "primary"
                showSearchSheet = false
            },
            onToggleWatchlist = viewModel::toggleHitInCurrentWatchlist,
            onDismiss = {
                searchMode = "primary"
                showSearchSheet = false
            },
        )
    }

    if (showTimeframeSheet) {
        TimeframePickerSheet(
            currentTimeframe = if (tfTarget == "secondary") state.secondaryTimeframe else state.timeframe,
            onSelect = { tf ->
                if (tfTarget == "secondary") {
                    viewModel.selectSecondaryTimeframe(tf)
                } else {
                    viewModel.selectTimeframe(tf)
                }
                tfTarget = "primary"
            },
            onDismiss = {
                tfTarget = "primary"
                showTimeframeSheet = false
            },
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

    if (showIndicatorsSheet) {
        IndicatorsSheet(
            settings = state.settings,
            onSettingsChange = viewModel::updateIndicatorSettings,
            onApplyParams = viewModel::applyIndicatorParams,
            onOpenConsensus = viewModel::openConsensusScreen,
            onOpenPriceAlert = {
                alertDraft = AlertDraft(
                    sourceSlug = state.analysis?.meta?.sourceSlug ?: state.sourceSlug,
                    symbol = state.analysis?.meta?.symbol ?: state.symbol,
                    currentPrice = state.analysis?.candles?.lastOrNull()?.close,
                )
            },
            compareSymbol = state.compareSeries?.symbol,
            onOpenCompare = {
                searchMode = "compare"
                viewModel.openSearchSheet()
                showSearchSheet = true
            },
            onClearCompare = viewModel::clearCompareMarket,
            onDismiss = { showIndicatorsSheet = false },
        )
    }

    if (showChartSettingsSheet) {
        ChartSettingsSheet(
            settings = state.settings,
            magnetMode = state.drawingPrefs.magnetMode,
            onSettingsChange = viewModel::updateIndicatorSettings,
            onMagnetModeChange = viewModel::setMagnetMode,
            onOpenPriceAlert = {
                alertDraft = AlertDraft(
                    sourceSlug = state.analysis?.meta?.sourceSlug ?: state.sourceSlug,
                    symbol = state.analysis?.meta?.symbol ?: state.symbol,
                    currentPrice = state.analysis?.candles?.lastOrNull()?.close,
                )
            },
            onToggleFullscreen = viewModel::toggleFullscreen,
            isFullscreen = state.isFullscreen,
            splitViewEnabled = state.splitViewEnabled,
            onToggleSplitView = viewModel::toggleSplitView,
            onStartReplay = viewModel::startReplay,
            onShareSnapshot = {
                val act = context as? Activity
                val ana = state.analysis
                if (act != null && ana != null) {
                    val lastPrice = ana.candles.lastOrNull()?.close?.let { Formatters.formatPrice(it, ana.meta) }.orEmpty()
                    val isDark = DvColors.BgCanvas.red < 0.5f
                    coroutineScope.launch {
                        ChartSnapshotter.captureAndShare(
                            activity = act,
                            rootView = rootView,
                            symbol = ana.meta.symbol,
                            sourceName = ana.meta.sourceName,
                            timeframe = ana.meta.timeframe,
                            priceText = lastPrice,
                            isDark = isDark,
                        )
                    }
                }
            },
            onResetView = viewModel::triggerResetView,
            onDismiss = { showChartSettingsSheet = false },
        )
    }

    if (showMarketStatusSheet) {
        MarketStatusSheet(
            analysis = state.analysis,
            symbol = state.symbol,
            sourceSlug = state.sourceSlug,
            timeframe = state.timeframe,
            liveMode = state.liveMode,
            onDismiss = { showMarketStatusSheet = false },
        )
    }

    alertDraft?.let { draft ->
        PriceAlertSheet(
            symbol = draft.symbol,
            sourceSlug = draft.sourceSlug,
            currentPrice = draft.currentPrice,
            onCreate = { target, above ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AlertNotifier.hasPermission(context)) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                viewModel.addPriceAlert(draft.sourceSlug, draft.symbol, target, above)
            },
            onDismiss = { alertDraft = null },
        )
    }
}

@Composable
private fun ChartTabView(
    state: MainUiState,
    isLandscape: Boolean,
    activeAlerts: List<PriceAlert>,
    onOpenSearch: () -> Unit,
    onOpenSecondarySearch: () -> Unit,
    onOpenTimeframe: () -> Unit,
    onOpenSecondaryTimeframe: () -> Unit,
    onCloseSplitView: () -> Unit,
    onRetrySecondary: () -> Unit,
    onSelectSplitPane: (Int) -> Unit,
    onSyncedCrosshairTime: (Long?) -> Unit,
    onOpenTools: () -> Unit,
    onOpenObjectTree: () -> Unit,
    onOpenDrawingProperties: (String) -> Unit,
    onOpenIndicators: () -> Unit,
    onOpenChartSettings: () -> Unit,
    onOpenMarketStatus: () -> Unit,
    onOpenConsensus: () -> Unit,
    onUpdateSettings: (IndicatorSettings) -> Unit,
    onQuickHorizontalLine: (Double) -> Unit,
    onLoadOlderHistory: () -> Unit,
    onToggleFullscreen: () -> Unit,
    hideChrome: Boolean,
    onQuickPriceAlert: (Double) -> Unit,
    onUpdatePriceAlert: (String, Double) -> Unit,
    onClearCompare: () -> Unit,
    onStepReplay: (Int) -> Unit,
    onToggleReplayPlay: () -> Unit,
    onCycleReplaySpeed: () -> Unit,
    onExitReplay: () -> Unit,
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
    val rawAnalysis = state.analysis
    val analysis = remember(rawAnalysis, state.replayActive, state.replayEndIdx) {
        if (rawAnalysis == null || !state.replayActive || state.replayEndIdx !in rawAnalysis.candles.indices) {
            rawAnalysis
        } else {
            val end = state.replayEndIdx
            val slicedCandles = rawAnalysis.candles.subList(0, end + 1)
            val ind = rawAnalysis.indicators
            val obs = ind.orderBlocks
            rawAnalysis.copy(
                candles = slicedCandles,
                indicators = ind.copy(
                    ema20 = ind.ema20.take(end + 1),
                    ema50 = ind.ema50.take(end + 1),
                    ema200 = ind.ema200.take(end + 1),
                    supertrend = ind.supertrend.take(end + 1),
                    orderBlocks = obs.copy(
                        bullish = obs.bullish.filter { it.startIdx <= end }.map { if (it.endIdx > end) it.copy(endIdx = end, mitigated = false) else it },
                        bearish = obs.bearish.filter { it.startIdx <= end }.map { if (it.endIdx > end) it.copy(endIdx = end, mitigated = false) else it },
                    ),
                    rsiMulti = ind.rsiMulti.copy(
                        mean = ind.rsiMulti.mean.take(end + 1),
                        fast = ind.rsiMulti.fast.take(end + 1),
                        obBars = ind.rsiMulti.obBars.filter { it <= end }.toSet(),
                        osBars = ind.rsiMulti.osBars.filter { it <= end }.toSet(),
                        divergences = ind.rsiMulti.divergences.filter { it.toIdx <= end },
                    ),
                    patterns = ind.patterns.filter { p -> p.segments.all { it.toIdx <= end && it.fromIdx <= end } },
                    consensus = ind.consensus.copy(
                        signals = ind.consensus.signals.filter { it.index <= end },
                    ),
                ),
            )
        }
    }
    val candles = analysis?.candles.orEmpty()
    val lastCandle = candles.lastOrNull()
    val prevCandle = if (candles.size >= 2) candles[candles.size - 2] else lastCandle
    val selectedDrawing = state.selectedDrawingId?.let { sid -> state.drawings.firstOrNull { it.id == sid } }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Sleek Uncluttered TradingView-style Header (zero permanent consensus pill; dynamic dot ONLY when enabled!)
        val palette = state.settings.style.candlePalette
        val bullCol = Color(palette.upArgb)
        val bearCol = Color(palette.downArgb)

        if (!state.splitViewEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgSurface)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    TickerLogo(
                        sourceSlug = analysis?.meta?.sourceSlug ?: state.sourceSlug,
                        symbol = analysis?.meta?.symbol ?: state.symbol,
                        size = 28.dp,
                        modifier = Modifier.clickable(onClick = onOpenSearch),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable(onClick = onOpenSearch),
                    ) {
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
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // Tappable live market status dot (opens Market Status sheet like TradingView)
                    val liveColor = when (state.liveMode) {
                        "streaming" -> DvColors.Bull
                        "polling" -> DvColors.OrangeFast
                        else -> DvColors.TextMuted
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onOpenMarketStatus)
                            .padding(6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(liveColor),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (lastCandle != null && prevCandle != null) {
                        val up = lastCandle.close >= prevCandle.close
                        val col = if (up) bullCol else bearCol
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatPrice(lastCandle.close, analysis?.meta),
                                color = col,
                                fontSize = 14.sp,
                                fontFamily = OpenChartMono,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = Formatters.formatChangePct(prevCandle.close, lastCandle.close),
                                color = col,
                                fontSize = 10.5.sp,
                                fontFamily = OpenChartMono,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    // Dynamic Consensus color dot — ONLY rendered when user enables Consensus indicator!
                    if (state.settings.showConsensusSignals) {
                        val cons = analysis?.indicators?.consensus
                        val dotCol = when {
                            cons?.verdict?.contains("BUY") == true -> bullCol
                            cons?.verdict?.contains("SELL") == true -> bearCol
                            else -> DvColors.TextMuted
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(dotCol.copy(alpha = 0.20f))
                                .border(1.dp, dotCol.copy(alpha = 0.6f), CircleShape)
                                .clickable(onClick = onOpenConsensus),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotCol),
                            )
                        }
                    }
                    if (hideChrome) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onToggleFullscreen)
                                .padding(5.dp),
                        ) {
                            FullscreenIcon(isFullscreen = true, color = DvColors.TextPrimary, size = 17.dp)
                        }
                    }
                }
            }

            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
        }

        if (state.loading && analysis != null) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = DvColors.TextSecondary,
                trackColor = DvColors.BgSurface,
            )
        } else if (state.error != null && analysis != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgElevated)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Showing cached data · ${state.error}",
                    color = DvColors.OrangeFast,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                    text = "Retry",
                    color = DvColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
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

        // 2. Full-Height Chart Area (Single or Symmetric Synced 2-Pane Split View)
        val primaryPane: @Composable (Modifier) -> Unit = { paneMod ->
            Column(modifier = paneMod.background(DvColors.BgCanvas)) {
                if (state.splitViewEnabled) {
                    val liveColor = when (state.liveMode) {
                        "streaming" -> DvColors.Bull
                        "polling" -> DvColors.OrangeFast
                        else -> DvColors.TextMuted
                    }
                    val cons = analysis?.indicators?.consensus
                    val consDotColor = if (state.settings.showConsensusSignals) {
                        when {
                            cons?.verdict?.contains("BUY") == true -> bullCol
                            cons?.verdict?.contains("SELL") == true -> bearCol
                            else -> DvColors.TextMuted
                        }
                    } else null
                    SplitPaneHeader(
                        sourceSlug = analysis?.meta?.sourceSlug ?: state.sourceSlug,
                        symbol = analysis?.meta?.symbol ?: state.symbol,
                        timeframe = state.timeframe,
                        priceText = lastCandle?.let { Formatters.formatPrice(it.close, analysis?.meta) },
                        changePctText = if (lastCandle != null && prevCandle != null) Formatters.formatChangePct(prevCandle.close, lastCandle.close) else null,
                        isUp = lastCandle != null && prevCandle != null && lastCandle.close >= prevCandle.close,
                        bullCol = bullCol,
                        bearCol = bearCol,
                        isFocused = state.activeSplitPane == 1,
                        liveStatusColor = liveColor,
                        onStatusClick = onOpenMarketStatus,
                        consensusDotColor = consDotColor,
                        onConsensusClick = onOpenConsensus,
                        showClose = false,
                        onHeaderTap = { onSelectSplitPane(1) },
                        onSymbolClick = {
                            onSelectSplitPane(1)
                            onOpenSearch()
                        },
                        onTimeframeClick = {
                            onSelectSplitPane(1)
                            onOpenTimeframe()
                        },
                        onCloseClick = {},
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        analysis != null -> {
                            ChartCanvas(
                                analysis = analysis,
                                settings = state.settings,
                                drawings = state.drawings,
                                alerts = activeAlerts,
                                selectedDrawingId = state.selectedDrawingId,
                                activeTool = state.activeTool,
                                activeDrawColor = state.activeDrawColor,
                                drawingPrefs = state.drawingPrefs,
                                pendingPoints = state.pendingPoints,
                                crosshairLocked = state.crosshairLocked,
                                zoomInCount = state.zoomInCount,
                                zoomOutCount = state.zoomOutCount,
                                resetViewCount = state.resetViewCount,
                                loadingOlder = state.olderBarsLoading,
                                hasMoreHistory = state.hasMoreHistory,
                                onSelectDrawing = onSelectDrawing,
                                onEraseDrawing = onEraseDrawing,
                                onCommitNewDrawing = onCommitNewDrawing,
                                onUpdatePendingPoints = onUpdatePendingPoints,
                                onUpdateDrawingLive = onUpdateDrawingLive,
                                onToggleLegendCollapse = onToggleLegendCollapse,
                                onCrosshairToggle = onCrosshairToggle,
                                onOpenConsensus = onOpenConsensus,
                                onUpdateSettings = onUpdateSettings,
                                onQuickHorizontalLine = onQuickHorizontalLine,
                                onQuickPriceAlert = onQuickPriceAlert,
                                onUpdatePriceAlert = onUpdatePriceAlert,
                                onLoadOlderHistory = onLoadOlderHistory,
                                compareSeries = state.compareSeries,
                                onClearCompare = onClearCompare,
                                externalCrosshairTimeMs = if (state.splitViewEnabled) state.syncedCrosshairTimeMs else null,
                                onCrosshairTimeChanged = onSyncedCrosshairTime,
                                onPaneFocused = { if (state.splitViewEnabled) onSelectSplitPane(1) },
                                compact = state.splitViewEnabled,
                                modifier = Modifier.fillMaxSize(),
                            )
                        if (state.replayActive && rawAnalysis != null) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 34.dp)
                                    .shadow(6.dp, RoundedCornerShape(9.dp))
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(DvColors.BgSurface.copy(alpha = 0.96f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Replay ${state.replayEndIdx + 1}/${rawAnalysis.candles.size}",
                                    color = DvColors.TextSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = OpenChartMono,
                                )
                                Text(
                                    text = "‹",
                                    color = DvColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(RoundedCornerShape(5.dp)).clickable { onStepReplay(-1) }.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                                Text(
                                    text = if (state.replayPlaying) "Pause" else "Play",
                                    color = DvColors.BgCanvas,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(DvColors.TextPrimary)
                                        .clickable(onClick = onToggleReplayPlay)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                                Text(
                                    text = "›",
                                    color = DvColors.TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clip(RoundedCornerShape(5.dp)).clickable { onStepReplay(1) }.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                                val speedLbl = when (state.replaySpeedMs) {
                                    350L -> "2×"
                                    160L -> "4×"
                                    else -> "1×"
                                }
                                Text(
                                    text = speedLbl,
                                    color = DvColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    fontFamily = OpenChartMono,
                                    modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(DvColors.BgElevated).clickable(onClick = onCycleReplaySpeed).padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                                Text(
                                    text = "Exit",
                                    color = DvColors.Bear,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clip(RoundedCornerShape(5.dp)).clickable(onClick = onExitReplay).padding(horizontal = 5.dp, vertical = 3.dp),
                                )
                            }
                        }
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
            }
        }

        val secondaryPane: @Composable (Modifier) -> Unit = { paneMod ->
            val secAnalysis = state.secondaryAnalysis
            val secLast = secAnalysis?.candles?.lastOrNull()
            val secPrev = if (secAnalysis != null && secAnalysis.candles.size >= 2) {
                secAnalysis.candles[secAnalysis.candles.size - 2]
            } else secLast
            val secConsDotColor = if (state.settings.showConsensusSignals) {
                val secCons = secAnalysis?.indicators?.consensus
                when {
                    secCons?.verdict?.contains("BUY") == true -> bullCol
                    secCons?.verdict?.contains("SELL") == true -> bearCol
                    else -> DvColors.TextMuted
                }
            } else null

            Column(modifier = paneMod.background(DvColors.BgCanvas)) {
                SplitPaneHeader(
                    sourceSlug = secAnalysis?.meta?.sourceSlug ?: state.secondarySourceSlug,
                    symbol = secAnalysis?.meta?.symbol ?: state.secondarySymbol,
                    timeframe = state.secondaryTimeframe,
                    priceText = secLast?.let { Formatters.formatPrice(it.close, secAnalysis.meta) },
                    changePctText = if (secLast != null && secPrev != null) Formatters.formatChangePct(secPrev.close, secLast.close) else null,
                    isUp = secLast != null && secPrev != null && secLast.close >= secPrev.close,
                    bullCol = bullCol,
                    bearCol = bearCol,
                    isFocused = state.activeSplitPane == 2,
                    liveStatusColor = null,
                    onStatusClick = {},
                    consensusDotColor = secConsDotColor,
                    onConsensusClick = onOpenConsensus,
                    showClose = true,
                    onHeaderTap = { onSelectSplitPane(2) },
                    onSymbolClick = {
                        onSelectSplitPane(2)
                        onOpenSecondarySearch()
                    },
                    onTimeframeClick = {
                        onSelectSplitPane(2)
                        onOpenSecondaryTimeframe()
                    },
                    onCloseClick = onCloseSplitView,
                )
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        secAnalysis != null -> {
                            ChartCanvas(
                                analysis = secAnalysis,
                                settings = state.settings,
                                drawings = state.secondaryDrawings,
                                alerts = emptyList(),
                                crosshairLocked = false,
                                resetViewCount = state.secondaryResetCount,
                                onToggleLegendCollapse = onToggleLegendCollapse,
                                onCrosshairToggle = onCrosshairToggle,
                                onOpenConsensus = onOpenConsensus,
                                onUpdateSettings = onUpdateSettings,
                                externalCrosshairTimeMs = state.syncedCrosshairTimeMs,
                                onCrosshairTimeChanged = onSyncedCrosshairTime,
                                onPaneFocused = { onSelectSplitPane(2) },
                                compact = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (state.secondaryLoading) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(2.dp).align(Alignment.TopCenter),
                                    color = DvColors.TextSecondary,
                                    trackColor = DvColors.BgSurface,
                                )
                            }
                        }
                        state.secondaryLoading -> {
                            CircularProgressIndicator(
                                color = DvColors.TextSecondary,
                                modifier = Modifier.align(Alignment.Center).size(26.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center).padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = state.secondaryError ?: "${state.secondarySymbol} unavailable",
                                    color = DvColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                )
                                Text(
                                    text = "Retry",
                                    color = DvColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(DvColors.BgElevated)
                                        .clickable(onClick = onRetrySecondary)
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.splitViewEnabled) {
            if (isLandscape) {
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    primaryPane(Modifier.weight(1f).fillMaxHeight())
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(DvColors.Hairline))
                    secondaryPane(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    primaryPane(Modifier.fillMaxWidth().weight(1f))
                    HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
                    secondaryPane(Modifier.fillMaxWidth().weight(1f))
                }
            }
        } else {
            primaryPane(Modifier.fillMaxWidth().weight(1f))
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
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.splitViewEnabled) {
                        val focusedTf = if (state.activeSplitPane == 2) state.secondaryTimeframe else state.timeframe
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(DvColors.BgElevated)
                                .clickable {
                                    if (state.activeSplitPane == 2) onOpenSecondaryTimeframe() else onOpenTimeframe()
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "P${state.activeSplitPane}",
                                color = DvColors.TextSecondary,
                                fontSize = 10.5.sp,
                                fontFamily = OpenChartMono,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = focusedTf,
                                color = DvColors.TextPrimary,
                                fontSize = 12.sp,
                                fontFamily = OpenChartMono,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else {
                        Text(
                            text = state.symbol,
                            color = DvColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onOpenSearch)
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                        )
                        Text(
                            text = state.timeframe,
                            color = DvColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onOpenTimeframe)
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenTools)
                            .padding(6.dp),
                    ) {
                        PencilToolIcon(color = DvColors.TextPrimary, size = 18.dp)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenIndicators)
                            .padding(6.dp),
                    ) {
                        IndicatorsIcon(color = DvColors.TextPrimary, size = 19.dp)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenChartSettings)
                            .padding(6.dp),
                    ) {
                        MoreHorizIcon(color = DvColors.TextPrimary, size = 18.dp)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = state.canUndoDrawing, onClick = onUndoDrawing)
                            .padding(5.dp),
                    ) {
                        UndoIcon(
                            color = if (state.canUndoDrawing) DvColors.TextPrimary else DvColors.TextMuted,
                            size = 17.dp,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = state.canRedoDrawing, onClick = onRedoDrawing)
                            .padding(5.dp),
                    ) {
                        RedoIcon(
                            color = if (state.canRedoDrawing) DvColors.TextPrimary else DvColors.TextMuted,
                            size = 17.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitPaneHeader(
    sourceSlug: String,
    symbol: String,
    timeframe: String,
    priceText: String?,
    changePctText: String?,
    isUp: Boolean,
    bullCol: Color,
    bearCol: Color,
    isFocused: Boolean,
    liveStatusColor: Color?,
    onStatusClick: () -> Unit,
    consensusDotColor: Color?,
    onConsensusClick: () -> Unit,
    showClose: Boolean,
    onHeaderTap: () -> Unit,
    onSymbolClick: () -> Unit,
    onTimeframeClick: () -> Unit,
    onCloseClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().background(DvColors.BgSurface)) {
        // Subtle top hairline indicates which pane currently holds focus (flat monochrome, zero blue)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isFocused) 1.5.dp else 1.dp)
                .background(if (isFocused) DvColors.TextPrimary.copy(alpha = 0.72f) else DvColors.Hairline),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clickable(onClick = onHeaderTap)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                TickerLogo(
                    sourceSlug = sourceSlug,
                    symbol = symbol,
                    size = 16.dp,
                    modifier = Modifier.clickable(onClick = onSymbolClick),
                )
                Text(
                    text = symbol,
                    color = if (isFocused) DvColors.TextPrimary else DvColors.TextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onSymbolClick)
                        .padding(horizontal = 2.dp, vertical = 1.dp),
                )
                Text(
                    text = timeframe,
                    color = DvColors.TextPrimary,
                    fontSize = 10.sp,
                    fontFamily = OpenChartMono,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(DvColors.BgElevated)
                        .clickable(onClick = onTimeframeClick)
                        .padding(horizontal = 5.dp, vertical = 1.5.dp),
                )
                if (liveStatusColor != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onStatusClick)
                            .padding(3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(liveStatusColor),
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (priceText != null) {
                    val priceCol = if (isUp) bullCol else bearCol
                    Text(
                        text = priceText,
                        color = priceCol,
                        fontSize = 11.sp,
                        fontFamily = OpenChartMono,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    if (changePctText != null) {
                        Text(
                            text = changePctText,
                            color = priceCol,
                            fontSize = 9.5.sp,
                            fontFamily = OpenChartMono,
                            maxLines = 1,
                        )
                    }
                }
                if (consensusDotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(consensusDotColor.copy(alpha = 0.22f))
                            .border(1.dp, consensusDotColor.copy(alpha = 0.6f), CircleShape)
                            .clickable(onClick = onConsensusClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(consensusDotColor),
                        )
                    }
                }
                if (showClose) {
                    Text(
                        text = "×",
                        color = DvColors.TextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onCloseClick)
                            .padding(horizontal = 4.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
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
                        AppTab.EXPLORE -> ExploreNavIcon(color = tint, size = 20.dp)
                        AppTab.PROFILE -> ProfileNavIcon(color = tint, size = 20.dp)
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
