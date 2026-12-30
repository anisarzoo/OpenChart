package app.openchart.android.data

import org.json.JSONArray
import org.json.JSONObject

internal object JsonParsers {
    fun <T> unwrapData(rawJson: String, decode: (Any) -> T): Result<T> {
        return runCatching {
            val root = JSONObject(rawJson)
            if (!root.optBoolean("ok", false)) {
                val msg = root.optString("error").ifBlank { "Unknown native error" }
                throw IllegalStateException(msg)
            }
            val payload = root.opt("data")
                ?: throw IllegalStateException("Missing payload from native bridge")
            decode(payload)
        }
    }

    fun parseVenues(arr: JSONArray): List<VenueMeta> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                VenueMeta(
                    slug = o.getString("slug"),
                    name = o.getString("name"),
                    category = o.getString("category"),
                    streamsLive = o.optBoolean("streams_live", false),
                    supportsTrending = o.optBoolean("supports_trending", false),
                )
            )
        }
    }

    fun parseSearchHits(arr: JSONArray): List<SearchHit> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                SearchHit(
                    sourceSlug = o.getString("source_slug"),
                    sourceName = o.getString("source_name"),
                    symbol = o.getString("symbol"),
                    fullSymbol = o.getString("full_symbol"),
                    base = o.optNullableString("base"),
                    quote = o.optNullableString("quote"),
                    market = o.optString("market", "Spot"),
                    etf = o.optBoolean("etf", false),
                    price = if (o.isNull("price")) null else o.optDouble("price"),
                )
            )
        }
    }

    fun parseChartAnalysis(o: JSONObject): ChartAnalysis {
        val metaObj = o.getJSONObject("meta")
        val meta = SymbolMeta(
            sourceSlug = metaObj.getString("source_slug"),
            sourceName = metaObj.getString("source_name"),
            symbol = metaObj.getString("symbol"),
            shortName = metaObj.getString("short_name"),
            baseAsset = metaObj.getString("base_asset"),
            quoteAsset = metaObj.optNullableString("quote_asset"),
            decimals = if (metaObj.isNull("decimals")) null else metaObj.getInt("decimals"),
            quotedInUnits = metaObj.optBoolean("quoted_in_units", false),
            isPrediction = metaObj.optBoolean("is_prediction", false),
            timeframe = metaObj.getString("timeframe"),
            timeframeMs = metaObj.optLong("timeframe_ms", 60_000L),
            streamsLive = metaObj.optBoolean("streams_live", false),
            supportsSeconds = metaObj.optBoolean("supports_seconds", true),
        )
        return ChartAnalysis(
            meta = meta,
            candles = parseCandles(o.getJSONArray("candles")),
            indicators = parseIndicators(o.getJSONObject("indicators")),
            mode = o.optString("mode", "polling"),
        )
    }

    fun parseLivePoll(o: JSONObject): LivePollResult {
        val changed = o.optBoolean("changed", false)
        return LivePollResult(
            changed = changed,
            mode = o.optString("mode", "idle"),
            status = o.optString("status", "idle"),
            candles = if (changed && !o.isNull("candles")) parseCandles(o.getJSONArray("candles")) else null,
            indicators = if (changed && !o.isNull("indicators")) parseIndicators(o.getJSONObject("indicators")) else null,
            sourceSlug = o.optNullableString("source_slug"),
            symbol = o.optNullableString("symbol"),
            timeframe = o.optNullableString("timeframe"),
        )
    }

    fun parsePriceMarks(arr: JSONArray): List<PriceMark> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(PriceMark(value = o.getDouble("value"), bold = o.optBoolean("bold", false)))
        }
    }

    fun parseTimeLabels(arr: JSONArray): List<TimeLabel> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                TimeLabel(
                    index = o.getInt("index"),
                    text = o.getString("text"),
                    bold = o.optBoolean("bold", false),
                )
            )
        }
    }

    fun parseWatchlistQuotes(arr: JSONArray): Map<String, WatchlistQuote> = buildMap(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val q = WatchlistQuote(
                sourceSlug = o.getString("source_slug"),
                symbol = o.getString("symbol"),
                price = o.getDouble("price"),
                prevPrice = if (o.isNull("prev_price")) null else o.optDouble("prev_price"),
                change = if (o.isNull("change")) null else o.optDouble("change"),
                changePct = if (o.isNull("change_pct")) null else o.optDouble("change_pct"),
                decimals = if (o.isNull("decimals")) null else o.getInt("decimals"),
                quotedInUnits = o.optBoolean("quoted_in_units", false),
                marketClosed = o.optBoolean("market_closed", false),
            )
            put(q.key, q)
        }
    }

    private fun parseCandles(arr: JSONArray): List<Candle> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                Candle(
                    openTime = o.getLong("open_time"),
                    closeTime = o.getLong("close_time"),
                    open = o.getDouble("open"),
                    high = o.getDouble("high"),
                    low = o.getDouble("low"),
                    close = o.getDouble("close"),
                    volume = o.getDouble("volume"),
                )
            )
        }
    }

    private fun parseNullableDoubleList(arr: JSONArray): List<Double?> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            add(if (arr.isNull(i)) null else arr.getDouble(i))
        }
    }

    private fun parseOrderBlocks(arr: JSONArray): List<OrderBlockBox> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(
                OrderBlockBox(
                    bullish = o.getBoolean("bullish"),
                    startIdx = o.getInt("start_idx"),
                    endIdx = o.getInt("end_idx"),
                    top = o.getDouble("top"),
                    bottom = o.getDouble("bottom"),
                    avg = o.getDouble("avg"),
                    mitigated = o.getBoolean("mitigated"),
                    volume = o.optDouble("volume", 0.0),
                    touches = o.optInt("touches", 0),
                    strength = o.optDouble("strength", 1.0).takeIf { it.isFinite() } ?: 1.0,
                )
            )
        }
    }

    private fun parseIndicators(o: JSONObject): IndicatorBundle {
        val stArr = o.getJSONArray("supertrend")
        val supertrend = buildList(stArr.length()) {
            for (i in 0 until stArr.length()) {
                val item = stArr.getJSONObject(i)
                add(
                    SupertrendPoint(
                        value = if (item.isNull("value")) null else item.getDouble("value"),
                        direction = item.getInt("direction"),
                    )
                )
            }
        }

        val obObj = o.getJSONObject("order_blocks")
        val orderBlocks = OrderBlockSet(
            swingLength = obObj.getInt("swing_length"),
            bullLimit = obObj.getInt("bull_limit"),
            bearLimit = obObj.getInt("bear_limit"),
            mode = obObj.getString("mode"),
            bullish = parseOrderBlocks(obObj.getJSONArray("bullish")),
            bearish = parseOrderBlocks(obObj.getJSONArray("bearish")),
        )

        val rsiObj = o.getJSONObject("rsi_multi")
        val obBarsArr = rsiObj.getJSONArray("ob_bars")
        val obBars = HashSet<Int>(obBarsArr.length())
        for (i in 0 until obBarsArr.length()) obBars.add(obBarsArr.getInt(i))
        val osBarsArr = rsiObj.getJSONArray("os_bars")
        val osBars = HashSet<Int>(osBarsArr.length())
        for (i in 0 until osBarsArr.length()) osBars.add(osBarsArr.getInt(i))

        val divArr = rsiObj.optJSONArray("divergences")
        val divergences = if (divArr != null) {
            buildList(divArr.length()) {
                for (i in 0 until divArr.length()) {
                    val d = divArr.getJSONObject(i)
                    add(
                        RsiDivergence(
                            bullish = d.optBoolean("bullish", true),
                            fromIdx = d.optInt("from_idx", 0),
                            toIdx = d.optInt("to_idx", 0),
                            fromPrice = d.optDouble("from_price", 0.0),
                            toPrice = d.optDouble("to_price", 0.0),
                            fromRsi = d.optDouble("from_rsi", 50.0),
                            toRsi = d.optDouble("to_rsi", 50.0),
                        ),
                    )
                }
            }
        } else emptyList()

        val rsiMulti = RsiMultiResult(
            length = rsiObj.getInt("length"),
            steps = rsiObj.getInt("steps"),
            overbought = rsiObj.getDouble("overbought"),
            oversold = rsiObj.getDouble("oversold"),
            mean = parseNullableDoubleList(rsiObj.getJSONArray("mean")),
            fast = parseNullableDoubleList(rsiObj.getJSONArray("fast")),
            currentMean = rsiObj.getDouble("current_mean"),
            currentFast = rsiObj.getDouble("current_fast"),
            overboughtPct = rsiObj.getDouble("overbought_pct"),
            oversoldPct = rsiObj.getDouble("oversold_pct"),
            obBars = obBars,
            osBars = osBars,
            divergences = divergences,
        )

        val patArr = o.getJSONArray("patterns")
        val patterns = buildList(patArr.length()) {
            for (i in 0 until patArr.length()) {
                val p = patArr.getJSONObject(i)
                val segArr = p.getJSONArray("segments")
                val segs = buildList(segArr.length()) {
                    for (j in 0 until segArr.length()) {
                        val s = segArr.getJSONObject(j)
                        add(
                            PatternSegment(
                                fromIdx = s.getInt("from_idx"),
                                fromPrice = s.getDouble("from_price"),
                                toIdx = s.getInt("to_idx"),
                                toPrice = s.getDouble("to_price"),
                            )
                        )
                    }
                }
                add(
                    ChartPattern(
                        name = p.getString("name"),
                        bias = p.getString("bias"),
                        anchorIdx = p.getInt("anchor_idx"),
                        anchorPrice = p.getDouble("anchor_price"),
                        segments = segs,
                        confirmed = p.optBoolean("confirmed", false),
                    )
                )
            }
        }

        val consObj = o.getJSONObject("consensus")
        val posObj = consObj.getJSONObject("position")
        val cellArr = consObj.getJSONArray("cells")
        val cells = buildList(cellArr.length()) {
            for (i in 0 until cellArr.length()) {
                val c = cellArr.getJSONObject(i)
                add(
                    ConsensusCell(
                        name = c.getString("name"),
                        category = c.getString("category"),
                        vote = c.getInt("vote"),
                        detail = c.getString("detail"),
                    )
                )
            }
        }
        val sigArr = consObj.getJSONArray("signals")
        val signals = buildList(sigArr.length()) {
            for (i in 0 until sigArr.length()) {
                val s = sigArr.getJSONObject(i)
                add(
                    ConsensusSignal(
                        index = s.getInt("index"),
                        label = s.getString("label"),
                        bullish = s.getBoolean("bullish"),
                        strong = s.getBoolean("strong"),
                        price = s.getDouble("price"),
                        buyVotes = s.getInt("buy_votes"),
                        sellVotes = s.getInt("sell_votes"),
                        activeCount = s.getInt("active_count"),
                        stopLoss = s.getDouble("stop_loss"),
                        takeProfit = s.getDouble("take_profit"),
                    )
                )
            }
        }

        val consensus = ConsensusSummary(
            verdict = consObj.getString("verdict"),
            mode = consObj.optString("mode", "Balanced"),
            buyVotes = consObj.getInt("buy_votes"),
            sellVotes = consObj.getInt("sell_votes"),
            activeCount = consObj.getInt("active_count"),
            winRatePct = if (consObj.isNull("win_rate_pct")) null else consObj.getDouble("win_rate_pct"),
            closedTrades = consObj.optInt("closed_trades", 0),
            position = ActivePosition(
                side = posObj.getString("side"),
                entryPrice = posObj.getDouble("entry_price"),
                stopLoss = posObj.getDouble("stop_loss"),
                takeProfit = posObj.getDouble("take_profit"),
            ),
            cells = cells,
            signals = signals,
        )

        val bbObj = o.optJSONObject("bollinger")
        val bollinger = if (bbObj != null) {
            BollingerSeries(
                upper = bbObj.optJSONArray("upper")?.let(::parseNullableDoubleList).orEmpty(),
                basis = bbObj.optJSONArray("basis")?.let(::parseNullableDoubleList).orEmpty(),
                lower = bbObj.optJSONArray("lower")?.let(::parseNullableDoubleList).orEmpty(),
            )
        } else BollingerSeries()
        val vwap = o.optJSONArray("vwap")?.let(::parseNullableDoubleList).orEmpty()
        val macdObj = o.optJSONObject("macd")
        val macd = if (macdObj != null) {
            MacdResult(
                macd = macdObj.optJSONArray("macd")?.let(::parseNullableDoubleList).orEmpty(),
                signal = macdObj.optJSONArray("signal")?.let(::parseNullableDoubleList).orEmpty(),
                histogram = macdObj.optJSONArray("histogram")?.let(::parseNullableDoubleList).orEmpty(),
                currentMacd = macdObj.optDouble("current_macd", 0.0).takeIf { it.isFinite() } ?: 0.0,
                currentSignal = macdObj.optDouble("current_signal", 0.0).takeIf { it.isFinite() } ?: 0.0,
                currentHist = macdObj.optDouble("current_hist", 0.0).takeIf { it.isFinite() } ?: 0.0,
            )
        } else MacdResult()

        val ichObj = o.optJSONObject("ichimoku")
        val ichimoku = if (ichObj != null) {
            IchimokuSeries(
                tenkan = ichObj.optJSONArray("tenkan")?.let(::parseNullableDoubleList).orEmpty(),
                kijun = ichObj.optJSONArray("kijun")?.let(::parseNullableDoubleList).orEmpty(),
                senkouA = ichObj.optJSONArray("senkou_a")?.let(::parseNullableDoubleList).orEmpty(),
                senkouB = ichObj.optJSONArray("senkou_b")?.let(::parseNullableDoubleList).orEmpty(),
                chikou = ichObj.optJSONArray("chikou")?.let(::parseNullableDoubleList).orEmpty(),
            )
        } else IchimokuSeries()
        val kcObj = o.optJSONObject("keltner")
        val keltner = if (kcObj != null) {
            BollingerSeries(
                upper = kcObj.optJSONArray("upper")?.let(::parseNullableDoubleList).orEmpty(),
                basis = kcObj.optJSONArray("basis")?.let(::parseNullableDoubleList).orEmpty(),
                lower = kcObj.optJSONArray("lower")?.let(::parseNullableDoubleList).orEmpty(),
            )
        } else BollingerSeries()
        val dcObj = o.optJSONObject("donchian")
        val donchian = if (dcObj != null) {
            BollingerSeries(
                upper = dcObj.optJSONArray("upper")?.let(::parseNullableDoubleList).orEmpty(),
                basis = dcObj.optJSONArray("basis")?.let(::parseNullableDoubleList).orEmpty(),
                lower = dcObj.optJSONArray("lower")?.let(::parseNullableDoubleList).orEmpty(),
            )
        } else BollingerSeries()
        val srObj = o.optJSONObject("stoch_rsi")
        val stochRsi = if (srObj != null) {
            StochRsiResult(
                k = srObj.optJSONArray("k")?.let(::parseNullableDoubleList).orEmpty(),
                d = srObj.optJSONArray("d")?.let(::parseNullableDoubleList).orEmpty(),
                currentK = srObj.optDouble("current_k", 50.0).takeIf { it.isFinite() } ?: 50.0,
                currentD = srObj.optDouble("current_d", 50.0).takeIf { it.isFinite() } ?: 50.0,
            )
        } else StochRsiResult()
        val atr14 = o.optJSONArray("atr14")?.let(::parseNullableDoubleList).orEmpty()
        val obv = o.optJSONArray("obv")?.let(::parseNullableDoubleList).orEmpty()

        return IndicatorBundle(
            ema20 = parseNullableDoubleList(o.getJSONArray("ema20")),
            ema50 = parseNullableDoubleList(o.getJSONArray("ema50")),
            ema200 = parseNullableDoubleList(o.getJSONArray("ema200")),
            supertrend = supertrend,
            orderBlocks = orderBlocks,
            rsiMulti = rsiMulti,
            patterns = patterns,
            consensus = consensus,
            bollinger = bollinger,
            vwap = vwap,
            macd = macd,
            ichimoku = ichimoku,
            keltner = keltner,
            donchian = donchian,
            stochRsi = stochRsi,
            atr14 = atr14,
            obv = obv,
        )
    }

    fun parseOlderBars(o: JSONObject): OlderBarsResult = OlderBarsResult(
        addedCount = o.getInt("added_count"),
        hasMore = o.optBoolean("has_more", false),
        candles = parseCandles(o.getJSONArray("candles")),
        indicators = parseIndicators(o.getJSONObject("indicators")),
    )

    fun parseSparklines(arr: JSONArray): Map<String, List<Double>> {
        val out = HashMap<String, List<Double>>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val src = o.getString("source_slug")
            val sym = o.getString("symbol").uppercase()
            val cArr = o.getJSONArray("closes")
            val closes = buildList(cArr.length()) {
                for (j in 0 until cArr.length()) {
                    val v = cArr.optDouble(j, Double.NaN)
                    if (v.isFinite()) add(v)
                }
            }
            if (closes.size >= 4) out["$src:$sym"] = closes
        }
        return out
    }

    fun parseCompareSeries(o: JSONObject): CompareSeries {
        val ptsArr = o.optJSONArray("points") ?: JSONArray()
        val map = LinkedHashMap<Long, Double>(ptsArr.length())
        for (i in 0 until ptsArr.length()) {
            val pt = ptsArr.getJSONObject(i)
            val c = pt.optDouble("c", Double.NaN)
            if (c.isFinite()) map[pt.getLong("t")] = c
        }
        return CompareSeries(
            sourceSlug = o.getString("source_slug"),
            symbol = o.getString("symbol"),
            closesByTime = map,
        )
    }

    fun parseWatchlistTicks(arr: JSONArray): Map<String, WatchlistQuote> = buildMap(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val q = WatchlistQuote(
                sourceSlug = o.getString("source_slug"),
                symbol = o.getString("symbol"),
                price = o.getDouble("price"),
                prevPrice = if (o.isNull("open_24h")) null else o.optDouble("open_24h"),
                change = if (o.isNull("change")) null else o.optDouble("change"),
                changePct = if (o.isNull("change_pct")) null else o.optDouble("change_pct"),
                decimals = null,
                quotedInUnits = false,
                marketClosed = false,
            )
            put(q.key, q)
        }
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }
}

