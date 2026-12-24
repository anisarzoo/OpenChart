use degenview_market_core::Kline;
use serde::{Deserialize, Serialize};

/// Tunable technical indicator parameters passed from the Android client.
#[derive(Clone, Debug, Deserialize, Serialize)]
#[serde(default)]
pub struct IndicatorParams {
    pub ob_swing_length: usize,
    pub ob_bull_limit: usize,
    pub ob_bear_limit: usize,
    pub ob_use_body: bool,
    pub rsi_length: usize,
    pub rsi_steps: usize,
    pub rsi_ob: f64,
    pub rsi_os: f64,
    pub ema_fast: usize,
    pub ema_mid: usize,
    pub ema_slow: usize,
    pub st_period: usize,
    pub st_mult: f64,
}

impl Default for IndicatorParams {
    fn default() -> Self {
        Self {
            ob_swing_length: 5,
            ob_bull_limit: 3,
            ob_bear_limit: 3,
            ob_use_body: false,
            rsi_length: 21,
            rsi_steps: 7,
            rsi_ob: 80.0,
            rsi_os: 20.0,
            ema_fast: 20,
            ema_mid: 50,
            ema_slow: 200,
            st_period: 10,
            st_mult: 3.0,
        }
    }
}

impl IndicatorParams {
    pub fn sanitized(&self) -> Self {
        let rsi_os = self.rsi_os.clamp(5.0, 45.0);
        let rsi_ob = self.rsi_ob.clamp(55.0, 95.0).max(rsi_os + 10.0);
        Self {
            ob_swing_length: self.ob_swing_length.clamp(2, 20),
            ob_bull_limit: self.ob_bull_limit.clamp(1, 10),
            ob_bear_limit: self.ob_bear_limit.clamp(1, 10),
            ob_use_body: self.ob_use_body,
            rsi_length: self.rsi_length.clamp(2, 100),
            rsi_steps: self.rsi_steps.clamp(2, 20),
            rsi_ob,
            rsi_os,
            ema_fast: self.ema_fast.clamp(2, 200),
            ema_mid: self.ema_mid.clamp(5, 300),
            ema_slow: self.ema_slow.clamp(10, 500),
            st_period: self.st_period.clamp(2, 50),
            st_mult: self.st_mult.clamp(0.5, 10.0),
        }
    }
}

/// Full technical indicator bundle computed on top of DegenView OHLCV bars.
#[derive(Clone, Debug, Serialize)]
pub struct IndicatorBundle {
    pub ema20: Vec<Option<f64>>,
    pub ema50: Vec<Option<f64>>,
    pub ema200: Vec<Option<f64>>,
    pub supertrend: Vec<SupertrendPoint>,
    pub order_blocks: OrderBlockSet,
    pub rsi_multi: RsiMultiResult,
    pub patterns: Vec<ChartPattern>,
    pub consensus: ConsensusSummary,
}

#[derive(Clone, Copy, Debug, Serialize)]
pub struct SupertrendPoint {
    pub value: Option<f64>,
    /// `1` for bullish support below price, `-1` for bearish resistance above price, `0` uninitialized.
    pub direction: i8,
}

#[derive(Clone, Debug, Serialize)]
pub struct OrderBlockBox {
    pub bullish: bool,
    pub start_idx: usize,
    pub end_idx: usize,
    pub top: f64,
    pub bottom: f64,
    pub avg: f64,
    pub mitigated: bool,
    pub volume: f64,
}

#[derive(Clone, Debug, Serialize)]
pub struct OrderBlockSet {
    pub swing_length: usize,
    pub bull_limit: usize,
    pub bear_limit: usize,
    pub mode: &'static str,
    pub bullish: Vec<OrderBlockBox>,
    pub bearish: Vec<OrderBlockBox>,
}

#[derive(Clone, Debug, Serialize)]
pub struct RsiMultiResult {
    pub length: usize,
    pub steps: usize,
    pub overbought: f64,
    pub oversold: f64,
    /// Smoothed multi-length average RSI (purple main line).
    pub mean: Vec<Option<f64>>,
    /// Shortest length RSI (orange fast line).
    pub fast: Vec<Option<f64>>,
    pub current_mean: f64,
    pub current_fast: f64,
    /// Share (0..100%) of length series currently >= overbought.
    pub overbought_pct: f64,
    /// Share (0..100%) of length series currently <= oversold.
    pub oversold_pct: f64,
    /// Bar indices currently in overbought or oversold extreme zone.
    pub ob_bars: Vec<usize>,
    pub os_bars: Vec<usize>,
}

#[derive(Clone, Debug, Serialize)]
pub struct PatternSegment {
    pub from_idx: usize,
    pub from_price: f64,
    pub to_idx: usize,
    pub to_price: f64,
}

#[derive(Clone, Debug, Serialize)]
pub struct ChartPattern {
    pub name: &'static str,
    /// `"bullish"`, `"bearish"`, or `"neutral"`.
    pub bias: &'static str,
    pub anchor_idx: usize,
    pub anchor_price: f64,
    pub segments: Vec<PatternSegment>,
    pub confirmed: bool,
}

#[derive(Clone, Debug, Serialize)]
pub struct ConsensusCell {
    pub name: &'static str,
    pub category: &'static str,
    /// `1` Buy, `-1` Sell, `0` Neutral.
    pub vote: i8,
    pub detail: String,
}

#[derive(Clone, Debug, Serialize)]
pub struct ConsensusSignal {
    pub index: usize,
    /// `"BUY"`, `"STRONG BUY"`, `"SELL"`, `"STRONG SELL"`.
    pub label: &'static str,
    pub bullish: bool,
    pub strong: bool,
    pub price: f64,
    pub buy_votes: u8,
    pub sell_votes: u8,
    pub active_count: u8,
    pub stop_loss: f64,
    pub take_profit: f64,
}

#[derive(Clone, Debug, Serialize)]
pub struct ActivePosition {
    /// `"LONG"`, `"SHORT"`, or `"FLAT"`.
    pub side: &'static str,
    pub entry_price: f64,
    pub stop_loss: f64,
    pub take_profit: f64,
}

#[derive(Clone, Debug, Serialize)]
pub struct ConsensusSummary {
    /// `"STRONG BUY"`, `"BUY"`, `"NEUTRAL"`, `"SELL"`, `"STRONG SELL"`.
    pub verdict: &'static str,
    pub buy_votes: u8,
    pub sell_votes: u8,
    pub active_count: u8,
    pub win_rate_pct: Option<f64>,
    pub closed_trades: u32,
    pub position: ActivePosition,
    pub cells: Vec<ConsensusCell>,
    pub signals: Vec<ConsensusSignal>,
}

/// Compute all overlays, sub-pane RSI Multi Length, Major Patterns, and 16-Indicator Consensus.
#[cfg(test)]
pub fn compute_all(candles: &[Kline]) -> IndicatorBundle {
    compute_all_with_params(candles, &IndicatorParams::default())
}

/// Compute indicators using caller-supplied parameters (sanitized internally).
pub fn compute_all_with_params(candles: &[Kline], params: &IndicatorParams) -> IndicatorBundle {
    let p = params.sanitized();
    let closes: Vec<f64> = candles.iter().map(|c| c.close).collect();
    let ema20 = ema(&closes, p.ema_fast);
    let ema50 = ema(&closes, p.ema_mid);
    let ema200 = ema(&closes, p.ema_slow);
    let atr14 = atr(candles, 14);
    let supertrend = supertrend_series(candles, p.st_period, p.st_mult);
    let order_blocks = detect_order_blocks(candles, &atr14, p.ob_swing_length, p.ob_bull_limit, p.ob_bear_limit, p.ob_use_body);
    let rsi_multi = compute_rsi_multi(&closes, p.rsi_length, p.rsi_steps, p.rsi_ob, p.rsi_os);
    let patterns = detect_major_patterns(candles, &atr14, 5, 5);
    let consensus = compute_consensus_16(candles, &ema20, &ema50, &ema200, &atr14, &supertrend);

    IndicatorBundle {
        ema20,
        ema50,
        ema200,
        supertrend,
        order_blocks,
        rsi_multi,
        patterns,
        consensus,
    }
}

