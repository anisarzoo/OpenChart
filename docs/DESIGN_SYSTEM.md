# Design System — OpenChart Android

OpenChart uses a calm, flat, high-density trading UI inspired by precision desktop terminals. Every screen, sheet, chart overlay, and widget must stay visually unified across **Dark**, **OLED Black**, and **Light** themes.

Source of truth:
- Colors, spacing, radius tokens: `android/app/src/main/kotlin/app/openchart/android/ui/theme/Color.kt`
- Theme wiring: `android/app/src/main/kotlin/app/openchart/android/ui/theme/Theme.kt`
- Typography & `tnum` helpers: `android/app/src/main/kotlin/app/openchart/android/ui/theme/Type.kt`
- Shared controls & sheets: `android/app/src/main/kotlin/app/openchart/android/ui/components/FlatControls.kt`

## 1. Color Rules

**Never use blue/cyan** for links, buttons, tabs, focus rings, swatches, or decorative chrome. Color is strictly reserved for market direction, alerts, and distinct indicator lines.

| Token | Dark (Obsidian) | OLED Black | Light | Purpose |
| --- | --- | --- | --- | --- |
| `bgCanvas` | `#0E1116` | `#000000` | `#F5F6F7` | Screen & chart canvas base |
| `bgSurface` | `#14181F` | `#0A0B0E` | `#FFFFFF` | Bars, sheets, headers, nav |
| `bgElevated` | `#1B2029` | `#14161A` | `#ECEDF0` | Inputs, pills, secondary fills |
| `bgHover` | `#242A35` | `#1D2026` | `#E1E3E7` | Active/selected chip fill |
| `hairline` | `#2F3644` | `#2C313A` | `#C7CBD1` | `1dp` structural dividers |
| `gridLine` | `#1D222D` | `#191C22` | `#E4E6EB` | Faint row/chart gridlines |
| `textPrimary` | `#EAECEF` | `#EAECEF` | `#13161B` | Primary labels & prices |
| `textSecondary` | `#A0A8B4` | `#A0A8B4` | `#4B525E` | Subtitles, metadata, links |
| `textMuted` | `#818A96` | `#7E8691` | `#616873` | Section headers, hints (WCAG AA) |
| `bull` | `#089981` | `#089981` | `#067A66` | Bullish price/signal |
| `bear` | `#F23645` | `#F23645` | `#C92332` | Bearish price/signal/delete |
| `purpleRsi` | `#9C6ADE` | `#9C6ADE` | `#7E49C6` | RSI line & pill |
| `orangeFast` | `#F59E0B` | `#F59E0B` | `#D97706` | Alerts, warnings, EMA fast |
| `goldPattern` | `#EAB308` | `#EAB308` | `#B45309` | Neutral patterns, favorites |

**Contrast rule:** Never place white text on amber (`#F59E0B`) or gold (`#EAB308`). Use dark ink (`#0F131A`) or `contrastInkFor(bg)` inside `ChartCanvas.kt`.

## 2. Spacing & Corner Radius

Use `DvSpacing` and `DvRadius` rather than ad-hoc numbers:

- **Spacing (`DvSpacing`):** `Xxs = 2dp`, `Xs = 4dp`, `Sm = 8dp`, `Md = 12dp`, `Lg = 16dp`, `Xl = 20dp`, `Xxl = 24dp`, `Section = 14dp`, `ScreenHorizontal = 16dp`, `MinTouchTarget = 44dp`.
- **Radii (`DvRadius`):** `Xs = 4dp`, `Sm = 6dp`, `Md = 8dp`, `Lg = 10dp`, `Xl = 12dp`, `SheetTop = 18dp`, `Pill = 999dp`.

## 3. Typography & Numeric Alignment

- **UI / headings / labels:** `OpenChartSans` (bundled static **Inter v4.1**: Regular, Medium, SemiBold, Bold).
- **Prices, `%`, ticks, countdowns, scores, tables:** `OpenChartMono` (bundled static **JetBrains Mono v2.304**) with **`tnum`** tabular figures via `tabularMonoStyle(...)`, `tabularSansStyle(...)`, or `TextStyle.tabular()`.
- Never use raw `FontFamily.Monospace`, `FontFamily.Serif`, or `Typeface.DEFAULT` in new UI.

## 4. Surfaces & Elevation

- Separate hierarchy with **tonal fill steps** and **`1dp` hairlines**, not drop shadows or nested bordered boxes.
- Do **not** wrap inner items inside bordered cards (no box-inside-box borders).
- Use `FlatShimmerPlaceholder` for loading placeholders instead of raw `"..."` text or harsh spinners where row layout is known.

## 5. Sheets, Controls & Icons

- **Bottom sheets:** Always use `FlatSheet` (`FlatControls.kt`), never `ModalBottomSheet`.
  - Keep `SheetHeader` pinned at the top.
  - Wrap scrollable bodies with `Modifier.weight(1f, fill = false).verticalScroll(...)` or `LazyColumn`.
  - `FlatSheet` handles `statusBarsPadding()`, `imePadding()`, `navigationBarsPadding()`, landscape `560dp` max width, and handle-only downward swipe dismiss so fast vertical scrolling never collapses a sheet.
- **Toggles & Sliders:** Use `CompactToggle` (soft white thumb in Light theme, smooth color transition) and `FlatSlider`.
- **Icons:** Custom SVG drawables (`res/drawable/ic_*.xml`) and Canvas glyphs (`NavIcons.kt`). Avoid Material `Icons.*` and avoid hardcoded light/dark stroke colors.
- **Touch targets:** Aim for `≥ 44dp` hit areas (using transparent padding around compact visual glyphs when needed).
- **Swatches & palettes:** Keep every swatch visually distinct and zero-blue (e.g., use warm sand `#D4A373` instead of cyan/blue or duplicate purple).

## 6. Chart Canvas Rules (120Hz)

- All `Paint`, `Path`, `PathEffect`, `SimpleDateFormat`, and `Date` instances must be hoisted in `ChartDrawScratch` or `remember(...)` — zero per-frame allocations inside `Canvas {}`.
- Keep pattern pills drawn **after** candles so wicks/bodies never slice across text.
- Suppress axis ticks (`80.0`, `20.0`, price ticks, time labels) whenever they collide with active pills or pane edges.
- Keep `Reset` buttons and loading pills clear of candles, volume, and OHLCV legends.
- Always test both **single-chart** and **split-view** (portrait & landscape) layouts with matching headers and live prices.

## 7. Pre-Merge UI Checklist

- [ ] Checked in **Dark**, **OLED**, and **Light** themes
- [ ] Checked in **Portrait** and **Landscape** (including split view and sheets + soft keyboard)
- [ ] Zero overlapping/clipped text, zero blue accents, zero nested borders
- [ ] All dynamic numeric values use `tnum`
- [ ] No new `ModalBottomSheet`, `LocalClipboardManager`, `Brush.*` gradients, or `Icons.*`
