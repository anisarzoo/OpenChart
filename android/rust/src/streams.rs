use crate::ports::Engine;
use degenview_market::candles::normalize;
use degenview_market::venue::candles::CandleRequest;
use degenview_market::venue::socket::{Frame, Keepalive, Session};
use degenview_market::venue::streams::CandleSockets;
use degenview_market_core::lock::lock;
use degenview_market_core::market::bucket::Grid;
use degenview_market_core::market::live::{LiveFold, extend_live};
use degenview_market_core::{DataSource, Kline, Timeframe, VenueSymbol};
use std::io;
use std::net::{TcpStream, ToSocketAddrs};
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};
use std::sync::{Arc, Mutex, OnceLock};
use std::thread::JoinHandle;
use std::time::{Duration, Instant};
use tungstenite::{Connector, Message, WebSocket, stream::MaybeTlsStream};

const CONNECT_TIMEOUT: Duration = Duration::from_secs(8);
const READ_TIMEOUT: Duration = Duration::from_secs(2);
const PING_AFTER: Duration = Duration::from_secs(15);
const PONG_TIMEOUT: Duration = Duration::from_secs(10);

#[allow(deprecated)]
fn tls_connector() -> Connector {
    static CONFIG: OnceLock<Arc<rustls::ClientConfig>> = OnceLock::new();
    let cfg = CONFIG.get_or_init(|| {
        crate::ports::ensure_tls_provider();
        let root_store = rustls::RootCertStore {
            roots: webpki_roots::TLS_SERVER_ROOTS.to_vec(),
        };
        let cfg = rustls::ClientConfig::builder_with_provider(Arc::new(
            rustls::crypto::ring::default_provider(),
        ))
        .with_safe_default_protocol_versions()
        .expect("tls versions")
        .with_root_certificates(root_store)
        .with_no_client_auth();
        Arc::new(cfg)
    });
    Connector::Rustls(cfg.clone())
}

pub struct LiveState {
    pub source: DataSource,
    pub symbol: String,
    pub timeframe: Timeframe,
    pub candles: Vec<Kline>,
    pub mode: &'static str,
    pub revision: u64,
    pub last_delivered_rev: u64,
    pub status: String,
}

pub struct StreamManager {
    state: Arc<Mutex<Option<LiveState>>>,
    stop_flag: Arc<AtomicBool>,
    generation: AtomicU64,
    workers: Mutex<Vec<JoinHandle<()>>>,
}

