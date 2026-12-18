use degenview_market::catalog::registry::Registry;
use degenview_market::ports::archive::{CandleArchive, Coverage, Error as ArchiveError, Merge, Series};
use degenview_market::ports::cache::{CacheStore, Cached};
use degenview_market::ports::clock::Clock;
use degenview_market::ports::context::MarketContext;
use degenview_market::ports::credentials::Credentials;
use degenview_market::ports::diagnostics::Diagnostics;
use degenview_market::ports::http::{Answer, Error as HttpError, Http, Pace, Request, Retry};
use degenview_market::ports::ledger::RequestLedger;
use degenview_market::venues::Venues;
use degenview_market_core::lock::lock;
use degenview_market_core::market::oanda::OandaCredentials;
use degenview_market_core::{DataSource, Kline};
use serde_json::Value;
use std::collections::{BTreeMap, HashMap, VecDeque};
use std::sync::{Arc, Mutex, OnceLock};
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};
use ureq::http::Response;

const TIMEOUT: Duration = Duration::from_secs(12);
const MAX_BODY_BYTES: u64 = 8 * 1024 * 1024;
const MAX_DIAGNOSTIC_LINES: usize = 200;

/// Installs the default rustls crypto provider once per process.
#[allow(deprecated)]
pub fn ensure_tls_provider() {
    static INIT: OnceLock<()> = OnceLock::new();
    INIT.get_or_init(|| {
        let _ = rustls::crypto::ring::default_provider().install_default();
    });
}

/// Real system wall clock in Unix epoch milliseconds.
pub struct SystemClock;

impl Clock for SystemClock {
    fn now_ms(&self) -> i64 {
        SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map_or(0, |d| d.as_millis().min(i64::MAX as u128) as i64)
    }
}

struct RateLimiter {
    slots: Mutex<VecDeque<Instant>>,
    span: Duration,
}

impl RateLimiter {
    fn new(gap: Duration) -> Self {
        Self {
            slots: Mutex::new(VecDeque::new()),
            span: gap,
        }
    }

    fn wait_for_slot(&self) {
        let now = Instant::now();
        let wait = {
            let mut slots = lock(&self.slots);
            while slots.front().is_some_and(|s| *s + self.span <= now) {
                slots.pop_front();
            }
            let slot = slots.back().map_or(now, |last| (*last + self.span).max(now));
            slots.push_back(slot);
            slot.saturating_duration_since(now)
        };
        if !wait.is_zero() {
            std::thread::sleep(wait);
        }
    }
}

struct Limiters {
    coingecko: RateLimiter,
    geckoterminal: RateLimiter,
    kraken: RateLimiter,
    tiingo: RateLimiter,
    crypto_cap: RateLimiter,
    alpaca: RateLimiter,
}

impl Limiters {
    fn new() -> Self {
        Self {
            coingecko: RateLimiter::new(Duration::from_secs(4)),
            geckoterminal: RateLimiter::new(Duration::from_millis(2_200)),
            kraken: RateLimiter::new(Duration::from_secs(6)),
            tiingo: RateLimiter::new(Duration::from_secs(1)),
            crypto_cap: RateLimiter::new(Duration::from_secs(2)),
            alpaca: RateLimiter::new(Duration::from_millis(350)),
        }
    }

    fn wait(&self, pace: Pace) {
        match pace {
            Pace::CoinGecko => self.coingecko.wait_for_slot(),
            Pace::GeckoTerminal => self.geckoterminal.wait_for_slot(),
            Pace::Kraken => self.kraken.wait_for_slot(),
            Pace::Tiingo => self.tiingo.wait_for_slot(),
            Pace::CryptoCap => self.crypto_cap.wait_for_slot(),
            Pace::Alpaca { waits } => {
                if waits {
                    self.alpaca.wait_for_slot();
                }
            }
        }
    }
}

/// HTTP transport over `ureq` with bundled Mozilla root certificates (`webpki-roots`).
pub struct NetHttp {
    agent: ureq::Agent,
    limiters: Limiters,
}