pub fn sma(values: &[f64], period: usize) -> Vec<Option<f64>> {
    let mut out = vec![None; values.len()];
    if period == 0 || values.len() < period {
        return out;
    }
    let mut sum = 0.0;
    for i in 0..values.len() {
        sum += values[i];
        if i >= period {
            sum -= values[i - period];
        }
        if i + 1 >= period {
            out[i] = Some(sum / period as f64);
        }
    }
    out
}

pub fn ema(values: &[f64], period: usize) -> Vec<Option<f64>> {
    let mut out = vec![None; values.len()];
    if period == 0 || values.len() < period {
        return out;
    }
    let alpha = 2.0 / (period as f64 + 1.0);
    let seed: f64 = values[..period].iter().sum::<f64>() / period as f64;
    out[period - 1] = Some(seed);
    let mut prev = seed;
    for i in period..values.len() {
        prev = alpha * values[i] + (1.0 - alpha) * prev;
        out[i] = Some(prev);
    }
    out
}

fn rma(values: &[f64], period: usize) -> Vec<Option<f64>> {
    let mut out = vec![None; values.len()];
    if period == 0 || values.len() < period {
        return out;
    }
    let seed: f64 = values[..period].iter().sum::<f64>() / period as f64;
    out[period - 1] = Some(seed);
    let mut prev = seed;
    let inv = 1.0 / period as f64;
    for i in period..values.len() {
        prev = prev + inv * (values[i] - prev);
        out[i] = Some(prev);
    }
    out
}

fn wma_opt(values: &[Option<f64>], period: usize) -> Vec<Option<f64>> {
    let mut out = vec![None; values.len()];
    if period == 0 || values.len() < period {
        return out;
    }
    let denom = (period * (period + 1) / 2) as f64;
    for i in (period - 1)..values.len() {
        let mut weighted = 0.0;
        let mut valid = true;
        for j in 0..period {
            let Some(v) = values[i + 1 - period + j] else {
                valid = false;
                break;
            };
            weighted += v * (j + 1) as f64;
        }
        if valid {
            out[i] = Some(weighted / denom);
        }
    }
    out
}

fn hma(values: &[f64], period: usize) -> Vec<Option<f64>> {
    if period < 2 {
        return values.iter().copied().map(Some).collect();
    }
    let half = (period / 2).max(1);
    let sqrt_p = ((period as f64).sqrt().round() as usize).max(1);
    let opt_vals: Vec<Option<f64>> = values.iter().copied().map(Some).collect();
    let w1 = wma_opt(&opt_vals, half);
    let w2 = wma_opt(&opt_vals, period);
    let diff: Vec<Option<f64>> = w1
        .iter()
        .zip(w2.iter())
        .map(|(a, b)| match (a, b) {
            (Some(v1), Some(v2)) => Some(2.0 * v1 - v2),
            _ => None,
        })
        .collect();
    wma_opt(&diff, sqrt_p)
}

fn true_ranges(candles: &[Kline]) -> Vec<f64> {
    let mut tr = Vec::with_capacity(candles.len());
    for i in 0..candles.len() {
        let c = &candles[i];
        let hl = (c.high - c.low).abs();
        if i == 0 {
            tr.push(hl);
        } else {
            let prev_c = candles[i - 1].close;
            tr.push(hl.max((c.high - prev_c).abs()).max((c.low - prev_c).abs()));
        }
    }
    tr
}

pub fn atr(candles: &[Kline], period: usize) -> Vec<Option<f64>> {
    let tr = true_ranges(candles);
    rma(&tr, period)
}

pub fn rsi_series(closes: &[f64], period: usize) -> Vec<Option<f64>> {
    let n = closes.len();
    let mut out = vec![None; n];
    if period == 0 || n <= period {
        return out;
    }
    let mut gains = vec![0.0; n];
    let mut losses = vec![0.0; n];
    for i in 1..n {
        let delta = closes[i] - closes[i - 1];
        if delta > 0.0 {
            gains[i] = delta;
        } else {
            losses[i] = -delta;
        }
    }
    let avg_g = rma(&gains[1..], period);
    let avg_l = rma(&losses[1..], period);
    for i in 1..n {
        if let (Some(g), Some(l)) = (avg_g[i - 1], avg_l[i - 1]) {
            let val = if l <= 1e-12 && g <= 1e-12 {
                50.0
            } else if l <= 1e-12 {
                100.0
            } else {
                100.0 - (100.0 / (1.0 + g / l))
            };
            out[i] = Some(val.clamp(0.0, 100.0));
        }
    }
    out
}

pub fn supertrend_series(candles: &[Kline], atr_len: usize, mult: f64) -> Vec<SupertrendPoint> {
    let n = candles.len();
    let mut out = vec![
        SupertrendPoint {
            value: None,
            direction: 0,
        };
        n
    ];
    let atr_vals = atr(candles, atr_len);
    if n == 0 {
        return out;
    }
    let mut final_upper = vec![0.0; n];
    let mut final_lower = vec![0.0; n];
    let mut dir = vec![1_i8; n];
    for i in 0..n {
        let Some(a) = atr_vals[i] else {
            continue;
        };
        let hl2 = 0.5 * (candles[i].high + candles[i].low);
        let basic_upper = hl2 + mult * a;
        let basic_lower = hl2 - mult * a;
        if i == 0 || atr_vals[i - 1].is_none() {
            final_upper[i] = basic_upper;
            final_lower[i] = basic_lower;
            dir[i] = if candles[i].close >= basic_lower { 1 } else { -1 };
        } else {
            final_upper[i] =
                if basic_upper < final_upper[i - 1] || candles[i - 1].close > final_upper[i - 1] {
                    basic_upper
                } else {
                    final_upper[i - 1]
                };
            final_lower[i] =
                if basic_lower > final_lower[i - 1] || candles[i - 1].close < final_lower[i - 1] {
                    basic_lower
                } else {
                    final_lower[i - 1]
                };
            dir[i] = if dir[i - 1] == -1 && candles[i].close > final_upper[i] {
                1
            } else if dir[i - 1] == 1 && candles[i].close < final_lower[i] {
                -1
            } else {
                dir[i - 1]
            };
        }
        out[i] = SupertrendPoint {
            value: Some(if dir[i] == 1 {
                final_lower[i]
            } else {
                final_upper[i]
            }),
            direction: dir[i],
        };
    }
    out
}

fn fmt_price(v: f64) -> String {
    if !v.is_finite() {
        return "-".to_owned();
    }
    let abs = v.abs();
    if abs >= 100.0 {
        format!("{v:.2}")
    } else if abs >= 1.0 {
        format!("{v:.3}")
    } else if abs >= 0.01 {
        format!("{v:.5}")
    } else {
        format!("{v:.7}")
    }
}

