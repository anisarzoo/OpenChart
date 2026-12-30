package app.openchart.android.ui.main

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.openchart.android.data.ActivePineScript
import app.openchart.android.data.AlertCheckWorker
import app.openchart.android.data.AlertHistoryEntry
import app.openchart.android.data.AlertNotifier
import app.openchart.android.data.AppTab
import app.openchart.android.data.AppThemeMode
import app.openchart.android.data.BackupCodec
import app.openchart.android.data.BundledPineScript
import app.openchart.android.data.ChartAnalysis
import app.openchart.android.data.ChartDrawing
import app.openchart.android.data.ChartOpenTarget
import app.openchart.android.data.ChartPoint
import app.openchart.android.data.CompareSeries
import app.openchart.android.data.DrawToolType
import app.openchart.android.data.DrawingPreferences
import app.openchart.android.data.DrawingStylePreset
import app.openchart.android.data.IndicatorParams
import app.openchart.android.data.IndicatorSettings
import app.openchart.android.data.MagnetMode
import app.openchart.android.data.MarketDiskCache
import app.openchart.android.data.NetworkMonitor
import app.openchart.android.data.NotificationPrefs
import app.openchart.android.data.OpenChartBackup
import app.openchart.android.data.PineRunOutput
import app.openchart.android.data.PineValidationResult
import app.openchart.android.data.PriceAlert
import app.openchart.android.data.PriceAlertEvaluator
import app.openchart.android.data.RustBridge
import app.openchart.android.data.SearchHit
import app.openchart.android.data.SignalAlertType
import app.openchart.android.data.SignalNotificationEvaluator
import app.openchart.android.data.TabBackStack
import app.openchart.android.data.TimeframeParser
import app.openchart.android.data.UserPineScript
import app.openchart.android.data.WatchlistEntry
import app.openchart.android.data.WatchlistList
import app.openchart.android.data.WatchlistQuote
import app.openchart.android.data.WatchlistSort
import app.openchart.android.data.WatchlistStore
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.sheets.DRAW_COLOR_PALETTE
import app.openchart.android.widget.OpenChartWatchlistWidget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

