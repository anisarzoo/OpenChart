package app.degenview.android.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class WatchlistStore(context: Context) {
    private val prefs = context.getSharedPreferences("degenview_prefs", Context.MODE_PRIVATE)

    fun loadLists(): List<WatchlistList> {
        val raw = prefs.getString(KEY_WATCHLIST_LISTS, null) ?: return DEFAULT_LISTS
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val itemsArr = o.getJSONArray("items")
                    val items = buildList(itemsArr.length()) {
                        for (j in 0 until itemsArr.length()) {
                            val it = itemsArr.getJSONObject(j)
                            add(
                                WatchlistEntry(
                                    sourceSlug = it.getString("source"),
                                    sourceName = it.getString("sourceName"),
                                    symbol = it.getString("symbol"),
                                    shortName = it.getString("shortName"),
                                    subtitle = it.optString("subtitle", ""),
                                    flagged = it.optBoolean("flagged", false),
                                )
                            )
                        }
                    }
                    add(
                        WatchlistList(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            items = items,
                        )
                    )
                }
            }.ifEmpty { DEFAULT_LISTS }
        }.getOrDefault(DEFAULT_LISTS)
    }

    fun saveLists(lists: List<WatchlistList>) {
        val arr = JSONArray()
        for (list in lists) {
            val itemsArr = JSONArray()
            for (item in list.items) {
                itemsArr.put(
                    JSONObject().apply {
                        put("source", item.sourceSlug)
                        put("sourceName", item.sourceName)
                        put("symbol", item.symbol)
                        put("shortName", item.shortName)
                        put("subtitle", item.subtitle)
                        put("flagged", item.flagged)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", list.id)
                    put("name", list.name)
                    put("items", itemsArr)
                }
            )
        }
        prefs.edit().putString(KEY_WATCHLIST_LISTS, arr.toString()).apply()
    }

    fun loadSelectedListId(): String =
        prefs.getString(KEY_SELECTED_LIST_ID, DEFAULT_LISTS.first().id) ?: DEFAULT_LISTS.first().id

    fun saveSelectedListId(id: String) {
        prefs.edit().putString(KEY_SELECTED_LIST_ID, id).apply()
    }

    fun loadActiveSelection(): Triple<String, String, String> {
        val src = prefs.getString(KEY_ACTIVE_SOURCE, "BINANCE") ?: "BINANCE"
        val sym = prefs.getString(KEY_ACTIVE_SYMBOL, "DOTUSDT.P") ?: "DOTUSDT.P"
        val tf = prefs.getString(KEY_ACTIVE_TF, "4h") ?: "4h"
        return Triple(src, sym, tf)
    }

    fun saveActiveSelection(sourceSlug: String, symbol: String, timeframe: String) {
        prefs.edit()
            .putString(KEY_ACTIVE_SOURCE, sourceSlug)
            .putString(KEY_ACTIVE_SYMBOL, symbol)
            .putString(KEY_ACTIVE_TF, timeframe)
            .apply()
    }

    fun loadIndicatorSettings(): IndicatorSettings {
        return IndicatorSettings(
            showOrderBlocks = prefs.getBoolean("ind_ob", true),
            showRsiMulti = prefs.getBoolean("ind_rsi_multi", true),
            showConsensusSignals = prefs.getBoolean("ind_consensus", true),
            showPatterns = prefs.getBoolean("ind_patterns", true),
            showEmas = prefs.getBoolean("ind_emas", false),
            showSupertrend = prefs.getBoolean("ind_supertrend", false),
            showVolume = prefs.getBoolean("ind_volume", true),
            logarithmic = prefs.getBoolean("ind_log", false),
            collapseChartLegend = prefs.getBoolean("ind_collapse_legend", false),
        )
    }

    fun saveIndicatorSettings(settings: IndicatorSettings) {
        prefs.edit()
            .putBoolean("ind_ob", settings.showOrderBlocks)
            .putBoolean("ind_rsi_multi", settings.showRsiMulti)
            .putBoolean("ind_consensus", settings.showConsensusSignals)
            .putBoolean("ind_patterns", settings.showPatterns)
            .putBoolean("ind_emas", settings.showEmas)
            .putBoolean("ind_supertrend", settings.showSupertrend)
            .putBoolean("ind_volume", settings.showVolume)
            .putBoolean("ind_log", settings.logarithmic)
            .putBoolean("ind_collapse_legend", settings.collapseChartLegend)
            .apply()
    }

    fun loadDrawings(marketKey: String): List<ChartDrawing> {
        val raw = prefs.getString("drawings_$marketKey", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val tool = DrawToolType.entries.firstOrNull { it.name == o.getString("tool") }
                        ?: continue
                    if (tool.isTemporary || tool == DrawToolType.NONE || tool == DrawToolType.ERASER) continue
                    val ptsArr = o.getJSONArray("points")
                    val pts = buildList(ptsArr.length()) {
                        for (j in 0 until ptsArr.length()) {
                            val p = ptsArr.getJSONObject(j)
                            add(ChartPoint(timeMs = p.getLong("t"), price = p.getDouble("p")))
                        }
                    }
                    val patternName = o.optString("pattern", LinePattern.SOLID.name)
                    val linePattern = LinePattern.entries.firstOrNull { it.name == patternName } ?: LinePattern.SOLID
                    val fibArr = o.optJSONArray("fibLevels")
                    val fibLevels = if (fibArr != null && fibArr.length() > 0) {
                        buildList(fibArr.length()) {
                            for (k in 0 until fibArr.length()) add(fibArr.getDouble(k))
                        }
                    } else DEFAULT_FIB_LEVELS
                    add(
                        ChartDrawing(
                            id = o.getString("id"),
                            tool = tool,
                            points = pts,
                            colorArgb = o.optLong("color", 0xFFE8ECF2L),
                            lineWidthDp = o.optDouble("width", 2.0).toFloat().coerceIn(1f, 8f),
                            linePattern = linePattern,
                            extendLeft = o.optBoolean("extendLeft", false),
                            extendRight = o.optBoolean("extendRight", false),
                            showFill = o.optBoolean("showFill", true),
                            fillAlpha = o.optDouble("fillAlpha", 0.16).toFloat().coerceIn(0f, 0.7f),
                            locked = o.optBoolean("locked", false),
                            visible = o.optBoolean("visible", true),
                            labelText = o.optString("label", ""),
                            fibLevels = fibLevels,
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveDrawings(marketKey: String, drawings: List<ChartDrawing>) {
        val arr = JSONArray()
        for (d in drawings) {
            if (d.tool.isTemporary) continue
            val ptsArr = JSONArray()
            for (p in d.points) {
                ptsArr.put(
                    JSONObject().apply {
                        put("t", p.timeMs)
                        put("p", p.price)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("tool", d.tool.name)
                    put("points", ptsArr)
                    put("color", d.colorArgb)
                    put("width", d.lineWidthDp.toDouble())
                    put("pattern", d.linePattern.name)
                    put("extendLeft", d.extendLeft)
                    put("extendRight", d.extendRight)
                    put("showFill", d.showFill)
                    put("fillAlpha", d.fillAlpha.toDouble())
                    put("locked", d.locked)
                    put("visible", d.visible)
                    put("label", d.labelText)
                    if (d.fibLevels != DEFAULT_FIB_LEVELS) {
                        val fa = JSONArray()
                        d.fibLevels.forEach { fa.put(it) }
                        put("fibLevels", fa)
                    }
                }
            )
        }
        prefs.edit().putString("drawings_$marketKey", arr.toString()).apply()
    }

    fun loadDrawingPrefs(): DrawingPreferences {
        val magName = prefs.getString("draw_magnet", MagnetMode.OFF.name)
        val magnet = MagnetMode.entries.firstOrNull { it.name == magName } ?: MagnetMode.OFF
        val keep = prefs.getBoolean("draw_keep", false)
        val hide = prefs.getBoolean("draw_hide_all", false)
        val lock = prefs.getBoolean("draw_lock_all", false)
        val favRaw = prefs.getString("draw_favorites", null)
        val favs = if (favRaw != null) {
            runCatching {
                val arr = JSONArray(favRaw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        DrawToolType.entries.firstOrNull { it.name == arr.getString(i) }?.let { t ->
                            if (t != DrawToolType.NONE && t != DrawToolType.ERASER) add(t)
                        }
                    }
                }.distinct()
            }.getOrDefault(DEFAULT_FAVORITE_TOOLS)
        } else DEFAULT_FAVORITE_TOOLS
        return DrawingPreferences(
            magnetMode = magnet,
            keepDrawing = keep,
            hideAllDrawings = hide,
            lockAllDrawings = lock,
            favorites = favs,
        )
    }

    fun saveDrawingPrefs(dp: DrawingPreferences) {
        val favArr = JSONArray()
        dp.favorites.forEach { favArr.put(it.name) }
        prefs.edit()
            .putString("draw_magnet", dp.magnetMode.name)
            .putBoolean("draw_keep", dp.keepDrawing)
            .putBoolean("draw_hide_all", dp.hideAllDrawings)
            .putBoolean("draw_lock_all", dp.lockAllDrawings)
            .putString("draw_favorites", favArr.toString())
            .apply()
    }

    fun saveApiKey(provider: String, keyA: String, keyB: String = "") {
        prefs.edit()
            .putString("key_${provider}_a", keyA)
            .putString("key_${provider}_b", keyB)
            .apply()
    }

    fun loadApiKey(provider: String): Pair<String, String> {
        val a = prefs.getString("key_${provider}_a", "") ?: ""
        val b = prefs.getString("key_${provider}_b", "") ?: ""
        return a to b
    }

    companion object {
        private const val KEY_WATCHLIST_LISTS = "watchlist_lists_v2"
        private const val KEY_SELECTED_LIST_ID = "selected_list_id"
        private const val KEY_ACTIVE_SOURCE = "active_source"
        private const val KEY_ACTIVE_SYMBOL = "active_symbol"
        private const val KEY_ACTIVE_TF = "active_tf"

        val DEFAULT_LISTS = listOf(
            WatchlistList(
                id = "perps",
                name = "Perps",
                items = listOf(
                    WatchlistEntry("BINANCE", "Binance", "BTCUSDT.P", "BTCUSDT.P", "Bitcoin / TetherUS PERP", flagged = true),
                    WatchlistEntry("BINANCE", "Binance", "ETHUSDT.P", "ETHUSDT.P", "Ethereum / TetherUS PERP", flagged = true),
                    WatchlistEntry("BINANCE", "Binance", "AVAXUSDT.P", "AVAXUSDT.P", "Avalanche / TetherUS PERP"),
                    WatchlistEntry("BINANCE", "Binance", "INJUSDT.P", "INJUSDT.P", "Injective / TetherUS PERP"),
                    WatchlistEntry("BINANCE", "Binance", "DOTUSDT.P", "DOTUSDT.P", "Polkadot / TetherUS PERP", flagged = true),
                    WatchlistEntry("BINANCE", "Binance", "SOLUSDT.P", "SOLUSDT.P", "Solana / TetherUS PERP"),
                    WatchlistEntry("BINANCE", "Binance", "FETUSDT.P", "FETUSDT.P", "Fetch.AI / TetherUS PERP"),
                ),
            ),
            WatchlistList(
                id = "crypto",
                name = "Crypto Spot",
                items = listOf(
                    WatchlistEntry("BINANCE", "Binance", "BTCUSDT", "BTCUSDT", "Bitcoin / TetherUS"),
                    WatchlistEntry("BINANCE", "Binance", "ETHUSDT", "ETHUSDT", "Ethereum / TetherUS"),
                    WatchlistEntry("BINANCE", "Binance", "SOLUSDT", "SOLUSDT", "Solana / TetherUS"),
                    WatchlistEntry("BINANCE", "Binance", "AVAXUSDT", "AVAXUSDT", "Avalanche / TetherUS"),
                    WatchlistEntry("CRYPTOCAP", "CRYPTOCAP", "TOTAL", "TOTAL", "Crypto Total Market Cap"),
                    WatchlistEntry("CRYPTOCAP", "CRYPTOCAP", "BTC.D", "BTC.D", "Bitcoin Dominance %"),
                ),
            ),
            WatchlistList(
                id = "stocks",
                name = "Stocks & Indices",
                items = listOf(
                    WatchlistEntry("YAHOO", "Yahoo Finance", "AAPL", "AAPL", "Apple Inc."),
                    WatchlistEntry("YAHOO", "Yahoo Finance", "NVDA", "NVDA", "NVIDIA Corp."),
                    WatchlistEntry("YAHOO", "Yahoo Finance", "MSFT", "MSFT", "Microsoft Corp."),
                    WatchlistEntry("YAHOO", "Yahoo Finance", "^GSPC", "^GSPC", "S&P 500 Index"),
                    WatchlistEntry("YAHOO", "Yahoo Finance", "^IXIC", "^IXIC", "NASDAQ Composite"),
                ),
            ),
        )
    }
}