impl StreamManager {
    pub fn global() -> &'static Self {
        static MANAGER: OnceLock<StreamManager> = OnceLock::new();
        MANAGER.get_or_init(|| Self {
            state: Arc::new(Mutex::new(None)),
            stop_flag: Arc::new(AtomicBool::new(false)),
            generation: AtomicU64::new(0),
            workers: Mutex::new(Vec::new()),
        })
    }

    pub fn stop(&self) {
        self.stop_flag.store(true, Ordering::SeqCst);
        self.generation.fetch_add(1, Ordering::SeqCst);
        let handles: Vec<JoinHandle<()>> = std::mem::take(&mut *lock(&self.workers));
        for h in handles {
            let _ = h.join();
        }
        *lock(&self.state) = None;
    }

    pub fn start(
        &self,
        source: DataSource,
        symbol: String,
        timeframe: Timeframe,
        initial_candles: Vec<Kline>,
        base_bars: Vec<Kline>,
    ) -> &'static str {
        self.stop();
        self.stop_flag.store(false, Ordering::SeqCst);
        let stream_gen = self.generation.fetch_add(1, Ordering::SeqCst) + 1;

        let venue_symbol = VenueSymbol::new(source, &symbol);
        let listing = venue_symbol.listing();
        let venue = Engine::global().venues.venue(source);

        let stream_info = venue.candle_stream().and_then(|stream| {
            if !stream.listings().contains(&listing) {
                return None;
            }
            let plan = venue_symbol.plan(timeframe)?;
            let base = plan.base();
            let sockets = stream.open(listing, std::slice::from_ref(&venue_symbol), base)?;
            Some((sockets, base, stream.partial()))
        });

        let mode = if stream_info.is_some() {
            "streaming"
        } else {
            "polling"
        };

        {
            let mut guard = lock(&self.state);
            *guard = Some(LiveState {
                source,
                symbol: symbol.clone(),
                timeframe,
                candles: initial_candles,
                mode,
                revision: 1,
                last_delivered_rev: 1,
                status: mode.to_owned(),
            });
        }

        let stop = self.stop_flag.clone();
        let state = self.state.clone();

        let handle = if let Some((sockets, base_tf, partial)) = stream_info {
            std::thread::spawn(move || {
                run_ws_stream(
                    stream_gen,
                    stop,
                    state,
                    source,
                    venue_symbol,
                    timeframe,
                    base_tf,
                    partial,
                    base_bars,
                    sockets,
                );
            })
        } else {
            std::thread::spawn(move || {
                run_polling_loop(stop, state, source, venue_symbol, timeframe);
            })
        };

        lock(&self.workers).push(handle);
        mode
    }

    pub fn poll(&self) -> Option<(DataSource, String, Timeframe, Vec<Kline>, &'static str, bool, String)> {
        let mut guard = lock(&self.state);
        let st = guard.as_mut()?;
        let changed = st.revision != st.last_delivered_rev;
        if changed {
            st.last_delivered_rev = st.revision;
        }
        Some((
            st.source,
            st.symbol.clone(),
            st.timeframe,
            if changed { st.candles.clone() } else { Vec::new() },
            st.mode,
            changed,
            st.status.clone(),
        ))
    }

    /// Merges older historical candles into the active live series and returns `(merged, added_count)`.
    pub fn prepend_history(
        &self,
        source: DataSource,
        symbol: &str,
        timeframe: Timeframe,
        older: Vec<Kline>,
    ) -> Option<(Vec<Kline>, usize)> {
        let mut guard = lock(&self.state);
        let st = guard.as_mut()?;
        if st.source != source || st.symbol != symbol || st.timeframe != timeframe {
            return None;
        }
        let earliest = st.candles.first().map(|c| c.open_time).unwrap_or(i64::MAX);
        let mut fresh_prefix: Vec<Kline> = older
            .into_iter()
            .filter(|k| k.open_time < earliest)
            .collect();
        fresh_prefix.sort_by_key(|k| k.open_time);
        fresh_prefix.dedup_by_key(|k| k.open_time);
        let added = fresh_prefix.len();
        if added > 0 {
            let mut merged = fresh_prefix;
            merged.extend(st.candles.iter().cloned());
            st.candles = merged;
            st.revision = st.revision.saturating_add(1);
        }
        Some((st.candles.clone(), added))
    }
}

fn connect_session(session: &Session) -> Result<WebSocket<MaybeTlsStream<TcpStream>>, String> {
    let addr_str = format!("{}:{}", session.host, session.port);
    let addr = addr_str
        .to_socket_addrs()
        .map_err(|e| format!("DNS error: {e}"))?
        .next()
        .ok_or_else(|| "no resolved addresses".to_owned())?;
    let tcp = TcpStream::connect_timeout(&addr, CONNECT_TIMEOUT)
        .map_err(|e| format!("TCP connect error: {e}"))?;
    let (mut socket, _) = tungstenite::client_tls_with_config(
        &session.url,
        tcp,
        None,
        Some(tls_connector()),
    )
    .map_err(|e| format!("WS handshake error: {e}"))?;

    match socket.get_mut() {
        MaybeTlsStream::Plain(s) => {
            let _ = s.set_read_timeout(Some(READ_TIMEOUT));
            let _ = s.set_write_timeout(Some(READ_TIMEOUT));
        }
        MaybeTlsStream::Rustls(s) => {
            let _ = s.sock.set_read_timeout(Some(READ_TIMEOUT));
            let _ = s.sock.set_write_timeout(Some(READ_TIMEOUT));
        }
        _ => {}
    }

    for sub in &session.subscribe {
        socket
            .send(Message::Text(sub.clone().into()))
            .map_err(|e| format!("WS subscribe error: {e}"))?;
    }
    Ok(socket)
}