/// Order Block Detector matching LuxAlgo defaults (`swing_length = 5, bull = 3, bear = 3, mode = Wick`),
/// refined with displacement check and last-opposing-candle origin selection.
pub fn detect_order_blocks(
    candles: &[Kline],
    atr14: &[Option<f64>],
    swing_length: usize,
    bull_limit: usize,
    bear_limit: usize,
    use_body: bool,
) -> OrderBlockSet {
    let n = candles.len();
    let mode = if use_body { "Body" } else { "Wick" };
    if n < swing_length * 2 + 2 {
        return OrderBlockSet {
            swing_length,
            bull_limit,
            bear_limit,
            mode,
            bullish: Vec::new(),
            bearish: Vec::new(),
        };
    }

    let mut last_swing_high: Option<(usize, f64)> = None;
    let mut last_swing_low: Option<(usize, f64)> = None;
    let mut high_crossed = false;
    let mut low_crossed = false;

    let mut all_bull: Vec<OrderBlockBox> = Vec::new();
    let mut all_bear: Vec<OrderBlockBox> = Vec::new();

    for i in (swing_length * 2)..n {
        let p = i - swing_length;
        let window_start = p - swing_length;
        let window_end = i;

        let p_high = candles[p].high;
        let is_pivot_high = (window_start..=window_end)
            .filter(|&k| k != p)
            .all(|k| candles[k].high < p_high);
        if is_pivot_high {
            last_swing_high = Some((p, p_high));
            high_crossed = false;
        }

        let p_low = candles[p].low;
        let is_pivot_low = (window_start..=window_end)
            .filter(|&k| k != p)
            .all(|k| candles[k].low > p_low);
        if is_pivot_low {
            last_swing_low = Some((p, p_low));
            low_crossed = false;
        }

        let close = candles[i].close;
        let bar_range = (candles[i].high - candles[i].low).abs();
        let has_displacement = atr14
            .get(i)
            .and_then(|v| *v)
            .map_or(true, |a| a <= 1e-12 || bar_range >= a * 0.50);

        if let Some((pivot_idx, level)) = last_swing_high {
            if !high_crossed && close > level && has_displacement {
                high_crossed = true;
                // Prefer last bearish (opposing) candle before the break; fallback to lowest low in leg.
                let opposing_idx = (pivot_idx..i)
                    .rev()
                    .find(|&k| candles[k].close < candles[k].open);
                let ob_idx = opposing_idx.unwrap_or_else(|| {
                    let mut best = pivot_idx;
                    let mut min_val = f64::INFINITY;
                    for k in pivot_idx..i {
                        let metric = if use_body {
                            candles[k].open.min(candles[k].close)
                        } else {
                            candles[k].low
                        };
                        if metric <= min_val {
                            min_val = metric;
                            best = k;
                        }
                    }
                    best
                });
                let ob_candle = &candles[ob_idx];
                let (bottom, top) = if use_body {
                    (
                        ob_candle.open.min(ob_candle.close),
                        ob_candle.open.max(ob_candle.close),
                    )
                } else {
                    (ob_candle.low, ob_candle.high)
                };
                if top > bottom {
                    all_bull.push(OrderBlockBox {
                        bullish: true,
                        start_idx: ob_idx,
                        end_idx: n - 1,
                        top,
                        bottom,
                        avg: 0.5 * (top + bottom),
                        mitigated: false,
                        volume: ob_candle.volume,
                    });
                }
            }
        }

        if let Some((pivot_idx, level)) = last_swing_low {
            if !low_crossed && close < level && has_displacement {
                low_crossed = true;
                // Prefer last bullish (opposing) candle before the break; fallback to highest high in leg.
                let opposing_idx = (pivot_idx..i)
                    .rev()
                    .find(|&k| candles[k].close > candles[k].open);
                let ob_idx = opposing_idx.unwrap_or_else(|| {
                    let mut best = pivot_idx;
                    let mut max_val = f64::NEG_INFINITY;
                    for k in pivot_idx..i {
                        let metric = if use_body {
                            candles[k].open.max(candles[k].close)
                        } else {
                            candles[k].high
                        };
                        if metric >= max_val {
                            max_val = metric;
                            best = k;
                        }
                    }
                    best
                });
                let ob_candle = &candles[ob_idx];
                let (bottom, top) = if use_body {
                    (
                        ob_candle.open.min(ob_candle.close),
                        ob_candle.open.max(ob_candle.close),
                    )
                } else {
                    (ob_candle.low, ob_candle.high)
                };
                if top > bottom {
                    all_bear.push(OrderBlockBox {
                        bullish: false,
                        start_idx: ob_idx,
                        end_idx: n - 1,
                        top,
                        bottom,
                        avg: 0.5 * (top + bottom),
                        mitigated: false,
                        volume: ob_candle.volume,
                    });
                }
            }
        }

        // Check mitigation on bars after creation
        for ob in &mut all_bull {
            if !ob.mitigated && i > ob.start_idx && candles[i].close < ob.bottom {
                ob.mitigated = true;
                ob.end_idx = i;
            }
        }
        for ob in &mut all_bear {
            if !ob.mitigated && i > ob.start_idx && candles[i].close > ob.top {
                ob.mitigated = true;
                ob.end_idx = i;
            }
        }
    }

    let filter_latest = |mut boxes: Vec<OrderBlockBox>, limit: usize| -> Vec<OrderBlockBox> {
        let mut active: Vec<OrderBlockBox> = boxes.drain(..).filter(|b| !b.mitigated).collect();
        if active.len() > limit {
            active.drain(0..(active.len() - limit));
        }
        active
    };

    OrderBlockSet {
        swing_length,
        bull_limit,
        bear_limit,
        mode,
        bullish: filter_latest(all_bull, bull_limit),
        bearish: filter_latest(all_bear, bear_limit),
    }
}

/// RSI Multi Length (`21 / 7 / 80 / 20 / close`): unique multi-period RSI bundle with OB/OS percentages.
pub fn compute_rsi_multi(
    closes: &[f64],
    length: usize,
    steps: usize,
    overbought: f64,
    oversold: f64,
) -> RsiMultiResult {
    let steps = steps.max(2);
    let min_len = length.saturating_sub(steps * 2).max(2);
    let mut lengths = Vec::with_capacity(steps);
    for s in 0..steps {
        let l = (min_len + ((length.saturating_sub(min_len)) * s) / (steps - 1)).max(2);
        if lengths.last().copied() != Some(l) {
            lengths.push(l);
        }
    }
    if lengths.is_empty() {
        lengths.push(length.max(2));
    }
    let matrix: Vec<Vec<Option<f64>>> = lengths.iter().map(|&l| rsi_series(closes, l)).collect();
    let n = closes.len();
    let mut mean = vec![None; n];
    let mut ob_bars = Vec::new();
    let mut os_bars = Vec::new();

    for i in 0..n {
        let mut sum = 0.0;
        let mut count = 0usize;
        for row in &matrix {
            if let Some(v) = row[i] {
                sum += v;
                count += 1;
            }
        }
        if count == lengths.len() {
            let m = sum / count as f64;
            mean[i] = Some(m);
            if m >= overbought {
                ob_bars.push(i);
            } else if m <= oversold {
                os_bars.push(i);
            }
        }
    }

    let fast = matrix.first().cloned().unwrap_or_else(|| vec![None; n]);
    let last_idx = n.saturating_sub(1);
    let current_mean = mean.get(last_idx).and_then(|v| *v).unwrap_or(50.0);
    let current_fast = fast.get(last_idx).and_then(|v| *v).unwrap_or(50.0);

    let mut ob_hits = 0usize;
    let mut os_hits = 0usize;
    let mut valid_cnt = 0usize;
    for row in &matrix {
        if let Some(v) = row.get(last_idx).and_then(|x| *x) {
            valid_cnt += 1;
            if v >= overbought {
                ob_hits += 1;
            }
            if v <= oversold {
                os_hits += 1;
            }
        }
    }
    let ob_pct = if valid_cnt > 0 {
        (ob_hits as f64 / valid_cnt as f64) * 100.0
    } else {
        0.0
    };
    let os_pct = if valid_cnt > 0 {
        (os_hits as f64 / valid_cnt as f64) * 100.0
    } else {
        0.0
    };

    RsiMultiResult {
        length,
        steps,
        overbought,
        oversold,
        mean,
        fast,
        current_mean,
        current_fast,
        overbought_pct: ob_pct,
        oversold_pct: os_pct,
        ob_bars,
        os_bars,
    }
}

