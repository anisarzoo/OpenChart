package app.degenview.android.ui.main

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.degenview.android.data.AppTab
import app.degenview.android.data.ChartAnalysis
import app.degenview.android.data.ChartDrawing
import app.degenview.android.data.ChartPoint
import app.degenview.android.data.DrawToolType
import app.degenview.android.data.DrawingPreferences
import app.degenview.android.data.IndicatorSettings
import app.degenview.android.data.MagnetMode
import app.degenview.android.data.RustBridge
import app.degenview.android.data.SearchHit
import app.degenview.android.data.WatchlistEntry
import app.degenview.android.data.WatchlistList
import app.degenview.android.data.WatchlistQuote
import app.degenview.android.data.WatchlistStore
import app.degenview.android.ui.sheets.DRAW_COLOR_PALETTE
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
    val sourceSlug: String = "BINANCE",
    val symbol: String = "DOTUSDT.P",
    val timeframe: String = "4h",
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
    val searchQuery: String = "",
    val searchFilter: String = "ALL",
    val searchHits: List<SearchHit> = emptyList(),
    val searchLoading: Boolean = false,
) {
    val activeMarketKey: String get() = "$sourceSlug:${symbol.uppercase()}"
}

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {
    private val store = WatchlistStore(application)
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val drawingUndoStack = ArrayDeque<List<ChartDrawing>>()
    private val drawingRedoStack = ArrayDeque<List<ChartDrawing>>()
    private var preDragDrawingsSnapshot: List<ChartDrawing>? = null

    private var chartJob: Job? = null
    private var livePollJob: Job? = null
    private var searchJob: Job? = null
    private var quotesJob: Job? = null

    init {
        val (savedSource, savedSymbol, savedTf) = store.loadActiveSelection()
        val lists = store.loadLists()
        val selectedListId = store.loadSelectedListId().let { savedId ->
            if (savedId == "FLAGGED" || lists.any { it.id == savedId }) savedId else lists.first().id
        }
        val settings = store.loadIndicatorSettings()
        val drawingPrefs = store.loadDrawingPrefs()
        val initialKey = "$savedSource:${savedSymbol.uppercase()}"
        val initialDrawings = store.loadDrawings(initialKey)

        _uiState.update {
            it.copy(
                sourceSlug = savedSource,
                symbol = savedSymbol,
                timeframe = savedTf,
                lists = lists,
                selectedListId = selectedListId,
                settings = settings,
                drawingPrefs = drawingPrefs,
                drawings = initialDrawings,
            )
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
            refreshQuotes()
            startLivePolling()
            startWatchlistQuoteLoop()
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AppTab.WATCHLIST) {
            refreshQuotes()
        } else if (tab == AppTab.EXPLORE) {
            openSearchSheet()
        }
    }

    fun selectMarket(sourceSlug: String, symbol: String, switchToChart: Boolean = true) {
        val tf = _uiState.value.timeframe
        if (switchToChart) {
            _uiState.update { it.copy(activeTab = AppTab.CHART) }
        }
        loadChart(sourceSlug, symbol, tf)
    }

    fun selectTimeframe(timeframe: String) {
        val current = _uiState.value
        if (current.timeframe == timeframe && current.analysis != null) return
        loadChart(current.sourceSlug, current.symbol, timeframe)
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
        refreshQuotes()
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

    fun refreshQuotes() {
        val items = _uiState.value.lists.flatMap { it.items }.distinctBy { it.key }
        if (items.isEmpty()) return
        quotesJob?.cancel()
        quotesJob = viewModelScope.launch {
            _uiState.update { it.copy(quotesRefreshing = true) }
            RustBridge.fetchWatchlistQuotes(items).onSuccess { map ->
                _uiState.update { st ->
                    st.copy(
                        quotes = st.quotes + map,
                        quotesRefreshing = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(quotesRefreshing = false) }
            }
        }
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
        val drawing = ChartDrawing(
            id = UUID.randomUUID().toString(),
            tool = tool,
            points = points,
            colorArgb = st.activeDrawColor,
            lineWidthDp = if (tool == DrawToolType.HIGHLIGHTER) 4f else 2f,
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
        val next = st.drawings.map { if (it.id == updated.id) updated else it }
        if (next != st.drawings) {
            recordAndSaveDrawings(next) { it }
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
    fun openSearchSheet() {
        if (_uiState.value.searchHits.isEmpty()) {
            runSearch(_uiState.value.searchFilter, _uiState.value.searchQuery, immediate = true)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        runSearch(_uiState.value.searchFilter, query, immediate = false)
    }

    fun updateSearchFilter(filter: String) {
        _uiState.update { it.copy(searchFilter = filter) }
        runSearch(filter, _uiState.value.searchQuery, immediate = true)
    }

    private fun runSearch(filter: String, query: String, immediate: Boolean) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(searchLoading = true) }
            if (!immediate) delay(260L)
            val result = if (query.isBlank() && filter == "ALL") {
                RustBridge.fetchTrending(24)
            } else {
                RustBridge.searchSymbols(filter, query)
            }
            result.onSuccess { hits ->
                _uiState.update { it.copy(searchHits = hits, searchLoading = false) }
            }.onFailure {
                _uiState.update { it.copy(searchLoading = false) }
            }
        }
    }

    private fun loadChart(sourceSlug: String, symbol: String, timeframe: String) {
        chartJob?.cancel()
        store.saveActiveSelection(sourceSlug, symbol, timeframe)
        val marketKey = "$sourceSlug:${symbol.uppercase()}"
        val savedDrawings = if (_uiState.value.activeMarketKey == marketKey) {
            _uiState.value.drawings
        } else {
            drawingUndoStack.clear()
            drawingRedoStack.clear()
            store.loadDrawings(marketKey)
        }

        _uiState.update {
            it.copy(
                sourceSlug = sourceSlug,
                symbol = symbol,
                timeframe = timeframe,
                loading = true,
                error = null,
                pendingPoints = emptyList(),
                selectedDrawingId = null,
                drawings = savedDrawings,
                canUndoDrawing = drawingUndoStack.isNotEmpty(),
                canRedoDrawing = drawingRedoStack.isNotEmpty(),
            )
        }
        chartJob = viewModelScope.launch {
            val result = RustBridge.analyzeChart(sourceSlug, symbol, timeframe, limit = 300)
            result.onSuccess { analysis ->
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
                    )
                }
            }.onFailure { err ->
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
                delay(650L)
                RustBridge.pollLive().onSuccess { poll ->
                    _uiState.update { state ->
                        val prev = state.analysis
                        if (poll.changed && prev != null && poll.candles != null && poll.indicators != null) {
                            state.copy(
                                analysis = prev.copy(
                                    candles = poll.candles,
                                    indicators = poll.indicators,
                                    mode = poll.mode,
                                ),
                                liveMode = poll.mode,
                                liveStatus = poll.status,
                            )
                        } else if (poll.mode != state.liveMode || poll.status != state.liveStatus) {
                            state.copy(liveMode = poll.mode, liveStatus = poll.status)
                        } else {
                            state
                        }
                    }
                }
            }
        }
    }

    private fun startWatchlistQuoteLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(10_000L)
                if (_uiState.value.activeTab == AppTab.WATCHLIST) {
                    refreshQuotes()
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        chartJob?.cancel()
        livePollJob?.cancel()
        searchJob?.cancel()
        quotesJob?.cancel()
        viewModelScope.launch { RustBridge.stopStream() }
    }
}
