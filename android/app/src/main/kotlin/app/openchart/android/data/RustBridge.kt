package app.openchart.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object RustBridge {
    init {
        System.loadLibrary("openchart_android")
    }

    @JvmStatic private external fun nativeInit(): String
    @JvmStatic private external fun nativeListVenues(): String
    @JvmStatic private external fun nativeSearchSymbols(source: String, query: String): String
    @JvmStatic private external fun nativeFetchTrending(limit: Int): String
    @JvmStatic private external fun nativeAnalyzeChart(
        source: String,
        symbol: String,
        timeframe: String,
        limit: Int,
    ): String
    @JvmStatic private external fun nativeAnalyzeChartWithParams(
        source: String,
        symbol: String,
        timeframe: String,
        limit: Int,
        paramsJson: String,
    ): String
    @JvmStatic private external fun nativeAnalyzeChartSnapshot(
        source: String,
        symbol: String,
        timeframe: String,
        limit: Int,
        paramsJson: String,
    ): String
    @JvmStatic private external fun nativeLoadOlderBars(
        source: String,
        symbol: String,
        timeframe: String,
        beforeMs: Long,
        count: Int,
    ): String
    @JvmStatic private external fun nativeFetchSparklines(itemsJson: String): String
    @JvmStatic private external fun nativePriceMarks(
        top: Double,
        bottom: Double,
        height: Float,
        minGap: Float,
        decimals: Int,
        logarithmic: Boolean,
    ): String
    @JvmStatic private external fun nativeTimeLabels(
        timesSecJson: String,
        timeframe: String,
        firstBar: Int,
        lastBar: Int,
        spacing: Float,
        fontSize: Float,
        tzOffsetSec: Int,
    ): String
    @JvmStatic private external fun nativePollLive(): String
    @JvmStatic private external fun nativeStopStream(): String
    @JvmStatic private external fun nativeFetchWatchlistQuotes(itemsJson: String): String
    @JvmStatic private external fun nativeSetApiKey(
        provider: String,
        keyA: String,
        keyB: String,
    ): String
    @JvmStatic private external fun nativeFetchCompareSeries(
        source: String,
        symbol: String,
        timeframe: String,
        limit: Int,
    ): String
    @JvmStatic private external fun nativeStartWatchlistStream(itemsJson: String): String
    @JvmStatic private external fun nativePollWatchlistStream(): String
    @JvmStatic private external fun nativeStopWatchlistStream(): String
    @JvmStatic private external fun nativeListBundledScripts(): String
    @JvmStatic private external fun nativeValidatePineScript(source: String): String
    @JvmStatic private external fun nativeRunPineScript(source: String, inputsJson: String): String

    suspend fun initEngine(): Result<String> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeInit()) { it.toString() }
    }

    suspend fun listVenues(): Result<List<VenueMeta>> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeListVenues()) { JsonParsers.parseVenues(it as JSONArray) }
    }

    suspend fun searchSymbols(sourceFilter: String, query: String): Result<List<SearchHit>> =
        withContext(Dispatchers.IO) {
            JsonParsers.unwrapData(nativeSearchSymbols(sourceFilter, query)) {
                JsonParsers.parseSearchHits(it as JSONArray)
            }
        }

    suspend fun fetchTrending(limit: Int = 24): Result<List<SearchHit>> =
        withContext(Dispatchers.IO) {
            JsonParsers.unwrapData(nativeFetchTrending(limit)) {
                JsonParsers.parseSearchHits(it as JSONArray)
            }
        }

    private fun buildParamsJson(params: IndicatorParams): String = JSONObject().apply {
        put("ob_swing_length", params.obSwingLength)
        put("ob_bull_limit", params.obBullLimit)
        put("ob_bear_limit", params.obBearLimit)
        put("ob_use_body", params.obUseBody)
        put("rsi_length", params.rsiLength)
        put("rsi_steps", params.rsiSteps)
        put("rsi_ob", params.rsiOverbought)
        put("rsi_os", params.rsiOversold)
        put("ema_fast", params.emaFast)
        put("ema_mid", params.emaMid)
        put("ema_slow", params.emaSlow)
        put("st_period", params.supertrendPeriod)
        put("st_mult", params.supertrendMult)
        put("show_mitigated_obs", params.showMitigatedObs)
        put("consensus_mode", params.consensusMode)
    }.toString()

    suspend fun analyzeChart(
        sourceSlug: String,
        symbol: String,
        timeframe: String,
        limit: Int = 500,
        params: IndicatorParams = IndicatorParams(),
    ): Result<ChartAnalysis> = withContext(Dispatchers.IO) {
        val paramsJson = buildParamsJson(params)
        JsonParsers.unwrapData(nativeAnalyzeChartWithParams(sourceSlug, symbol, timeframe, limit, paramsJson)) {
            JsonParsers.parseChartAnalysis(it as JSONObject)
        }
    }

    suspend fun analyzeChartSnapshot(
        sourceSlug: String,
        symbol: String,
        timeframe: String,
        limit: Int = 500,
        params: IndicatorParams = IndicatorParams(),
    ): Result<ChartAnalysis> = withContext(Dispatchers.IO) {
        val paramsJson = buildParamsJson(params)
        JsonParsers.unwrapData(nativeAnalyzeChartSnapshot(sourceSlug, symbol, timeframe, limit, paramsJson)) {
            JsonParsers.parseChartAnalysis(it as JSONObject)
        }
    }

    suspend fun loadOlderBars(
        sourceSlug: String,
        symbol: String,
        timeframe: String,
        beforeMs: Long,
        count: Int = 250,
    ): Result<OlderBarsResult> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeLoadOlderBars(sourceSlug, symbol, timeframe, beforeMs, count)) {
            JsonParsers.parseOlderBars(it as JSONObject)
        }
    }

    suspend fun fetchSparklines(items: List<WatchlistEntry>): Result<Map<String, List<Double>>> =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext Result.success(emptyMap())
            val arr = JSONArray()
            for (item in items) {
                arr.put(JSONObject().apply { put("source_slug", item.sourceSlug); put("symbol", item.symbol) })
            }
            JsonParsers.unwrapData(nativeFetchSparklines(arr.toString())) {
                JsonParsers.parseSparklines(it as JSONArray)
            }
        }

    suspend fun pollLive(): Result<LivePollResult> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativePollLive()) {
            JsonParsers.parseLivePoll(it as JSONObject)
        }
    }

    suspend fun stopStream(): Result<String> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeStopStream()) { it.toString() }
    }

    fun priceMarksSync(
        top: Double,
        bottom: Double,
        height: Float,
        minGap: Float,
        decimals: Int?,
        logarithmic: Boolean,
    ): List<PriceMark> {
        val raw = nativePriceMarks(top, bottom, height, minGap, decimals ?: -1, logarithmic)
        return JsonParsers.unwrapData(raw) { JsonParsers.parsePriceMarks(it as JSONArray) }
            .getOrDefault(emptyList())
    }

    fun timeLabelsSync(
        timesSecJson: String,
        timeframe: String,
        firstBar: Int,
        lastBar: Int,
        spacing: Float,
        fontSize: Float,
        tzOffsetSec: Int,
    ): List<TimeLabel> {
        val raw = nativeTimeLabels(
            timesSecJson,
            timeframe,
            firstBar,
            lastBar,
            spacing,
            fontSize,
            tzOffsetSec,
        )
        return JsonParsers.unwrapData(raw) { JsonParsers.parseTimeLabels(it as JSONArray) }
            .getOrDefault(emptyList())
    }

    suspend fun fetchWatchlistQuotes(items: List<WatchlistEntry>): Result<Map<String, WatchlistQuote>> =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext Result.success(emptyMap())
            val arr = JSONArray()
            for (item in items) {
                arr.put(
                    JSONObject().apply {
                        put("source_slug", item.sourceSlug)
                        put("symbol", item.symbol)
                    }
                )
            }
            JsonParsers.unwrapData(nativeFetchWatchlistQuotes(arr.toString())) {
                JsonParsers.parseWatchlistQuotes(it as JSONArray)
            }
        }

    suspend fun setApiKey(provider: String, keyA: String, keyB: String = ""): Result<String> =
        withContext(Dispatchers.IO) {
            JsonParsers.unwrapData(nativeSetApiKey(provider, keyA, keyB)) { it.toString() }
        }

    suspend fun fetchCompareSeries(
        sourceSlug: String,
        symbol: String,
        timeframe: String,
        limit: Int = 500,
    ): Result<CompareSeries> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeFetchCompareSeries(sourceSlug, symbol, timeframe, limit)) {
            JsonParsers.parseCompareSeries(it as JSONObject)
        }
    }

    suspend fun startWatchlistStream(items: List<WatchlistEntry>): Result<String> =
        withContext(Dispatchers.IO) {
            val arr = JSONArray()
            for (item in items) {
                if (item.sourceSlug.equals("BINANCE", ignoreCase = true)) {
                    arr.put(JSONObject().apply { put("source_slug", item.sourceSlug); put("symbol", item.symbol) })
                }
            }
            if (arr.length() == 0) return@withContext Result.success("none")
            JsonParsers.unwrapData(nativeStartWatchlistStream(arr.toString())) { it.toString() }
        }

    suspend fun pollWatchlistStream(): Result<Map<String, WatchlistQuote>> =
        withContext(Dispatchers.IO) {
            JsonParsers.unwrapData(nativePollWatchlistStream()) {
                JsonParsers.parseWatchlistTicks(it as JSONArray)
            }
        }

    suspend fun stopWatchlistStream(): Result<String> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeStopWatchlistStream()) { it.toString() }
    }

    suspend fun listBundledScripts(): Result<List<BundledPineScript>> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeListBundledScripts()) {
            PineParsers.parseBundledScripts(it as JSONArray)
        }
    }

    suspend fun validatePineScript(source: String): Result<PineValidationResult> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeValidatePineScript(source)) {
            PineParsers.parseValidation(it as JSONObject)
        }
    }

    suspend fun runPineScript(
        scriptId: String,
        source: String,
        inputsJson: String = "{}",
    ): Result<PineRunOutput> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeRunPineScript(source, inputsJson)) {
            PineParsers.parseRunOutput(scriptId, it as JSONObject)
        }
    }
}