/// Non-spam Major Chart Patterns using ATR-relative tolerances & clamped trendline projections.
pub fn detect_major_patterns(candles: &[Kline], atr14: &[Option<f64>], left: usize, right: usize) -> Vec<ChartPattern> {
    let n = candles.len();
    if n < left + right + 20 {
        return Vec::new();
    }
    let ref_price = candles[n - 1].close.abs().max(1e-9);
    let atr_now = atr14
        .iter()
        .rev()
        .find_map(|v| *v)
        .unwrap_or(ref_price * 0.015);
    let atr_pct = (atr_now / ref_price).clamp(0.002, 0.08);
    let eq_tol = (atr_pct * 1.4).clamp(0.003, 0.035);
    let depth_min = (atr_pct * 1.2).clamp(0.003, 0.035);
    let flat_tol = (atr_pct * 0.7).clamp(0.002, 0.02);
    let slope_min = (atr_pct * 0.9).clamp(0.003, 0.025);

    let mut piv_highs: Vec<(usize, f64)> = Vec::new();
    let mut piv_lows: Vec<(usize, f64)> = Vec::new();
    for p in left..(n - right) {
        let ph = candles[p].high;
        let pl = candles[p].low;
        if ((p - left)..=(p + right)).filter(|&k| k != p).all(|k| candles[k].high < ph) {
            piv_highs.push((p, ph));
        }
        if ((p - left)..=(p + right)).filter(|&k| k != p).all(|k| candles[k].low > pl) {
            piv_lows.push((p, pl));
        }
    }

    let mut patterns: Vec<ChartPattern> = Vec::new();
    let cutoff = n.saturating_sub(180);

    // 1. Most recent Double Top
    if piv_highs.len() >= 2 {
        for win in piv_highs.windows(2).rev() {
            let (i1, p1) = win[0];
            let (i2, p2) = win[1];
            if i1 < cutoff || i2.saturating_sub(i1) < 8 || i2.saturating_sub(i1) > 75 {
                continue;
            }
            if ((p1 - p2).abs() / p1.max(1e-9)) <= eq_tol {
                let valley = candles[i1..=i2]
                    .iter()
                    .enumerate()
                    .min_by(|a, b| a.1.low.total_cmp(&b.1.low))
                    .map(|(off, c)| (i1 + off, c.low));
                if let Some((iv, v_low)) = valley {
                    if (p1.min(p2) - v_low) / p1.max(1e-9) >= depth_min {
                        let confirmed = candles[i2..].iter().any(|c| c.close < v_low);
                        patterns.push(ChartPattern {
                            name: "Double Top",
                            bias: "bearish",
                            anchor_idx: i2,
                            anchor_price: p2,
                            segments: vec![
                                PatternSegment {
                                    from_idx: i1,
                                    from_price: p1,
                                    to_idx: iv,
                                    to_price: v_low,
                                },
                                PatternSegment {
                                    from_idx: iv,
                                    from_price: v_low,
                                    to_idx: i2,
                                    to_price: p2,
                                },
                                PatternSegment {
                                    from_idx: i1,
                                    from_price: v_low,
                                    to_idx: (n - 1).min(i2 + 12),
                                    to_price: v_low,
                                },
                            ],
                            confirmed,
                        });
                        break;
                    }
                }
            }
        }
    }

    // 2. Most recent Double Bottom
    if piv_lows.len() >= 2 {
        for win in piv_lows.windows(2).rev() {
            let (i1, p1) = win[0];
            let (i2, p2) = win[1];
            if i1 < cutoff || i2.saturating_sub(i1) < 8 || i2.saturating_sub(i1) > 75 {
                continue;
            }
            if ((p1 - p2).abs() / p1.max(1e-9)) <= eq_tol {
                let peak = candles[i1..=i2]
                    .iter()
                    .enumerate()
                    .max_by(|a, b| a.1.high.total_cmp(&b.1.high))
                    .map(|(off, c)| (i1 + off, c.high));
                if let Some((ip, p_high)) = peak {
                    if (p_high - p1.max(p2)) / p1.max(1e-9) >= depth_min {
                        let confirmed = candles[i2..].iter().any(|c| c.close > p_high);
                        patterns.push(ChartPattern {
                            name: "Double Bottom",
                            bias: "bullish",
                            anchor_idx: i2,
                            anchor_price: p2,
                            segments: vec![
                                PatternSegment {
                                    from_idx: i1,
                                    from_price: p1,
                                    to_idx: ip,
                                    to_price: p_high,
                                },
                                PatternSegment {
                                    from_idx: ip,
                                    from_price: p_high,
                                    to_idx: i2,
                                    to_price: p2,
                                },
                                PatternSegment {
                                    from_idx: i1,
                                    from_price: p_high,
                                    to_idx: (n - 1).min(i2 + 12),
                                    to_price: p_high,
                                },
                            ],
                            confirmed,
                        });
                        break;
                    }
                }
            }
        }
    }

    // 3. Triangle / Wedge from latest 2 swing highs & 2 swing lows (clamped to prevent runaway lines)
    if piv_highs.len() >= 2 && piv_lows.len() >= 2 {
        let (h1_i, h1_p) = piv_highs[piv_highs.len() - 2];
        let (h2_i, h2_p) = piv_highs[piv_highs.len() - 1];
        let (l1_i, l1_p) = piv_lows[piv_lows.len() - 2];
        let (l2_i, l2_p) = piv_lows[piv_lows.len() - 1];
        let span_start = h1_i.min(l1_i);
        let span_end = h2_i.max(l2_i);
        if span_start >= cutoff && h2_i > h1_i && l2_i > l1_i && span_end + 45 >= n {
            let dh = (h2_p - h1_p) / h1_p.max(1e-9);
            let dl = (l2_p - l1_p) / l1_p.max(1e-9);
            let (name, bias) = if dh.abs() <= flat_tol && dl > slope_min {
                ("Asc Triangle", "bullish")
            } else if dl.abs() <= flat_tol && dh < -slope_min {
                ("Desc Triangle", "bearish")
            } else if dh < -slope_min && dl > slope_min {
                ("Sym Triangle", "neutral")
            } else if dh < -slope_min && dl < -flat_tol * 0.5 && dl > dh * 0.9 {
                ("Falling Wedge", "bullish")
            } else if dh > flat_tol * 0.5 && dl > slope_min && dh < dl * 0.9 {
                ("Rising Wedge", "bearish")
            } else {
                ("", "")
            };
            if !name.is_empty() {
                let end_idx = (n - 1).min(span_end + 8);
                let h_slope = (h2_p - h1_p) / (h2_i - h1_i) as f64;
                let l_slope = (l2_p - l1_p) / (l2_i - l1_i) as f64;
                let h_end = h2_p + h_slope * (end_idx - h2_i) as f64;
                let l_end = l2_p + l_slope * (end_idx - l2_i) as f64;
                let win_hi = candles[span_start..=end_idx].iter().map(|c| c.high).fold(f64::NEG_INFINITY, f64::max);
                let win_lo = candles[span_start..=end_idx].iter().map(|c| c.low).fold(f64::INFINITY, f64::min);
                let pad = atr_now * 2.0;
                if h_end >= l_end && h_end <= win_hi + pad && l_end >= win_lo - pad {
                    let mid = 0.5 * (h_end + l_end);
                    let last_close = candles[end_idx].close;
                    let confirmed = last_close > h_end || last_close < l_end;
                    patterns.push(ChartPattern {
                        name,
                        bias,
                        anchor_idx: end_idx,
                        anchor_price: mid,
                        segments: vec![
                            PatternSegment {
                                from_idx: h1_i,
                                from_price: h1_p,
                                to_idx: end_idx,
                                to_price: h_end,
                            },
                            PatternSegment {
                                from_idx: l1_i,
                                from_price: l1_p,
                                to_idx: end_idx,
                                to_price: l_end,
                            },
                        ],
                        confirmed,
                    });
                }
            }
        }
    }

    patterns.truncate(4);
    patterns
}

