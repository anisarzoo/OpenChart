# Architecture — OpenChart Android

OpenChart pairs a **pure-Rust market data & chart-axis core** with a **Kotlin / Jetpack Compose** native Android frontend communicating over a thin JSON-over-JNI boundary.

## Directory Map

```text
OpenChart/
├── Cargo.toml                  # Workspace for the 3 shared Rust crates
├── crates/                     # Pure Rust (from upstream DegenView, GPL-3.0-only)
│   ├── market-core/            # Instruments, symbols, timeframes, klines, traits
│   ├── market/                 # Venue adapters (Binance, Bybit, OKX, Coinbase, etc.)
│   └── chart-core/             # Price-axis & time-axis tick math
├── android/
│   ├── rust/                   # Android JNI bridge (libopenchart_android.so)
│   │   └── src/
│   │       ├── lib.rs          # Exported Java_app_openchart_android_data_RustBridge_*
│   │       ├── ports.rs        # Engine singleton, TLS HTTP transport, API credentials
│   │       ├── streams.rs      # Live chart WS + Watchlist mini-ticker WS streams
│   │       └── indicators.rs   # OB, RSI Multi, Patterns, EMA, Supertrend, Consensus
│   └── app/src/main/kotlin/app/openchart/android/
│       ├── MainActivity.kt     # Edge-to-edge host, deep links, high-refresh display mode
│       ├── data/               # RustBridge, Models, JsonParsers, WatchlistStore,
│       │                       # MarketDiskCache, NetworkMonitor, BackupCodec,
│       │                       # AlertNotifier, AlertCheckWorker (WorkManager)
│       ├── ui/theme/           # Color (Dark/OLED/Light, DvSpacing, DvRadius), Theme, Type
│       ├── ui/components/      # FlatControls (FlatSheet, CompactToggle, FlatSlider),
│       │                       # NavIcons, TickerLogo
│       ├── ui/chart/           # ChartCanvas, ChartDrawingRenderer (ChartDrawScratch),
│       │                       # ChartViewportMath, DrawingGeometry, DrawingMath,
│       │                       # ChartSnapshotter, Formatters
│       ├── ui/screens/         # WatchlistScreen, ExploreScreen, SignalsScreen, ProfileScreen
│       ├── ui/sheets/          # ChartSettingsSheet, ConsensusSheet, SymbolSearchSheet,
│       │                       # ToolsAndTimeframeSheets
│       ├── ui/main/            # MainScreen, MainScreenViewModel
│       └── widget/             # OpenChartWidget (Jetpack Glance Day/Night responsive)
├── assets/                     # Brand SVGs & README screenshots
├── docs/                       # Maintainer docs (DESIGN_SYSTEM, RELEASING, ARCHITECTURE)
├── AGENTS.md                   # AI coding agent & contributor rules
├── CONTRIBUTING.md             # PR guidelines
└── LICENSE.md                  # GPL-3.0-only
```

## Key Data Flows

### 1. JNI Boundary (`RustBridge.kt` ↔ `android/rust/src/lib.rs`)
- All native methods live on `app.openchart.android.data.RustBridge` and return `{ ok, data?, error? }` JSON envelopes wrapped in `catch_unwind` (`guard_jni`) so Rust panics never abort the JVM.
- `RustBridge` runs all network/analysis calls on `Dispatchers.IO`.
- Synchronous axis-tick calls (`priceMarksSync`, `timeLabelsSync`) call directly into `degenview-chart-core` so Android and desktop axis math match exactly.

### 2. Primary Chart vs Split View
- **Primary pane:** Calls `nativeAnalyzeChartWithParams` → starts/replaces `StreamManager::global()` live WebSocket stream (falling back to polling). Polled by `MainScreenViewModel.startLivePolling()` (`650ms`).
- **Secondary split pane:** Calls `nativeAnalyzeChartSnapshot` (`start_stream = false`), so it **never** overwrites pane 1's WebSocket.
  - When both panes view the **same symbol**, pane 2's live candle is patched immediately on pane 1's tick (`0 ms` skew).
  - A background snapshot loop (`3s`) refreshes pane 2 for different symbols/indicators.
  - Request sequence guards (`chartLoadSeq`, `secondaryLoadSeq`) prevent stale async responses from overwriting a newer selection.
- **Synced crosshair:** `ChartCanvas` accepts `externalCrosshairTimeMs` and emits `onCrosshairTimeChanged` only from local user interactions to avoid feedback loops.

### 3. Watchlist Live Streaming & Caching
- `WatchlistStreamManager` opens Binance Spot & Futures mini-ticker WebSockets while the `Watchlist` tab is active; stopped immediately when leaving the tab or in `onCleared()` (via a detached IO scope since `viewModelScope` is already cancelled).
- `MarketDiskCache` persists quotes, sparklines, and last chart payloads for instant startup and offline fallback.

### 4. Persistence, Alerts & Security
- `WatchlistStore` stores lists, drawings, settings, alerts, history, and notification prefs in `SharedPreferences` (JSON).
- Optional provider API keys (CMC, Tiingo, Alpaca, OANDA) are encrypted via Android Keystore and excluded from backups and exports (`BackupCodec`).
- `AlertCheckWorker` (WorkManager, 15-min minimum interval) runs only when enabled in `Profile ▸ Notifications`, checking manual price alerts, up to 6 symbols for closed-bar technical signals, and refreshing `OpenChartWatchlistWidget`.
- `CrashLogger` saves the most recent uncaught exception locally (`filesDir/last_crash.log`) for viewing in `Profile ▸ Diagnostics`. Nothing is uploaded automatically.

## Invariants to Preserve

- **Viewport math (`ChartViewportMath.kt`):** Always guard `coerceIn` against inverted bounds, non-finite values, and cross-asset stale manual Y-axis ranges (`manualTopPrice`/`manualBottomPrice` reset on market/timeframe switch and Y-axis double-tap).
- **Closed-bar signals:** Signal notifications evaluate only closed bars (never the forming live candle) and anchor dedup keys on candle `openTime`.
- **ABI filtering:** Release builds target `arm64-v8a` and `x86_64` only to keep APK/AAB size lean.
