# Versioning & Releasing — OpenChart Android

Single source of truth for version bumps, release builds, signing, GitHub Releases, and Google Play / F-Droid uploads.

## 1. Where the Version Lives

`android/app/build.gradle.kts`:

```kotlin
defaultConfig {
    versionCode = 1
    versionName = "1.0.0"
}
```

*(Optionally mirror the release version in `android/rust/Cargo.toml` for major/minor releases.)*

## 2. Version Bumping Rules (SemVer + `versionCode`)

Every published build **must** strictly increment `versionCode` by `+1` (Google Play rejects duplicate or lower `versionCode` values).

| Change type | `versionName` | `versionCode` | Example |
| --- | --- | --- | --- |
| First public release | `1.0.0` | `1` | `1.0.0` (`1`) |
| Bug fixes, crashes, UI polish, perf (no breaking change) | **PATCH** (`x.y.Z+1`) | `+1` | `1.0.0` → `1.0.1` (`2`) |
| New user-facing feature (backwards-compatible) | **MINOR** (`x.Y+1.0`) | `+1` | `1.0.1` → `1.1.0` (`3`) |
| Breaking change to saved backups, DB schema, or major redesign | **MAJOR** (`X+1.0.0`) | `+1` | `1.x.y` → `2.0.0` (`N+1`) |
| Pre-release / beta testing build | `x.y.z-rc.1` | `+1` | `1.1.0-rc.1` (`4`) |

> Do **not** bump `versionName`/`versionCode` on every tiny commit during active development — bump once per release PR/tag (unless uploading a new Play Console internal/beta build, in which case increment `versionCode`).

## 3. Pre-Release Gate (Must All Pass)

```bash
# 1. Rust tests
cargo test --locked
cargo test --locked --manifest-path android/rust/Cargo.toml

# 2. Cross-compile native Android libraries (arm64-v8a + x86_64)
cd android/rust
cargo build --release --locked --target aarch64-linux-android
cargo build --release --locked --target x86_64-linux-android
cp target/aarch64-linux-android/release/libopenchart_android.so ../app/src/main/jniLibs/arm64-v8a/
cp target/x86_64-linux-android/release/libopenchart_android.so ../app/src/main/jniLibs/x86_64/

# 3. Android unit tests, R8 release APK, and Play AAB
cd ..
./gradlew testDebugUnitTest assembleDebug assembleRelease bundleRelease
```

Verify release artifacts:
- Zero Kotlin, R8, or `lintVitalRelease` errors.
- Release APK & AAB contain **only** `arm64-v8a` and `x86_64` `.so` files (`libopenchart_android.so`, `libandroidx.graphics.path.so`).
- Smoke-test on a real Android device: launch, Watchlist live ticks, Chart pan/zoom/Y-axis cross-asset switch, Split View (portrait & landscape), `FlatSheet` fast swipe scroll, Light & Dark themes, and Glance widget.

## 4. Keystore & Signing (Keep Secrets Out of Git!)

Generate a release keystore **once**, store it **outside** the repository, and **back it up safely** (losing it prevents updating the same package ID outside Play App Signing):

```bash
keytool -genkeypair -v \
  -keystore ~/openchart-release.jks \
  -alias openchart \
  -keyalg RSA -keysize 4096 -validity 10000
```

Add signing credentials via environment variables or a gitignored `android/keystore.properties` — **never** commit `.jks`, `.keystore`, or passwords.

Sign the unsigned release APK locally with `apksigner`:

```bash
apksigner sign \
  --ks ~/openchart-release.jks \
  --ks-key-alias openchart \
  --out OpenChart-v1.0.0.apk \
  android/app/build/outputs/apk/release/app-release-unsigned.apk

apksigner verify OpenChart-v1.0.0.apk
sha256sum OpenChart-v1.0.0.apk > OpenChart-v1.0.0.apk.sha256
```

## 5. Cutting a GitHub Release

1. Ensure `main` CI is green and `versionCode`/`versionName` are updated in `android/app/build.gradle.kts`.
2. Tag the release commit:
   ```bash
   git tag -a v1.0.0 -m "OpenChart v1.0.0"
   git push origin v1.0.0
   ```
3. Create a GitHub Release for `v1.0.0` (via GitHub UI or `gh release create`), attach:
   - `OpenChart-v1.0.0.apk`
   - `OpenChart-v1.0.0.apk.sha256`
4. Include concise, user-facing release notes (New / Fixed / Breaking).

## 6. Google Play & F-Droid Notes

- **Package ID:** `app.openchart.android` (must never change after first Play Store upload).
- **License compliance (GPL-3.0-only):** Keep the public repository updated to match every published APK/AAB tag, and retain attribution to upstream [DegenView](https://github.com/degenview/degenview).
- **Play App Signing:** Upload the signed `.aab` (`app-release.aab`) and let Google manage the app signing key while keeping your upload key backed up.
- **Impersonation protection:** While code is GPL-3.0, the **OpenChart** name, SVG logo, and Play Store screenshots/copy are reserved and not licensed for impersonation.