impl NetHttp {
    pub fn new() -> Self {
        ensure_tls_provider();
        let config = ureq::Agent::config_builder()
            .timeout_global(Some(TIMEOUT))
            .http_status_as_error(false)
            .max_redirects(5)
            .build();
        Self {
            agent: ureq::Agent::new_with_config(config),
            limiters: Limiters::new(),
        }
    }
}

fn read_raw_answer(
    answer: Result<Response<ureq::Body>, ureq::Error>,
    max_body_bytes: u64,
) -> Result<(Answer, Option<String>), HttpError> {
    let mut response = match answer {
        Ok(resp) => resp,
        Err(ureq::Error::StatusCode(code)) => return Err(HttpError::Status(code)),
        Err(error) => return Err(HttpError::Network(error.to_string())),
    };
    let status = response.status().as_u16();
    let retry_after = response
        .headers()
        .get("retry-after")
        .and_then(|value| value.to_str().ok())
        .map(str::to_owned);
    let set_cookies = response
        .headers()
        .get_all("set-cookie")
        .iter()
        .filter_map(|value| value.to_str().ok())
        .map(str::to_owned)
        .collect();
    let body = match response
        .body_mut()
        .with_config()
        .limit(max_body_bytes)
        .read_to_string()
    {
        Ok(text) => text,
        Err(ureq::Error::BodyExceedsLimit(limit)) => return Err(HttpError::BodyTooLarge(limit)),
        Err(_) if status >= 300 => String::new(),
        Err(error) => return Err(HttpError::Network(error.to_string())),
    };
    Ok((
        Answer {
            status,
            body,
            set_cookies,
        },
        retry_after,
    ))
}

fn retry_delay(retry_after: Option<&str>, attempt: usize) -> Duration {
    if let Some(secs) = retry_after.and_then(|v| v.trim().parse::<u64>().ok()) {
        return Duration::from_secs(secs.min(5));
    }
    Duration::from_millis(250_u64.saturating_mul(1_u64 << attempt.min(3)))
}

fn is_transient(err: &HttpError) -> bool {
    matches!(
        err,
        HttpError::Status(408 | 425 | 429 | 500..=599) | HttpError::Network(_)
    )
}

impl Http for NetHttp {
    fn get(&self, request: &Request<'_>) -> Result<String, HttpError> {
        if let Some(pace) = request.pace {
            self.limiters.wait(pace);
        }
        let limit = request.max_body_bytes.unwrap_or(MAX_BODY_BYTES);
        let attempts = if request.retry == Retry::Transient {
            2
        } else {
            1
        };
        let mut last_err = HttpError::Network("request did not run".to_owned());
        for attempt in 0..attempts {
            let mut req = self.agent.get(request.url);
            for &(name, value) in request.headers {
                req = req.header(name, value);
            }
            match read_raw_answer(req.call(), limit) {
                Ok((answer, retry_after)) if answer.status >= 400 => {
                    let err = HttpError::Status(answer.status);
                    if attempt + 1 < attempts && is_transient(&err) {
                        std::thread::sleep(retry_delay(retry_after.as_deref(), attempt));
                        last_err = err;
                        continue;
                    }
                    return Err(err);
                }
                Ok((answer, _)) => return Ok(answer.body),
                Err(err) => {
                    if attempt + 1 < attempts && is_transient(&err) {
                        std::thread::sleep(retry_delay(None, attempt));
                        last_err = err;
                        continue;
                    }
                    return Err(err);
                }
            }
        }
        Err(last_err)
    }

    fn get_raw(&self, request: &Request<'_>) -> Result<Answer, HttpError> {
        if let Some(pace) = request.pace {
            self.limiters.wait(pace);
        }
        let limit = request.max_body_bytes.unwrap_or(MAX_BODY_BYTES);
        let mut req = self.agent.get(request.url);
        for &(name, value) in request.headers {
            req = req.header(name, value);
        }
        read_raw_answer(req.call(), limit).map(|(answer, _)| answer)
    }