#[allow(clippy::too_many_arguments)]
fn run_ws_stream(
    _gen: u64,
    stop: Arc<AtomicBool>,
    state: Arc<Mutex<Option<LiveState>>>,
    source: DataSource,
    venue_symbol: VenueSymbol,
    target_tf: Timeframe,
    base_tf: Timeframe,
    partial: bool,
    initial_base_bars: Vec<Kline>,
    sockets: CandleSockets,
) {
    let Some(session) = sockets.sessions.into_iter().next() else {
        run_polling_loop(stop, state, source, venue_symbol, target_tf);
        return;
    };

    let grid = venue_symbol
        .plan(target_tf)
        .map_or(Grid::Utc, |plan| plan.grid());
    let mut fold = LiveFold::default();
    if !initial_base_bars.is_empty() && base_tf != target_tf {
        let mut guard = lock(&state);
        if let Some(st) = guard.as_mut() {
            let current = std::mem::take(&mut st.candles);
            st.candles = fold.merge_fetched(
                grid,
                target_tf,
                current.clone(),
                initial_base_bars,
                &current,
                None,
                500,
            );
        }
    }

    let mut backoff_secs = 1_u64;
    while !stop.load(Ordering::SeqCst) {
        match connect_session(&session) {
            Ok(mut socket) => {
                backoff_secs = 1;
                {
                    let mut guard = lock(&state);
                    if let Some(st) = guard.as_mut() {
                        st.mode = "streaming";
                        st.status = "live".to_owned();
                    }
                }
                let mut last_msg = Instant::now();
                let mut last_data = Instant::now();
                let mut ping_sent: Option<Instant> = None;

                while !stop.load(Ordering::SeqCst) {
                    match socket.read() {
                        Ok(Message::Pong(_)) => {
                            last_msg = Instant::now();
                            ping_sent = None;
                        }
                        Ok(Message::Ping(payload)) => {
                            last_msg = Instant::now();
                            let _ = socket.send(Message::Pong(payload));
                        }
                        Ok(Message::Text(ref text))
                            if matches!(
                                session.keepalive,
                                Keepalive::Text { pong, .. } if text.as_str().starts_with(pong)
                            ) =>
                        {
                            last_msg = Instant::now();
                            ping_sent = None;
                        }
                        Ok(msg) => {
                            let now = Instant::now();
                            last_msg = now;
                            last_data = now;
                            ping_sent = None;
                            let updates = match &msg {
                                Message::Text(t) => (sockets.parse)(Frame::Text(t.as_str())),
                                Message::Binary(b) => (sockets.parse)(Frame::Binary(b)),
                                Message::Close(_) => break,
                                _ => Vec::new(),
                            };
                            if !updates.is_empty() {
                                let mut guard = lock(&state);
                                if let Some(st) = guard.as_mut() {
                                    let mut any_changed = false;
                                    for (msg_sym, kline) in updates {
                                        if source.same_id(&msg_sym, venue_symbol.as_str())
                                            || msg_sym == venue_symbol.as_str()
                                        {
                                            let changed = if partial {
                                                extend_live(grid, target_tf, &mut st.candles, &kline)
                                                    .is_some()
                                            } else {
                                                fold.apply(
                                                    grid,
                                                    target_tf,
                                                    base_tf,
                                                    &mut st.candles,
                                                    kline,
                                                )
                                                .is_some()
                                            };
                                            if changed {
                                                any_changed = true;
                                            }
                                        }
                                    }
                                    if any_changed {
                                        st.revision = st.revision.saturating_add(1);
                                        st.status = "live".to_owned();
                                    }
                                }
                            }
                        }
                        Err(tungstenite::Error::Io(e))
                            if matches!(
                                e.kind(),
                                io::ErrorKind::TimedOut | io::ErrorKind::WouldBlock
                            ) =>
                        {
                            let now = Instant::now();
                            if now.duration_since(last_data) >= session.max_data_silence
                                || ping_sent.is_some_and(|p| now.duration_since(p) >= PONG_TIMEOUT)
                            {
                                break;
                            }
                            if ping_sent.is_none() && now.duration_since(last_msg) >= PING_AFTER {
                                let send_res = socket.send(match session.keepalive {
                                    Keepalive::Frame => Message::Ping(Vec::new().into()),
                                    Keepalive::Text { ping, .. } => Message::Text(ping.into()),
                                });
                                if send_res.is_err() {
                                    break;
                                }
                                ping_sent = Some(now);
                            }
                        }
                        Err(_) => break,
                    }
                }
            }
            Err(err) => {
                let mut guard = lock(&state);
                if let Some(st) = guard.as_mut() {
                    st.status = format!("reconnecting ({err})");
                }
            }
        }

        // Brief interruptible backoff before reconnecting
        for _ in 0..(backoff_secs * 5) {
            if stop.load(Ordering::SeqCst) {
                return;
            }
            std::thread::sleep(Duration::from_millis(200));
        }
        backoff_secs = (backoff_secs * 2).min(15);
    }
}

