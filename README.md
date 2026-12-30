<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/openchart-logo.svg" />
    <source media="(prefers-color-scheme: light)" srcset="assets/openchart-logo-light.svg" />
    <img src="assets/openchart-logo-light.svg" alt="OpenChart" width="360" />
  </picture>
</p>

<p align="center">
  <strong>Open-source, high-refresh native Android charting app powered by Rust + Jetpack Compose.</strong><br />
  Crypto, stocks, forex, indices, and prediction markets — no account required, no ads, zero tracking.
</p>

<p align="center">
  <a href="https://github.com/anisarzoo/OpenChart/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/anisarzoo/OpenChart/actions/workflows/ci.yml/badge.svg" /></a>
  <a href="https://github.com/anisarzoo/OpenChart/releases/latest"><img alt="Latest Release" src="https://img.shields.io/github/v/release/anisarzoo/OpenChart?label=Release&color=2f3644" /></a>
  <a href="LICENSE.md"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0--only-2f3644.svg" /></a>
  <img alt="Platform: Android" src="https://img.shields.io/badge/Platform-Android%20(arm64%20%7C%20x86__64)-2f3644.svg" />
  <img alt="Core: Rust JNI" src="https://img.shields.io/badge/Core-Rust%20JNI-2f3644.svg" />
  <img alt="UI: Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose-2f3644.svg" />
</p>

## Install