    fn post_json(&self, request: &Request<'_>, body: &str) -> Result<Answer, HttpError> {
        if let Some(pace) = request.pace {
            self.limiters.wait(pace);
        }
        let limit = request.max_body_bytes.unwrap_or(MAX_BODY_BYTES);
        let mut req = self
            .agent
            .post(request.url)
            .header("Content-Type", "application/json");
        for &(name, value) in request.headers {
            req = req.header(name, value);
        }
        read_raw_answer(req.send(body), limit).map(|(answer, _)| answer)
    }
}

/// Optional user-supplied credentials configured on the device.
#[derive(Default)]
pub struct AndroidCredentials {
    alpaca: Mutex<Option<(String, String)>>,
    oanda: Mutex<Option<OandaCredentials>>,
    cmc: Mutex<Option<String>>,
    tiingo: Mutex<Option<String>>,
}

impl AndroidCredentials {
    pub fn set_cmc(&self, key: Option<String>) {
        *lock(&self.cmc) = key.filter(|s| !s.trim().is_empty());
    }

    pub fn set_tiingo(&self, key: Option<String>) {
        *lock(&self.tiingo) = key.filter(|s| !s.trim().is_empty());
    }

    pub fn set_alpaca(&self, key: Option<(String, String)>) {
        *lock(&self.alpaca) = key.filter(|(k, s)| !k.trim().is_empty() && !s.trim().is_empty());
    }

    pub fn set_oanda(&self, creds: Option<OandaCredentials>) {
        *lock(&self.oanda) = creds;
    }
}

impl Credentials for AndroidCredentials {
    fn alpaca(&self) -> Option<(String, String)> {
        lock(&self.alpaca).clone()
    }

    fn oanda(&self) -> Option<OandaCredentials> {
        lock(&self.oanda).clone()
    }

    fn cmc(&self) -> Option<String> {
        lock(&self.cmc).clone()
    }

    fn tiingo(&self) -> Option<String> {
        lock(&self.tiingo).clone()
    }
}

/// TTL-aware in-memory lookup cache for venue catalogs and metadata.
pub struct MemoryCache {
    clock: Arc<SystemClock>,
    entries: Mutex<HashMap<(String, String), (i64, Value)>>,
}

impl MemoryCache {
    pub fn new(clock: Arc<SystemClock>) -> Self {
        Self {
            clock,
            entries: Mutex::default(),
        }
    }
}

impl CacheStore for MemoryCache {
    fn get_value(&self, namespace: &str, key: &str, ttl: Duration) -> Option<Cached<Value>> {
        let (at_ms, value) = lock(&self.entries)
            .get(&(namespace.to_owned(), key.to_owned()))?
            .clone();
        let elapsed_ms = self.clock.now_ms().saturating_sub(at_ms).max(0) as u64;
        let age = Duration::from_millis(elapsed_ms);
        Some(Cached {
            value,
            age,
            fresh: age < ttl,
        })
    }

    fn put_value(&self, namespace: &str, key: &str, value: Value) {
        lock(&self.entries).insert(
            (namespace.to_owned(), key.to_owned()),
            (self.clock.now_ms(), value),
        );
    }
}

/// Bounded in-memory candle archive & request ledger.
#[derive(Default)]
pub struct MemoryArchive {
    candles: Mutex<HashMap<Series, BTreeMap<i64, Kline>>>,
    coverage: Mutex<HashMap<Series, Coverage>>,
    requests: Mutex<VecDeque<(DataSource, i64)>>,
    downloads: Mutex<VecDeque<(DataSource, i64, usize)>>,
}

impl CandleArchive for MemoryArchive {
    fn candles(
        &self,
        series: &Series,
        start_ms: i64,
        end_ms: i64,
        max: usize,
    ) -> Result<Vec<Kline>, ArchiveError> {
        let stored = lock(&self.candles);
        let Some(map) = stored.get(series) else {
            return Ok(Vec::new());
        };
        let mut out: Vec<Kline> = map
            .range(start_ms..end_ms.max(start_ms))
            .rev()
            .take(max)
            .map(|(_, kline)| kline.clone())
            .collect();
        out.reverse();
        Ok(out)
    }