fn compute_consensus_16(
    candles: &[Kline],
    ema20: &[Option<f64>],
    ema50: &[Option<f64>],
    ema200: &[Option<f64>],
    atr14: &[Option<f64>],
    supertrend: &[SupertrendPoint],
) -> ConsensusSummary {
    let n = candles.len();
    let closes: Vec<f64> = candles.iter().map(|c| c.close).collect();
    if n < 30 {
        return ConsensusSummary {
            verdict: "NEUTRAL",
            buy_votes: 0,
            sell_votes: 0,
            active_count: 0,
            win_rate_pct: None,
            closed_trades: 0,
            position: ActivePosition {
                side: "FLAT",
                entry_price: 0.0,
                stop_loss: 0.0,
                take_profit: 0.0,
            },
            cells: Vec::new(),
            signals: Vec::new(),
        };
    }

    let hma21 = hma(&closes, 21);
    let psar_dir = compute_psar_dir(candles);
    let ichimoku_vote = compute_ichimoku_votes(candles);
    let (bb_vote, kc_vote) = compute_volatility_votes(candles, atr14);
    let rsi14 = rsi_series(&closes, 14);
    let macd_vote = compute_macd_votes(&closes);
    let stoch_vote = compute_stoch_votes(candles);
    let cci_vote = compute_cci_votes(candles, 20);
    let (adx_vote, adx_mag) = compute_adx_votes(candles, 14);
    let (mfi_vote, obv_vote, vwma_vote, has_volume) = compute_volume_votes(candles);

    // Precompute per-bar vote matrix for closed-bar signals + accurate backtest
    let mut prev_dir: i8 = 0; // 1 long, -1 short
    let mut signals = Vec::new();
    let mut wins = 0_u32;
    let mut losses = 0_u32;
    let mut active_pos: Option<(i8, f64, f64, f64)> = None;

    for i in 1..n {
        let mut buy = 0_u8;
        let mut sell = 0_u8;
        let mut trend_b = 0_u8;
        let mut trend_s = 0_u8;
        let mut vol_b = 0_u8;
        let mut vol_s = 0_u8;
        let mut mom_b = 0_u8;
        let mut mom_s = 0_u8;
        let mut str_b = 0_u8;
        let mut str_s = 0_u8;

        let tally = |v: i8, b: &mut u8, s: &mut u8, cb: &mut u8, cs: &mut u8| {
            if v > 0 {
                *b += 1;
                *cb += 1;
            } else if v < 0 {
                *s += 1;
                *cs += 1;
            }
        };

        // 1. EMA fast/mid
        let v_ema20_50 = match (ema20[i], ema50[i]) {
            (Some(a), Some(b)) if a > b && closes[i] > a => 1,
            (Some(a), Some(b)) if a < b && closes[i] < a => -1,
            _ => 0,
        };
        tally(v_ema20_50, &mut buy, &mut sell, &mut trend_b, &mut trend_s);

        // 2. EMA mid/slow (only counted in active_cnt once slow EMA has warmed up)
        let ema200_ready = ema200[i].is_some() && ema50[i].is_some();
        let v_ema50_200 = match (ema50[i], ema200[i]) {
            (Some(a), Some(b)) if a > b => 1,
            (Some(a), Some(b)) if a < b => -1,
            _ => 0,
        };
        tally(v_ema50_200, &mut buy, &mut sell, &mut trend_b, &mut trend_s);

        // 3. HMA21
        let v_hma = match (hma21[i], hma21[i - 1]) {
            (Some(curr), Some(prev)) if curr > prev && closes[i] > curr => 1,
            (Some(curr), Some(prev)) if curr < prev && closes[i] < curr => -1,
            _ => 0,
        };
        tally(v_hma, &mut buy, &mut sell, &mut trend_b, &mut trend_s);

        // 4. Ichimoku
        tally(ichimoku_vote[i], &mut buy, &mut sell, &mut trend_b, &mut trend_s);

        // 5. Supertrend
        let v_st = supertrend[i].direction;
        tally(v_st, &mut buy, &mut sell, &mut trend_b, &mut trend_s);

        // 6. PSAR
        tally(psar_dir[i], &mut buy, &mut sell, &mut trend_b, &mut trend_s);

        // 7-8. Bollinger & Keltner (counted in Volatility category)
        tally(bb_vote[i], &mut buy, &mut sell, &mut vol_b, &mut vol_s);
        tally(kc_vote[i], &mut buy, &mut sell, &mut vol_b, &mut vol_s);

        // 9. RSI(14)
        let v_rsi = match rsi14[i] {
            Some(r) if r <= 38.0 => 1,
            Some(r) if r >= 62.0 => -1,
            _ => 0,
        };
        tally(v_rsi, &mut buy, &mut sell, &mut mom_b, &mut mom_s);

        // 10. MACD
        tally(macd_vote[i], &mut buy, &mut sell, &mut mom_b, &mut mom_s);

        // 11. Stoch
        tally(stoch_vote[i], &mut buy, &mut sell, &mut mom_b, &mut mom_s);

        // 12. CCI(20)
        tally(cci_vote[i], &mut buy, &mut sell, &mut mom_b, &mut mom_s);

        // 13. ADX/DMI
        tally(adx_vote[i], &mut buy, &mut sell, &mut str_b, &mut str_s);

        // 14-16. MFI, OBV, VWMA
        if has_volume {
            tally(mfi_vote[i], &mut buy, &mut sell, &mut str_b, &mut str_s);
            tally(obv_vote[i], &mut buy, &mut sell, &mut str_b, &mut str_s);
            tally(vwma_vote[i], &mut buy, &mut sell, &mut str_b, &mut str_s);
        }

        let active_cnt = (if has_volume { 16_u8 } else { 13_u8 }) - u8::from(!ema200_ready);
        let req_normal = ((active_cnt as u16 + 1) / 2) as u8;
        let req_strong = (((active_cnt as u16) * 11 + 15) / 16) as u8;

        let bull_cats = (trend_b > 0) as u8 + (vol_b > 0) as u8 + (mom_b > 0) as u8 + (str_b > 0) as u8;
        let bear_cats = (trend_s > 0) as u8 + (vol_s > 0) as u8 + (mom_s > 0) as u8 + (str_s > 0) as u8;

        // Check SL / TP outcome on open position
        if let Some((side, _entry, sl, tp)) = active_pos {
            if side == 1 {
                if candles[i].low <= sl {
                    losses += 1;
                    active_pos = None;
                } else if candles[i].high >= tp {
                    wins += 1;
                    active_pos = None;
                }
            } else if side == -1 {
                if candles[i].high >= sl {
                    losses += 1;
                    active_pos = None;
                } else if candles[i].low <= tp {
                    wins += 1;
                    active_pos = None;
                }
            }
        }

        // Emit historical signals on CLOSED bars only (avoid flickering last forming bar),
        // filtering out dead-flat chop when ADX is available and < 14.
        let is_closed_bar = i < n - 1;
        let not_chop = adx_mag[i].map_or(true, |a| a >= 14.0);
        let a = atr14[i].unwrap_or_else(|| (candles[i].high - candles[i].low).max(1e-9));
        let bull_ok = is_closed_bar && not_chop && buy >= req_normal && buy >= sell + 3 && bull_cats >= 2;
        let bear_ok = is_closed_bar && not_chop && sell >= req_normal && sell >= buy + 3 && bear_cats >= 2;

        if bull_ok && prev_dir != 1 {
            // Settle any prior opposite open position mark-to-market before flipping.
            if let Some((side, entry, _, _)) = active_pos.take() {
                if (side == 1 && closes[i] > entry) || (side == -1 && closes[i] < entry) {
                    wins += 1;
                } else {
                    losses += 1;
                }
            }
            prev_dir = 1;
            let strong = buy >= req_strong;
            let sl = closes[i] - 1.5 * a;
            let tp = closes[i] + 3.0 * a;
            active_pos = Some((1, closes[i], sl, tp));
            signals.push(ConsensusSignal {
                index: i,
                label: if strong { "STRONG BUY" } else { "BUY" },
                bullish: true,
                strong,
                price: closes[i],
                buy_votes: buy,
                sell_votes: sell,
                active_count: active_cnt,
                stop_loss: sl,
                take_profit: tp,
            });
        } else if bear_ok && prev_dir != -1 {
            if let Some((side, entry, _, _)) = active_pos.take() {
                if (side == 1 && closes[i] > entry) || (side == -1 && closes[i] < entry) {
                    wins += 1;
                } else {
                    losses += 1;
                }
            }
            prev_dir = -1;
            let strong = sell >= req_strong;
            let sl = closes[i] + 1.5 * a;
            let tp = closes[i] - 3.0 * a;
            active_pos = Some((-1, closes[i], sl, tp));
            signals.push(ConsensusSignal {
                index: i,
                label: if strong { "STRONG SELL" } else { "SELL" },
                bullish: false,
                strong,
                price: closes[i],
                buy_votes: buy,
                sell_votes: sell,
                active_count: active_cnt,
                stop_loss: sl,
                take_profit: tp,
            });
        }
    }

    // Current snapshot on last bar
    let last = n - 1;
    let ema200_ready_last = ema200[last].is_some() && ema50[last].is_some();
    let cells = vec![
        ConsensusCell {
            name: "EMA20/50",
            category: "Trend",
            vote: match (ema20[last], ema50[last]) {
                (Some(a), Some(b)) if a > b && closes[last] > a => 1,
                (Some(a), Some(b)) if a < b && closes[last] < a => -1,
                _ => 0,
            },
            detail: match (ema20[last], ema50[last]) {
                (Some(a), Some(b)) => format!("{}/{}", fmt_price(a), fmt_price(b)),
                _ => "Warming".to_owned(),
            },
        },
        ConsensusCell {
            name: "EMA50/200",
            category: "Trend",
            vote: match (ema50[last], ema200[last]) {
                (Some(a), Some(b)) if a > b => 1,
                (Some(a), Some(b)) if a < b => -1,
                _ => 0,
            },
            detail: if ema200_ready_last {
                format!("{}/{}", fmt_price(ema50[last].unwrap_or(0.0)), fmt_price(ema200[last].unwrap_or(0.0)))
            } else {
                "Warming".to_owned()
            },
        },
        ConsensusCell {
            name: "HMA21",
            category: "Trend",
            vote: match (hma21[last], hma21[last - 1]) {
                (Some(curr), Some(prev)) if curr > prev && closes[last] > curr => 1,
                (Some(curr), Some(prev)) if curr < prev && closes[last] < curr => -1,
                _ => 0,
            },
            detail: hma21[last].map_or("-".into(), fmt_price),
        },
        ConsensusCell {
            name: "Ichimoku",
            category: "Trend",
            vote: ichimoku_vote[last],
            detail: "Cloud".to_owned(),
        },
        ConsensusCell {
            name: "Supertrend",
            category: "Trend",
            vote: supertrend[last].direction,
            detail: supertrend[last].value.map_or("-".into(), fmt_price),
        },
        ConsensusCell {
            name: "PSAR",
            category: "Trend",
            vote: psar_dir[last],
            detail: if psar_dir[last] > 0 { "Below" } else { "Above" }.to_owned(),
        },
        ConsensusCell {
            name: "Bollinger",
            category: "Volatility",
            vote: bb_vote[last],
            detail: "20, 2.0".to_owned(),
        },
        ConsensusCell {
            name: "Keltner",
            category: "Volatility",
            vote: kc_vote[last],
            detail: "20, 1.5".to_owned(),
        },
        ConsensusCell {
            name: "RSI(14)",
            category: "Momentum",
            vote: match rsi14[last] {
                Some(r) if r <= 38.0 => 1,
                Some(r) if r >= 62.0 => -1,
                _ => 0,
            },
            detail: rsi14[last].map_or("-".into(), |r| format!("{r:.1}")),
        },
        ConsensusCell {
            name: "MACD",
            category: "Momentum",
            vote: macd_vote[last],
            detail: "12/26/9".to_owned(),
        },
        ConsensusCell {
            name: "Stoch",
            category: "Momentum",
            vote: stoch_vote[last],
            detail: "14,3,3".to_owned(),
        },
        ConsensusCell {
            name: "CCI(20)",
            category: "Momentum",
            vote: cci_vote[last],
            detail: "+/-100".to_owned(),
        },
        ConsensusCell {
            name: "ADX/DMI",
            category: "Strength",
            vote: adx_vote[last],
            detail: "DI+/DI-".to_owned(),
        },
        ConsensusCell {
            name: "MFI(14)",
            category: "Volume",
            vote: if has_volume { mfi_vote[last] } else { 0 },
            detail: if has_volume { "14" } else { "No Vol" }.to_owned(),
        },
        ConsensusCell {
            name: "OBV",
            category: "Volume",
            vote: if has_volume { obv_vote[last] } else { 0 },
            detail: if has_volume { "vs EMA" } else { "No Vol" }.to_owned(),
        },
        ConsensusCell {
            name: "VWMA20",
            category: "Volume",
            vote: if has_volume { vwma_vote[last] } else { 0 },
            detail: if has_volume { "20" } else { "No Vol" }.to_owned(),
        },
    ];

    let buy_votes = cells.iter().filter(|c| c.vote > 0).count() as u8;
    let sell_votes = cells.iter().filter(|c| c.vote < 0).count() as u8;
    let active_count = (if has_volume { 16_u8 } else { 13_u8 }) - u8::from(!ema200_ready_last);
    let req_normal = ((active_count as u16 + 1) / 2) as u8;
    let req_strong = (((active_count as u16) * 11 + 15) / 16) as u8;

    let verdict = if buy_votes >= req_strong && buy_votes >= sell_votes + 4 {
        "STRONG BUY"
    } else if buy_votes >= req_normal && buy_votes >= sell_votes + 2 {
        "BUY"
    } else if sell_votes >= req_strong && sell_votes >= buy_votes + 4 {
        "STRONG SELL"
    } else if sell_votes >= req_normal && sell_votes >= buy_votes + 2 {
        "SELL"
    } else {
        "NEUTRAL"
    };

    let closed_trades = wins + losses;
    let win_rate_pct = if closed_trades > 0 {
        Some((wins as f64 / closed_trades as f64) * 100.0)
    } else {
        None
    };

    let position = match active_pos {
        Some((1, entry, sl, tp)) => ActivePosition {
            side: "LONG",
            entry_price: entry,
            stop_loss: sl,
            take_profit: tp,
        },
        Some((-1, entry, sl, tp)) => ActivePosition {
            side: "SHORT",
            entry_price: entry,
            stop_loss: sl,
            take_profit: tp,
        },
        _ => ActivePosition {
            side: "FLAT",
            entry_price: 0.0,
            stop_loss: 0.0,
            take_profit: 0.0,
        },
    };

    ConsensusSummary {
        verdict,
        buy_votes,
        sell_votes,
        active_count,
        win_rate_pct,
        closed_trades,
        position,
        cells,
        signals,
    }
}

