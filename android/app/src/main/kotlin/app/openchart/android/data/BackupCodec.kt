package app.openchart.android.data

import org.json.JSONArray
import org.json.JSONObject

// Portable backup payload. Deliberately excludes all API keys and secrets.
data class OpenChartBackup(
    val lists: List<WatchlistList>,
    val settings: IndicatorSettings,
    val drawingPrefs: DrawingPreferences,
    val drawingsByMarket: Map<String, List<ChartDrawing>>,
    val themeMode: AppThemeMode,
    val watchlistSort: WatchlistSort,
    val priceAlerts: List<PriceAlert>,
    val notificationPrefs: NotificationPrefs = NotificationPrefs(),
    val customTimeframes: List<String> = emptyList(),
)

object BackupCodec {
    const val SCHEMA_VERSION = 1

    fun encode(backup: OpenChartBackup): String {
        val root = JSONObject().apply {
            put("app", "OpenChart")
            put("version", SCHEMA_VERSION)
            put("themeMode", backup.themeMode.name)
            put("watchlistSort", backup.watchlistSort.name)
            put("lists", encodeLists(backup.lists))
            put("settings", encodeSettings(backup.settings))
            put("drawingPrefs", encodeDrawingPrefs(backup.drawingPrefs))
            put("alerts", encodeAlerts(backup.priceAlerts))
            put("notificationPrefs", encodeNotificationPrefs(backup.notificationPrefs))
            put("customTimeframes", JSONArray().apply { backup.customTimeframes.forEach { put(it) } })
            val drawingsObj = JSONObject()
            for ((marketKey, list) in backup.drawingsByMarket) {
                if (list.isNotEmpty()) {
                    drawingsObj.put(marketKey, encodeDrawings(list))
                }
            }
            put("drawingsByMarket", drawingsObj)
        }
        return root.toString(2)
    }

