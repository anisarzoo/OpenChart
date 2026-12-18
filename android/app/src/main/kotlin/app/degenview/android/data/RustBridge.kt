package app.degenview.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object RustBridge {
    init {
        System.loadLibrary("degenview_android")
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

    suspend fun analyzeChart(
        sourceSlug: String,
        symbol: String,
        timeframe: String,
        limit: Int = 320,
    ): Result<ChartAnalysis> = withContext(Dispatchers.IO) {
        JsonParsers.unwrapData(nativeAnalyzeChart(sourceSlug, symbol, timeframe, limit)) {
            JsonParsers.parseChartAnalysis(it as JSONObject)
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
}