fn compute_psar_dir(candles: &[Kline]) -> Vec<i8> {
    let n = candles.len();
    let mut out = vec![1_i8; n];
    if n < 2 {
        return out;
    }
    let mut up = candles[1].close >= candles[0].close;
    let mut sar = if up { candles[0].low } else { candles[0].high };
    let mut ep = if up { candles[0].high } else { candles[0].low };
    let mut af = 0.02;
    for i in 1..n {
        let h = candles[i].high;
        let l = candles[i].low;
        sar += af * (ep - sar);
        if up {
            if i >= 2 {
                sar = sar.min(candles[i - 1].low).min(candles[i - 2].low);
            }
            if l < sar {
                up = false;
                sar = ep;
                ep = l;
                af = 0.02;
            } else {
                if h > ep {
                    ep = h;
                    af = (af + 0.02).min(0.2);
                }
            }
        } else {
            if i >= 2 {
                sar = sar.max(candles[i - 1].high).max(candles[i - 2].high);
            }
            if h > sar {
                up = true;
                sar = ep;
                ep = h;
                af = 0.02;
            } else {
                if l < ep {
                    ep = l;
                    af = (af + 0.02).min(0.2);
                }
            }
        }
        out[i] = if up { 1 } else { -1 };
    }
    out
}

fn midpoint(candles: &[Kline], idx: usize, len: usize) -> Option<f64> {
    if idx + 1 < len {
        return None;
    }
    let slice = &candles[(idx + 1 - len)..=idx];
    let hi = slice.iter().map(|c| c.high).fold(f64::NEG_INFINITY, f64::max);
    let lo = slice.iter().map(|c| c.low).fold(f64::INFINITY, f64::min);
    Some(0.5 * (hi + lo))
}