fn run_polling_loop(
    stop: Arc<AtomicBool>,
    state: Arc<Mutex<Option<LiveState>>>,
    source: DataSource,
    venue_symbol: VenueSymbol,
    timeframe: Timeframe,
) {
    let venue = Engine::global().venues.venue(source);
    let paced = venue
        .info()
        .pace
        .is_some_and(|p| p.spaces_requests());
    let interval_secs = if paced { 16_u64 } else { 5_u64 };

    while !stop.load(Ordering::SeqCst) {
        for _ in 0..(interval_secs * 5) {
            if stop.load(Ordering::SeqCst) {
                return;
            }
            std::thread::sleep(Duration::from_millis(200));
        }

        let req = CandleRequest::latest(&venue_symbol, timeframe, 12);
        if let Ok(fresh) = venue.candles().fetch(&req).map(normalize) {
            if !fresh.is_empty() {
                let mut guard = lock(&state);
                if let Some(st) = guard.as_mut() {
                    let mut changed = false;
                    for k in fresh {
                        if let Some(pos) = st.candles.iter().position(|c| c.open_time == k.open_time) {
                            if st.candles[pos] != k {
                                st.candles[pos] = k;
                                changed = true;
                            }
                        } else if st
                            .candles
                            .last()
                            .is_none_or(|last| k.open_time > last.open_time)
                        {
                            st.candles.push(k);
                            changed = true;
                        }
                    }
                    if changed {
                        st.revision = st.revision.saturating_add(1);
                        st.status = "polled".to_owned();
                    }
                }
            }
        }
    }
}

/// Live mini-ticker WebSocket stream for Binance Spot & Futures symbols on the Watchlist tab.
#[derive(Clone, Debug, serde::Serialize)]
pub struct WatchlistTick {
    pub source_slug: String,
    pub symbol: String,
    pub price: f64,
    pub open_24h: f64,
    pub change: f64,
    pub change_pct: f64,
}

pub struct WatchlistStreamManager {
    ticks: Arc<Mutex<std::collections::HashMap<String, WatchlistTick>>>,
    stop_flag: Arc<AtomicBool>,
    workers: Mutex<Vec<JoinHandle<()>>>,
}

impl WatchlistStreamManager {
    pub fn global() -> &'static Self {
        static MANAGER: OnceLock<WatchlistStreamManager> = OnceLock::new();
        MANAGER.get_or_init(|| Self {
            ticks: Arc::new(Mutex::new(std::collections::HashMap::new())),
            stop_flag: Arc::new(AtomicBool::new(false)),
            workers: Mutex::new(Vec::new()),
        })
    }

    pub fn stop(&self) {
        self.stop_flag.store(true, Ordering::SeqCst);
        let handles: Vec<JoinHandle<()>> = std::mem::take(&mut *lock(&self.workers));
        for h in handles {
            let _ = h.join();
        }
    }

    pub fn start_binance(&self, spot_symbols: Vec<String>, perp_symbols: Vec<String>) {
        self.stop();
        self.stop_flag.store(false, Ordering::SeqCst);
        if !spot_symbols.is_empty() {
            let stop = self.stop_flag.clone();
            let ticks = self.ticks.clone();
            let streams = spot_symbols
                .into_iter()
                .take(40)
                .map(|s| format!("{}@miniTicker", s.to_ascii_lowercase()))
                .collect::<Vec<_>>()
                .join("/");
            let url = format!("wss://stream.binance.com:9443/stream?streams={streams}");
            let h = std::thread::spawn(move || {
                run_binance_mini_ticker(stop, ticks, "stream.binance.com", 9443, url, false);
            });
            lock(&self.workers).push(h);
        }
        if !perp_symbols.is_empty() {
            let stop = self.stop_flag.clone();
            let ticks = self.ticks.clone();
            let streams = perp_symbols
                .into_iter()
                .take(40)
                .map(|s| format!("{}@miniTicker", s.trim_end_matches(".P").trim_end_matches(".p").to_ascii_lowercase()))
                .collect::<Vec<_>>()
                .join("/");
            let url = format!("wss://fstream.binance.com/stream?streams={streams}");
            let h = std::thread::spawn(move || {
                run_binance_mini_ticker(stop, ticks, "fstream.binance.com", 443, url, true);
            });
            lock(&self.workers).push(h);
        }
    }

    pub fn drain_ticks(&self) -> Vec<WatchlistTick> {
        let mut guard = lock(&self.ticks);
        if guard.is_empty() {
            return Vec::new();
        }
        guard.drain().map(|(_, v)| v).collect()
    }
}