    fun decode(rawJson: String): Result<OpenChartBackup> = runCatching {
        val root = JSONObject(rawJson)
        val app = root.optString("app", "")
        require(app == "OpenChart") { "Not an OpenChart backup file" }
        val version = root.optInt("version", 0)
        require(version in 1..SCHEMA_VERSION) { "Unsupported backup version: $version" }

        val lists = root.optJSONArray("lists")?.let(::decodeLists).orEmpty()
            .ifEmpty { WatchlistStore.DEFAULT_LISTS }
        val settings = root.optJSONObject("settings")?.let(::decodeSettings) ?: IndicatorSettings()
        val drawingPrefs = root.optJSONObject("drawingPrefs")?.let(::decodeDrawingPrefs) ?: DrawingPreferences()
        val themeMode = AppThemeMode.entries.firstOrNull { it.name == root.optString("themeMode") } ?: AppThemeMode.DARK
        val watchlistSort = WatchlistSort.entries.firstOrNull { it.name == root.optString("watchlistSort") } ?: WatchlistSort.CUSTOM
        val alerts = root.optJSONArray("alerts")?.let(::decodeAlerts).orEmpty()
        val notificationPrefs = root.optJSONObject("notificationPrefs")?.let(::decodeNotificationPrefs) ?: NotificationPrefs()
        val customTimeframes = root.optJSONArray("customTimeframes")?.let { arr ->
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val tf = arr.optString(i).trim()
                    if (tf.isNotEmpty()) add(tf)
                }
            }.distinct().take(12)
        }.orEmpty()
        val drawingsByMarket = mutableMapOf<String, List<ChartDrawing>>()
        val dObj = root.optJSONObject("drawingsByMarket")
        if (dObj != null) {
            val keys = dObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val arr = dObj.optJSONArray(key) ?: continue
                val parsed = decodeDrawings(arr)
                if (parsed.isNotEmpty()) drawingsByMarket[key] = parsed
            }
        }
        OpenChartBackup(
            lists = lists,
            settings = settings,
            drawingPrefs = drawingPrefs,
            drawingsByMarket = drawingsByMarket,
            themeMode = themeMode,
            watchlistSort = watchlistSort,
            priceAlerts = alerts,
            notificationPrefs = notificationPrefs,
            customTimeframes = customTimeframes,
        )
    }

    internal fun encodeLists(lists: List<WatchlistList>): JSONArray = JSONArray().apply {
        for (list in lists) {
            put(
                JSONObject().apply {
                    put("id", list.id)
                    put("name", list.name)
                    put(
                        "items",
                        JSONArray().apply {
                            for (item in list.items) {
                                put(
                                    JSONObject().apply {
                                        put("source", item.sourceSlug)
                                        put("sourceName", item.sourceName)
                                        put("symbol", item.symbol)
                                        put("shortName", item.shortName)
                                        put("subtitle", item.subtitle)
                                        put("flagged", item.flagged)
                                    },
                                )
                            }
                        },
                    )
                },
            )
        }
    }

    internal fun decodeLists(arr: JSONArray): List<WatchlistList> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val itemsArr = o.optJSONArray("items") ?: JSONArray()
            val items = buildList(itemsArr.length()) {
                for (j in 0 until itemsArr.length()) {
                    val it = itemsArr.getJSONObject(j)
                    add(
                        WatchlistEntry(
                            sourceSlug = it.getString("source"),
                            sourceName = it.optString("sourceName", it.getString("source")),
                            symbol = it.getString("symbol"),
                            shortName = it.optString("shortName", it.getString("symbol")),
                            subtitle = it.optString("subtitle", ""),
                            flagged = it.optBoolean("flagged", false),
                        ),
                    )
                }
            }
            add(WatchlistList(id = o.getString("id"), name = o.getString("name"), items = items))
        }
    }

    internal fun encodeDrawings(drawings: List<ChartDrawing>): JSONArray = JSONArray().apply {
        for (d in drawings) {
            if (d.tool.isTemporary) continue
            put(
                JSONObject().apply {
                    put("id", d.id)
                    put("tool", d.tool.name)
                    put(
                        "points",
                        JSONArray().apply {
                            for (p in d.points) {
                                put(JSONObject().apply { put("t", p.timeMs); put("p", p.price) })
                            }
                        },
                    )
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
                        put("fibLevels", JSONArray().apply { d.fibLevels.forEach { put(it) } })
                    }
                },
            )
        }
    }

    internal fun decodeDrawings(arr: JSONArray): List<ChartDrawing> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val tool = DrawToolType.entries.firstOrNull { it.name == o.optString("tool") } ?: continue
            if (tool.isTemporary || tool == DrawToolType.NONE || tool == DrawToolType.ERASER) continue
            val ptsArr = o.optJSONArray("points") ?: continue
            val pts = buildList(ptsArr.length()) {
                for (j in 0 until ptsArr.length()) {
                    val p = ptsArr.getJSONObject(j)
                    add(ChartPoint(timeMs = p.getLong("t"), price = p.getDouble("p")))
                }
            }
            val linePattern = LinePattern.entries.firstOrNull { it.name == o.optString("pattern") } ?: LinePattern.SOLID
            val fibArr = o.optJSONArray("fibLevels")
            val fibLevels = if (fibArr != null && fibArr.length() > 0) {
                buildList(fibArr.length()) { for (k in 0 until fibArr.length()) add(fibArr.getDouble(k)) }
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
                ),
            )
        }
    }

    internal fun encodeAlerts(alerts: List<PriceAlert>): JSONArray = JSONArray().apply {
        for (a in alerts) {
            put(
                JSONObject().apply {
                    put("id", a.id)
                    put("source", a.sourceSlug)
                    put("symbol", a.symbol)
                    put("target", a.targetPrice)
                    put("above", a.above)
                    put("triggered", a.triggered)
                    a.triggeredAtMs?.let { put("triggeredAt", it) }
                    put("createdAt", a.createdAtMs)
                },
            )
        }
    }

    internal fun decodeAlerts(arr: JSONArray): List<PriceAlert> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val target = o.optDouble("target", Double.NaN)
            if (!target.isFinite() || target <= 0.0) continue
            add(
                PriceAlert(
                    id = o.getString("id"),
                    sourceSlug = o.getString("source"),
                    symbol = o.getString("symbol"),
                    targetPrice = target,
                    above = o.optBoolean("above", true),
                    triggered = o.optBoolean("triggered", false),
                    triggeredAtMs = if (o.has("triggeredAt")) o.optLong("triggeredAt") else null,
                    createdAtMs = o.optLong("createdAt", 0L),
                ),
            )
        }
    }

    internal fun encodeNotificationPrefs(np: NotificationPrefs): JSONObject = JSONObject().apply {
        put("buy", np.enableBuySignals)
        put("sell", np.enableSellSignals)
        put("rsi", np.enableRsiExtreme)
        put("obTap", np.enableOrderBlockTap)
        put("pattern", np.enablePatternBreakout)
        put("flaggedOnly", np.flaggedOnly)
        put("cooldownMin", np.cooldownMinutes.coerceAtLeast(0))
        put("bgChecks", np.backgroundChecksEnabled)
    }

    internal fun decodeNotificationPrefs(o: JSONObject): NotificationPrefs = NotificationPrefs(
        enableBuySignals = o.optBoolean("buy", false),
        enableSellSignals = o.optBoolean("sell", false),
        enableRsiExtreme = o.optBoolean("rsi", false),
        enableOrderBlockTap = o.optBoolean("obTap", false),
        enablePatternBreakout = o.optBoolean("pattern", false),
        flaggedOnly = o.optBoolean("flaggedOnly", false),
        cooldownMinutes = o.optInt("cooldownMin", 60).coerceAtLeast(0),
        backgroundChecksEnabled = o.optBoolean("bgChecks", false),
    )

    private fun encodeSettings(s: IndicatorSettings): JSONObject = JSONObject().apply {
        val st = s.style
        val p = s.params
        put("ob", s.showOrderBlocks)
        put("rsi", s.showRsiMulti)
        put("consensus", s.showConsensusSignals)
        put("patterns", s.showPatterns)
        put("emas", s.showEmas)
        put("supertrend", s.showSupertrend)
        put("volume", s.showVolume)
        put("bb", s.showBollinger)
        put("vwap", s.showVwap)
        put("macd", s.showMacd)
        put("ichimoku", s.showIchimoku)
        put("keltner", s.showKeltner)
        put("donchian", s.showDonchian)
        put("stochRsi", s.showStochRsi)
        put("atr", s.showAtr)
        put("obv", s.showObv)
        if (s.customMas.isNotEmpty()) {
            put(
                "customMas",
                JSONArray().apply {
                    s.customMas.forEach { ma ->
                        put(
                            JSONObject().apply {
                                put("id", ma.id)
                                put("type", ma.type.name)
                                put("period", ma.period.coerceIn(2, 500))
                                put("color", ma.colorArgb)
                            },
                        )
                    }
                },
            )
        }
        if (s.favoriteIndicators.isNotEmpty()) {
            put("favIndicators", JSONArray().apply { s.favoriteIndicators.forEach { put(it) } })
        }
        put("log", s.logarithmic)
        put("collapseLegend", s.collapseChartLegend)
        put("chartType", s.chartType.name)
        put("style", JSONObject().apply {
            put("grid", st.gridMode.name)
            put("crosshair", st.crosshairStyle.name)
            put("palette", st.candlePalette.name)
            put("bg", st.canvasBg.name)
            put("countdown", st.showCountdown)
            put("ohlcv", st.showOhlcv)
            put("watermark", st.showWatermark)
            put("rsiFrac", st.rsiHeightFraction.toDouble())
            put("rsiCollapsed", st.rsiCollapsed)
            put("rsiMaximized", st.rsiMaximized)
            put("volAlpha", st.volumeOpacity.toDouble())
            put("obAlpha", st.obFillOpacity.toDouble())
            put("ema20Col", st.ema20ColorArgb)
            put("ema50Col", st.ema50ColorArgb)
            put("ema200Col", st.ema200ColorArgb)
            put("rsiCol", st.rsiColorArgb)
            put("scale", st.scaleMode.name)
        })
        put("params", JSONObject().apply {
            put("obSwing", p.obSwingLength)
            put("obBull", p.obBullLimit)
            put("obBear", p.obBearLimit)
            put("obBody", p.obUseBody)
            put("rsiLen", p.rsiLength)
            put("rsiSteps", p.rsiSteps)
            put("rsiOb", p.rsiOverbought)
            put("rsiOs", p.rsiOversold)
            put("emaFast", p.emaFast)
            put("emaMid", p.emaMid)
            put("emaSlow", p.emaSlow)
            put("stLen", p.supertrendPeriod)
            put("stMult", p.supertrendMult)
            put("obMitigated", p.showMitigatedObs)
            put("consMode", p.consensusMode)
        })
    }

    private fun decodeSettings(o: JSONObject): IndicatorSettings {
        val so = o.optJSONObject("style")
        val style = if (so != null) {
            ChartStyleConfig(
                gridMode = GridMode.entries.firstOrNull { it.name == so.optString("grid") } ?: GridMode.BOTH,
                crosshairStyle = CrosshairStyle.entries.firstOrNull { it.name == so.optString("crosshair") } ?: CrosshairStyle.DASHED,
                candlePalette = CandlePalette.entries.firstOrNull { it.name == so.optString("palette") } ?: CandlePalette.CLASSIC,
                canvasBg = CanvasBgPreset.entries.firstOrNull { it.name == so.optString("bg") } ?: CanvasBgPreset.THEME,
                showCountdown = so.optBoolean("countdown", true),
                showOhlcv = so.optBoolean("ohlcv", true),
                showWatermark = so.optBoolean("watermark", true),
                rsiHeightFraction = so.optDouble("rsiFrac", 0.25).toFloat().coerceIn(0.12f, 0.72f),
                rsiCollapsed = so.optBoolean("rsiCollapsed", false),
                rsiMaximized = so.optBoolean("rsiMaximized", false),
                volumeOpacity = so.optDouble("volAlpha", 0.22).toFloat().coerceIn(0.05f, 0.80f),
                obFillOpacity = so.optDouble("obAlpha", 0.20).toFloat().coerceIn(0.05f, 0.65f),
                ema20ColorArgb = so.optLong("ema20Col", 0xFFF59E0BL),
                ema50ColorArgb = so.optLong("ema50Col", 0xFFA78BFAL),
                ema200ColorArgb = so.optLong("ema200Col", 0xFFE2E8F0L),
                rsiColorArgb = so.optLong("rsiCol", 0xFF9C6ADEL),
                scaleMode = PriceScaleMode.entries.firstOrNull { it.name == so.optString("scale") } ?: PriceScaleMode.REGULAR,
            )
        } else ChartStyleConfig()
        val po = o.optJSONObject("params")
        val params = if (po != null) {
            IndicatorParams(
                obSwingLength = po.optInt("obSwing", 5).coerceIn(2, 20),
                obBullLimit = po.optInt("obBull", 3).coerceIn(1, 10),
                obBearLimit = po.optInt("obBear", 3).coerceIn(1, 10),
                obUseBody = po.optBoolean("obBody", false),
                rsiLength = po.optInt("rsiLen", 21).coerceIn(2, 100),
                rsiSteps = po.optInt("rsiSteps", 7).coerceIn(2, 20),
                rsiOverbought = po.optDouble("rsiOb", 80.0).coerceIn(55.0, 95.0),
                rsiOversold = po.optDouble("rsiOs", 20.0).coerceIn(5.0, 45.0),
                emaFast = po.optInt("emaFast", 20).coerceIn(2, 200),
                emaMid = po.optInt("emaMid", 50).coerceIn(5, 300),
                emaSlow = po.optInt("emaSlow", 200).coerceIn(10, 500),
                supertrendPeriod = po.optInt("stLen", 10).coerceIn(2, 50),
                supertrendMult = po.optDouble("stMult", 3.0).coerceIn(0.5, 10.0),
                showMitigatedObs = po.optBoolean("obMitigated", false),
                consensusMode = po.optString("consMode", "balanced"),
            )
        } else IndicatorParams()
        val customMas = o.optJSONArray("customMas")?.let { arr ->
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val mo = arr.getJSONObject(i)
                    val t = CustomMaType.entries.firstOrNull { it.name == mo.optString("type") } ?: continue
                    val period = mo.optInt("period", 20).coerceIn(2, 500)
                    val id = mo.optString("id").ifBlank { "${t.name}_${period}_$i" }
                    add(CustomMaConfig(id = id, type = t, period = period, colorArgb = mo.optLong("color", 0xFFD4A373L)))
                }
            }
        }.orEmpty()
        val favInds = o.optJSONArray("favIndicators")?.let { arr ->
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
        }.orEmpty()
        return IndicatorSettings(
            showOrderBlocks = o.optBoolean("ob", true),
            showRsiMulti = o.optBoolean("rsi", true),
            showConsensusSignals = o.optBoolean("consensus", false),
            showPatterns = o.optBoolean("patterns", true),
            showEmas = o.optBoolean("emas", false),
            showSupertrend = o.optBoolean("supertrend", false),
            showVolume = o.optBoolean("volume", true),
            showBollinger = o.optBoolean("bb", false),
            showVwap = o.optBoolean("vwap", false),
            showMacd = o.optBoolean("macd", false),
            showIchimoku = o.optBoolean("ichimoku", false),
            showKeltner = o.optBoolean("keltner", false),
            showDonchian = o.optBoolean("donchian", false),
            showStochRsi = o.optBoolean("stochRsi", false),
            showAtr = o.optBoolean("atr", false),
            showObv = o.optBoolean("obv", false),
            customMas = customMas,
            favoriteIndicators = favInds,
            logarithmic = o.optBoolean("log", false),
            collapseChartLegend = o.optBoolean("collapseLegend", false),
            chartType = ChartType.entries.firstOrNull { it.name == o.optString("chartType") } ?: ChartType.CANDLES,
            style = style,
            params = params,
        )
    }

    private fun encodeDrawingPrefs(dp: DrawingPreferences): JSONObject = JSONObject().apply {
        put("magnet", dp.magnetMode.name)
        put("keep", dp.keepDrawing)
        put("hideAll", dp.hideAllDrawings)
        put("lockAll", dp.lockAllDrawings)
        put("favorites", JSONArray().apply { dp.favorites.forEach { put(it.name) } })
    }

    private fun decodeDrawingPrefs(o: JSONObject): DrawingPreferences {
        val magnet = MagnetMode.entries.firstOrNull { it.name == o.optString("magnet") } ?: MagnetMode.OFF
        val favArr = o.optJSONArray("favorites")
        val favs = if (favArr != null) {
            buildList(favArr.length()) {
                for (i in 0 until favArr.length()) {
                    DrawToolType.entries.firstOrNull { it.name == favArr.getString(i) }?.let { t ->
                        if (t != DrawToolType.NONE && t != DrawToolType.ERASER) add(t)
                    }
                }
            }.distinct()
        } else DEFAULT_FAVORITE_TOOLS
        return DrawingPreferences(
            magnetMode = magnet,
            keepDrawing = o.optBoolean("keep", false),
            hideAllDrawings = o.optBoolean("hideAll", false),
            lockAllDrawings = o.optBoolean("lockAll", false),
            favorites = favs,
        )
    }
}

