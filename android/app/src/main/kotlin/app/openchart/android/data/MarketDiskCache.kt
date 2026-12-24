package app.openchart.android.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local privacy-first uncaught crash logger for diagnosing on-device issues without third-party SDKs.
 */
object CrashLogger {
    private const val FILE_NAME = "last_crash.log"
    private const val MAX_BYTES = 16_000
    @Volatile private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val ts = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", java.util.Locale.US)
                    .format(java.util.Date())
                val body = buildString {
                    appendLine("OpenChart crash · $ts")
                    appendLine("Thread: ${thread.name}")
                    appendLine("Android API: ${android.os.Build.VERSION.SDK_INT} · ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                    appendLine()
                    appendLine(throwable.stackTraceToString())
                }
                val trimmed = if (body.length > MAX_BYTES) body.take(MAX_BYTES) else body
                File(appCtx.filesDir, FILE_NAME).writeText(trimmed, Charsets.UTF_8)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readLastCrash(context: Context): String? {
        val f = File(context.applicationContext.filesDir, FILE_NAME)
        if (!f.exists() || f.length() == 0L) return null
        return runCatching { f.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun clearLastCrash(context: Context) {
        runCatching {
            val f = File(context.applicationContext.filesDir, FILE_NAME)
            if (f.exists()) f.delete()
        }
    }
}

/**
 * Offline disk cache inside cacheDir (auto-excluded from backups) storing recent charts, quotes & sparklines.
 */
class MarketDiskCache(context: Context) {
    private val cacheRoot = File(context.applicationContext.cacheDir, "market_cache").apply { mkdirs() }
    private val quotesFile = File(cacheRoot, "watchlist_quotes.json")
    private val sparklinesFile = File(cacheRoot, "watchlist_sparklines.json")

    private fun chartFile(sourceSlug: String, symbol: String, timeframe: String): File {
        val safe = "${sourceSlug}_${symbol}_${timeframe}".replace(Regex("[^A-Za-z0-9_.-]"), "_")
        return File(cacheRoot, "chart_$safe.json")
    }

    fun saveChart(analysis: ChartAnalysis) {
        runCatching {
            val m = analysis.meta
            val root = JSONObject().apply {
                put("savedAt", System.currentTimeMillis())
                put("meta", JSONObject().apply {
                    put("source_slug", m.sourceSlug)
                    put("source_name", m.sourceName)
                    put("symbol", m.symbol)
                    put("short_name", m.shortName)
                    put("base_asset", m.baseAsset)
                    if (m.quoteAsset != null) put("quote_asset", m.quoteAsset)
                    if (m.decimals != null) put("decimals", m.decimals)
                    put("quoted_in_units", m.quotedInUnits)
                    put("is_prediction", m.isPrediction)
                    put("timeframe", m.timeframe)
                    put("timeframe_ms", m.timeframeMs)
                    put("streams_live", m.streamsLive)
                })
                put("candles", JSONArray().apply {
                    analysis.candles.takeLast(500).forEach { c ->
                        put(JSONObject().apply {
                            put("open_time", c.openTime)
                            put("close_time", c.closeTime)
                            put("open", c.open)
                            put("high", c.high)
                            put("low", c.low)
                            put("close", c.close)
                            put("volume", c.volume)
                        })
                    }
                })
                put("indicators", encodeIndicatorsCompact(analysis.indicators))
            }
            val target = chartFile(m.sourceSlug, m.symbol, m.timeframe)
            val tmp = File(cacheRoot, "${target.name}.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
            pruneOldCharts()
        }
    }

    fun loadChart(sourceSlug: String, symbol: String, timeframe: String): ChartAnalysis? {
        val f = chartFile(sourceSlug, symbol, timeframe)
        if (!f.exists()) return null
        return runCatching {
            val root = JSONObject(f.readText(Charsets.UTF_8))
            val parsed = JsonParsers.parseChartAnalysis(root)
            parsed.copy(mode = "cached")
        }.getOrNull()
    }

    fun saveQuotes(quotes: Map<String, WatchlistQuote>) {
        if (quotes.isEmpty()) return
        runCatching {
            val arr = JSONArray()
            quotes.values.forEach { q ->
                arr.put(JSONObject().apply {
                    put("source_slug", q.sourceSlug)
                    put("symbol", q.symbol)
                    put("price", q.price)
                    if (q.prevPrice != null && q.prevPrice.isFinite()) put("prev_price", q.prevPrice)
                    if (q.change != null && q.change.isFinite()) put("change", q.change)
                    if (q.changePct != null && q.changePct.isFinite()) put("change_pct", q.changePct)
                    if (q.decimals != null) put("decimals", q.decimals)
                    put("quoted_in_units", q.quotedInUnits)
                    put("market_closed", q.marketClosed)
                })
            }
            quotesFile.writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    fun loadQuotes(): Map<String, WatchlistQuote> {
        if (!quotesFile.exists()) return emptyMap()
        return runCatching {
            JsonParsers.parseWatchlistQuotes(JSONArray(quotesFile.readText(Charsets.UTF_8)))
        }.getOrDefault(emptyMap())
    }

    fun saveSparklines(sparklines: Map<String, List<Double>>) {
        if (sparklines.isEmpty()) return
        runCatching {
            val obj = JSONObject()
            sparklines.forEach { (k, values) ->
                if (values.size >= 4) {
                    obj.put(k, JSONArray().apply { values.forEach { put(it) } })
                }
            }
            sparklinesFile.writeText(obj.toString(), Charsets.UTF_8)
        }
    }

    fun loadSparklines(): Map<String, List<Double>> {
        if (!sparklinesFile.exists()) return emptyMap()
        return runCatching {
            val obj = JSONObject(sparklinesFile.readText(Charsets.UTF_8))
            val out = mutableMapOf<String, List<Double>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = obj.optJSONArray(k) ?: continue
                val vals = buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optDouble(i, Double.NaN)
                        if (v.isFinite()) add(v)
                    }
                }
                if (vals.size >= 4) out[k] = vals
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun pruneOldCharts() {
        val charts = cacheRoot.listFiles { _, name -> name.startsWith("chart_") && name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (charts.size > 20) {
            charts.drop(20).forEach { it.delete() }
        }
    }

    private fun encodeOptDoubles(list: List<Double?>): JSONArray = JSONArray().apply {
        list.forEach { v -> if (v != null && v.isFinite()) put(v) else put(JSONObject.NULL) }
    }

    private fun encodeObs(list: List<OrderBlockBox>): JSONArray = JSONArray().apply {
        list.forEach { ob ->
            put(JSONObject().apply {
                put("bullish", ob.bullish)
                put("start_idx", ob.startIdx)
                put("end_idx", ob.endIdx)
                put("top", ob.top)
                put("bottom", ob.bottom)
                put("avg", ob.avg)
                put("mitigated", ob.mitigated)
                put("volume", ob.volume)
                put("touches", ob.touches)
                put("strength", ob.strength)
            })
        }
    }

    private fun encodeIndicatorsCompact(ind: IndicatorBundle): JSONObject = JSONObject().apply {
        put("ema20", encodeOptDoubles(ind.ema20))
        put("ema50", encodeOptDoubles(ind.ema50))
        put("ema200", encodeOptDoubles(ind.ema200))
        put("supertrend", JSONArray().apply {
            ind.supertrend.forEach { s ->
                put(JSONObject().apply {
                    if (s.value != null && s.value.isFinite()) put("value", s.value) else put("value", JSONObject.NULL)
                    put("direction", s.direction)
                })
            }
        })
        put("order_blocks", JSONObject().apply {
            put("swing_length", ind.orderBlocks.swingLength)
            put("bull_limit", ind.orderBlocks.bullLimit)
            put("bear_limit", ind.orderBlocks.bearLimit)
            put("mode", ind.orderBlocks.mode)
            put("bullish", encodeObs(ind.orderBlocks.bullish))
            put("bearish", encodeObs(ind.orderBlocks.bearish))
        })
        put("rsi_multi", JSONObject().apply {
            val r = ind.rsiMulti
            put("length", r.length)
            put("steps", r.steps)
            put("overbought", r.overbought)
            put("oversold", r.oversold)
            put("mean", encodeOptDoubles(r.mean))
            put("fast", encodeOptDoubles(r.fast))
            put("current_mean", r.currentMean)
            put("current_fast", r.currentFast)
            put("overbought_pct", r.overboughtPct)
            put("oversold_pct", r.oversoldPct)
            put("ob_bars", JSONArray().apply { r.obBars.forEach { put(it) } })
            put("os_bars", JSONArray().apply { r.osBars.forEach { put(it) } })
            put("divergences", JSONArray().apply {
                r.divergences.forEach { d ->
                    put(JSONObject().apply {
                        put("bullish", d.bullish)
                        put("from_idx", d.fromIdx)
                        put("to_idx", d.toIdx)
                        put("from_price", d.fromPrice)
                        put("to_price", d.toPrice)
                        put("from_rsi", d.fromRsi)
                        put("to_rsi", d.toRsi)
                    })
                }
            })
        })
        put("patterns", JSONArray().apply {
            ind.patterns.forEach { p ->
                put(JSONObject().apply {
                    put("name", p.name)
                    put("bias", p.bias)
                    put("anchor_idx", p.anchorIdx)
                    put("anchor_price", p.anchorPrice)
                    put("confirmed", p.confirmed)
                    put("segments", JSONArray().apply {
                        p.segments.forEach { s ->
                            put(JSONObject().apply {
                                put("from_idx", s.fromIdx)
                                put("from_price", s.fromPrice)
                                put("to_idx", s.toIdx)
                                put("to_price", s.toPrice)
                            })
                        }
                    })
                })
            }
        })
        put("consensus", JSONObject().apply {
            val c = ind.consensus
            put("verdict", c.verdict)
            put("mode", c.mode)
            put("buy_votes", c.buyVotes)
            put("sell_votes", c.sellVotes)
            put("active_count", c.activeCount)
            if (c.winRatePct != null && c.winRatePct.isFinite()) put("win_rate_pct", c.winRatePct) else put("win_rate_pct", JSONObject.NULL)
            put("closed_trades", c.closedTrades)
            put("position", JSONObject().apply {
                put("side", c.position.side)
                put("entry_price", c.position.entryPrice)
                put("stop_loss", c.position.stopLoss)
                put("take_profit", c.position.takeProfit)
            })
            put("cells", JSONArray().apply {
                c.cells.forEach { cell ->
                    put(JSONObject().apply {
                        put("name", cell.name)
                        put("category", cell.category)
                        put("vote", cell.vote)
                        put("detail", cell.detail)
                    })
                }
            })
            put("signals", JSONArray().apply {
                c.signals.forEach { s ->
                    put(JSONObject().apply {
                        put("index", s.index)
                        put("label", s.label)
                        put("bullish", s.bullish)
                        put("strong", s.strong)
                        put("price", s.price)
                        put("buy_votes", s.buyVotes)
                        put("sell_votes", s.sellVotes)
                        put("active_count", s.activeCount)
                        put("stop_loss", s.stopLoss)
                        put("take_profit", s.takeProfit)
                    })
                }
            })
        })
    }
}

