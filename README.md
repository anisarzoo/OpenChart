<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/openchart-logo.svg" />
    <source media="(prefers-color-scheme: light)" srcset="assets/openchart-logo-light.svg" />
    <img src="assets/openchart-logo-light.svg" alt="OpenChart" width="360" />
  </picture>
</p>

# OpenChart

Open-source native Android charting app for crypto, stocks, forex, indices, and prediction markets, built with **Kotlin / Jetpack Compose** and a **Rust JNI core** powered by the market and chart-axis crates from [DegenView](https://github.com/degenview/degenview).

## Features

- **4-tab mobile layout:** `Watchlist`, `Chart`, `Consensus`, and `Explore`.
- **Multi-list Watchlists:** Create, rename, and delete custom lists/categories, flag symbols, copy across lists, and poll live quotes with 24h changes.
- **Interactive candlestick charts:** Pan, focal pinch-to-zoom, price-axis Y-zoom, time-axis X-zoom, live candle close countdown, crosshair scrub, and double-tap reset.
- **25 TradingView-style drawing tools:**
  - *Trend:* Trendline, Horizontal Ray, Horizontal Line, Vertical Line, Cross Line, Ray, Extended Line, Info Line, Parallel Channel
  - *Fib & Gann:* Fib Retracement & Fib Extension (shaded zones, ratio + price labels, optional `1.272` / `1.618` targets)
  - *Forecast & Measure:* Long Position & Short Position (TP/SL zones, R:R ratio, outcome tracking), Price Range, Date Range, Date & Price, temporary Measure
  - *Shapes & Freehand:* Rectangle, Circle, Ellipse, Arrow, Brush, Highlighter (RDP-simplified)
  - *Annotations:* Text, Callout, Price Label
- **Mobile precision drawing UX:** Weak/Strong OHLC magnet snapping, tap-tap & press-drag placement with live crosshair axis tags, floating selection bar (color, thickness, dash pattern, lock, delete, properties), `Object Tree`, `Keep Drawing`, `Hide All`, `Lock All`, Favorites starring, and Undo/Redo persisted per market.
- **Built-in technical overlays:** Order Block Detector (`5·3·3 Wick`), RSI Multi Length (`21·7`), major chart patterns, EMA 20/50/200, Supertrend, and a 16-Indicator Consensus dashboard with historical win rate and entry/SL/TP tracking.

## Repository layout

- `crates/market-core`, `crates/market`, `crates/chart-core` — pure Rust market types, venue adapters, and chart axis arithmetic (from upstream DegenView).
- `android/rust/` — Rust JNI bridge (`libdegenview_android.so`) with TLS WebSocket/HTTP transport and technical indicators.
- `android/app/` — Native Android Jetpack Compose UI and drawing engine.

## Building from source

### Prerequisites

- Rust toolchain (`1.95+`) with Android targets:
  ```bash
  rustup target add aarch64-linux-android x86_64-linux-android
  cargo install cargo-ndk
  ```
- Android SDK (API 36), NDK, and JDK 17.

### 1. Build native Rust libraries

From `android/rust/`:

```bash
cargo ndk -t arm64-v8a -t x86_64 -o ../app/src/main/jniLibs build --release
```

### 2. Test & assemble APK

From `android/`:

```bash
./gradlew testDebugUnitTest assembleDebug
```

(On Windows, use `.\gradlew.bat`.)

### 3. Run Rust tests

From the repository root:

```bash
cargo test
cargo test --manifest-path android/rust/Cargo.toml
```

## Notes before publishing

- The Android `applicationId` / Kotlin package is currently `app.degenview.android` (matching the JNI symbol names in `android/rust/src/lib.rs`). Rename both the Kotlin package/namespace and the `Java_...` JNI exports before uploading to the Google Play Store.
- Release signing keys (`*.keystore`, `*.jks`) and compiled binaries (`*.apk`, `*.aab`, `*.so`) are excluded via `.gitignore`.

## License & Attribution

**GPL-3.0-only** — see [LICENSE.md](LICENSE.md).

The market data, venue adapters, and chart-axis crates under `crates/` originate from [DegenView](https://github.com/degenview/degenview) (GPL-3.0-only).
