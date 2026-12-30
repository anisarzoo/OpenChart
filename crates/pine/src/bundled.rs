//! Built-in open-source Pine v6 indicators bundled under GPL-3.0-only (upstream DegenView studies).

use serde::Serialize;

#[derive(Clone, Debug, Serialize)]
pub struct BundledScript {
    pub id: &'static str,
    pub name: &'static str,
    pub category: &'static str,
    pub overlay: bool,
    pub summary: &'static str,
    pub aliases: &'static [&'static str],
    pub source: &'static str,
}

macro_rules! bundled {
    ($id:literal, $name:literal, $cat:literal, $overlay:literal, $summary:literal, [$($alias:literal),* $(,)?]) => {
        BundledScript {
            id: $id,
            name: $name,
            category: $cat,
            overlay: $overlay,
            summary: $summary,
            aliases: &[$($alias),*],
            source: include_str!(concat!("../bundled/", $id, ".pine")),
        }
    };
}

pub static ALL: &[BundledScript] = &[
    bundled!("ichimoku-cloud", "Ichimoku Cloud", "TREND", true, "Midline averages and projected cloud.", ["ichimoku", "kumo", "tenkan", "kijun"]),
    bundled!("parabolic-sar", "Parabolic SAR", "TREND", true, "Trailing stop that accelerates toward price.", ["psar", "sar"]),
    bundled!("donchian-channels", "Donchian Channels", "VOLATILITY", true, "Highest high and lowest low channel.", ["donchian", "turtle"]),
    bundled!("keltner-channels", "Keltner Channels", "VOLATILITY", true, "EMA with ATR-scaled envelope bands.", ["keltner", "kc"]),
    bundled!("vwap", "VWAP (Bands)", "VOLUME", true, "Daily VWAP with std-dev bands.", ["vwap", "anchored"]),
    bundled!("moving-average-ribbon", "MA Ribbon (6×)", "TREND", true, "Six moving averages of increasing length.", ["ribbon", "guppy", "ma"]),
    bundled!("williams-fractals", "Williams Fractals", "SMART", true, "Swing highs and lows confirmed both sides.", ["fractal", "swing", "pivot"]),
    bundled!("linear-regression-bands", "Linear Regression Bands", "TREND", true, "Least-squares line with deviation bands.", ["linreg", "regression"]),
    bundled!("macd", "MACD", "MOMENTUM", false, "Moving Average Convergence Divergence.", ["macd", "histogram"]),
    bundled!("rsi", "RSI (14)", "MOMENTUM", false, "Wilder's Relative Strength Index.", ["rsi"]),
    bundled!("stochastic", "Stochastic", "MOMENTUM", false, "Close position inside recent range (%K/%D).", ["stoch", "%k", "%d"]),
    bundled!("stochastic-rsi", "Stochastic RSI", "MOMENTUM", false, "Stochastic formula applied to RSI.", ["stochrsi", "stoch rsi"]),
    bundled!("cci", "CCI", "MOMENTUM", false, "Commodity Channel Index.", ["cci"]),
    bundled!("williams-r", "Williams %R", "MOMENTUM", false, "Close distance below recent high.", ["wpr", "%r"]),
    bundled!("adx-dmi", "ADX / DMI", "TREND", false, "Trend strength with +DI and -DI.", ["adx", "dmi"]),
    bundled!("aroon", "Aroon", "TREND", false, "Recency of highest high and lowest low.", ["aroon"]),
    bundled!("atr", "ATR", "VOLATILITY", false, "Wilder's Average True Range.", ["atr", "true range"]),
    bundled!("obv", "OBV", "VOLUME", false, "On-Balance Volume with signal MA.", ["obv"]),
    bundled!("money-flow-index", "Money Flow Index", "VOLUME", false, "Volume-weighted RSI (0–100).", ["mfi"]),
    bundled!("chaikin-money-flow", "Chaikin Money Flow", "VOLUME", false, "Buying/selling pressure over N bars.", ["cmf", "chaikin"]),
    bundled!("awesome-oscillator", "Awesome Oscillator", "MOMENTUM", false, "Fast minus slow midpoint average.", ["ao", "bill williams"]),
];

