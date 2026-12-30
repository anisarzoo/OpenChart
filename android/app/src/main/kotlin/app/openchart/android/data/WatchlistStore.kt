package app.openchart.android.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class WatchlistStore(context: Context) {
    private val prefs = context.getSharedPreferences("openchart_prefs", Context.MODE_PRIVATE)
    private val keyPrefs = context.getSharedPreferences("openchart_secure_keys", Context.MODE_PRIVATE)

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

    fun loadCustomTimeframes(): List<String> {
        val raw = prefs.getString(KEY_CUSTOM_TIMEFRAMES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val tf = arr.optString(i).trim()
                    if (tf.isNotEmpty()) add(tf)
                }
            }.distinct().take(MAX_CUSTOM_TIMEFRAMES)
        }.getOrDefault(emptyList())
    }

    fun saveCustomTimeframes(timeframes: List<String>) {
        val arr = JSONArray()
        for (tf in timeframes.distinct().take(MAX_CUSTOM_TIMEFRAMES)) {
            arr.put(tf)
        }
        prefs.edit().putString(KEY_CUSTOM_TIMEFRAMES, arr.toString()).apply()
    }

    fun loadRecentSearches(): List<String> {
        val raw = prefs.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val q = arr.optString(i).trim()
                    if (q.isNotEmpty()) add(q)
                }
            }.distinct().take(MAX_RECENT_SEARCHES)
        }.getOrDefault(emptyList())
    }

    fun saveRecentSearches(queries: List<String>) {
        val arr = JSONArray()
        for (q in queries.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_RECENT_SEARCHES)) {
            arr.put(q)
        }
        prefs.edit().putString(KEY_RECENT_SEARCHES, arr.toString()).apply()
    }

    fun loadUserPineScripts(): List<UserPineScript> {
        val raw = prefs.getString(KEY_USER_PINE_SCRIPTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        UserPineScript(
                            id = o.getString("id"),
                            name = o.optString("name", "Untitled Script"),
                            overlay = o.optBoolean("overlay", false),
                            source = o.getString("source"),
                            updatedAtMs = o.optLong("updatedAt", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveUserPineScripts(scripts: List<UserPineScript>) {
        val arr = JSONArray()
        scripts.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("overlay", s.overlay)
                    put("source", s.source)
                    put("updatedAt", s.updatedAtMs)
                },
            )
        }
        prefs.edit().putString(KEY_USER_PINE_SCRIPTS, arr.toString()).apply()
    }

    fun loadActivePineScripts(): List<ActivePineScript> {
        val raw = prefs.getString(KEY_ACTIVE_PINE_SCRIPTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ActivePineScript(
                            id = o.getString("id"),
                            name = o.optString("name", "Script"),
                            source = o.getString("source"),
                            isBundled = o.optBoolean("isBundled", false),
                            overlay = o.optBoolean("overlay", false),
                            inputsJson = o.optString("inputsJson", "{}"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveActivePineScripts(scripts: List<ActivePineScript>) {
        val arr = JSONArray()
        scripts.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("source", s.source)
                    put("isBundled", s.isBundled)
                    put("overlay", s.overlay)
                    put("inputsJson", s.inputsJson)
                },
            )
        }
        prefs.edit().putString(KEY_ACTIVE_PINE_SCRIPTS, arr.toString()).apply()
    }

    fun loadIndicatorSettings(): IndicatorSettings {
        val typeName = prefs.getString("ind_chart_type", ChartType.CANDLES.name)
        val chartType = ChartType.entries.firstOrNull { it.name == typeName } ?: ChartType.CANDLES
        val gridMode = GridMode.entries.firstOrNull { it.name == prefs.getString("style_grid", GridMode.BOTH.name) } ?: GridMode.BOTH
        val chStyle = CrosshairStyle.entries.firstOrNull { it.name == prefs.getString("style_crosshair", CrosshairStyle.DASHED.name) } ?: CrosshairStyle.DASHED
        val palette = CandlePalette.entries.firstOrNull { it.name == prefs.getString("style_palette", CandlePalette.CLASSIC.name) } ?: CandlePalette.CLASSIC
        val bg = CanvasBgPreset.entries.firstOrNull { it.name == prefs.getString("style_bg", CanvasBgPreset.THEME.name) } ?: CanvasBgPreset.THEME
        val scaleMode = PriceScaleMode.entries.firstOrNull { it.name == prefs.getString("style_scale", PriceScaleMode.REGULAR.name) } ?: PriceScaleMode.REGULAR
        val style = ChartStyleConfig(
            gridMode = gridMode,
            crosshairStyle = chStyle,
            candlePalette = palette,
            canvasBg = bg,
            showCountdown = prefs.getBoolean("style_countdown", true),
            showOhlcv = prefs.getBoolean("style_ohlcv", true),
            showWatermark = prefs.getBoolean("style_watermark", true),
            rsiHeightFraction = prefs.getFloat("style_rsi_frac", 0.25f).coerceIn(0.12f, 0.72f),
            rsiCollapsed = prefs.getBoolean("style_rsi_collapsed", false),
            rsiMaximized = prefs.getBoolean("style_rsi_maximized", false),
            volumeOpacity = prefs.getFloat("style_vol_alpha", 0.22f).coerceIn(0.05f, 0.80f),
            obFillOpacity = prefs.getFloat("style_ob_alpha", 0.20f).coerceIn(0.05f, 0.65f),
            ema20ColorArgb = prefs.getLong("style_ema20_col", 0xFFF59E0BL),
            ema50ColorArgb = prefs.getLong("style_ema50_col", 0xFFA78BFAL),
            ema200ColorArgb = prefs.getLong("style_ema200_col", 0xFFE2E8F0L),
            rsiColorArgb = prefs.getLong("style_rsi_col", 0xFF9C6ADEL),
            scaleMode = scaleMode,
        )
        val params = IndicatorParams(
            obSwingLength = prefs.getInt("param_ob_swing", 5).coerceIn(2, 20),
            obBullLimit = prefs.getInt("param_ob_bull", 3).coerceIn(1, 10),
            obBearLimit = prefs.getInt("param_ob_bear", 3).coerceIn(1, 10),
            obUseBody = prefs.getBoolean("param_ob_body", false),
            rsiLength = prefs.getInt("param_rsi_len", 21).coerceIn(2, 100),
            rsiSteps = prefs.getInt("param_rsi_steps", 7).coerceIn(2, 20),
            rsiOverbought = prefs.getFloat("param_rsi_ob", 80f).toDouble(),
            rsiOversold = prefs.getFloat("param_rsi_os", 20f).toDouble(),
            emaFast = prefs.getInt("param_ema_fast", 20).coerceIn(2, 200),
            emaMid = prefs.getInt("param_ema_mid", 50).coerceIn(5, 300),
            emaSlow = prefs.getInt("param_ema_slow", 200).coerceIn(10, 500),
            supertrendPeriod = prefs.getInt("param_st_len", 10).coerceIn(2, 50),
            supertrendMult = prefs.getFloat("param_st_mult", 3.0f).toDouble(),
            showMitigatedObs = prefs.getBoolean("param_ob_mitigated", false),
            consensusMode = prefs.getString("param_cons_mode", "balanced") ?: "balanced",
        )
        val customMas = prefs.getString("ind_custom_mas", null)?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val t = CustomMaType.entries.firstOrNull { it.name == o.optString("type") } ?: continue
                        val period = o.optInt("period", 20).coerceIn(2, 500)
                        val id = o.optString("id").ifBlank { "${t.name}_${period}_$i" }
                        add(CustomMaConfig(id = id, type = t, period = period, colorArgb = o.optLong("color", 0xFFD4A373L)))
                    }
                }
            }.getOrDefault(emptyList())
        }.orEmpty()
        val favInds = prefs.getString("ind_favorites", null)?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                buildSet {
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i).trim()
                        if (id.isNotEmpty()) add(id)
                    }
                }
            }.getOrDefault(emptySet())
        }.orEmpty()
        return IndicatorSettings(
            showOrderBlocks = prefs.getBoolean("ind_ob", true),
            showRsiMulti = prefs.getBoolean("ind_rsi_multi", true),
            showConsensusSignals = prefs.getBoolean("ind_consensus", false),
            showPatterns = prefs.getBoolean("ind_patterns", true),
            showEmas = prefs.getBoolean("ind_emas", false),
            showSupertrend = prefs.getBoolean("ind_supertrend", false),
            showVolume = prefs.getBoolean("ind_volume", true),
            showBollinger = prefs.getBoolean("ind_bb", false),
            showVwap = prefs.getBoolean("ind_vwap", false),
            showMacd = prefs.getBoolean("ind_macd", false),
            showIchimoku = prefs.getBoolean("ind_ichimoku", false),
            showKeltner = prefs.getBoolean("ind_keltner", false),
            showDonchian = prefs.getBoolean("ind_donchian", false),
            showStochRsi = prefs.getBoolean("ind_stoch_rsi", false),
            showAtr = prefs.getBoolean("ind_atr", false),
            showObv = prefs.getBoolean("ind_obv", false),
            customMas = customMas,
            favoriteIndicators = favInds,
            logarithmic = prefs.getBoolean("ind_log", false),
            collapseChartLegend = prefs.getBoolean("ind_collapse_legend", false),
            chartType = chartType,
            style = style,
            params = params,
        )
    }

    fun saveIndicatorSettings(settings: IndicatorSettings) {
        val st = settings.style
        val p = settings.params
        prefs.edit()
            .putBoolean("ind_ob", settings.showOrderBlocks)
            .putBoolean("ind_rsi_multi", settings.showRsiMulti)
            .putBoolean("ind_consensus", settings.showConsensusSignals)
            .putBoolean("ind_patterns", settings.showPatterns)
            .putBoolean("ind_emas", settings.showEmas)
            .putBoolean("ind_supertrend", settings.showSupertrend)
            .putBoolean("ind_volume", settings.showVolume)
            .putBoolean("ind_bb", settings.showBollinger)
            .putBoolean("ind_vwap", settings.showVwap)
            .putBoolean("ind_macd", settings.showMacd)
            .putBoolean("ind_ichimoku", settings.showIchimoku)
            .putBoolean("ind_keltner", settings.showKeltner)
            .putBoolean("ind_donchian", settings.showDonchian)
            .putBoolean("ind_stoch_rsi", settings.showStochRsi)
            .putBoolean("ind_atr", settings.showAtr)
            .putBoolean("ind_obv", settings.showObv)
            .putString(
                "ind_custom_mas",
                JSONArray().apply {
                    settings.customMas.forEach { ma ->
                        put(
                            JSONObject().apply {
                                put("id", ma.id)
                                put("type", ma.type.name)
                                put("period", ma.period.coerceIn(2, 500))
                                put("color", ma.colorArgb)
                            },
                        )
                    }
                }.toString(),
            )
            .putString(
                "ind_favorites",
                JSONArray().apply { settings.favoriteIndicators.forEach { put(it) } }.toString(),
            )
            .putBoolean("ind_log", settings.logarithmic)
            .putBoolean("ind_collapse_legend", settings.collapseChartLegend)
            .putString("ind_chart_type", settings.chartType.name)
            .putString("style_grid", st.gridMode.name)
            .putString("style_crosshair", st.crosshairStyle.name)
            .putString("style_palette", st.candlePalette.name)
            .putString("style_bg", st.canvasBg.name)
            .putBoolean("style_countdown", st.showCountdown)
            .putBoolean("style_ohlcv", st.showOhlcv)
            .putBoolean("style_watermark", st.showWatermark)
            .putFloat("style_rsi_frac", st.rsiHeightFraction.coerceIn(0.12f, 0.72f))
            .putBoolean("style_rsi_collapsed", st.rsiCollapsed)
            .putBoolean("style_rsi_maximized", st.rsiMaximized)
            .putFloat("style_vol_alpha", st.volumeOpacity.coerceIn(0.05f, 0.80f))
            .putFloat("style_ob_alpha", st.obFillOpacity.coerceIn(0.05f, 0.65f))
            .putLong("style_ema20_col", st.ema20ColorArgb)
            .putLong("style_ema50_col", st.ema50ColorArgb)
            .putLong("style_ema200_col", st.ema200ColorArgb)
            .putLong("style_rsi_col", st.rsiColorArgb)
            .putString("style_scale", st.scaleMode.name)
            .putInt("param_ob_swing", p.obSwingLength)
            .putInt("param_ob_bull", p.obBullLimit)
            .putInt("param_ob_bear", p.obBearLimit)
            .putBoolean("param_ob_body", p.obUseBody)
            .putInt("param_rsi_len", p.rsiLength)
            .putInt("param_rsi_steps", p.rsiSteps)
            .putFloat("param_rsi_ob", p.rsiOverbought.toFloat())
            .putFloat("param_rsi_os", p.rsiOversold.toFloat())
            .putInt("param_ema_fast", p.emaFast)
            .putInt("param_ema_mid", p.emaMid)
            .putInt("param_ema_slow", p.emaSlow)
            .putInt("param_st_len", p.supertrendPeriod)
            .putFloat("param_st_mult", p.supertrendMult.toFloat())
            .putBoolean("param_ob_mitigated", p.showMitigatedObs)
            .putString("param_cons_mode", p.consensusMode)
            .apply()
    }

    fun loadToolStyles(): Map<DrawToolType, DrawingStylePreset> {
        val raw = prefs.getString("draw_tool_styles", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<DrawToolType, DrawingStylePreset>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val tool = DrawToolType.entries.firstOrNull { it.name == k } ?: continue
                val so = obj.optJSONObject(k) ?: continue
                val pat = LinePattern.entries.firstOrNull { it.name == so.optString("p") } ?: LinePattern.SOLID
                out[tool] = DrawingStylePreset(
                    colorArgb = so.optLong("c", 0xFFE8ECF2L),
                    lineWidthDp = so.optDouble("w", 2.0).toFloat().coerceIn(1f, 8f),
                    linePattern = pat,
                )
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun saveToolStyles(styles: Map<DrawToolType, DrawingStylePreset>) {
        val obj = JSONObject()
        for ((tool, preset) in styles) {
            obj.put(
                tool.name,
                JSONObject().apply {
                    put("c", preset.colorArgb)
                    put("w", preset.lineWidthDp.toDouble())
                    put("p", preset.linePattern.name)
                },
            )
        }
        prefs.edit().putString("draw_tool_styles", obj.toString()).apply()
    }

    fun loadThemeMode(): AppThemeMode {
        val name = prefs.getString(KEY_THEME_MODE, AppThemeMode.DARK.name)
        return AppThemeMode.entries.firstOrNull { it.name == name } ?: AppThemeMode.DARK
    }

    fun saveThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun loadWatchlistSort(): WatchlistSort {
        val name = prefs.getString(KEY_WATCHLIST_SORT, WatchlistSort.CUSTOM.name)
        return WatchlistSort.entries.firstOrNull { it.name == name } ?: WatchlistSort.CUSTOM
    }

    fun saveWatchlistSort(sort: WatchlistSort) {
        prefs.edit().putString(KEY_WATCHLIST_SORT, sort.name).apply()
    }

    fun loadPriceAlerts(): List<PriceAlert> {
        val raw = prefs.getString(KEY_PRICE_ALERTS, null) ?: return emptyList()
        return runCatching { BackupCodec.decodeAlerts(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun savePriceAlerts(alerts: List<PriceAlert>) {
        prefs.edit().putString(KEY_PRICE_ALERTS, BackupCodec.encodeAlerts(alerts).toString()).apply()
    }

    fun loadNotificationPrefs(): NotificationPrefs {
        val raw = prefs.getString(KEY_NOTIFICATION_PREFS, null) ?: return NotificationPrefs()
        return runCatching { BackupCodec.decodeNotificationPrefs(JSONObject(raw)) }.getOrDefault(NotificationPrefs())
    }

    fun saveNotificationPrefs(np: NotificationPrefs) {
        prefs.edit().putString(KEY_NOTIFICATION_PREFS, BackupCodec.encodeNotificationPrefs(np).toString()).apply()
    }

    fun loadAlertHistory(): List<AlertHistoryEntry> {
        val raw = prefs.getString(KEY_ALERT_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val type = SignalAlertType.entries.firstOrNull { it.name == o.optString("type") } ?: SignalAlertType.PRICE
                    val price = if (o.isNull("price")) null else o.optDouble("price", Double.NaN).takeIf { it.isFinite() }
                    add(
                        AlertHistoryEntry(
                            id = o.optString("id"),
                            type = type,
                            sourceSlug = o.optString("source"),
                            symbol = o.optString("symbol"),
                            timeframe = o.optString("tf", ""),
                            title = o.optString("title"),
                            message = o.optString("message"),
                            price = price,
                            timestampMs = o.optLong("ts", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAlertHistory(entries: List<AlertHistoryEntry>) {
        val arr = JSONArray()
        for (e in entries.take(MAX_ALERT_HISTORY)) {
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("type", e.type.name)
                    put("source", e.sourceSlug)
                    put("symbol", e.symbol)
                    put("tf", e.timeframe)
                    put("title", e.title)
                    put("message", e.message)
                    if (e.price != null && e.price.isFinite()) put("price", e.price) else put("price", JSONObject.NULL)
                    put("ts", e.timestampMs)
                },
            )
        }
        prefs.edit().putString(KEY_ALERT_HISTORY, arr.toString()).apply()
    }

    fun loadSignalDedup(): Map<String, Long> {
        val raw = prefs.getString(KEY_SIGNAL_DEDUP, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, Long>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = obj.optLong(k, 0L)
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun saveSignalDedup(map: Map<String, Long>) {
        val pruned = if (map.size > 400) {
            map.entries.sortedByDescending { it.value }.take(300)
        } else {
            map.entries
        }
        val obj = JSONObject()
        for ((k, v) in pruned) {
            obj.put(k, v)
        }
        prefs.edit().putString(KEY_SIGNAL_DEDUP, obj.toString()).apply()
    }

    fun loadAllDrawings(): Map<String, List<ChartDrawing>> {
        val prefix = "drawings_"
        val out = mutableMapOf<String, List<ChartDrawing>>()
        for ((k, _) in prefs.all) {
            if (k.startsWith(prefix)) {
                val marketKey = k.removePrefix(prefix)
                val list = loadDrawings(marketKey)
                if (list.isNotEmpty()) out[marketKey] = list
            }
        }
        return out
    }

    fun replaceAllDrawings(drawingsByMarket: Map<String, List<ChartDrawing>>) {
        val editor = prefs.edit()
        for ((k, _) in prefs.all) {
            if (k.startsWith("drawings_")) editor.remove(k)
        }
        for ((marketKey, list) in drawingsByMarket) {
            if (list.isNotEmpty()) {
                editor.putString("drawings_$marketKey", BackupCodec.encodeDrawings(list).toString())
            }
        }
        editor.apply()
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
        val editor = keyPrefs.edit()
        writeEncryptedSecret(editor, "enc_${provider}_a", keyA.trim())
        writeEncryptedSecret(editor, "enc_${provider}_b", keyB.trim())
        editor.apply()
        // Always ensure legacy plaintext entries are removed.
        prefs.edit()
            .remove("key_${provider}_a")
            .remove("key_${provider}_b")
            .apply()
    }

    fun loadApiKey(provider: String): Pair<String, String> {
        val legacyA = prefs.getString("key_${provider}_a", null)
        val legacyB = prefs.getString("key_${provider}_b", null)
        if (!legacyA.isNullOrBlank() || !legacyB.isNullOrBlank()) {
            saveApiKey(provider, legacyA.orEmpty(), legacyB.orEmpty())
        } else if (legacyA != null || legacyB != null) {
            prefs.edit().remove("key_${provider}_a").remove("key_${provider}_b").apply()
        }
        val a = readEncryptedSecret("enc_${provider}_a")
        val b = readEncryptedSecret("enc_${provider}_b")
        return a to b
    }

    private fun getOrCreateAesKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun writeEncryptedSecret(editor: android.content.SharedPreferences.Editor, key: String, value: String) {
        if (value.isEmpty()) {
            editor.remove(key)
            return
        }
        runCatching {
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
            val iv = cipher.iv
            val ct = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + ct.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(ct, 0, combined, 1 + iv.size, ct.size)
            editor.putString(key, Base64.encodeToString(combined, Base64.NO_WRAP))
        }.onFailure {
            editor.remove(key)
        }
    }

    private fun readEncryptedSecret(key: String): String {
        val encoded = keyPrefs.getString(key, null) ?: return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 14) return ""
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen !in 12..16 || combined.size <= 1 + ivLen) return ""
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ct = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrDefault("")
    }

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "openchart_api_keys_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_WATCHLIST_LISTS = "watchlist_lists_v2"
        private const val KEY_SELECTED_LIST_ID = "selected_list_id"
        private const val KEY_ACTIVE_SOURCE = "active_source"
        private const val KEY_ACTIVE_SYMBOL = "active_symbol"
        private const val KEY_ACTIVE_TF = "active_tf"
        private const val KEY_THEME_MODE = "app_theme_mode"
        private const val KEY_WATCHLIST_SORT = "watchlist_sort"
        private const val KEY_PRICE_ALERTS = "price_alerts_v1"
        private const val KEY_NOTIFICATION_PREFS = "notification_prefs_v1"
        private const val KEY_ALERT_HISTORY = "alert_history_v1"
        private const val KEY_SIGNAL_DEDUP = "signal_dedup_v1"
        private const val KEY_CUSTOM_TIMEFRAMES = "custom_timeframes_v1"
        private const val KEY_RECENT_SEARCHES = "recent_searches_v1"
        private const val KEY_USER_PINE_SCRIPTS = "user_pine_scripts_v1"
        private const val KEY_ACTIVE_PINE_SCRIPTS = "active_pine_scripts_v1"
        private const val MAX_CUSTOM_TIMEFRAMES = 12
        private const val MAX_RECENT_SEARCHES = 8
        private const val MAX_ALERT_HISTORY = 100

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