fn run_binance_mini_ticker(
    stop: Arc<AtomicBool>,
    ticks: Arc<Mutex<std::collections::HashMap<String, WatchlistTick>>>,
    host: &str,
    port: u16,
    url: String,
    is_perp: bool,
) {
    let mut backoff_secs = 1_u64;
    while !stop.load(Ordering::SeqCst) {
        let addr_str = format!("{host}:{port}");
        let Ok(mut addrs) = addr_str.to_socket_addrs() else { return };
        let Some(addr) = addrs.next() else { return };
        let tcp_res = TcpStream::connect_timeout(&addr, CONNECT_TIMEOUT);
        if let Ok(tcp) = tcp_res
            && let Ok((mut socket, _)) = tungstenite::client_tls_with_config(&url, tcp, None, Some(tls_connector()))
        {
            backoff_secs = 1;
            match socket.get_mut() {
                MaybeTlsStream::Rustls(s) => {
                    let _ = s.sock.set_read_timeout(Some(READ_TIMEOUT));
                    let _ = s.sock.set_write_timeout(Some(READ_TIMEOUT));
                }
                _ => {}
            }
            while !stop.load(Ordering::SeqCst) {
                match socket.read() {
                    Ok(Message::Text(t)) => {
                        if let Ok(val) = serde_json::from_str::<serde_json::Value>(t.as_str()) {
                            let data = val.get("data").unwrap_or(&val);
                            let sym_raw = data.get("s").and_then(|x| x.as_str());
                            let c_val = data.get("c").and_then(|x| x.as_str()).and_then(|s| s.parse::<f64>().ok());
                            let o_val = data.get("o").and_then(|x| x.as_str()).and_then(|s| s.parse::<f64>().ok());
                            if let (Some(sr), Some(c), Some(o)) = (sym_raw, c_val, o_val)
                                && c.is_finite()
                                && o.is_finite()
                                && o > 1e-12
                            {
                                let symbol = if is_perp { format!("{sr}.P") } else { sr.to_owned() };
                                let chg = c - o;
                                let pct = (chg / o) * 100.0;
                                let key = format!("BINANCE:{symbol}");
                                lock(&ticks).insert(
                                    key,
                                    WatchlistTick {
                                        source_slug: "BINANCE".to_owned(),
                                        symbol,
                                        price: c,
                                        open_24h: o,
                                        change: chg,
                                        change_pct: pct,
                                    },
                                );
                            }
                        }
                    }
                    Ok(Message::Ping(p)) => {
                        let _ = socket.send(Message::Pong(p));
                    }
                    Ok(Message::Close(_)) => break,
                    Err(tungstenite::Error::Io(e))
                        if matches!(e.kind(), io::ErrorKind::TimedOut | io::ErrorKind::WouldBlock) => {}
                    Err(_) => break,
                    _ => {}
                }
            }
        }
        for _ in 0..(backoff_secs * 5) {
            if stop.load(Ordering::SeqCst) {
                return;
            }
            std::thread::sleep(Duration::from_millis(200));
        }
        backoff_secs = (backoff_secs * 2).min(15);
    }
}