fn compute_ichimoku_votes(candles: &[Kline]) -> Vec<i8> {
    let n = candles.len();
    let mut out = vec![0_i8; n];
    for i in 0..n {
        if let (Some(tenkan), Some(kijun), Some(senkou_b)) = (
            midpoint(candles, i, 9),
            midpoint(candles, i, 26),
            midpoint(candles, i, 52),
        ) {
            let senkou_a = 0.5 * (tenkan + kijun);
            let cloud_top = senkou_a.max(senkou_b);
            let cloud_bot = senkou_a.min(senkou_b);
            let close = candles[i].close;
            out[i] = if close > cloud_top && tenkan > kijun {
                1
            } else if close < cloud_bot && tenkan < kijun {
                -1
            } else {
                0
            };
        }
    }
    out
}

fn compute_volatility_votes(candles: &[Kline], atr14: &[Option<f64>]) -> (Vec<i8>, Vec<i8>) {
    let n = candles.len();
    let closes: Vec<f64> = candles.iter().map(|c| c.close).collect();
    let basis = sma(&closes, 20);
    let e20 = ema(&closes, 20);
    let mut bb = vec![0_i8; n];
    let mut kc = vec![0_i8; n];

    for i in 19..n {
        if let Some(m) = basis[i] {
            let var = closes[(i + 1 - 20)..=i]
                .iter()
                .map(|c| (c - m).powi(2))
                .sum::<f64>()
                / 20.0;
            let sd = var.sqrt();
            let upper = m + 2.0 * sd;
            let lower = m - 2.0 * sd;
            bb[i] = if closes[i] > upper {
                1
            } else if closes[i] < lower {
                -1
            } else {
                0
            };
        }
        if let (Some(m), Some(a)) = (e20[i], atr14[i]) {
            let upper = m + 1.5 * a;
            let lower = m - 1.5 * a;
            kc[i] = if closes[i] > upper {
                1
            } else if closes[i] < lower {
                -1
            } else {
                0
            };
        }
    }
    (bb, kc)
}

fn compute_macd_votes(closes: &[f64]) -> Vec<i8> {
    let n = closes.len();
    let e12 = ema(closes, 12);
    let e26 = ema(closes, 26);
    let mut macd_line = vec![0.0; n];
    let mut valid_start = None;
    for i in 0..n {
        if let (Some(a), Some(b)) = (e12[i], e26[i]) {
            macd_line[i] = a - b;
            if valid_start.is_none() {
                valid_start = Some(i);
            }
        }
    }
    let mut out = vec![0_i8; n];
    if let Some(start) = valid_start {
        let sig = ema(&macd_line[start..], 9);
        for i in start..n {
            if let Some(s) = sig[i - start] {
                out[i] = if macd_line[i] > s {
                    1
                } else if macd_line[i] < s {
                    -1
                } else {
                    0
                };
            }
        }
    }
    out
}

fn compute_stoch_votes(candles: &[Kline]) -> Vec<i8> {
    let n = candles.len();
    let mut k_raw = vec![None; n];
    for i in 13..n {
        let win = &candles[(i - 13)..=i];
        let hh = win.iter().map(|c| c.high).fold(f64::NEG_INFINITY, f64::max);
        let ll = win.iter().map(|c| c.low).fold(f64::INFINITY, f64::min);
        let span = hh - ll;
        k_raw[i] = Some(if span <= 1e-12 {
            50.0
        } else {
            ((candles[i].close - ll) / span) * 100.0
        });
    }
    // %K = SMA(3) of k_raw
    let mut k = vec![None; n];
    for i in 15..n {
        if let (Some(a), Some(b), Some(c)) = (k_raw[i - 2], k_raw[i - 1], k_raw[i]) {
            k[i] = Some((a + b + c) / 3.0);
        }
    }
    let mut out = vec![0_i8; n];
    for i in 17..n {
        if let (Some(a), Some(b), Some(c)) = (k[i - 2], k[i - 1], k[i]) {
            let d = (a + b + c) / 3.0;
            out[i] = if c > d && c < 80.0 {
                1
            } else if c < d && c > 20.0 {
                -1
            } else {
                0
            };
        }
    }
    out
}

fn compute_cci_votes(candles: &[Kline], period: usize) -> Vec<i8> {
    let n = candles.len();
    let tp: Vec<f64> = candles
        .iter()
        .map(|c| (c.high + c.low + c.close) / 3.0)
        .collect();
    let tp_sma = sma(&tp, period);
    let mut out = vec![0_i8; n];
    for i in (period.saturating_sub(1))..n {
        if let Some(m) = tp_sma[i] {
            let mad = tp[(i + 1 - period)..=i]
                .iter()
                .map(|x| (x - m).abs())
                .sum::<f64>()
                / period as f64;
            if mad > 1e-12 {
                let cci = (tp[i] - m) / (0.015 * mad);
                out[i] = if cci > 100.0 {
                    1
                } else if cci < -100.0 {
                    -1
                } else {
                    0
                };
            }
        }
    }
    out
}