@Immutable
data class MainUiState(
    val activeTab: AppTab = AppTab.CHART,
    val tabBackStack: List<AppTab> = emptyList(),
    val showConsensusScreen: Boolean = false,
    val sourceSlug: String = "BINANCE",
    val symbol: String = "DOTUSDT.P",
    val timeframe: String = "4h",
    val customTimeframes: List<String> = emptyList(),
    val analysis: ChartAnalysis? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val liveMode: String = "connecting",
    val liveStatus: String = "connecting",
    val lists: List<WatchlistList> = WatchlistStore.DEFAULT_LISTS,
    val selectedListId: String = WatchlistStore.DEFAULT_LISTS.first().id,
    val quotes: Map<String, WatchlistQuote> = emptyMap(),
    val quotesRefreshing: Boolean = false,
    val settings: IndicatorSettings = IndicatorSettings(),
    val crosshairLocked: Boolean = false,
    val activeTool: DrawToolType = DrawToolType.NONE,
    val activeDrawColor: Long = DRAW_COLOR_PALETTE.first(),
    val drawingPrefs: DrawingPreferences = DrawingPreferences(),
    val pendingPoints: List<ChartPoint> = emptyList(),
    val selectedDrawingId: String? = null,
    val drawings: List<ChartDrawing> = emptyList(),
    val canUndoDrawing: Boolean = false,
    val canRedoDrawing: Boolean = false,
    val zoomInCount: Int = 0,
    val zoomOutCount: Int = 0,
    val resetViewCount: Int = 0,
    val searchQuery: String = "",
    val searchFilter: String = "ALL",
    val searchHits: List<SearchHit> = emptyList(),
    val searchLoading: Boolean = false,
    val searchError: String? = null,
    val recentSearches: List<String> = emptyList(),
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val watchlistSort: WatchlistSort = WatchlistSort.CUSTOM,
    val sparklines: Map<String, List<Double>> = emptyMap(),
    val olderBarsLoading: Boolean = false,
    val hasMoreHistory: Boolean = true,
    val isFullscreen: Boolean = false,
    val toolStyleDefaults: Map<DrawToolType, DrawingStylePreset> = emptyMap(),
    val priceAlerts: List<PriceAlert> = emptyList(),
    val notificationPrefs: NotificationPrefs = NotificationPrefs(),
    val alertHistory: List<AlertHistoryEntry> = emptyList(),
    val activeAlertBanner: String? = null,
    val backupStatus: String? = null,
    val isOnline: Boolean = true,
    val compareSeries: CompareSeries? = null,
    val compareLoading: Boolean = false,
    val replayActive: Boolean = false,
    val replayEndIdx: Int = -1,
    val replayPlaying: Boolean = false,
    val replaySpeedMs: Long = 700L,
    val watchlistStreaming: Boolean = false,
    val splitViewEnabled: Boolean = false,
    val secondarySourceSlug: String = "BINANCE",
    val secondarySymbol: String = "ETHUSDT.P",
    val secondaryTimeframe: String = "1D",
    val secondaryAnalysis: ChartAnalysis? = null,
    val secondaryLoading: Boolean = false,
    val secondaryError: String? = null,
    val secondaryDrawings: List<ChartDrawing> = emptyList(),
    val secondaryResetCount: Int = 0,
    val activeSplitPane: Int = 1,
    val syncedCrosshairTimeMs: Long? = null,
    val bundledPineScripts: List<BundledPineScript> = emptyList(),
    val userPineScripts: List<UserPineScript> = emptyList(),
    val activePineScripts: List<ActivePineScript> = emptyList(),
    val pineOutputs: Map<String, PineRunOutput> = emptyMap(),
) {
    val activeMarketKey: String get() = "$sourceSlug:${symbol.uppercase()}"
    val canNavigateBack: Boolean
        get() = showConsensusScreen ||
            replayActive ||
            isFullscreen ||
            (activeTab == AppTab.CHART && (activeTool != DrawToolType.NONE || selectedDrawingId != null || crosshairLocked || splitViewEnabled)) ||
            tabBackStack.isNotEmpty() ||
            activeTab != AppTab.CHART
}

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {
    private val store = WatchlistStore(application)
    private val diskCache = MarketDiskCache(application)
    private val networkMonitor = NetworkMonitor(application)
    private val _uiState = MutableStateFlow(MainUiState(isOnline = networkMonitor.isOnline.value))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val drawingUndoStack = ArrayDeque<List<ChartDrawing>>()
    private val drawingRedoStack = ArrayDeque<List<ChartDrawing>>()
    private var preDragDrawingsSnapshot: List<ChartDrawing>? = null

    private var chartJob: Job? = null
    private var livePollJob: Job? = null
    private var searchJob: Job? = null
    private var quotesJob: Job? = null
    private var olderJob: Job? = null
    private var sparklinesJob: Job? = null
    private var compareJob: Job? = null
    private var replayJob: Job? = null
    private var watchlistStreamJob: Job? = null
    private var watchlistQuoteLoopJob: Job? = null
    private var secondaryChartJob: Job? = null
    private var secondaryLiveJob: Job? = null
    private var pineRunJob: Job? = null
    private var chartLoadSeq: Long = 0L
    private var secondaryLoadSeq: Long = 0L
    private var searchSeq: Long = 0L
    private var lastWidgetRefreshMs: Long = 0L

    init {
        val (savedSource, savedSymbol, savedTf) = store.loadActiveSelection()
        val lists = store.loadLists()
        val selectedListId = store.loadSelectedListId().let { savedId ->
            if (savedId == "FLAGGED" || lists.any { it.id == savedId }) savedId else lists.first().id
        }
        val settings = store.loadIndicatorSettings()
        val drawingPrefs = store.loadDrawingPrefs()
        val themeMode = store.loadThemeMode()
        val watchlistSort = store.loadWatchlistSort()
        val priceAlerts = store.loadPriceAlerts()
        val notificationPrefs = store.loadNotificationPrefs()
        val alertHistory = store.loadAlertHistory()
        val toolStyles = store.loadToolStyles()
        val customTimeframes = store.loadCustomTimeframes()
        val recentSearches = store.loadRecentSearches()
        val userPineScripts = store.loadUserPineScripts()
        val activePineScripts = store.loadActivePineScripts()
        val initialKey = "$savedSource:${savedSymbol.uppercase()}"
        val initialDrawings = store.loadDrawings(initialKey)
        val cachedQuotes = diskCache.loadQuotes()
        val cachedSparks = diskCache.loadSparklines()
        val cachedChart = diskCache.loadChart(savedSource, savedSymbol, savedTf)
        if (notificationPrefs.backgroundChecksEnabled) {
            AlertCheckWorker.schedule(application, true)
        }

        _uiState.update {
            it.copy(
                sourceSlug = savedSource,
                symbol = savedSymbol,
                timeframe = savedTf,
                customTimeframes = customTimeframes,
                recentSearches = recentSearches,
                userPineScripts = userPineScripts,
                activePineScripts = activePineScripts,
                analysis = cachedChart,
                loading = cachedChart == null,
                lists = lists,
                selectedListId = selectedListId,
                quotes = cachedQuotes,
                sparklines = cachedSparks,
                settings = settings,
                drawingPrefs = drawingPrefs,
                themeMode = themeMode,
                watchlistSort = watchlistSort,
                priceAlerts = priceAlerts,
                notificationPrefs = notificationPrefs,
                alertHistory = alertHistory,
                toolStyleDefaults = toolStyles,
                drawings = initialDrawings,
            )
        }

        viewModelScope.launch {
            var wasOnline = networkMonitor.isOnline.value
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOnline = online) }
                if (online && !wasOnline) {
                    val st = _uiState.value
                    if (st.analysis == null || st.error != null) {
                        loadChart(st.sourceSlug, st.symbol, st.timeframe)
                    }
                    refreshQuotes(silent = st.quotes.isNotEmpty())
                }
                wasOnline = online
            }
        }

        viewModelScope.launch {
            RustBridge.initEngine()
            for (provider in listOf("cmc", "tiingo", "alpaca", "oanda")) {
                val (a, b) = store.loadApiKey(provider)
                if (a.isNotBlank()) {
                    RustBridge.setApiKey(provider, a, b)
                }
            }
            loadChart(savedSource, savedSymbol, savedTf)
            RustBridge.listBundledScripts().onSuccess { list ->
                _uiState.update { it.copy(bundledPineScripts = list) }
            }
            refreshQuotes()
            startLivePolling()
            startWatchlistQuoteLoop()
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { st ->
            val (nextTab, nextStack) = TabBackStack.pushTab(st.activeTab, st.tabBackStack, tab)
            st.copy(
                activeTab = nextTab,
                tabBackStack = nextStack,
                showConsensusScreen = false,
            )
        }
        if (tab == AppTab.WATCHLIST) {
            refreshQuotes(silent = _uiState.value.quotes.isNotEmpty())
            startWatchlistLiveStream()
        } else {
            stopWatchlistLiveStream()
            if (tab == AppTab.EXPLORE) {
                openSearchSheet()
            }
        }
    }

    fun openConsensusScreen() {
        _uiState.update { it.copy(showConsensusScreen = true) }
    }

    fun closeConsensusScreen() {
        _uiState.update { it.copy(showConsensusScreen = false) }
    }

    fun handleBackPress(): Boolean {
        val st = _uiState.value
        if (st.showConsensusScreen) {
            _uiState.update { it.copy(showConsensusScreen = false) }
            return true
        }
        if (st.replayActive) {
            exitReplay()
            return true
        }
        if (st.isFullscreen) {
            _uiState.update { it.copy(isFullscreen = false) }
            return true
        }
        if (st.activeTab == AppTab.CHART) {
            if (st.activeTool != DrawToolType.NONE) {
                _uiState.update { it.copy(activeTool = DrawToolType.NONE, pendingPoints = emptyList()) }
                return true
            }
            if (st.selectedDrawingId != null) {
                _uiState.update { it.copy(selectedDrawingId = null) }
                return true
            }
            if (st.crosshairLocked) {
                _uiState.update { it.copy(crosshairLocked = false, syncedCrosshairTimeMs = null) }
                return true
            }
            if (st.splitViewEnabled) {
                toggleSplitView()
                return true
            }
        }
        val popped = TabBackStack.popBack(st.activeTab, st.tabBackStack) ?: return false
        _uiState.update { it.copy(activeTab = popped.first, tabBackStack = popped.second) }
        if (popped.first == AppTab.WATCHLIST) {
            refreshQuotes(silent = _uiState.value.quotes.isNotEmpty())
            startWatchlistLiveStream()
        } else {
            stopWatchlistLiveStream()
        }
        return true
    }

    fun selectMarket(sourceSlug: String, symbol: String, switchToChart: Boolean = true) {
        val tf = _uiState.value.timeframe
        if (switchToChart) {
            stopWatchlistLiveStream()
            _uiState.update { st ->
                val (nextTab, nextStack) = TabBackStack.navigateToMarket(st.activeTab, st.tabBackStack)
                st.copy(
                    activeTab = nextTab,
                    tabBackStack = nextStack,
                    showConsensusScreen = false,
                )
            }
        }
        loadChart(sourceSlug, symbol, tf)
    }

    fun selectTimeframe(timeframe: String) {
        val current = _uiState.value
        if (current.timeframe == timeframe && current.analysis != null) return
        loadChart(current.sourceSlug, current.symbol, timeframe)
    }

    fun addCustomTimeframe(timeframe: String) {
        val canonical = TimeframeParser.parse(timeframe).getOrNull() ?: return
        if (canonical in TimeframeParser.PRESET_TIMEFRAMES) return
        val current = _uiState.value.customTimeframes
        if (canonical in current) return
        val next = (current + canonical).takeLast(12)
        store.saveCustomTimeframes(next)
        _uiState.update { it.copy(customTimeframes = next) }
    }

    fun removeCustomTimeframe(timeframe: String) {
        val next = _uiState.value.customTimeframes.filterNot { it == timeframe }
        store.saveCustomTimeframes(next)
        _uiState.update { it.copy(customTimeframes = next) }
    }

    fun retry() {
        val s = _uiState.value
        loadChart(s.sourceSlug, s.symbol, s.timeframe)
    }

    fun toggleCrosshair() {
        _uiState.update {
            it.copy(
                crosshairLocked = !it.crosshairLocked,
                activeTool = DrawToolType.NONE,
                pendingPoints = emptyList(),
                selectedDrawingId = null,
            )
        }
    }

    fun toggleLegendCollapse() {
        val next = _uiState.value.settings.let { it.copy(collapseChartLegend = !it.collapseChartLegend) }
        updateIndicatorSettings(next)
    }

    fun updateIndicatorSettings(settings: IndicatorSettings) {
        store.saveIndicatorSettings(settings)
        _uiState.update { it.copy(settings = settings) }
    }

    fun toggleSplitView() {
        val st = _uiState.value
        if (st.splitViewEnabled) {
            secondaryLoadSeq++
            secondaryChartJob?.cancel()
            secondaryLiveJob?.cancel()
            _uiState.update {
                it.copy(
                    splitViewEnabled = false,
                    activeSplitPane = 1,
                    secondaryLoading = false,
                    secondaryError = null,
                    syncedCrosshairTimeMs = null,
                )
            }
            return
        }
        val useDefaults = st.secondaryAnalysis == null
        val secSource = if (useDefaults) "BINANCE" else st.secondarySourceSlug
        val secSymbol = if (useDefaults) {
            if (st.symbol.uppercase().startsWith("BTC")) "ETHUSDT.P" else "BTCUSDT.P"
        } else st.secondarySymbol
        val secTf = if (useDefaults) {
            if (st.timeframe == "1D") "4h" else "1D"
        } else st.secondaryTimeframe
        _uiState.update {
            it.copy(
                splitViewEnabled = true,
                activeSplitPane = 1,
                secondarySourceSlug = secSource,
                secondarySymbol = secSymbol,
                secondaryTimeframe = secTf,
            )
        }
        loadSecondaryChart(secSource, secSymbol, secTf)
        startSecondaryLiveLoop()
    }

    fun selectActiveSplitPane(pane: Int) {
        val target = if (pane == 2) 2 else 1
        _uiState.update { if (it.activeSplitPane == target) it else it.copy(activeSplitPane = target) }
    }

    fun triggerSecondaryResetView() {
        _uiState.update { it.copy(secondaryResetCount = it.secondaryResetCount + 1) }
    }

    fun selectSecondaryMarket(sourceSlug: String, symbol: String) {
        val tf = _uiState.value.secondaryTimeframe
        loadSecondaryChart(sourceSlug, symbol, tf)
    }

    fun selectSecondaryTimeframe(timeframe: String) {
        val st = _uiState.value
        if (st.secondaryTimeframe == timeframe && st.secondaryAnalysis != null) return
        loadSecondaryChart(st.secondarySourceSlug, st.secondarySymbol, timeframe)
    }

    fun retrySecondaryChart() {
        val st = _uiState.value
        loadSecondaryChart(st.secondarySourceSlug, st.secondarySymbol, st.secondaryTimeframe)
    }

    fun setSyncedCrosshairTime(timeMs: Long?) {
        _uiState.update { if (it.syncedCrosshairTimeMs == timeMs) it else it.copy(syncedCrosshairTimeMs = timeMs) }
    }

    private fun startSecondaryLiveLoop() {
        secondaryLiveJob?.cancel()
        secondaryLiveJob = viewModelScope.launch {
            while (isActive) {
                delay(3_000L)
                val st = _uiState.value
                if (!st.splitViewEnabled) break
                if (st.activeTab != AppTab.CHART || st.secondaryLoading) continue
                val reqSrc = st.secondarySourceSlug
                val reqSym = st.secondarySymbol
                val reqTf = st.secondaryTimeframe
                val params = st.settings.params
                RustBridge.analyzeChartSnapshot(reqSrc, reqSym, reqTf, limit = 500, params = params)
                    .onSuccess { fresh ->
                        _uiState.update { cur ->
                            if (!cur.splitViewEnabled ||
                                cur.secondaryLoading ||
                                !cur.secondarySourceSlug.equals(reqSrc, ignoreCase = true) ||
                                !cur.secondarySymbol.equals(reqSym, ignoreCase = true) ||
                                cur.secondaryTimeframe != reqTf ||
                                cur.secondaryAnalysis == fresh
                            ) {
                                cur
                            } else {
                                cur.copy(secondaryAnalysis = fresh, secondaryError = null)
                            }
                        }
                    }
            }
        }
    }

    private fun loadSecondaryChart(sourceSlug: String, symbol: String, timeframe: String) {
        val reqSeq = ++secondaryLoadSeq
        secondaryChartJob?.cancel()
        val cached = diskCache.loadChart(sourceSlug, symbol, timeframe)
        val secDrawings = store.loadDrawings("$sourceSlug:${symbol.uppercase()}")
        _uiState.update {
            it.copy(
                secondarySourceSlug = sourceSlug,
                secondarySymbol = symbol,
                secondaryTimeframe = timeframe,
                secondaryDrawings = secDrawings,
                secondaryAnalysis = cached ?: it.secondaryAnalysis?.takeIf { a ->
                    a.meta.sourceSlug.equals(sourceSlug, ignoreCase = true) &&
                        a.meta.symbol.equals(symbol, ignoreCase = true) &&
                        a.meta.timeframe == timeframe
                },
                secondaryLoading = cached == null,
                secondaryError = null,
            )
        }
        secondaryChartJob = viewModelScope.launch {
            val params = _uiState.value.settings.params
            RustBridge.analyzeChartSnapshot(sourceSlug, symbol, timeframe, limit = 500, params = params)
                .onSuccess { analysis ->
                    if (reqSeq != secondaryLoadSeq || !isActive) return@onSuccess
                    diskCache.saveChart(analysis)
                    val resolvedDrawings = store.loadDrawings("${analysis.meta.sourceSlug}:${analysis.meta.symbol.uppercase()}")
                    _uiState.update {
                        if (!it.splitViewEnabled) {
                            it.copy(secondaryLoading = false, secondaryError = null)
                        } else {
                            it.copy(
                                secondarySourceSlug = analysis.meta.sourceSlug,
                                secondarySymbol = analysis.meta.symbol,
                                secondaryTimeframe = analysis.meta.timeframe,
                                secondaryAnalysis = analysis,
                                secondaryDrawings = resolvedDrawings,
                                secondaryLoading = false,
                                secondaryError = null,
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (reqSeq != secondaryLoadSeq || !isActive) return@onFailure
                    _uiState.update {
                        it.copy(
                            secondaryLoading = false,
                            secondaryError = err.message ?: "Unable to load secondary chart",
                        )
                    }
                }
        }
    }

    private fun maybeRefreshWidget(quotesToPersist: Map<String, WatchlistQuote>? = null) {
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastWidgetRefreshMs < 30_000L) return
        lastWidgetRefreshMs = nowMs
        if (quotesToPersist != null) {
            diskCache.saveQuotes(quotesToPersist)
        }
        viewModelScope.launch {
            OpenChartWatchlistWidget.refreshSafely(getApplication())
        }
    }

    fun applyIndicatorParams(params: IndicatorParams) {
        val next = _uiState.value.settings.copy(params = params)
        store.saveIndicatorSettings(next)
        _uiState.update { it.copy(settings = next) }
        val st = _uiState.value
        loadChart(st.sourceSlug, st.symbol, st.timeframe)
        if (st.splitViewEnabled) {
            loadSecondaryChart(st.secondarySourceSlug, st.secondarySymbol, st.secondaryTimeframe)
        }
    }

    fun toggleFullscreen() {
        _uiState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun loadOlderHistory() {
        val st = _uiState.value
        val analysis = st.analysis ?: return
        val earliestMs = analysis.candles.firstOrNull()?.openTime ?: return
        if (st.olderBarsLoading || !st.hasMoreHistory || olderJob?.isActive == true) return
        olderJob = viewModelScope.launch {
            _uiState.update { it.copy(olderBarsLoading = true) }
            RustBridge.loadOlderBars(
                sourceSlug = analysis.meta.sourceSlug,
                symbol = analysis.meta.symbol,
                timeframe = analysis.meta.timeframe,
                beforeMs = earliestMs,
                count = 250,
            ).onSuccess { res ->
                _uiState.update { cur ->
                    val prev = cur.analysis
                    if (prev != null &&
                        prev.meta.sourceSlug.equals(analysis.meta.sourceSlug, ignoreCase = true) &&
                        prev.meta.symbol.equals(analysis.meta.symbol, ignoreCase = true) &&
                        prev.meta.timeframe == analysis.meta.timeframe
                    ) {
                        cur.copy(
                            analysis = prev.copy(candles = res.candles, indicators = res.indicators),
                            olderBarsLoading = false,
                            hasMoreHistory = res.hasMore && res.addedCount > 0,
                        )
                    } else {
                        cur.copy(olderBarsLoading = false)
                    }
                }
            }.onFailure {
                _uiState.update { it.copy(olderBarsLoading = false, hasMoreHistory = false) }
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        store.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setWatchlistSort(sort: WatchlistSort) {
        store.saveWatchlistSort(sort)
        _uiState.update { it.copy(watchlistSort = sort) }
    }

    fun moveEntryInList(entry: WatchlistEntry, listId: String, delta: Int) {
        val updated = _uiState.value.lists.map { list ->
            if (list.id != listId) {
                list
            } else {
                val idx = list.items.indexOfFirst { it.key == entry.key }
                val target = idx + delta
                if (idx >= 0 && target in list.items.indices) {
                    val mutable = list.items.toMutableList()
                    val moved = mutable.removeAt(idx)
                    mutable.add(target, moved)
                    list.copy(items = mutable)
                } else list
            }
        }
        store.saveLists(updated)
        _uiState.update { it.copy(lists = updated) }
    }

    fun moveEntryToEdge(entry: WatchlistEntry, listId: String, toTop: Boolean) {
        val updated = _uiState.value.lists.map { list ->
            if (list.id != listId) {
                list
            } else {
                val idx = list.items.indexOfFirst { it.key == entry.key }
                if (idx >= 0) {
                    val mutable = list.items.toMutableList()
                    val moved = mutable.removeAt(idx)
                    if (toTop) mutable.add(0, moved) else mutable.add(moved)
                    list.copy(items = mutable)
                } else list
            }
        }
        store.saveLists(updated)
        _uiState.update { it.copy(lists = updated) }
    }

    fun reorderEntryInList(listId: String, fromKey: String, toKey: String) {
        if (fromKey == toKey) return
        var changed = false
        val updated = _uiState.value.lists.map { list ->
            if (list.id != listId) {
                list
            } else {
                val fromIdx = list.items.indexOfFirst { it.key == fromKey }
                val toIdx = list.items.indexOfFirst { it.key == toKey }
                if (fromIdx >= 0 && toIdx >= 0 && fromIdx != toIdx) {
                    val mutable = list.items.toMutableList()
                    val moved = mutable.removeAt(fromIdx)
                    mutable.add(toIdx, moved)
                    changed = true
                    list.copy(items = mutable)
                } else list
            }
        }
        if (changed) {
            store.saveLists(updated)
            _uiState.update { it.copy(lists = updated) }
        }
    }

    fun moveEntryToList(entry: WatchlistEntry, fromListId: String, targetListId: String) {
        if (fromListId == targetListId) return
        val updated = _uiState.value.lists.map { list ->
            when (list.id) {
                fromListId -> list.copy(items = list.items.filterNot { it.key == entry.key })
                targetListId -> if (list.items.none { it.key == entry.key }) {
                    list.copy(items = listOf(entry) + list.items)
                } else list
                else -> list
            }
        }
        store.saveLists(updated)
        _uiState.update { it.copy(lists = updated) }
        refreshQuotes()
    }

    fun addPriceAlert(sourceSlug: String, symbol: String, targetPrice: Double, above: Boolean) {
        if (!targetPrice.isFinite() || targetPrice <= 0.0) return
        val alert = PriceAlert(
            id = UUID.randomUUID().toString(),
            sourceSlug = sourceSlug,
            symbol = symbol.uppercase(),
            targetPrice = targetPrice,
            above = above,
            createdAtMs = System.currentTimeMillis(),
        )
        val next = listOf(alert) + _uiState.value.priceAlerts
        store.savePriceAlerts(next)
        _uiState.update { it.copy(priceAlerts = next) }
    }

    fun deletePriceAlert(id: String) {
        val next = _uiState.value.priceAlerts.filterNot { it.id == id }
        store.savePriceAlerts(next)
        _uiState.update { it.copy(priceAlerts = next) }
    }

    fun rearmPriceAlert(id: String) {
        val next = _uiState.value.priceAlerts.map { if (it.id == id) it.copy(triggered = false, triggeredAtMs = null) else it }
        store.savePriceAlerts(next)
        _uiState.update { it.copy(priceAlerts = next) }
    }

    fun updatePriceAlertTarget(id: String, newPrice: Double) {
        if (!newPrice.isFinite() || newPrice <= 0.0) return
        val st = _uiState.value
        val next = st.priceAlerts.map { alert ->
            if (alert.id != id) {
                alert
            } else {
                val refPrice = if (alert.marketKey == st.activeMarketKey) {
                    st.analysis?.candles?.lastOrNull()?.close
                } else {
                    st.quotes[alert.marketKey]?.price
                }
                val nextAbove = if (refPrice != null && refPrice.isFinite()) newPrice >= refPrice else alert.above
                alert.copy(
                    targetPrice = newPrice,
                    above = nextAbove,
                    triggered = false,
                    triggeredAtMs = null,
                )
            }
        }
        store.savePriceAlerts(next)
        _uiState.update { it.copy(priceAlerts = next) }
    }

    fun updateNotificationPrefs(prefs: NotificationPrefs) {
        store.saveNotificationPrefs(prefs)
        AlertCheckWorker.schedule(getApplication(), prefs.backgroundChecksEnabled)
        _uiState.update { it.copy(notificationPrefs = prefs) }
    }

    fun clearAlertHistory() {
        store.saveAlertHistory(emptyList())
        _uiState.update { it.copy(alertHistory = emptyList()) }
    }

    fun openFromDeepLink(target: ChartOpenTarget) {
        val tf = target.timeframe?.takeIf { it.isNotBlank() } ?: _uiState.value.timeframe
        stopWatchlistLiveStream()
        _uiState.update { st ->
            val (nextTab, nextStack) = TabBackStack.navigateToMarket(st.activeTab, st.tabBackStack)
            st.copy(
                activeTab = nextTab,
                tabBackStack = nextStack,
                showConsensusScreen = false,
            )
        }
        loadChart(target.sourceSlug, target.symbol, tf)
    }

    fun dismissAlertBanner() {
        _uiState.update { it.copy(activeAlertBanner = null) }
    }

    fun buildBackupJson(): String {
        val st = _uiState.value
        val backup = OpenChartBackup(
            lists = st.lists,
            settings = st.settings,
            drawingPrefs = st.drawingPrefs,
            drawingsByMarket = store.loadAllDrawings(),
            themeMode = st.themeMode,
            watchlistSort = st.watchlistSort,
            priceAlerts = st.priceAlerts,
            notificationPrefs = st.notificationPrefs,
            customTimeframes = st.customTimeframes,
        )
        return BackupCodec.encode(backup)
    }

    fun restoreBackupJson(rawJson: String) {
        BackupCodec.decode(rawJson).onSuccess { backup ->
            store.saveLists(backup.lists)
            store.saveIndicatorSettings(backup.settings)
            store.saveDrawingPrefs(backup.drawingPrefs)
            store.replaceAllDrawings(backup.drawingsByMarket)
            store.saveThemeMode(backup.themeMode)
            store.saveWatchlistSort(backup.watchlistSort)
            store.savePriceAlerts(backup.priceAlerts)
            store.saveNotificationPrefs(backup.notificationPrefs)
            store.saveCustomTimeframes(backup.customTimeframes)
            AlertCheckWorker.schedule(getApplication(), backup.notificationPrefs.backgroundChecksEnabled)

            val st = _uiState.value
            val nextListId = if (st.selectedListId == "FLAGGED" || backup.lists.any { it.id == st.selectedListId }) {
                st.selectedListId
            } else backup.lists.first().id
            val currentDrawings = backup.drawingsByMarket[st.activeMarketKey].orEmpty()
            drawingUndoStack.clear()
            drawingRedoStack.clear()
            _uiState.update {
                it.copy(
                    lists = backup.lists,
                    selectedListId = nextListId,
                    settings = backup.settings,
                    drawingPrefs = backup.drawingPrefs,
                    drawings = currentDrawings,
                    selectedDrawingId = null,
                    canUndoDrawing = false,
                    canRedoDrawing = false,
                    themeMode = backup.themeMode,
                    watchlistSort = backup.watchlistSort,
                    priceAlerts = backup.priceAlerts,
                    notificationPrefs = backup.notificationPrefs,
                    customTimeframes = backup.customTimeframes,
                    backupStatus = "Backup restored (${backup.lists.size} lists, ${backup.priceAlerts.size} alerts).",
                )
            }
            refreshQuotes()
        }.onFailure { err ->
            _uiState.update { it.copy(backupStatus = "Import failed: ${err.message ?: "Invalid file"}") }
        }
    }

    fun setBackupStatus(message: String) {
        _uiState.update { it.copy(backupStatus = message) }
    }

    private fun evaluateAlerts(pricesByKey: Map<String, Double>) {
        val st = _uiState.value
        val current = st.priceAlerts
        if (current.isEmpty() || pricesByKey.isEmpty()) return
        val nowMs = System.currentTimeMillis()
        val (updated, fired) = PriceAlertEvaluator.evaluate(current, pricesByKey, nowMs)
        if (fired.isNotEmpty()) {
            store.savePriceAlerts(updated)
            val app = getApplication<Application>()
            val newEntries = fired.map { alert ->
                val tf = if (alert.marketKey == st.activeMarketKey) st.timeframe else ""
                val dir = if (alert.above) "crossed above" else "crossed below"
                AlertHistoryEntry(
                    id = "price_${alert.id}_$nowMs",
                    type = SignalAlertType.PRICE,
                    sourceSlug = alert.sourceSlug,
                    symbol = alert.symbol,
                    timeframe = tf,
                    title = "${alert.symbol} Price Alert",
                    message = "${alert.symbol} (${alert.sourceSlug}) $dir ${Formatters.formatPrice(alert.targetPrice)}",
                    price = alert.targetPrice,
                    timestampMs = nowMs,
                ).also { entry -> AlertNotifier.notifyEvent(app, entry) }
            }
            val mergedHistory = (newEntries + st.alertHistory).take(100)
            store.saveAlertHistory(mergedHistory)
            val first = fired.first()
            val banner = if (fired.size == 1) {
                "Alert hit: ${first.symbol} ${if (first.above) "≥" else "≤"} ${Formatters.formatPrice(first.targetPrice)}"
            } else {
                "${fired.size} price alerts hit (incl. ${first.symbol})"
            }
            _uiState.update {
                it.copy(
                    priceAlerts = updated,
                    alertHistory = mergedHistory,
                    activeAlertBanner = banner,
                )
            }
        }
    }

    private fun evaluateChartSignals(analysis: ChartAnalysis) {
        val st = _uiState.value
        val prefs = st.notificationPrefs
        if (!prefs.anySignalEnabled) return
        val marketKey = "${analysis.meta.sourceSlug}:${analysis.meta.symbol.uppercase()}"
        val isFlagged = st.lists.any { list -> list.items.any { it.key == marketKey && it.flagged } }
        val dedup = store.loadSignalDedup()
        val nowMs = System.currentTimeMillis()
        val result = SignalNotificationEvaluator.evaluate(
            analysis = analysis,
            prefs = prefs,
            isFlagged = isFlagged,
            dedupState = dedup,
            nowMs = nowMs,
        )
        if (result.updatedDedup != dedup) {
            store.saveSignalDedup(result.updatedDedup)
        }
        if (result.events.isNotEmpty()) {
            val app = getApplication<Application>()
            result.events.forEach { AlertNotifier.notifyEvent(app, it) }
            val mergedHistory = (result.events + _uiState.value.alertHistory).take(100)
            store.saveAlertHistory(mergedHistory)
            val first = result.events.first()
            val banner = if (result.events.size == 1) first.title else "${result.events.size} signal alerts (incl. ${first.symbol})"
            _uiState.update { it.copy(alertHistory = mergedHistory, activeAlertBanner = banner) }
        }
    }

    fun saveApiKey(provider: String, keyA: String, keyB: String) {
        store.saveApiKey(provider, keyA, keyB)
        viewModelScope.launch {
            RustBridge.setApiKey(provider, keyA, keyB)
        }
    }

    fun getApiKey(provider: String): Pair<String, String> = store.loadApiKey(provider)

    // Watchlist categories & list management
    fun selectWatchlistCategory(listId: String) {
        store.saveSelectedListId(listId)
        _uiState.update { it.copy(selectedListId = listId) }
        refreshQuotes(silent = _uiState.value.quotes.isNotEmpty())
    }

    fun createWatchlist(name: String) {
        val id = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "list" } + "_" + System.currentTimeMillis().toString().takeLast(4)
        val updated = _uiState.value.lists + WatchlistList(id = id, name = name, items = emptyList())
        store.saveLists(updated)
        store.saveSelectedListId(id)
        _uiState.update { it.copy(lists = updated, selectedListId = id) }
    }

    fun renameWatchlist(id: String, newName: String) {
        val updated = _uiState.value.lists.map { if (it.id == id) it.copy(name = newName) else it }
        store.saveLists(updated)
        _uiState.update { it.copy(lists = updated) }
    }

    fun deleteWatchlist(id: String) {
        val current = _uiState.value.lists
        if (current.size <= 1) return
        val updated = current.filterNot { it.id == id }
        val nextId = if (_uiState.value.selectedListId == id) updated.first().id else _uiState.value.selectedListId
        store.saveLists(updated)
        store.saveSelectedListId(nextId)
        _uiState.update { it.copy(lists = updated, selectedListId = nextId) }
    }

    fun toggleEntryFlag(entry: WatchlistEntry) {
        val nextFlag = !entry.flagged
        val updated = _uiState.value.lists.map { list ->
            list.copy(
                items = list.items.map { item ->
                    if (item.key == entry.key) item.copy(flagged = nextFlag) else item
                },
            )
        }
        store.saveLists(updated)
        _uiState.update { it.copy(lists = updated) }
    }

    fun addEntryToList(entry: WatchlistEntry, targetListId: String) {
        val updated = _uiState.value.lists.map { list ->
            if (list.id == targetListId && list.items.none { it.key == entry.key }) {
                list.copy(items = listOf(entry) + list.items)
            } else {
                list
            }
        }
        store.saveLists(updated)
        _uiState.update { it.copy(lists = updated) }
        refreshQuotes()
    }

    fun removeEntryFromList(entry: WatchlistEntry, listId: String) {
        val updated = _uiState.value.lists.map { list ->
            if (list.id == listId) {
                list.copy(items = list.items.filterNot { it.key == entry.key })
            } else {
                list
            }
        }
        store.saveLists(updated)
        _uiState.update { it.copy(lists = updated) }
    }

    fun toggleHitInCurrentWatchlist(hit: SearchHit) {
        val state = _uiState.value
        val targetList = state.lists.firstOrNull { it.id == state.selectedListId } ?: state.lists.firstOrNull() ?: return
        toggleHitInList(hit, targetList.id)
    }

    fun toggleHitInList(hit: SearchHit, targetListId: String) {
        val targetList = _uiState.value.lists.firstOrNull { it.id == targetListId } ?: return
        val key = "${hit.sourceSlug}:${hit.fullSymbol.uppercase()}"
        val exists = targetList.items.any { it.key == key }
        if (exists) {
            removeEntryFromList(
                WatchlistEntry(hit.sourceSlug, hit.sourceName, hit.fullSymbol, hit.symbol),
                targetList.id,
            )
        } else {
            val subtitle = when {
                !hit.base.isNullOrBlank() && !hit.quote.isNullOrBlank() -> "${hit.base} / ${hit.quote}"
                hit.symbol.contains(" — ") -> hit.symbol.substringAfter(" — ")
                else -> ""
            }
            addEntryToList(
                WatchlistEntry(
                    sourceSlug = hit.sourceSlug,
                    sourceName = hit.sourceName,
                    symbol = hit.fullSymbol,
                    shortName = hit.fullSymbol,
                    subtitle = subtitle,
                ),
                targetList.id,
            )
        }
    }

    fun refreshQuotes(silent: Boolean = false) {
        val items = _uiState.value.lists.flatMap { it.items }.distinctBy { it.key }
        if (items.isEmpty()) return
        if (silent && quotesJob?.isActive == true) return
        quotesJob?.cancel()
        quotesJob = viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(quotesRefreshing = true) }
            RustBridge.fetchWatchlistQuotes(items).onSuccess { map ->
                val merged = _uiState.value.quotes + map
                diskCache.saveQuotes(merged)
                _uiState.update { st ->
                    st.copy(
                        quotes = merged,
                        quotesRefreshing = if (!silent) false else st.quotesRefreshing,
                    )
                }
                evaluateAlerts(map.mapValues { it.value.price })
                maybeRefreshWidget()
            }.onFailure {
                if (!silent) _uiState.update { it.copy(quotesRefreshing = false) }
            }
        }
        if (sparklinesJob?.isActive != true) {
            sparklinesJob = viewModelScope.launch {
                RustBridge.fetchSparklines(items).onSuccess { map ->
                    if (map.isNotEmpty()) {
                        val merged = _uiState.value.sparklines + map
                        diskCache.saveSparklines(merged)
                        _uiState.update { st -> st.copy(sparklines = merged) }
                    }
                }
            }
        }
    }

    private fun startWatchlistLiveStream() {
        val items = _uiState.value.lists.flatMap { it.items }.distinctBy { it.key }
        val hasBinance = items.any { it.sourceSlug.equals("BINANCE", ignoreCase = true) }
        if (!hasBinance) return
        watchlistStreamJob?.cancel()
        watchlistStreamJob = viewModelScope.launch {
            RustBridge.startWatchlistStream(items).onSuccess {
                _uiState.update { it.copy(watchlistStreaming = true) }
                while (isActive && _uiState.value.activeTab == AppTab.WATCHLIST) {
                    delay(550L)
                    RustBridge.pollWatchlistStream().onSuccess { ticks ->
                        if (ticks.isNotEmpty()) {
                            var latestQuotes: Map<String, WatchlistQuote>? = null
                            _uiState.update { st ->
                                val nextQuotes = st.quotes.toMutableMap()
                                ticks.forEach { (k, tick) ->
                                    val prev = nextQuotes[k]
                                    nextQuotes[k] = tick.copy(
                                        decimals = prev?.decimals,
                                        quotedInUnits = prev?.quotedInUnits ?: false,
                                    )
                                }
                                latestQuotes = nextQuotes
                                st.copy(quotes = nextQuotes)
                            }
                            evaluateAlerts(ticks.mapValues { it.value.price })
                            maybeRefreshWidget(latestQuotes)
                        }
                    }
                }
            }.onFailure {
                _uiState.update { it.copy(watchlistStreaming = false) }
            }
        }
    }

    private fun stopWatchlistLiveStream() {
        watchlistStreamJob?.cancel()
        watchlistStreamJob = null
        _uiState.update { it.copy(watchlistStreaming = false) }
        viewModelScope.launch { RustBridge.stopWatchlistStream() }
    }

    fun setCompareMarket(sourceSlug: String, symbol: String) {
        val st = _uiState.value
        if (sourceSlug.equals(st.sourceSlug, ignoreCase = true) && symbol.equals(st.symbol, ignoreCase = true)) {
            clearCompareMarket()
            return
        }
        compareJob?.cancel()
        val reqSrc = st.sourceSlug
        val reqSym = st.symbol
        val reqTf = st.timeframe
        _uiState.update { it.copy(compareLoading = true) }
        compareJob = viewModelScope.launch {
            RustBridge.fetchCompareSeries(sourceSlug, symbol, reqTf, limit = 500)
                .onSuccess { series ->
                    if (!isActive) return@onSuccess
                    _uiState.update { cur ->
                        if (!cur.sourceSlug.equals(reqSrc, ignoreCase = true) ||
                            !cur.symbol.equals(reqSym, ignoreCase = true) ||
                            cur.timeframe != reqTf
                        ) {
                            cur.copy(compareLoading = false)
                        } else {
                            val nextStyle = if (cur.settings.effectiveScaleMode == app.openchart.android.data.PriceScaleMode.REGULAR) {
                                cur.settings.style.copy(scaleMode = app.openchart.android.data.PriceScaleMode.PERCENT)
                            } else cur.settings.style
                            val nextSettings = cur.settings.copy(style = nextStyle)
                            store.saveIndicatorSettings(nextSettings)
                            cur.copy(compareSeries = series, compareLoading = false, settings = nextSettings)
                        }
                    }
                }
                .onFailure {
                    if (isActive) _uiState.update { it.copy(compareLoading = false) }
                }
        }
    }

    fun clearCompareMarket() {
        compareJob?.cancel()
        _uiState.update { it.copy(compareSeries = null, compareLoading = false) }
    }

    fun startReplay() {
        val candles = _uiState.value.analysis?.candles ?: return
        if (candles.size < 30) return
        replayJob?.cancel()
        val startIdx = (candles.size - 60).coerceAtLeast(20)
        _uiState.update {
            it.copy(
                replayActive = true,
                replayEndIdx = startIdx,
                replayPlaying = false,
                crosshairLocked = false,
                activeTool = DrawToolType.NONE,
            )
        }
    }

    fun stepReplay(delta: Int) {
        val maxIdx = (_uiState.value.analysis?.candles?.lastIndex ?: 0).coerceAtLeast(0)
        _uiState.update { st ->
            if (!st.replayActive) return@update st
            val next = (st.replayEndIdx + delta).coerceIn(20.coerceAtMost(maxIdx), maxIdx)
            st.copy(replayEndIdx = next, replayPlaying = if (next >= maxIdx) false else st.replayPlaying)
        }
    }

    fun toggleReplayPlay() {
        val st = _uiState.value
        if (!st.replayActive) return
        if (st.replayPlaying) {
            replayJob?.cancel()
            _uiState.update { it.copy(replayPlaying = false) }
            return
        }
        val maxIdx = st.analysis?.candles?.lastIndex ?: return
        if (st.replayEndIdx >= maxIdx) {
            _uiState.update { it.copy(replayEndIdx = (maxIdx - 60).coerceAtLeast(20)) }
        }
        _uiState.update { it.copy(replayPlaying = true) }
        replayJob?.cancel()
        replayJob = viewModelScope.launch {
            while (isActive && _uiState.value.replayPlaying && _uiState.value.replayActive) {
                delay(_uiState.value.replaySpeedMs.coerceIn(150L, 1500L))
                val cur = _uiState.value
                val end = cur.analysis?.candles?.lastIndex ?: break
                if (cur.replayEndIdx >= end) {
                    _uiState.update { it.copy(replayPlaying = false) }
                    break
                }
                _uiState.update { it.copy(replayEndIdx = (it.replayEndIdx + 1).coerceAtMost(end)) }
            }
        }
    }

    fun cycleReplaySpeed() {
        _uiState.update { st ->
            val nextMs = when (st.replaySpeedMs) {
                700L -> 350L
                350L -> 160L
                else -> 700L
            }
            st.copy(replaySpeedMs = nextMs)
        }
    }

    fun exitReplay() {
        replayJob?.cancel()
        _uiState.update { it.copy(replayActive = false, replayPlaying = false, replayEndIdx = -1) }
    }

    // Drawing tools, editing & preferences
    fun selectDrawingTool(tool: DrawToolType) {
        _uiState.update {
            it.copy(
                activeTool = tool,
                pendingPoints = emptyList(),
                selectedDrawingId = null,
                crosshairLocked = false,
            )
        }
    }

    fun selectDrawingColor(colorArgb: Long) {
        val st = _uiState.value
        val selId = st.selectedDrawingId
        if (selId != null) {
            val target = st.drawings.firstOrNull { it.id == selId }
            if (target != null && !target.locked) {
                updateDrawing(target.copy(colorArgb = colorArgb))
            }
        }
        _uiState.update { it.copy(activeDrawColor = colorArgb) }
    }

    fun selectDrawing(id: String?) {
        _uiState.update { it.copy(selectedDrawingId = id) }
    }

    fun updatePendingPoints(points: List<ChartPoint>) {
        _uiState.update { it.copy(pendingPoints = points) }
    }

    fun commitNewDrawing(tool: DrawToolType, points: List<ChartPoint>) {
        if (tool == DrawToolType.NONE || tool == DrawToolType.ERASER || tool.isTemporary || points.isEmpty()) return
        val st = _uiState.value
        val preset = st.toolStyleDefaults[tool]
        val drawing = ChartDrawing(
            id = UUID.randomUUID().toString(),
            tool = tool,
            points = points,
            colorArgb = preset?.colorArgb ?: st.activeDrawColor,
            lineWidthDp = preset?.lineWidthDp ?: if (tool == DrawToolType.HIGHLIGHTER) 4f else 2f,
            linePattern = preset?.linePattern ?: app.openchart.android.data.LinePattern.SOLID,
        )
        val keep = st.drawingPrefs.keepDrawing
        recordAndSaveDrawings(st.drawings + drawing) {
            it.copy(
                pendingPoints = emptyList(),
                activeTool = if (keep) tool else DrawToolType.NONE,
                selectedDrawingId = if (keep) null else drawing.id,
            )
        }
    }

    fun updateDrawingPointsLive(id: String, points: List<ChartPoint>, isFinal: Boolean) {
        val st = _uiState.value
        if (preDragDrawingsSnapshot == null) {
            preDragDrawingsSnapshot = st.drawings
        }
        val next = st.drawings.map { d -> if (d.id == id) d.copy(points = points) else d }
        if (isFinal) {
            val snap = preDragDrawingsSnapshot
            preDragDrawingsSnapshot = null
            if (snap != null && snap != next) {
                drawingUndoStack.addLast(snap)
                if (drawingUndoStack.size > 30) drawingUndoStack.removeFirst()
                drawingRedoStack.clear()
                store.saveDrawings(st.activeMarketKey, next)
                _uiState.update {
                    it.copy(
                        drawings = next,
                        canUndoDrawing = drawingUndoStack.isNotEmpty(),
                        canRedoDrawing = false,
                    )
                }
            } else {
                _uiState.update { it.copy(drawings = next) }
            }
        } else {
            _uiState.update { it.copy(drawings = next) }
        }
    }

    fun updateDrawing(updated: ChartDrawing) {
        val st = _uiState.value
        val prev = st.drawings.firstOrNull { it.id == updated.id }
        val next = st.drawings.map { if (it.id == updated.id) updated else it }
        if (next != st.drawings) {
            val styleChanged = prev != null && (
                prev.colorArgb != updated.colorArgb ||
                    prev.lineWidthDp != updated.lineWidthDp ||
                    prev.linePattern != updated.linePattern
                )
            val nextStyles = if (styleChanged) {
                val preset = DrawingStylePreset(updated.colorArgb, updated.lineWidthDp, updated.linePattern)
                (st.toolStyleDefaults + (updated.tool to preset)).also { store.saveToolStyles(it) }
            } else st.toolStyleDefaults
            recordAndSaveDrawings(next) { it.copy(toolStyleDefaults = nextStyles) }
        }
    }

    fun deleteDrawing(id: String) {
        val st = _uiState.value
        val next = st.drawings.filterNot { it.id == id }
        if (next.size == st.drawings.size) return
        recordAndSaveDrawings(next) { state ->
            state.copy(selectedDrawingId = if (state.selectedDrawingId == id) null else state.selectedDrawingId)
        }
    }

    fun cloneDrawing(id: String) {
        val st = _uiState.value
        val src = st.drawings.firstOrNull { it.id == id } ?: return
        val tfMs = st.analysis?.meta?.timeframeMs ?: 3_600_000L
        val candles = st.analysis?.candles.orEmpty()
        val span = if (candles.isNotEmpty()) {
            val hi = candles.takeLast(60).maxOf { it.high }
            val lo = candles.takeLast(60).minOf { it.low }
            (hi - lo).coerceAtLeast(1e-6)
        } else 1.0
        val offsetPts = src.points.map { p ->
            ChartPoint(timeMs = p.timeMs + tfMs * 2L, price = p.price - span * 0.025)
        }
        val clone = src.copy(id = UUID.randomUUID().toString(), points = offsetPts, locked = false)
        recordAndSaveDrawings(st.drawings + clone) { it.copy(selectedDrawingId = clone.id) }
    }

    fun toggleDrawingVisibility(id: String) {
        val d = _uiState.value.drawings.firstOrNull { it.id == id } ?: return
        updateDrawing(d.copy(visible = !d.visible))
    }

    fun toggleDrawingLock(id: String) {
        val d = _uiState.value.drawings.firstOrNull { it.id == id } ?: return
        updateDrawing(d.copy(locked = !d.locked))
    }

    fun toggleFavoriteTool(tool: DrawToolType) {
        val cur = _uiState.value.drawingPrefs
        val nextFavs = if (tool in cur.favorites) cur.favorites - tool else cur.favorites + tool
        updateDrawingPrefs(cur.copy(favorites = nextFavs))
    }

    fun cycleMagnetMode() {
        val cur = _uiState.value.drawingPrefs
        val next = when (cur.magnetMode) {
            MagnetMode.OFF -> MagnetMode.WEAK
            MagnetMode.WEAK -> MagnetMode.STRONG
            MagnetMode.STRONG -> MagnetMode.OFF
        }
        updateDrawingPrefs(cur.copy(magnetMode = next))
    }

    fun setMagnetMode(mode: MagnetMode) {
        updateDrawingPrefs(_uiState.value.drawingPrefs.copy(magnetMode = mode))
    }

    fun addQuickHorizontalLine(price: Double) {
        val st = _uiState.value
        val nowMs = st.analysis?.candles?.lastOrNull()?.openTime ?: System.currentTimeMillis()
        val drawing = ChartDrawing(
            id = UUID.randomUUID().toString(),
            tool = DrawToolType.HORIZONTAL_LINE,
            points = listOf(ChartPoint(timeMs = nowMs, price = price)),
            colorArgb = st.activeDrawColor,
            lineWidthDp = 2f,
        )
        recordAndSaveDrawings(st.drawings + drawing) { it.copy(selectedDrawingId = drawing.id) }
    }

    fun triggerResetView() {
        _uiState.update {
            it.copy(
                crosshairLocked = false,
                selectedDrawingId = null,
                activeTool = DrawToolType.NONE,
                resetViewCount = it.resetViewCount + 1,
            )
        }
    }

    fun toggleKeepDrawing() {
        val cur = _uiState.value.drawingPrefs
        updateDrawingPrefs(cur.copy(keepDrawing = !cur.keepDrawing))
    }

    fun toggleHideAllDrawings() {
        val cur = _uiState.value.drawingPrefs
        updateDrawingPrefs(cur.copy(hideAllDrawings = !cur.hideAllDrawings))
    }

    fun toggleLockAllDrawings() {
        val cur = _uiState.value.drawingPrefs
        updateDrawingPrefs(cur.copy(lockAllDrawings = !cur.lockAllDrawings))
    }

    fun triggerZoomIn() {
        _uiState.update { it.copy(zoomInCount = it.zoomInCount + 1) }
    }

    fun triggerZoomOut() {
        _uiState.update { it.copy(zoomOutCount = it.zoomOutCount + 1) }
    }

    private fun updateDrawingPrefs(next: DrawingPreferences) {
        store.saveDrawingPrefs(next)
        _uiState.update { it.copy(drawingPrefs = next) }
    }

    private fun recordAndSaveDrawings(next: List<ChartDrawing>, transform: (MainUiState) -> MainUiState) {
        val st = _uiState.value
        drawingUndoStack.addLast(st.drawings)
        if (drawingUndoStack.size > 30) drawingUndoStack.removeFirst()
        drawingRedoStack.clear()
        store.saveDrawings(st.activeMarketKey, next)
        _uiState.update {
            transform(
                it.copy(
                    drawings = next,
                    canUndoDrawing = drawingUndoStack.isNotEmpty(),
                    canRedoDrawing = false,
                )
            )
        }
    }

    fun undoDrawing() {
        if (drawingUndoStack.isEmpty()) return
        val st = _uiState.value
        val prev = drawingUndoStack.removeLast()
        drawingRedoStack.addLast(st.drawings)
        store.saveDrawings(st.activeMarketKey, prev)
        _uiState.update { state ->
            state.copy(
                drawings = prev,
                pendingPoints = emptyList(),
                selectedDrawingId = state.selectedDrawingId?.takeIf { sid -> prev.any { it.id == sid } },
                canUndoDrawing = drawingUndoStack.isNotEmpty(),
                canRedoDrawing = drawingRedoStack.isNotEmpty(),
            )
        }
    }

    fun redoDrawing() {
        if (drawingRedoStack.isEmpty()) return
        val st = _uiState.value
        val next = drawingRedoStack.removeLast()
        drawingUndoStack.addLast(st.drawings)
        store.saveDrawings(st.activeMarketKey, next)
        _uiState.update { state ->
            state.copy(
                drawings = next,
                pendingPoints = emptyList(),
                selectedDrawingId = state.selectedDrawingId?.takeIf { sid -> next.any { it.id == sid } },
                canUndoDrawing = drawingUndoStack.isNotEmpty(),
                canRedoDrawing = drawingRedoStack.isNotEmpty(),
            )
        }
    }

    fun clearDrawings() {
        val st = _uiState.value
        if (st.drawings.isEmpty()) return
        recordAndSaveDrawings(emptyList()) {
            it.copy(pendingPoints = emptyList(), selectedDrawingId = null)
        }
    }

    // Search
    fun openSearchSheet(clearQuery: Boolean = false) {
        val st = _uiState.value
        if (clearQuery && st.searchQuery.isNotEmpty()) {
            _uiState.update { it.copy(searchQuery = "", searchError = null) }
            runSearch(st.searchFilter, "", immediate = true)
            return
        }
        if (st.searchHits.isEmpty() && !st.searchLoading && st.searchError == null) {
            runSearch(st.searchFilter, st.searchQuery, immediate = true)
        }
    }

    fun retrySearch() {
        val st = _uiState.value
        recordRecentSearch(st.searchQuery)
        runSearch(st.searchFilter, st.searchQuery, immediate = true)
    }

    fun recordRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val cur = _uiState.value.recentSearches
        val next = (listOf(trimmed) + cur.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
        if (next != cur) {
            store.saveRecentSearches(next)
            _uiState.update { it.copy(recentSearches = next) }
        }
    }

    fun removeRecentSearch(query: String) {
        val next = _uiState.value.recentSearches.filterNot { it.equals(query, ignoreCase = true) }
        store.saveRecentSearches(next)
        _uiState.update { it.copy(recentSearches = next) }
    }

    fun clearRecentSearches() {
        store.saveRecentSearches(emptyList())
        _uiState.update { it.copy(recentSearches = emptyList()) }
    }

    fun selectRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        recordRecentSearch(trimmed)
        _uiState.update { it.copy(searchQuery = trimmed, searchError = null, searchHits = emptyList()) }
        runSearch(_uiState.value.searchFilter, trimmed, immediate = true)
    }

    fun updateSearchQuery(query: String) {
        val prev = _uiState.value.searchQuery
        val changed = prev.trim() != query.trim()
        _uiState.update {
            it.copy(
                searchQuery = query,
                searchError = null,
                // Clear stale network hits on query change so users never see old BTC results under a new query.
                searchHits = if (changed) emptyList() else it.searchHits,
            )
        }
        runSearch(_uiState.value.searchFilter, query, immediate = false)
    }

    fun updateSearchFilter(filter: String) {
        _uiState.update { it.copy(searchFilter = filter, searchError = null, searchHits = emptyList()) }
        runSearch(filter, _uiState.value.searchQuery, immediate = true)
    }

    private fun runSearch(filter: String, query: String, immediate: Boolean) {
        val reqSeq = ++searchSeq
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(searchLoading = true, searchError = null) }
            if (!immediate) delay(240L)
            if (reqSeq != searchSeq || !isActive) return@launch
            val result = if (query.isBlank() && filter == "ALL") {
                RustBridge.fetchTrending(24)
            } else {
                RustBridge.searchSymbols(filter, query)
            }
            if (reqSeq != searchSeq || !isActive) return@launch
            result.onSuccess { hits ->
                _uiState.update { it.copy(searchHits = hits, searchLoading = false, searchError = null) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        searchLoading = false,
                        searchError = err.message ?: "Unable to fetch market search results. Check connection or API keys.",
                    )
                }
            }
        }
    }

    private fun loadChart(sourceSlug: String, symbol: String, timeframe: String) {
        val reqSeq = ++chartLoadSeq
        chartJob?.cancel()
        val marketKey = "$sourceSlug:${symbol.uppercase()}"
        val savedDrawings = if (_uiState.value.activeMarketKey == marketKey) {
            _uiState.value.drawings
        } else {
            drawingUndoStack.clear()
            drawingRedoStack.clear()
            store.loadDrawings(marketKey)
        }

        val cached = diskCache.loadChart(sourceSlug, symbol, timeframe)
        exitReplay()
        _uiState.update {
            // Keep existing candles visible when switching timeframe on the SAME market so the chart
            // never unmounts to a black spinner flash; show the slim overlay progress bar instead.
            val sameMarket = it.analysis != null &&
                it.analysis.meta.sourceSlug.equals(sourceSlug, ignoreCase = true) &&
                it.analysis.meta.symbol.equals(symbol, ignoreCase = true)
            val keepAnalysis = cached ?: if (sameMarket) it.analysis else null
            it.copy(
                sourceSlug = sourceSlug,
                symbol = symbol,
                timeframe = timeframe,
                analysis = keepAnalysis,
                loading = cached == null,
                error = null,
                pendingPoints = emptyList(),
                selectedDrawingId = null,
                drawings = savedDrawings,
                pineOutputs = if (cached != null && sameMarket && cached.meta.timeframe == it.analysis?.meta?.timeframe) it.pineOutputs else emptyMap(),
                canUndoDrawing = drawingUndoStack.isNotEmpty(),
                canRedoDrawing = drawingRedoStack.isNotEmpty(),
            )
        }
        chartJob = viewModelScope.launch {
            val params = _uiState.value.settings.params
            val result = RustBridge.analyzeChart(sourceSlug, symbol, timeframe, limit = 500, params = params)
            if (reqSeq != chartLoadSeq || !isActive) return@launch
            result.onSuccess { analysis ->
                store.saveActiveSelection(analysis.meta.sourceSlug, analysis.meta.symbol, analysis.meta.timeframe)
                diskCache.saveChart(analysis)
                val resolvedKey = "${analysis.meta.sourceSlug}:${analysis.meta.symbol.uppercase()}"
                val loadedDrawings = store.loadDrawings(resolvedKey)
                _uiState.update {
                    it.copy(
                        sourceSlug = analysis.meta.sourceSlug,
                        symbol = analysis.meta.symbol,
                        timeframe = analysis.meta.timeframe,
                        analysis = analysis,
                        loading = false,
                        error = null,
                        liveMode = analysis.mode,
                        liveStatus = if (analysis.mode == "streaming") "live" else "polled",
                        drawings = loadedDrawings,
                        olderBarsLoading = false,
                        hasMoreHistory = analysis.candles.size >= 100,
                    )
                }
                analysis.candles.lastOrNull()?.close?.let { price ->
                    evaluateAlerts(mapOf(resolvedKey to price))
                }
                evaluateChartSignals(analysis)
                _uiState.value.compareSeries?.let { cmp ->
                    setCompareMarket(cmp.sourceSlug, cmp.symbol)
                }
                rerunActivePineScripts()
            }.onFailure { err ->
                if (reqSeq != chartLoadSeq || !isActive) return@onFailure
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = err.message ?: "Unable to fetch market data",
                    )
                }
            }
        }
    }

    private fun startLivePolling() {
        livePollJob?.cancel()
        livePollJob = viewModelScope.launch {
            while (isActive) {
                delay(TimeframeParser.pollIntervalMs(_uiState.value.timeframe))
                if (_uiState.value.loading) continue
                RustBridge.pollLive().onSuccess { poll ->
                    var appliedChange = false
                    _uiState.update { state ->
                        if (state.loading) return@update state
                        // Drop stale ticks emitted by the previous timeframe/symbol stream while switching.
                        val matchesActive = (poll.sourceSlug == null || poll.sourceSlug.equals(state.sourceSlug, ignoreCase = true)) &&
                            (poll.symbol == null || poll.symbol.equals(state.symbol, ignoreCase = true)) &&
                            (poll.timeframe == null || poll.timeframe == state.timeframe)
                        if (!matchesActive) return@update state
                        val prev = state.analysis
                        if (poll.changed && prev != null && poll.candles != null && poll.indicators != null) {
                            appliedChange = true
                            val latestPrice = poll.candles.lastOrNull()?.close
                            val sec = state.secondaryAnalysis
                            val updatedSec = if (
                                state.splitViewEnabled &&
                                sec != null &&
                                latestPrice != null &&
                                sec.candles.isNotEmpty() &&
                                sec.meta.sourceSlug.equals(prev.meta.sourceSlug, ignoreCase = true) &&
                                sec.meta.symbol.equals(prev.meta.symbol, ignoreCase = true)
                            ) {
                                val lastSec = sec.candles.last()
                                if (lastSec.close == latestPrice && latestPrice <= lastSec.high && latestPrice >= lastSec.low) {
                                    sec
                                } else {
                                    val patchedLast = lastSec.copy(
                                        close = latestPrice,
                                        high = maxOf(lastSec.high, latestPrice),
                                        low = minOf(lastSec.low, latestPrice),
                                    )
                                    sec.copy(candles = sec.candles.dropLast(1) + patchedLast)
                                }
                            } else sec
                            state.copy(
                                analysis = prev.copy(
                                    candles = poll.candles,
                                    indicators = poll.indicators,
                                    mode = poll.mode,
                                ),
                                secondaryAnalysis = updatedSec,
                                liveMode = poll.mode,
                                liveStatus = poll.status,
                            )
                        } else if (poll.mode != state.liveMode || poll.status != state.liveStatus) {
                            state.copy(liveMode = poll.mode, liveStatus = poll.status)
                        } else {
                            state
                        }
                    }
                    if (appliedChange && poll.candles != null) {
                        val latestAnalysis = _uiState.value.analysis
                        val meta = latestAnalysis?.meta
                        val price = poll.candles.lastOrNull()?.close
                        if (meta != null && price != null) {
                            evaluateAlerts(mapOf("${meta.sourceSlug}:${meta.symbol.uppercase()}" to price))
                        }
                        if (latestAnalysis != null) {
                            evaluateChartSignals(latestAnalysis)
                        }
                        if (_uiState.value.activePineScripts.isNotEmpty()) {
                            rerunActivePineScripts()
                        }
                    }
                }
            }
        }
    }

    private fun startWatchlistQuoteLoop() {
        watchlistQuoteLoopJob?.cancel()
        watchlistQuoteLoopJob = viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                if (_uiState.value.activeTab == AppTab.WATCHLIST) {
                    refreshQuotes(silent = true)
                }
            }
        }
    }

    fun toggleBundledPineScript(script: BundledPineScript) {
        val active = _uiState.value.activePineScripts
        val fullId = "builtin:${script.id}"
        val next = if (active.any { it.id == fullId }) {
            active.filterNot { it.id == fullId }
        } else {
            active + ActivePineScript(
                id = fullId,
                name = script.name,
                source = script.source,
                isBundled = true,
                overlay = script.overlay,
            )
        }
        store.saveActivePineScripts(next)
        _uiState.update { st ->
            st.copy(
                activePineScripts = next,
                pineOutputs = st.pineOutputs.filterKeys { k -> next.any { it.id == k } },
            )
        }
        rerunActivePineScripts()
    }

    fun toggleUserPineScript(script: UserPineScript) {
        val active = _uiState.value.activePineScripts
        val fullId = "user:${script.id}"
        val next = if (active.any { it.id == fullId }) {
            active.filterNot { it.id == fullId }
        } else {
            active + ActivePineScript(
                id = fullId,
                name = script.name,
                source = script.source,
                isBundled = false,
                overlay = script.overlay,
            )
        }
        store.saveActivePineScripts(next)
        _uiState.update { st ->
            st.copy(
                activePineScripts = next,
                pineOutputs = st.pineOutputs.filterKeys { k -> next.any { it.id == k } },
            )
        }
        rerunActivePineScripts()
    }

    fun removeActivePineScript(scriptId: String) {
        val next = _uiState.value.activePineScripts.filterNot { it.id == scriptId }
        store.saveActivePineScripts(next)
        _uiState.update { st ->
            st.copy(
                activePineScripts = next,
                pineOutputs = st.pineOutputs.filterKeys { k -> next.any { it.id == k } },
            )
        }
    }

    fun updateActivePineInputs(scriptId: String, inputsJson: String) {
        val next = _uiState.value.activePineScripts.map { s ->
            if (s.id == scriptId) s.copy(inputsJson = inputsJson) else s
        }
        store.saveActivePineScripts(next)
        _uiState.update { it.copy(activePineScripts = next) }
        rerunActivePineScripts()
    }

    fun saveUserPineScript(
        existingId: String?,
        name: String,
        source: String,
        overlay: Boolean,
        activateImmediately: Boolean = true,
    ) {
        val id = existingId ?: UUID.randomUUID().toString()
        val script = UserPineScript(
            id = id,
            name = name.ifBlank { "Untitled Script" },
            overlay = overlay,
            source = source,
            updatedAtMs = System.currentTimeMillis(),
        )
        val curUser = _uiState.value.userPineScripts
        val nextUser = if (curUser.any { it.id == id }) {
            curUser.map { if (it.id == id) script else it }
        } else {
            listOf(script) + curUser
        }
        store.saveUserPineScripts(nextUser)

        val fullId = "user:$id"
        val curActive = _uiState.value.activePineScripts
        val nextActive = when {
            curActive.any { it.id == fullId } -> curActive.map {
                if (it.id == fullId) it.copy(name = script.name, source = script.source, overlay = script.overlay) else it
            }
            activateImmediately -> curActive + ActivePineScript(
                id = fullId,
                name = script.name,
                source = script.source,
                isBundled = false,
                overlay = script.overlay,
            )
            else -> curActive
        }
        store.saveActivePineScripts(nextActive)
        _uiState.update { it.copy(userPineScripts = nextUser, activePineScripts = nextActive) }
        rerunActivePineScripts()
    }

    fun deleteUserPineScript(id: String) {
        val nextUser = _uiState.value.userPineScripts.filterNot { it.id == id }
        val fullId = "user:$id"
        val nextActive = _uiState.value.activePineScripts.filterNot { it.id == fullId }
        store.saveUserPineScripts(nextUser)
        store.saveActivePineScripts(nextActive)
        _uiState.update { st ->
            st.copy(
                userPineScripts = nextUser,
                activePineScripts = nextActive,
                pineOutputs = st.pineOutputs - fullId,
            )
        }
    }

    suspend fun validatePineScript(source: String): Result<PineValidationResult> =
        RustBridge.validatePineScript(source)

    fun rerunActivePineScripts() {
        val scripts = _uiState.value.activePineScripts
        if (scripts.isEmpty() || _uiState.value.analysis == null) return
        pineRunJob?.cancel()
        pineRunJob = viewModelScope.launch {
            val nextOutputs = LinkedHashMap<String, PineRunOutput>(scripts.size)
            for (s in scripts) {
                RustBridge.runPineScript(s.id, s.source, s.inputsJson).onSuccess { out ->
                    nextOutputs[s.id] = out
                }
            }
            if (isActive) {
                _uiState.update { it.copy(pineOutputs = nextOutputs) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkMonitor.unregister()
        chartJob?.cancel()
        livePollJob?.cancel()
        searchJob?.cancel()
        quotesJob?.cancel()
        olderJob?.cancel()
        sparklinesJob?.cancel()
        compareJob?.cancel()
        replayJob?.cancel()
        watchlistStreamJob?.cancel()
        watchlistQuoteLoopJob?.cancel()
        secondaryChartJob?.cancel()
        secondaryLiveJob?.cancel()
        // viewModelScope is already cancelled before onCleared(), so stop native streams on a detached worker.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { RustBridge.stopStream() }
            runCatching { RustBridge.stopWatchlistStream() }
        }
    }
}
