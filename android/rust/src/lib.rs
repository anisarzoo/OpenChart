mod indicators;
mod ports;
mod streams;

use degenview_chart_core::axis::price::{PriceAxis, marks as price_marks};
use degenview_chart_core::axis::time::{Cadence, TimeAxis, hour24};
use degenview_market::candles::normalize;
use degenview_market::venue::candles::{CandleRequest, Span};
use degenview_market::venue::quotes::QuoteRequest;
use degenview_market::venue::search::{Cut, Found, Order, SearchResult};
use degenview_market_core::exchange::Market;
use degenview_market_core::lock::lock;
use degenview_market_core::market::oanda::{OandaCredentials, OandaEnvironment};
use degenview_market_core::{DataSource, InstrumentId, Kline, TimeUnit, Timeframe, VenueSymbol};
use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jdouble, jfloat, jint, jstring};
use ports::Engine;
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::panic::{AssertUnwindSafe, catch_unwind};
use std::sync::{Mutex, OnceLock};
use std::time::{Duration, Instant};
use streams::StreamManager;

fn current_indicator_params() -> &'static Mutex<indicators::IndicatorParams> {
    static PARAMS: OnceLock<Mutex<indicators::IndicatorParams>> = OnceLock::new();
    PARAMS.get_or_init(|| Mutex::new(indicators::IndicatorParams::default()))
}

struct LastChartContext {
    ticker: String,
    ticker_id: String,
    currency: String,
    candles: Vec<Kline>,
}

fn last_chart_context() -> &'static Mutex<Option<LastChartContext>> {
    static CTX: OnceLock<Mutex<Option<LastChartContext>>> = OnceLock::new();
    CTX.get_or_init(|| Mutex::new(None))
}

struct SparklineCacheEntry {
    fetched_at: Instant,
    closes: Vec<f64>,
}

fn sparkline_cache() -> &'static Mutex<HashMap<String, SparklineCacheEntry>> {
    static CACHE: OnceLock<Mutex<HashMap<String, SparklineCacheEntry>>> = OnceLock::new();
    CACHE.get_or_init(|| Mutex::new(HashMap::new()))
}

const MONTHS: [&str; 12] = [
    "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
];

#[derive(Serialize)]
struct ApiResponse<T: Serialize> {
    ok: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    data: Option<T>,
    #[serde(skip_serializing_if = "Option::is_none")]
    error: Option<String>,
}

#[derive(Serialize)]
pub struct VenueMeta {
    slug: &'static str,
    name: &'static str,
    category: &'static str,
    streams_live: bool,
    supports_trending: bool,
}

#[derive(Serialize)]
pub struct SearchHitDto {
    source_slug: &'static str,
    source_name: &'static str,
    symbol: String,
    full_symbol: String,
    base: Option<String>,
    quote: Option<String>,
    market: String,
    etf: bool,
    price: Option<f64>,
}

#[derive(Serialize)]
struct CandleDto {
    open_time: i64,
    close_time: i64,
    open: f64,
    high: f64,
    low: f64,
    close: f64,
    volume: f64,
}

#[derive(Serialize)]
struct SymbolMetaDto {
    source_slug: &'static str,
    source_name: &'static str,
    symbol: String,
    short_name: String,
    base_asset: String,
    quote_asset: Option<String>,
    decimals: Option<u8>,
    quoted_in_units: bool,
    is_prediction: bool,
    timeframe: String,
    timeframe_ms: i64,
    streams_live: bool,
    supports_seconds: bool,
}

#[derive(Serialize)]
pub struct ChartAnalysisDto {
    meta: SymbolMetaDto,
    candles: Vec<CandleDto>,
    indicators: indicators::IndicatorBundle,
    mode: &'static str,
}

#[derive(Serialize)]
struct LivePollDto {
    changed: bool,
    mode: &'static str,
    status: String,
    #[serde(skip_serializing_if = "Option::is_none")]
    source_slug: Option<&'static str>,
    #[serde(skip_serializing_if = "Option::is_none")]
    symbol: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    timeframe: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    candles: Option<Vec<CandleDto>>,
    #[serde(skip_serializing_if = "Option::is_none")]
    indicators: Option<indicators::IndicatorBundle>,
}

#[derive(Serialize)]
struct PriceMarkDto {
    value: f64,
    bold: bool,
}

#[derive(Serialize)]
struct TimeLabelDto {
    index: usize,
    text: String,
    bold: bool,
}

fn ok_json<T: Serialize>(val: T) -> String {
    serde_json::to_string(&ApiResponse {
        ok: true,
        data: Some(val),
        error: None,
    })
    .unwrap_or_else(|e| err_json(&format!("serialize error: {e}")))
}

