# AGENTS.md — OpenChart

Guidance for developers and AI coding agents working in this repository.

## Required reading

Read the matching doc before editing:

| Area | Doc |
| --- | --- |
| Any UI, colors, spacing, typography, sheets, icons, or widget styling | [Design system](docs/DESIGN_SYSTEM.md) |
| Module layout, Rust JNI boundary, live streaming, caching, or alerts | [Architecture](docs/ARCHITECTURE.md) |
| Bumping versions, cutting releases, signing APKs/AABs, or Play Store | [Releasing & versioning](docs/RELEASING.md) |
| PR conventions and contribution rules | [Contributing](CONTRIBUTING.md) |

## Non-negotiable rules

1. **Never blue.** Zero blue/cyan accents, buttons, links, swatches, or badges. Color is strictly for data and state (bull/bear/warning/indicator series).
2. **Flat precision UI.** Tonal surfaces (`BgCanvas` → `BgSurface` → `BgElevated` → `BgHover`) + `1dp` hairlines only. No gradients, no neon glows, no nested bordered card stacks, and no Material default `Icons.*`.
3. **Typography & tabular numbers.** Use `OpenChartSans` (Inter) for prose/UI and `OpenChartMono` (JetBrains Mono) with `tnum` (`tabularMonoStyle` / `tabularSansStyle` / `fontFeatureSettings = "tnum"`) on every live price, `%`, axis tick, countdown, score, and table readout so numbers never jitter.
4. **`FlatSheet` only.** Never introduce `ModalBottomSheet` (inner scroll/overscroll flings cause accidental collapse). Always use `FlatSheet` from `ui/components/FlatControls.kt`, with pinned header and `Modifier.weight(1f, fill = false)` on scrollable bodies.
5. **Custom SVG/Canvas icons only.** Keep all icons vector/Canvas drawables consistent with `NavIcons.kt` and `res/drawable/ic_*.xml`.
6. **120Hz performance.** Never allocate `Paint`, `Path`, `PathEffect`, `SimpleDateFormat`, or `Date` inside `Canvas` draw loops — reuse `ChartDrawScratch` or `remember(...)`. Hoist derived series (e.g., Heikin Ashi) with `remember`.
7. **Touch targets & contrast.** Keep interactive hit areas `≥ 44dp` (`DvSpacing.MinTouchTarget`) where practical. Never draw white text on amber/gold backgrounds — use `contrastInkFor(bg)`. Verify both **Dark** and **Light** (and **OLED**) themes and **portrait + landscape** layouts.
8. **No secrets or binaries in git.** Never commit `.apk`, `.aab`, `.so`, `local.properties`, API keys, `.jks`, or `.keystore` files.
9. **Respect GPL-3.0-only.** Keep attribution to upstream [DegenView](https://github.com/degenview/degenview) intact for `crates/market-core`, `crates/market`, and `crates/chart-core`.
10. **Bump versions on release.** Always follow [docs/RELEASING.md](docs/RELEASING.md) before tagging a release or uploading to Google Play (`versionCode` must strictly increase every upload).

## Verification before finishing any change

```bash
# Rust tests (shared crates + Android JNI crate)
cargo test --locked
cargo test --locked --manifest-path android/rust/Cargo.toml

# Android unit tests + debug/release builds
cd android
./gradlew testDebugUnitTest assembleDebug assembleRelease bundleRelease
```

On Windows, replace `./gradlew` with `.\gradlew.bat`.

When modifying `android/rust/`:
- Rebuild both `aarch64-linux-android` and `x86_64-linux-android` `.so` libraries and copy them into `android/app/src/main/jniLibs/{arm64-v8a,x86_64}/libopenchart_android.so`.
- Verify release APK and AAB contain **only** `arm64-v8a` and `x86_64` `.so` libraries.