    fn store(
        &self,
        series: &Series,
        candles: &[Kline],
        downloaded: Option<Coverage>,
    ) -> Result<(), ArchiveError> {
        let mut stored = lock(&self.candles);
        let held = stored.entry(series.clone()).or_default();
        for candle in candles {
            held.insert(candle.open_time, candle.clone());
        }
        if let Some(span) = downloaded {
            let mut cov = lock(&self.coverage);
            let joined = cov.get(series).map_or(span, |old| old.joined(span));
            cov.insert(series.clone(), joined);
        }
        Ok(())
    }

    fn merge(&self, series: &Series, open_time: i64, merge: &mut Merge<'_>) -> Result<(), ArchiveError> {
        let mut stored = lock(&self.candles);
        let held = stored.entry(series.clone()).or_default();
        let coverage = lock(&self.coverage).get(series).copied();
        if let Some(candle) = merge(held.get(&open_time), coverage) {
            held.insert(open_time, candle);
        }
        Ok(())
    }

    fn coverage(&self, series: &Series) -> Result<Option<Coverage>, ArchiveError> {
        Ok(lock(&self.coverage).get(series).copied())
    }
}

impl RequestLedger for MemoryArchive {
    fn record_request(&self, source: DataSource, at_ms: i64) -> Result<(), ArchiveError> {
        let mut q = lock(&self.requests);
        if q.len() >= 2000 {
            q.pop_front();
        }
        q.push_back((source, at_ms));
        Ok(())
    }

    fn requests_since(&self, source: DataSource, since_ms: i64) -> Result<u64, ArchiveError> {
        Ok(lock(&self.requests)
            .iter()
            .filter(|(s, at)| *s == source && *at >= since_ms)
            .count() as u64)
    }

    fn record_download(&self, source: DataSource, at_ms: i64, candles: usize) -> Result<(), ArchiveError> {
        let mut q = lock(&self.downloads);
        if q.len() >= 2000 {
            q.pop_front();
        }
        q.push_back((source, at_ms, candles));
        Ok(())
    }

    fn downloaded_since(&self, source: DataSource, since_ms: i64) -> Result<u64, ArchiveError> {
        Ok(lock(&self.downloads)
            .iter()
            .filter(|(s, at, _)| *s == source && *at >= since_ms)
            .map(|(_, _, c)| *c as u64)
            .sum())
    }
}

/// Bounded ring-buffer diagnostics logger.
#[derive(Default)]
pub struct AndroidDiagnostics {
    lines: Mutex<VecDeque<String>>,
}

impl AndroidDiagnostics {
    #[allow(dead_code)]
    pub fn recent(&self) -> Vec<String> {
        lock(&self.lines).iter().cloned().collect()
    }
}

impl Diagnostics for AndroidDiagnostics {
    fn note(&self, source: DataSource, line: &str) {
        let mut lines = lock(&self.lines);
        if lines.len() >= MAX_DIAGNOSTIC_LINES {
            lines.pop_front();
        }
        lines.push_back(format!("{}: {line}", source.watchlist_slug()));
    }
}

/// Global market engine shared across JNI calls.
#[allow(dead_code)]
pub struct Engine {
    pub venues: Venues,
    pub catalogs: Arc<Registry>,
    pub credentials: Arc<AndroidCredentials>,
    pub diagnostics: Arc<AndroidDiagnostics>,
}

impl Engine {
    pub fn global() -> &'static Self {
        static ENGINE: OnceLock<Engine> = OnceLock::new();
        ENGINE.get_or_init(|| {
            ensure_tls_provider();
            let clock = Arc::new(SystemClock);
            let archive = Arc::new(MemoryArchive::default());
            let credentials = Arc::new(AndroidCredentials::default());
            let diagnostics = Arc::new(AndroidDiagnostics::default());
            let catalogs = Arc::new(Registry::default());
            let context = MarketContext {
                http: Arc::new(NetHttp::new()),
                clock: clock.clone(),
                credentials: credentials.clone(),
                cache: Arc::new(MemoryCache::new(clock)),
                archive: archive.clone(),
                ledger: archive,
                diagnostics: diagnostics.clone(),
                catalogs: catalogs.clone(),
            };
            let venues = Venues::new(&context);
            Self {
                venues,
                catalogs,
                credentials,
                diagnostics,
            }
        })
    }
}