Download the latest signed APK from [**GitHub Releases → Latest**](https://github.com/anisarzoo/OpenChart/releases/latest):

1. Open the link above on your Android phone (Android 8.0+, `arm64-v8a` or `x86_64`).
2. Download `OpenChart-v*.apk` and tap to install (allow *"Install unknown apps"* for your browser or Files app if prompted).
3. *(Optional)* Add `https://github.com/anisarzoo/OpenChart` to [**Obtainium**](https://github.com/ImranR98/Obtainium) for automatic update notifications on new releases.

---

## Screenshots

<p align="center">
  <img src="assets/screenshots/split-landscape.png" alt="OpenChart Landscape 2-Chart Split View" width="92%" />
</p>

<p align="center">
  <img src="assets/screenshots/chart-dark.png" alt="Chart Dark Theme" width="15%" />
  <img src="assets/screenshots/chart-light.png" alt="Chart Light Theme" width="15%" />
  <img src="assets/screenshots/watchlist-dark.png" alt="Watchlist Dark Theme" width="15%" />
  <img src="assets/screenshots/drawings-dark.png" alt="Drawing Tools Sheet" width="15%" />
  <img src="assets/screenshots/consensus-light.png" alt="16-Indicator Consensus" width="15%" />
  <img src="assets/screenshots/profile-dark.png" alt="Profile & Settings" width="15%" />
</p>

## Features

- **4-tab flat interface:** `Watchlist`, `Chart`, `Explore`, and `Profile` — designed with **Inter** + **JetBrains Mono** (`tnum` tabular figures), custom SVG icons, and **Dark**, **OLED Black**, **Light**, and **System** themes.
- **120Hz interactive charting engine:**
  - Smooth velocity-based inertia/fling panning, focal pinch-to-zoom, Y-axis price scaling, X-axis time scaling, double-tap reset, and live candle close countdown.
  - Zero per-frame `Canvas` allocations, mutual label anti-overlap, crisp haptics, and dynamic high-refresh display mode selection.
- **2-Chart Split View (Landscape & Portrait):**
  - Independent symbols and timeframes per pane, synced cross-pane crosshair & OHLCV readout, live updates on both panes, and pixel-aligned compact pane headers.
- **Multi-list Watchlists & Live Streaming:**
  - Custom lists/categories, pinned `+` new-list button, flagged symbols, drag-to-reorder mode, one-tap Move/Copy to List, Move to Top/Bottom, 24h sparklines, sorting, and live Binance Spot & Futures WebSocket mini-ticker streaming.
- **Native Pine Script v6 Engine & Searchable Indicator Catalog:**
  - Pure-Rust Pine v6 compiler/runtime (`crates/pine`) with **21 bundled open-source `.pine` indicators** (`ADX/DMI`, `Aroon`, `ATR`, `Awesome Oscillator`, `CCI`, `CMF`, `Donchian`, `Ichimoku`, `Keltner`, `LinReg Bands`, `MACD`, `MFI`, `MA Ribbon`, `OBV`, `Parabolic SAR`, `RSI`, `Stochastic`, `Stoch RSI`, `VWAP`, `Williams Fractals`, `Williams %R`), plus a built-in **`+ New Script`** editor with live line-numbered `Check` and auto-generated `input.*` settings.
  - Searchable `Indicators` sheet with categories, favorites, **Bollinger Bands**, **Session VWAP**, **MACD**, **Ichimoku Cloud**, **Keltner**, **Donchian**, **Stochastic RSI**, **ATR (14)**, **OBV**, and multi-instance custom **SMA / EMA / WMA** moving averages.
  - Seconds (`1s`–`30s`) and custom intervals (`Add custom interval`), bounded fast search, Explore recent/popular chips, smooth zero-flicker timeframe switching, and flat press feedback across all controls.
- **25 TradingView-style Drawing Tools:**
  - *Trend:* Trendline, Horizontal Ray, Horizontal Line, Vertical Line, Cross Line, Ray, Extended Line, Info Line, Parallel Channel
  - *Fib:* Fib Retracement & Fib Extension (shaded zones, ratio + price labels, optional `1.272` / `1.618` targets)
  - *Forecast & Measure:* Long/Short Position (TP/SL zones, R:R ratio), Price Range, Date Range, Date & Price, temporary Measure
  - *Shapes, Freehand & Annotations:* Rectangle, Circle, Ellipse, Arrow, Brush, Highlighter (RDP-simplified), Text, Callout, Price Label
  - Weak/Strong OHLC magnet snapping, floating selection bar, `Object Tree`, `Keep Drawing`, `Hide All`, `Lock All`, favorites, and per-market Undo/Redo.
- **Technical Overlays & 16-Indicator Consensus:**
  - Order Block Detector (`5·3·3 Wick`/`Body`, displacement filter, touch badges, optional S/R-flip mitigated zones), RSI Multi Length (with regular divergences), Major Chart Patterns (Double Top/Bottom, Triangles, Wedges, H&S, Bull/Bear Flags), EMA ribbon, Supertrend, and Volume.
  - Opt-in Consensus dot opens a full 16-indicator breakdown with Balanced / Trend / Reversal modes, category balance meters, and historical stats.
- **Power Tools & Privacy:**
  - **Compare Overlay**, **Bar Replay** (zero-hindsight playback), **Chart Snapshot PNG** sharing, **Jetpack Glance home-screen widget** (Day/Night responsive), and **Smart Alerts** (closed-bar signal evaluation, draggable orange alert lines, WorkManager background checks, Alerts & History inbox).
  - **Offline Disk Cache**, local **Diagnostics** crash log viewer, **JSON Backup / Restore**, and optional API keys encrypted via Android Keystore (Binance, Bybit, OKX, Hyperliquid, Yahoo Finance & Polymarket work without keys).

## Repository Layout

- `crates/market-core`, `crates/market`, `crates/chart-core`, `crates/pine` — pure Rust market types, venue adapters, chart-axis arithmetic, and Pine Script v6 engine (originating from [DegenView](https://github.com/degenview/degenview)).
- `android/rust/` — Rust JNI bridge (`libopenchart_android.so`) with TLS WebSocket/HTTP transport, live streams, and technical indicator calculations.
- `android/app/` — Native Android app (`app.openchart.android`) built with Kotlin, Jetpack Compose, Material 3, WorkManager, and Jetpack Glance.

## Building from Source

### Prerequisites

- **Rust** (`1.95+`) with Android targets:
  ```bash
  rustup target add aarch64-linux-android x86_64-linux-android
  ```
- **Android SDK** (API 36), **NDK**, and **JDK 17**.

### 1. Build native Rust libraries

From `android/rust/` (using your configured NDK linker in `.cargo/config.toml` or `cargo-ndk`):

```bash
# Option A: cargo directly (with NDK linkers configured)
cargo build --release --locked --target aarch64-linux-android
cargo build --release --locked --target x86_64-linux-android
cp target/aarch64-linux-android/release/libopenchart_android.so ../app/src/main/jniLibs/arm64-v8a/
cp target/x86_64-linux-android/release/libopenchart_android.so ../app/src/main/jniLibs/x86_64/

# Option B: cargo-ndk
cargo ndk -t arm64-v8a -t x86_64 -o ../app/src/main/jniLibs build --release --locked
```

### 2. Run tests & build APK / AAB

From `android/`:

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease bundleRelease
```

*(On Windows, use `.\gradlew.bat`.)*

### 3. Run Rust tests

```bash
cargo test --locked
cargo test --locked --manifest-path android/rust/Cargo.toml
```

## Documentation & Contributing

- [AGENTS.md](AGENTS.md) — rules & verification workflow for contributors and AI coding agents
- [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md) — colors, spacing, typography (`tnum`), `FlatSheet`, icons, and 120Hz Canvas rules
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — module map, JNI boundary, split-view sync, caching, and invariants
- [docs/RELEASING.md](docs/RELEASING.md) — version bumping (`versionCode`/`versionName`), signing, GitHub Releases, and Play Store notes
- [CONTRIBUTING.md](CONTRIBUTING.md) — PR guidelines

Bug reports, chart-engine improvements, venue adapters, and UI refinements are welcome!

> Release signing keys (`*.keystore`, `*.jks`), local configs (`local.properties`), and compiled binaries (`*.apk`, `*.aab`, `*.so`) are excluded via `.gitignore`.

## License & Branding

**GPL-3.0-only** — see [LICENSE.md](LICENSE.md).

The Rust market data, venue adapters, and chart-axis crates under `crates/` originate from **[DegenView](https://github.com/degenview/degenview)** (GPL-3.0-only).

While the source code is licensed under GPL-3.0, the **OpenChart** name, SVG logos, and screenshots are reserved by the project maintainer and are not licensed for misleading use or app-store impersonation.
