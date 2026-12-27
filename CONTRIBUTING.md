# Contributing to OpenChart

Thank you for helping improve OpenChart!

## Quick Guidelines

1. **Keep changes focused:** Open one pull request per feature or bug fix with a clear summary and screenshots for any UI change.
2. **Design consistency:**
   - Flat surfaces (tonal fills + `1dp` hairlines, no gradients/glows or nested borders).
   - No blue accents or links — reserve color for price and signal states.
   - Use `OpenChartSans` (Inter) and `OpenChartMono` (JetBrains Mono) with tabular figures (`tnum`) on numeric readouts.
   - Use `FlatSheet` for bottom sheets and custom SVG/vector drawables for icons.
3. **Never commit secrets or binaries:** Do not commit `.apk`, `.aab`, `.so`, `local.properties`, API keys, or keystores.
4. **License:** All contributions are submitted under **GPL-3.0-only** (matching the repository and upstream [DegenView](https://github.com/degenview/degenview) crates).

## Before Opening a PR

Run both test suites:

```bash
cargo test --locked --manifest-path android/rust/Cargo.toml
cd android && ./gradlew testDebugUnitTest
```

If you change `android/rust/`, rebuild both `arm64-v8a` and `x86_64` native libraries locally and verify `assembleDebug` builds cleanly.