fn compute_adx_votes(candles: &[Kline], period: usize) -> (Vec<i8>, Vec<Option<f64>>) {
    let n = candles.len();
    let mut out = vec![0_i8; n];
    let mut mag = vec![None; n];
    if n <= period * 2 {
        return (out, mag);
    }
    let mut plus_dm = vec![0.0; n];
    let mut minus_dm = vec![0.0; n];
    for i in 1..n {
        let up_move = candles[i].high - candles[i - 1].high;
        let down_move = candles[i - 1].low - candles[i].low;
        if up_move > down_move && up_move > 0.0 {
            plus_dm[i] = up_move;
        }
        if down_move > up_move && down_move > 0.0 {
            minus_dm[i] = down_move;
        }
    }
    let tr = true_ranges(candles);
    let tr_rma = rma(&tr[1..], period);
    let p_rma = rma(&plus_dm[1..], period);
    let m_rma = rma(&minus_dm[1..], period);

    let mut dx = vec![0.0; n];
    for i in 1..n {
        if let (Some(t), Some(p), Some(m)) = (tr_rma[i - 1], p_rma[i - 1], m_rma[i - 1]) {
            if t > 1e-12 {
                let di_plus = 100.0 * (p / t);
                let di_minus = 100.0 * (m / t);
                let denom = di_plus + di_minus;
                if denom > 1e-12 {
                    dx[i] = 100.0 * (di_plus - di_minus).abs() / denom;
                }
            }
        }
    }
    let adx_vals = rma(&dx[period..], period);
    for i in (period + 1)..n {
        if let (Some(t), Some(p), Some(m), Some(adx)) = (
            tr_rma[i - 1],
            p_rma[i - 1],
            m_rma[i - 1],
            adx_vals.get(i - period).and_then(|v| *v),
        ) {
            mag[i] = Some(adx);
            if t > 1e-12 && adx >= 18.0 {
                out[i] = if p > m { 1 } else if m > p { -1 } else { 0 };
            }
        }
    }
    (out, mag)
}

fn compute_volume_votes(candles: &[Kline]) -> (Vec<i8>, Vec<i8>, Vec<i8>, bool) {
    let n = candles.len();
    let total_vol: f64 = candles.iter().rev().take(20).map(|c| c.volume.max(0.0)).sum();
    if total_vol <= 1e-9 {
        return (vec![0; n], vec![0; n], vec![0; n], false);
    }

    let mut mfi_v = vec![0_i8; n];
    let mut obv_series = vec![0.0; n];
    let mut vwma_v = vec![0_i8; n];

    for i in 1..n {
        obv_series[i] = if candles[i].close > candles[i - 1].close {
            obv_series[i - 1] + candles[i].volume
        } else if candles[i].close < candles[i - 1].close {
            obv_series[i - 1] - candles[i].volume
        } else {
            obv_series[i - 1]
        };
    }
    let obv_ema = ema(&obv_series, 20);
    let obv_v: Vec<i8> = obv_series
        .iter()
        .zip(obv_ema.iter())
        .map(|(&o, &e)| match e {
            Some(ev) if o > ev => 1,
            Some(ev) if o < ev => -1,
            _ => 0,
        })
        .collect();

    for i in 14..n {
        let mut pos = 0.0;
        let mut neg = 0.0;
        for j in (i - 13)..=i {
            let tp_now = (candles[j].high + candles[j].low + candles[j].close) / 3.0;
            let tp_prev = (candles[j - 1].high + candles[j - 1].low + candles[j - 1].close) / 3.0;
            let mf = tp_now * candles[j].volume.max(0.0);
            if tp_now > tp_prev {
                pos += mf;
            } else if tp_now < tp_prev {
                neg += mf;
            }
        }
        if pos + neg > 1e-9 {
            let mfi = 100.0 - (100.0 / (1.0 + pos / neg.max(1e-9)));
            mfi_v[i] = if mfi <= 35.0 {
                1
            } else if mfi >= 65.0 {
                -1
            } else {
                0
            };
        }
    }

    for i in 19..n {
        let win = &candles[(i - 19)..=i];
        let v_sum: f64 = win.iter().map(|c| c.volume.max(0.0)).sum();
        if v_sum > 1e-9 {
            let pv_sum: f64 = win.iter().map(|c| c.close * c.volume.max(0.0)).sum();
            let vwma = pv_sum / v_sum;
            vwma_v[i] = if candles[i].close > vwma {
                1
            } else if candles[i].close < vwma {
                -1
            } else {
                0
            };
        }
    }

    (mfi_v, obv_v, vwma_v, true)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn synthetic_trend(count: usize, start: f64, step: f64, with_volume: bool) -> Vec<Kline> {
        (0..count)
            .map(|i| {
                let open = start + i as f64 * step;
                let close = open + step * 0.8 + ((i % 3) as f64 - 1.0) * 0.1;
                let high = open.max(close) + 0.5;
                let low = open.min(close) - 0.5;
                Kline {
                    open_time: 1_700_000_000_000 + (i as i64) * 3_600_000,
                    close_time: 1_700_000_000_000 + (i as i64 + 1) * 3_600_000 - 1,
                    open,
                    high,
                    low,
                    close,
                    volume: if with_volume { 1000.0 + i as f64 * 10.0 } else { 0.0 },
                }
            })
            .collect()
    }

    #[test]
    fn consensus_handles_uptrend_and_zero_volume_cleanly() {
        let up_candles = synthetic_trend(240, 100.0, 0.7, true);
        let bundle = compute_all(&up_candles);
        assert_eq!(bundle.consensus.active_count, 16);
        assert!(bundle.consensus.buy_votes > bundle.consensus.sell_votes);
        assert!(bundle.ema200.last().unwrap().is_some());

        let zero_vol = synthetic_trend(240, 200.0, -0.6, false);
        let zv_bundle = compute_all(&zero_vol);
        assert_eq!(zv_bundle.consensus.active_count, 13);
        assert!(zv_bundle.consensus.sell_votes > zv_bundle.consensus.buy_votes);
        assert_eq!(zv_bundle.consensus.cells[13].detail, "No Vol");
    }

    #[test]
    fn rsi_multi_bounds_and_order_blocks_never_panic() {
        let mut candles = synthetic_trend(90, 50.0, -0.3, true);
        candles.extend(synthetic_trend(60, 25.0, 0.9, true));
        let bundle = compute_all(&candles);
        assert!(bundle.rsi_multi.current_mean >= 0.0 && bundle.rsi_multi.current_mean <= 100.0);
        assert!(bundle.rsi_multi.overbought_pct >= 0.0 && bundle.rsi_multi.overbought_pct <= 100.0);
        assert!(bundle.order_blocks.bullish.len() <= 3);
        assert!(bundle.order_blocks.bearish.len() <= 3);
    }

    #[test]
    fn consensus_excludes_warming_ema200_and_skips_forming_bar() {
        let short = synthetic_trend(80, 100.0, 0.6, true);
        let bundle = compute_all(&short);
        assert!(bundle.ema200.last().unwrap().is_none());
        assert_eq!(bundle.consensus.active_count, 15);
        assert_eq!(bundle.consensus.cells[1].detail, "Warming");
        for sig in &bundle.consensus.signals {
            assert!(sig.index < short.len() - 1, "signal must not emit on forming last bar");
        }
        assert_eq!(fmt_price(0.0001234), "0.0001234");
        assert_eq!(fmt_price(45746.8), "45746.80");
    }

    #[test]
    fn rsi_multi_deduplicates_lengths_and_patterns_stay_bounded() {
        let up = synthetic_trend(100, 1.0, 0.02, true);
        let closes: Vec<f64> = up.iter().map(|c| c.close).collect();
        let rsi = compute_rsi_multi(&closes, 10, 15, 80.0, 20.0);
        assert!(rsi.current_mean >= 0.0 && rsi.current_mean <= 100.0);

        let bundle = compute_all(&up);
        for pat in &bundle.patterns {
            for seg in &pat.segments {
                assert!(seg.to_idx < up.len());
                assert!(seg.from_price.is_finite() && seg.to_price.is_finite());
            }
        }
    }
}