fn err_json(msg: &str) -> String {
    serde_json::to_string(&ApiResponse::<serde_json::Value> {
        ok: false,
        data: None,
        error: Some(msg.to_owned()),
    })
    .unwrap_or_else(|_| r#"{"ok":false,"error":"internal json error"}"#.to_owned())
}

fn to_jstring(env: &mut JNIEnv<'_>, text: &str) -> jstring {
    match env.new_string(text) {
        Ok(s) => s.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

fn read_str(env: &mut JNIEnv<'_>, s: &JString<'_>) -> String {
    env.get_string(s).map(|j| j.into()).unwrap_or_default()
}

fn guard_jni<F>(env: &mut JNIEnv<'_>, f: F) -> jstring
where
    F: FnOnce(&mut JNIEnv<'_>) -> String,
{
    let text = match catch_unwind(AssertUnwindSafe(|| f(env))) {
        Ok(json) => json,
        Err(_) => err_json("native panic recovered"),
    };
    to_jstring(env, &text)
}

fn venue_category(source: DataSource) -> &'static str {
    if source.is_forex() {
        "Forex"
    } else if source.is_prediction_market() {
        "Predictions"
    } else if matches!(source, DataSource::Alpaca | DataSource::Yahoo) {
        "Stocks & Indices"
    } else {
        "Crypto"
    }
}

fn parse_source(slug: &str) -> Result<DataSource, String> {
    DataSource::from_watchlist_slug(slug.trim())
        .ok_or_else(|| format!("unknown venue '{slug}'"))
}

fn kline_to_dto(k: &Kline) -> CandleDto {
    CandleDto {
        open_time: k.open_time,
        close_time: k.close_time,
        open: k.open,
        high: k.high,
        low: k.low,
        close: k.close,
        volume: k.volume,
    }
}

fn search_hit_to_dto(hit: SearchResult) -> SearchHitDto {
    let market = format!("{:?}", hit.market());
    SearchHitDto {
        source_slug: hit.source.watchlist_slug(),
        source_name: hit.source.display_name(),
        symbol: hit.symbol,
        full_symbol: hit.full_symbol,
        base: hit.base,
        quote: hit.quote,
        market,
        etf: hit.etf,
        price: hit.price,
    }
}

fn settle_found(found: Found, limit: usize) -> Vec<SearchResult> {
    let Found { mut hits, order, cut } = found;
    if let Order::Ranked { looked_for } = order {
        let q = looked_for.trim().to_ascii_lowercase();
        hits.sort_by_key(|hit| {
            let sym = hit.symbol.to_ascii_lowercase();
            let full = hit.full_symbol.to_ascii_lowercase();
            let tier = if sym == q || full == q {
                0
            } else if sym.starts_with(&q) || full.starts_with(&q) {
                1
            } else if sym.contains(&q) || full.contains(&q) {
                2
            } else {
                3
            };
            (tier, sym.len())
        });
    }
    let cap = match cut {
        Cut::All => limit,
        Cut::First(n) => n.min(limit),
        Cut::OfEachMarket(n) => (n * 2).min(limit),
    };
    hits.truncate(cap);
    hits
}

pub(crate) fn list_venues() -> Vec<VenueMeta> {
    DataSource::ALL
        .into_iter()
        .map(|source| {
            let venue = Engine::global().venues.venue(source);
            VenueMeta {
                slug: source.watchlist_slug(),
                name: source.display_name(),
                category: venue_category(source),
                streams_live: venue.candle_stream().is_some(),
                supports_trending: venue.trending().is_some(),
            }
        })
        .collect()
}

pub(crate) fn search_symbols(source_filter: &str, query: &str) -> Result<Vec<SearchHitDto>, String> {
    let trimmed = query.trim();
    let filter = source_filter.trim();
    if trimmed.is_empty() && (filter.is_empty() || filter.eq_ignore_ascii_case("ALL")) {
        return fetch_trending(24);
    }

    let venues_to_ask: Vec<DataSource> = if filter.eq_ignore_ascii_case("ALL") || filter.is_empty()
    {
        vec![
            DataSource::Binance,
            DataSource::Bybit,
            DataSource::Okx,
            DataSource::Coinbase,
            DataSource::Hyperliquid,
            DataSource::Yahoo,
            DataSource::Polymarket,
            DataSource::CryptoCap,
        ]
    } else if filter.eq_ignore_ascii_case("CRYPTO") {
        vec![
            DataSource::Binance,
            DataSource::Bybit,
            DataSource::Okx,
            DataSource::Coinbase,
            DataSource::Hyperliquid,
            DataSource::KuCoin,
            DataSource::CryptoCap,
        ]
    } else if filter.eq_ignore_ascii_case("STOCKS") {
        vec![DataSource::Yahoo, DataSource::Alpaca]
    } else if filter.eq_ignore_ascii_case("FOREX") {
        vec![DataSource::Oanda, DataSource::Tiingo]
    } else if filter.eq_ignore_ascii_case("PREDICTIONS") {
        vec![DataSource::Polymarket, DataSource::Kalshi]
    } else {
        vec![parse_source(filter)?]
    };

    let effective_query = if trimmed.is_empty() {
        if filter.eq_ignore_ascii_case("STOCKS") {
            "US"
        } else if filter.eq_ignore_ascii_case("FOREX") {
            "USD"
        } else if filter.eq_ignore_ascii_case("PREDICTIONS") {
            ""
        } else {
            "USDT"
        }
    } else {
        trimmed
    };

    let engine = Engine::global();
    let total = venues_to_ask.len();
    let (tx, rx) = std::sync::mpsc::channel();
    for (order, src) in venues_to_ask.into_iter().enumerate() {
        let tx = tx.clone();
        let q = effective_query.to_owned();
        let is_empty_q = trimmed.is_empty();
        std::thread::spawn(move || {
            let venue = engine.venues.venue(src);
            if is_empty_q && venue.trending().is_some() {
                if let Ok(hits) = venue.trending().unwrap().fetch_trending(10) {
                    if !hits.is_empty() {
                        let _ = tx.send((order, hits));
                        return;
                    }
                }
            }
            let mut hits = match venue.search().search_tickers(&q) {
                Ok(found) => settle_found(found, 15),
                Err(_) => settle_found(venue.search().known_tickers(&q), 10),
            };
            if hits.is_empty() && is_empty_q {
                hits = settle_found(venue.search().known_tickers(""), 10);
            }
            let _ = tx.send((order, hits));
        });
    }
    drop(tx);

    // Return fast-responding venues within a strict deadline so one blocked ISP host never stalls search.
    let deadline = std::time::Instant::now() + std::time::Duration::from_millis(3_200);
    let mut batches: Vec<(usize, Vec<SearchHitDto>)> = Vec::with_capacity(total);
    for _ in 0..total {
        let remaining = deadline.saturating_duration_since(std::time::Instant::now());
        if remaining.is_zero() {
            break;
        }
        match rx.recv_timeout(remaining) {
            Ok((order, hits)) => batches.push((order, hits.into_iter().map(search_hit_to_dto).collect())),
            Err(_) => break,
        }
    }
    batches.sort_by_key(|(order, _)| *order);
    let mut results = Vec::new();
    for (_, hits) in batches {
        results.extend(hits);
    }

    Ok(results)
}

pub(crate) fn fetch_trending(limit: usize) -> Result<Vec<SearchHitDto>, String> {
    let engine = Engine::global();
    let (tx, rx) = std::sync::mpsc::channel();
    let tasks: Vec<(usize, Box<dyn FnOnce() -> Vec<SearchHitDto> + Send>)> = vec![
        (0, Box::new(move || {
            let v = engine.venues.venue(DataSource::Binance);
            v.search().search_tickers("BTC").map(|f| settle_found(f, 5)).unwrap_or_default().into_iter().map(search_hit_to_dto).collect()
        })),
        (1, Box::new(move || {
            let v = engine.venues.venue(DataSource::Yahoo);
            let mut hits = settle_found(v.search().known_tickers(""), 4);
            if hits.is_empty() {
                if let Ok(f) = v.search().search_tickers("AAPL") {
                    hits = settle_found(f, 4);
                }
            }
            hits.into_iter().map(search_hit_to_dto).collect()
        })),
        (2, Box::new(move || {
            let v = engine.venues.venue(DataSource::CryptoCap);
            settle_found(v.search().known_tickers(""), 4).into_iter().map(search_hit_to_dto).collect()
        })),
        (3, Box::new(move || {
            engine.venues.venue(DataSource::Polymarket).trending().and_then(|t| t.fetch_trending(5).ok()).unwrap_or_default().into_iter().map(search_hit_to_dto).collect()
        })),
        (4, Box::new(move || {
            let v = engine.venues.venue(DataSource::Oanda);
            settle_found(v.search().known_tickers(""), 3).into_iter().map(search_hit_to_dto).collect()
        })),
    ];
    let total = tasks.len();
    for (order, f) in tasks {
        let tx = tx.clone();
        std::thread::spawn(move || {
            let _ = tx.send((order, f()));
        });
    }
    drop(tx);

    let deadline = std::time::Instant::now() + std::time::Duration::from_millis(3_000);
    let mut batches: Vec<(usize, Vec<SearchHitDto>)> = Vec::with_capacity(total);
    for _ in 0..total {
        let remaining = deadline.saturating_duration_since(std::time::Instant::now());
        if remaining.is_zero() {
            break;
        }
        match rx.recv_timeout(remaining) {
            Ok(batch) => batches.push(batch),
            Err(_) => break,
        }
    }
    batches.sort_by_key(|(order, _)| *order);
    let mut out = Vec::new();
    for (_, hits) in batches {
        out.extend(hits);
    }
    out.truncate(limit);
    Ok(out)
}

pub(crate) fn analyze_chart(
    source_slug: &str,
    symbol: &str,
    timeframe_str: &str,
    limit: usize,
) -> Result<ChartAnalysisDto, String> {
    analyze_chart_with_params(source_slug, symbol, timeframe_str, limit, indicators::IndicatorParams::default())
}

pub(crate) fn analyze_chart_with_params(
    source_slug: &str,
    symbol: &str,
    timeframe_str: &str,
    limit: usize,
    params: indicators::IndicatorParams,
) -> Result<ChartAnalysisDto, String> {
    analyze_chart_internal(source_slug, symbol, timeframe_str, limit, params, true)
}

fn analyze_chart_internal(
    source_slug: &str,
    symbol: &str,
    timeframe_str: &str,
    limit: usize,
    params: indicators::IndicatorParams,
    start_stream: bool,
) -> Result<ChartAnalysisDto, String> {
    let params = params.sanitized();
    if start_stream {
        *lock(current_indicator_params()) = params.clone();
    }

    let source = parse_source(source_slug)?;
    let tf = Timeframe::parse(timeframe_str).map_err(|e| e.to_string())?;
    let engine = Engine::global();
    let instrument = InstrumentId::new(source, symbol);
    let venue_symbol = instrument.venue_symbol();
    let listing = instrument.listing();
    let venue = engine.venues.venue(source);

    let limit = limit.clamp(60, 1000);
    let req = CandleRequest {
        symbol: &venue_symbol,
        timeframe: tf,
        span: Span::Latest(limit),
    };
    let candles = venue
        .candles()
        .fetch(&req)
        .map(normalize)
        .map_err(|e| format_provider_error(&e.kind, source, tf))?;

    if candles.is_empty() {
        return Err(format!("No candle data returned for {} on {}", symbol, source.display_name()));
    }

    let streams_live = venue
        .candle_stream()
        .is_some_and(|s| s.listings().contains(&listing));

    let supports_seconds = venue_symbol.plan(Timeframe::SECOND_1).is_some();

    let base_bars = venue_symbol
        .plan(tf)
        .filter(|plan| !plan.is_native() && streams_live)
        .and_then(|plan| {
            let base_req = CandleRequest::latest(&venue_symbol, plan.base(), plan.per_target());
            let base = venue.candles().fetch(&base_req).ok()?;
            Some(plan.newest_bucket(&normalize(base)))
        })
        .unwrap_or_default();

    let bundle = indicators::compute_all_with_params(&candles, &params);
    let canonical = instrument.canonical_symbol();
    let base_asset = source.base_asset(&canonical);
    let quote_asset = source.quote_asset(&canonical);
    let short_name = instrument.short_name(&base_asset);
    let decimals = source.quoted_decimals(&canonical);
    let quoted_in_units = source.quoted_in_units(&canonical);

    let mode = if start_stream {
        *lock(last_chart_context()) = Some(LastChartContext {
            ticker: canonical.clone(),
            ticker_id: format!("{}:{}", source.watchlist_slug(), canonical),
            currency: quote_asset.clone().unwrap_or_else(|| "USD".to_owned()),
            candles: candles.clone(),
        });
        StreamManager::global().start(
            source,
            canonical.clone(),
            tf,
            candles.clone(),
            base_bars,
        )
    } else {
        "snapshot"
    };

    Ok(ChartAnalysisDto {
        meta: SymbolMetaDto {
            source_slug: source.watchlist_slug(),
            source_name: source.display_name(),
            symbol: canonical,
            short_name,
            base_asset,
            quote_asset,
            decimals,
            quoted_in_units,
            is_prediction: source.is_prediction_market(),
            timeframe: tf.label(),
            timeframe_ms: tf.nominal_ms(),
            streams_live,
            supports_seconds,
        },
        candles: candles.iter().map(kline_to_dto).collect(),
        indicators: bundle,
        mode,
    })
}

fn format_provider_error(
    kind: &degenview_market::error::ErrorKind,
    source: DataSource,
    requested_tf: Timeframe,
) -> String {
    use degenview_market::error::ErrorKind;
    let name = source.display_name();
    match kind {
        ErrorKind::Unsupported { timeframe } => {
            format!("{} isn't supported on this {name} market.", timeframe.label())
        }
        ErrorKind::RateLimited => format!("{name} is rate-limiting requests — wait a moment and retry."),
        ErrorKind::Blocked => format!("{name} blocked this request from the current network."),
        ErrorKind::Unauthorized | ErrorKind::MissingKey => format!("{name} requires valid API credentials."),
        ErrorKind::NotInPlan => format!("This {name} plan doesn't include {} candles.", requested_tf.label()),
        ErrorKind::UnknownSymbol => format!("Market not found on {name}."),
        ErrorKind::NoData => format!("No candle data returned by {name} for {}.", requested_tf.label()),
        ErrorKind::NoOlderData => "No older candle history available.".to_owned(),
        ErrorKind::NoTimeRange => format!("{name} doesn't support time-range history queries."),
        ErrorKind::NotOnFeed { symbol, feed } => format!("{symbol} isn't available on the {feed} feed."),
        ErrorKind::Refused(Some(msg)) => msg.clone(),
        ErrorKind::Refused(None) => format!("{name} refused the request."),
        ErrorKind::Transport(_) => format!("Network error reaching {name}. Check your connection and retry."),
        ErrorKind::Malformed(_) => format!("Unexpected response from {name}."),
        ErrorKind::Unisolated | ErrorKind::Interrupted => format!("Request to {name} was interrupted."),
        ErrorKind::Archive(msg) => format!("Local cache error: {msg}"),
    }
}

fn cadence_for(tf: Timeframe) -> Cadence {
    match tf.unit() {
        TimeUnit::Second => Cadence::Seconds,
        TimeUnit::Minute => Cadence::Minutes,
        TimeUnit::Hour => Cadence::Hours,
        TimeUnit::Day => Cadence::Days,
        TimeUnit::Week => Cadence::Weeks,
        TimeUnit::Month => Cadence::Months,
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeInit(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jstring {
    guard_jni(&mut env, |_| {
        let _ = Engine::global();
        ok_json("ready")
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeListVenues(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jstring {
    guard_jni(&mut env, |_| ok_json(list_venues()))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeSearchSymbols(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    source: JString<'_>,
    query: JString<'_>,
) -> jstring {
    guard_jni(&mut env, |env| {
        let src = read_str(env, &source);
        let q = read_str(env, &query);
        match search_symbols(&src, &q) {
            Ok(hits) => ok_json(hits),
            Err(e) => err_json(&e),
        }
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeFetchTrending(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    limit: jint,
) -> jstring {
    guard_jni(&mut env, |_| match fetch_trending(limit.clamp(1, 50) as usize) {
        Ok(hits) => ok_json(hits),
        Err(e) => err_json(&e),
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeAnalyzeChart(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    source: JString<'_>,
    symbol: JString<'_>,
    timeframe: JString<'_>,
    limit: jint,
) -> jstring {
    guard_jni(&mut env, |env| {
        let src = read_str(env, &source);
        let sym = read_str(env, &symbol);
        let tf = read_str(env, &timeframe);
        match analyze_chart(&src, &sym, &tf, limit.max(60) as usize) {
            Ok(res) => ok_json(res),
            Err(e) => err_json(&e),
        }
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativePriceMarks(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    top: jdouble,
    bottom: jdouble,
    height: jfloat,
    min_gap: jfloat,
    decimals: jint,
    logarithmic: jboolean,
) -> jstring {
    guard_jni(&mut env, |_| {
        let log_mode = logarithmic != 0 && top > 0.0 && bottom > 0.0;
        let dec = (decimals >= 0).then_some(decimals as u32);
        let y_fn = |price: f64| -> f32 {
            if log_mode {
                let lt = top.ln();
                let lb = bottom.ln();
                let span = (lt - lb).abs().max(1e-12);
                ((lt - price.max(1e-12).ln()) / span) as f32 * height
            } else {
                let span = (top - bottom).abs().max(1e-12);
                ((top - price) / span) as f32 * height
            }
        };
        let marks = price_marks(&PriceAxis {
            top,
            bottom,
            height,
            min_gap,
            decimals: dec,
            logarithmic: log_mode,
            y: &y_fn,
        });
        let dto: Vec<PriceMarkDto> = marks
            .into_iter()
            .map(|m| PriceMarkDto {
                value: m.value,
                bold: m.bold,
            })
            .collect();
        ok_json(dto)
    })
}

struct CachedTimeAxis {
    raw_times: String,
    cadence: Cadence,
    tz_offset_sec: i32,
    len: usize,
    axis: TimeAxis,
}

fn cached_time_axis() -> &'static Mutex<Option<CachedTimeAxis>> {
    static CACHE: OnceLock<Mutex<Option<CachedTimeAxis>>> = OnceLock::new();
    CACHE.get_or_init(|| Mutex::new(None))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeTimeLabels(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    times_sec_json: JString<'_>,
    timeframe: JString<'_>,
    first_bar: jint,
    last_bar: jint,
    spacing: jfloat,
    font_size: jfloat,
    tz_offset_sec: jint,
) -> jstring {
    guard_jni(&mut env, |env| {
        let raw_times = read_str(env, &times_sec_json);
        let tf_str = read_str(env, &timeframe);
        let tf = Timeframe::parse(&tf_str).unwrap_or(Timeframe::HOUR_4);
        let cadence = cadence_for(tf);

        let mut cache = lock(cached_time_axis());
        let needs_rebuild = cache.as_ref().is_none_or(|c| {
            c.raw_times != raw_times || c.cadence != cadence || c.tz_offset_sec != tz_offset_sec
        });
        if needs_rebuild {
            let times: Vec<i64> = match serde_json::from_str(&raw_times) {
                Ok(v) => v,
                Err(e) => return err_json(&format!("bad times json: {e}")),
            };
            if times.is_empty() {
                return ok_json(Vec::<TimeLabelDto>::new());
            }
            let shifted: Vec<i64> = times.iter().map(|t| *t + i64::from(tz_offset_sec)).collect();
            let len = shifted.len();
            *cache = Some(CachedTimeAxis {
                raw_times,
                cadence,
                tz_offset_sec,
                len,
                axis: TimeAxis::new(&shifted, cadence),
            });
        }
        let Some(entry) = cache.as_ref() else {
            return ok_json(Vec::<TimeLabelDto>::new());
        };
        if entry.len == 0 {
            return ok_json(Vec::<TimeLabelDto>::new());
        }
        let mut measure = |text: &str| text.chars().count() as f32 * (font_size * 0.62);
        let selection = entry.axis.select(spacing.max(1.0), font_size.max(8.0), &MONTHS, &mut measure, &hour24);
        let first = (first_bar.max(0) as usize).min(entry.len - 1);
        let last = (last_bar.max(0) as usize).min(entry.len - 1).max(first);
        let labels = entry.axis.labels(&selection, first, last, &MONTHS, &hour24);
        let dto: Vec<TimeLabelDto> = labels
            .into_iter()
            .map(|l| TimeLabelDto {
                index: l.index,
                text: l.text,
                bold: l.bold,
            })
            .collect();
        ok_json(dto)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativePollLive(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jstring {
    guard_jni(&mut env, |_| {
        let Some((src, sym, tf, candles, mode, changed, status)) = StreamManager::global().poll()
        else {
            return ok_json(LivePollDto {
                changed: false,
                mode: "idle",
                status: "idle".to_owned(),
                source_slug: None,
                symbol: None,
                timeframe: None,
                candles: None,
                indicators: None,
            });
        };
        let src_slug = src.watchlist_slug();
        let tf_label = tf.label();
        if !changed {
            return ok_json(LivePollDto {
                changed: false,
                mode,
                status,
                source_slug: Some(src_slug),
                symbol: Some(sym),
                timeframe: Some(tf_label),
                candles: None,
                indicators: None,
            });
        }
        let params = lock(current_indicator_params()).clone();
        let bundle = indicators::compute_all_with_params(&candles, &params);
        if let Some(ctx) = lock(last_chart_context()).as_mut() {
            ctx.candles = candles.clone();
        }
        ok_json(LivePollDto {
            changed: true,
            mode,
            status,
            source_slug: Some(src_slug),
            symbol: Some(sym),
            timeframe: Some(tf_label),
            candles: Some(candles.iter().map(kline_to_dto).collect()),
            indicators: Some(bundle),
        })
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeStopStream(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jstring {
    guard_jni(&mut env, |_| {
        StreamManager::global().stop();
        ok_json("stopped")
    })
}

#[derive(Deserialize)]
struct QuoteQueryItem {
    source_slug: String,
    symbol: String,
}

#[derive(Serialize)]
struct WatchlistQuoteDto {
    source_slug: String,
    symbol: String,
    price: f64,
    prev_price: Option<f64>,
    change: Option<f64>,
    change_pct: Option<f64>,
    decimals: Option<u8>,
    quoted_in_units: bool,
    market_closed: bool,
}

fn fetch_watchlist_quotes(items: Vec<QuoteQueryItem>) -> Vec<WatchlistQuoteDto> {
    let engine = Engine::global();
    let mut grouped: HashMap<(DataSource, Market), Vec<(QuoteQueryItem, VenueSymbol)>> =
        HashMap::new();
    for item in items {
        let Ok(src) = parse_source(&item.source_slug) else {
            continue;
        };
        let vs = VenueSymbol::new(src, &item.symbol);
        let mkt = vs.market();
        grouped.entry((src, mkt)).or_default().push((item, vs));
    }

    let mut out = Vec::new();
    std::thread::scope(|scope| {
        let handles: Vec<_> = grouped
            .into_iter()
            .map(|((src, market), batch)| {
                scope.spawn(move || {
                    let venue = engine.venues.venue(src);
                    let mut quotes_map: HashMap<String, (f64, Option<f64>, bool)> = HashMap::new();

                    if let Some(q_src) = venue.quotes() {
                        let reqs: Vec<QuoteRequest> = batch
                            .iter()
                            .map(|(_, vs)| QuoteRequest {
                                symbol: vs.clone(),
                                chain: None,
                            })
                            .collect();
                        let chunk_size = q_src.batch_size(market).max(1);
                        for chunk in reqs.chunks(chunk_size) {
                            if let Ok(fetched) = q_src.fetch_quotes(market, chunk) {
                                for (k, sq) in fetched.outcome.quotes {
                                    quotes_map.insert(k, (sq.price, sq.previous_day_price, sq.market_closed));
                                }
                            }
                        }
                    }

                    let mut group_dtos = Vec::with_capacity(batch.len());
                    for (item, vs) in batch {
                        let canon = vs.as_str();
                        let hit = quotes_map
                            .get(canon)
                            .or_else(|| quotes_map.get(&item.symbol))
                            .copied();
                        let (price, prev, closed) = match hit {
                            Some(found) if found.0.is_finite() => found,
                            _ => {
                                // Fallback: fetch 2 latest daily candles for 24h change when quotes endpoint lacks symbol
                                let fallback = venue
                                    .candles()
                                    .fetch(&CandleRequest::latest(&vs, Timeframe::DAY_1, 2))
                                    .ok()
                                    .map(normalize)
                                    .unwrap_or_default();
                                if let Some(last) = fallback.last() {
                                    let prev_p = if fallback.len() >= 2 {
                                        Some(fallback[fallback.len() - 2].close)
                                    } else {
                                        Some(last.open)
                                    };
                                    (last.close, prev_p, false)
                                } else {
                                    continue;
                                }
                            }
                        };
                        let (change, change_pct) = match prev {
                            Some(p) if p.is_finite() && p.abs() > 1e-12 => {
                                let chg = price - p;
                                (Some(chg), Some((chg / p.abs()) * 100.0))
                            }
                            _ => (None, None),
                        };
                        group_dtos.push(WatchlistQuoteDto {
                            source_slug: item.source_slug,
                            symbol: item.symbol,
                            price,
                            prev_price: prev,
                            change,
                            change_pct,
                            decimals: src.quoted_decimals(canon),
                            quoted_in_units: src.quoted_in_units(canon),
                            market_closed: closed,
                        });
                    }
                    group_dtos
                })
            })
            .collect();

        for h in handles {
            if let Ok(rows) = h.join() {
                out.extend(rows);
            }
        }
    });
    out
}

#[derive(Serialize)]
struct OlderBarsDto {
    added_count: usize,
    has_more: bool,
    candles: Vec<CandleDto>,
    indicators: indicators::IndicatorBundle,
}

#[derive(Serialize)]
struct SparklineDto {
    source_slug: String,
    symbol: String,
    closes: Vec<f64>,
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeAnalyzeChartWithParams(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    source: JString<'_>,
    symbol: JString<'_>,
    timeframe: JString<'_>,
    limit: jint,
    params_json: JString<'_>,
) -> jstring {
    guard_jni(&mut env, |env| {
        let src = read_str(env, &source);
        let sym = read_str(env, &symbol);
        let tf = read_str(env, &timeframe);
        let p_raw = read_str(env, &params_json);
        let params: indicators::IndicatorParams = serde_json::from_str(&p_raw).unwrap_or_default();
        match analyze_chart_with_params(&src, &sym, &tf, limit.max(60) as usize, params) {
            Ok(res) => ok_json(res),
            Err(e) => err_json(&e),
        }
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeAnalyzeChartSnapshot(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    source: JString<'_>,
    symbol: JString<'_>,
    timeframe: JString<'_>,
    limit: jint,
    params_json: JString<'_>,
) -> jstring {
    guard_jni(&mut env, |env| {
        let src = read_str(env, &source);
        let sym = read_str(env, &symbol);
        let tf = read_str(env, &timeframe);
        let p_raw = read_str(env, &params_json);
        let params: indicators::IndicatorParams = serde_json::from_str(&p_raw).unwrap_or_default();
        match analyze_chart_internal(&src, &sym, &tf, limit.max(60) as usize, params, false) {
            Ok(res) => ok_json(res),
            Err(e) => err_json(&e),
        }
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeLoadOlderBars(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    source: JString<'_>,
    symbol: JString<'_>,
    timeframe: JString<'_>,
    before_ms: jni::sys::jlong,
    count: jint,
) -> jstring {
    guard_jni(&mut env, |env| {
        let src_str = read_str(env, &source);
        let sym = read_str(env, &symbol);
        let tf_str = read_str(env, &timeframe);
        let Ok(src) = parse_source(&src_str) else {
            return err_json("unknown venue");
        };
        let Ok(tf) = Timeframe::parse(&tf_str) else {
            return err_json("invalid timeframe");
        };
        let max = count.clamp(50, 500) as usize;
        let instrument = InstrumentId::new(src, &sym);
        let venue_symbol = instrument.venue_symbol();
        let canonical = instrument.canonical_symbol();
        let venue = Engine::global().venues.venue(src);
        let end_ms = before_ms.saturating_sub(1).max(0);
        let req = CandleRequest::between(&venue_symbol, tf, 0, end_ms, max);
        let older = match venue.candles().fetch(&req).map(normalize) {
            Ok(v) => v,
            Err(e) => return err_json(&format!("{:?}", e.kind)),
        };
        let fetched_len = older.len();
        let Some((merged, added_count)) = StreamManager::global().prepend_history(src, &canonical, tf, older) else {
            return err_json("active chart changed");
        };
        let params = lock(current_indicator_params()).clone();
        let bundle = indicators::compute_all_with_params(&merged, &params);
        ok_json(OlderBarsDto {
            added_count,
            has_more: added_count > 0 && fetched_len >= max.saturating_sub(5),
            candles: merged.iter().map(kline_to_dto).collect(),
            indicators: bundle,
        })
    })
}

fn fetch_sparklines(items: Vec<QuoteQueryItem>) -> Vec<SparklineDto> {
    let engine = Engine::global();
    let ttl = Duration::from_secs(300);
    let mut cached_out = Vec::new();
    let mut to_fetch = Vec::new();

    {
        let cache = lock(sparkline_cache());
        for item in items {
            let key = format!("{}:{}", item.source_slug.to_ascii_uppercase(), item.symbol.to_ascii_uppercase());
            if let Some(entry) = cache.get(&key)
                && entry.fetched_at.elapsed() < ttl
            {
                cached_out.push(SparklineDto {
                    source_slug: item.source_slug,
                    symbol: item.symbol,
                    closes: entry.closes.clone(),
                });
            } else {
                to_fetch.push(item);
            }
        }
    }

    if !to_fetch.is_empty() {
        std::thread::scope(|scope| {
            let handles: Vec<_> = to_fetch
                .into_iter()
                .map(|item| {
                    scope.spawn(move || {
                        let Ok(src) = parse_source(&item.source_slug) else { return None };
                        let vs = VenueSymbol::new(src, &item.symbol);
                        let tf = if matches!(src, DataSource::Yahoo | DataSource::Alpaca | DataSource::Tiingo) {
                            Timeframe::DAY_1
                        } else {
                            Timeframe::HOUR_1
                        };
                        let bars = engine
                            .venues
                            .venue(src)
                            .candles()
                            .fetch(&CandleRequest::latest(&vs, tf, 24))
                            .ok()
                            .map(normalize)?;
                        let closes: Vec<f64> = bars.iter().map(|b| b.close).filter(|v| v.is_finite()).collect();
                        if closes.len() < 4 {
                            return None;
                        }
                        Some((item, closes))
                    })
                })
                .collect();

            let mut cache = lock(sparkline_cache());
            for h in handles {
                if let Ok(Some((item, closes))) = h.join() {
                    let key = format!("{}:{}", item.source_slug.to_ascii_uppercase(), item.symbol.to_ascii_uppercase());
                    cache.insert(key, SparklineCacheEntry { fetched_at: Instant::now(), closes: closes.clone() });
                    cached_out.push(SparklineDto {
                        source_slug: item.source_slug,
                        symbol: item.symbol,
                        closes,
                    });
                }
            }
        });
    }
    cached_out
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeFetchSparklines(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    items_json: JString<'_>,
) -> jstring {
    guard_jni(&mut env, |env| {
        let raw = read_str(env, &items_json);
        let items: Vec<QuoteQueryItem> = match serde_json::from_str(&raw) {
            Ok(v) => v,
            Err(e) => return err_json(&format!("bad sparkline json: {e}")),
        };
        ok_json(fetch_sparklines(items))
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeFetchWatchlistQuotes(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    items_json: JString<'_>,
) -> jstring {
    guard_jni(&mut env, |env| {
        let raw = read_str(env, &items_json);
        let items: Vec<QuoteQueryItem> = match serde_json::from_str(&raw) {
            Ok(v) => v,
            Err(e) => return err_json(&format!("bad quote request json: {e}")),
        };
        ok_json(fetch_watchlist_quotes(items))
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeSetApiKey(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    provider: JString<'_>,
    key_a: JString<'_>,
    key_b: JString<'_>,
) -> jstring {
    guard_jni(&mut env, |env| {
        let p = read_str(env, &provider).to_ascii_lowercase();
        let a = read_str(env, &key_a);
        let b = read_str(env, &key_b);
        let creds = &Engine::global().credentials;
        match p.as_str() {
            "cmc" | "coinmarketcap" => creds.set_cmc(Some(a)),
            "tiingo" => creds.set_tiingo(Some(a)),
            "alpaca" => creds.set_alpaca(Some((a, b))),
            "oanda" => {
                if a.trim().is_empty() || b.trim().is_empty() {
                    creds.set_oanda(None);
                } else {
                    creds.set_oanda(Some(OandaCredentials {
                        account_id: b,
                        access_token: a,
                        environment: OandaEnvironment::Live,
                    }));
                }
            }
            _ => return err_json("unsupported key provider"),
        }
        ok_json("saved")
    })
}

#[derive(Serialize)]
struct ComparePointDto {
    t: i64,
    c: f64,
}

#[derive(Serialize)]
struct CompareSeriesDto {
    source_slug: String,
    symbol: String,
    points: Vec<ComparePointDto>,
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeFetchCompareSeries(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    source: JString<'_>,
    symbol: JString<'_>,
    timeframe: JString<'_>,
    limit: jint,
) -> jstring {
    guard_jni(&mut env, |env| {
        let src_str = read_str(env, &source);
        let sym = read_str(env, &symbol);
        let tf_str = read_str(env, &timeframe);
        let Ok(src) = parse_source(&src_str) else {
            return err_json("unknown venue");
        };
        let Ok(tf) = Timeframe::parse(&tf_str) else {
            return err_json("invalid timeframe");
        };
        let instrument = InstrumentId::new(src, &sym);
        let vs = instrument.venue_symbol();
        let req = CandleRequest::latest(&vs, tf, limit.clamp(60, 500) as usize);
        let bars = match Engine::global().venues.venue(src).candles().fetch(&req).map(normalize) {
            Ok(v) => v,
            Err(e) => return err_json(&format!("{:?}", e.kind)),
        };
        let points = bars
            .into_iter()
            .filter(|b| b.close.is_finite())
            .map(|b| ComparePointDto {
                t: b.open_time,
                c: b.close,
            })
            .collect();
        ok_json(CompareSeriesDto {
            source_slug: src_str,
            symbol: instrument.canonical_symbol(),
            points,
        })
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeStartWatchlistStream(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    items_json: JString<'_>,
) -> jstring {
    guard_jni(&mut env, |env| {
        let raw = read_str(env, &items_json);
        let items: Vec<QuoteQueryItem> = match serde_json::from_str(&raw) {
            Ok(v) => v,
            Err(e) => return err_json(&format!("bad stream json: {e}")),
        };
        let mut spot = Vec::new();
        let mut perp = Vec::new();
        for item in items {
            if item.source_slug.eq_ignore_ascii_case("BINANCE") {
                if item.symbol.to_ascii_uppercase().ends_with(".P") {
                    perp.push(item.symbol);
                } else {
                    spot.push(item.symbol);
                }
            }
        }
        streams::WatchlistStreamManager::global().start_binance(spot, perp);
        ok_json("started")
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativePollWatchlistStream(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jstring {
    guard_jni(&mut env, |_| {
        ok_json(streams::WatchlistStreamManager::global().drain_ticks())
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeStopWatchlistStream(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jstring {
    guard_jni(&mut env, |_| {
        streams::WatchlistStreamManager::global().stop();
        ok_json("stopped")
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeListBundledScripts(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
) -> jstring {
    guard_jni(&mut env, |_| ok_json(degenview_pine::bundled::ALL))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeValidatePineScript(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    source: JString<'_>,
) -> jstring {
    guard_jni(&mut env, |env| {
        let src = read_str(env, &source);
        ok_json(degenview_pine::validate_script(&src))
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_app_openchart_android_data_RustBridge_nativeRunPineScript(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    source: JString<'_>,
    inputs_json: JString<'_>,
) -> jstring {
    guard_jni(&mut env, |env| {
        let src = read_str(env, &source);
        let raw_inputs = read_str(env, &inputs_json);
        let overrides: HashMap<String, serde_json::Value> = if raw_inputs.trim().is_empty() {
            HashMap::new()
        } else {
            serde_json::from_str(&raw_inputs).unwrap_or_default()
        };
        let (ticker, ticker_id, currency, candles) = {
            let guard = lock(last_chart_context());
            match guard.as_ref() {
                Some(ctx) if !ctx.candles.is_empty() => (
                    ctx.ticker.clone(),
                    ctx.ticker_id.clone(),
                    ctx.currency.clone(),
                    ctx.candles.clone(),
                ),
                _ => return err_json("Load a chart before running scripts."),
            }
        };
        let res = degenview_pine::run_script(&src, &candles, &ticker, &ticker_id, &currency, &overrides);
        ok_json(res)
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn lists_all_venues() {
        let venues = list_venues();
        assert_eq!(venues.len(), DataSource::ALL.len());
        assert!(venues.iter().any(|v| v.slug == "BINANCE" && v.streams_live));
        assert!(venues.iter().any(|v| v.slug == "YAHOO"));
    }
}