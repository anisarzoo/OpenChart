package app.openchart.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Standardized flat spacing scale for OpenChart Android.
 */
object DvSpacing {
    val Xxs = 2.dp
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Xxl = 24.dp
    val Section = 14.dp
    val ScreenHorizontal = 16.dp
    val MinTouchTarget = 44.dp
}

/**
 * Standardized flat corner-radius scale for OpenChart Android.
 */
object DvRadius {
    val Xs = 4.dp
    val Sm = 6.dp
    val Md = 8.dp
    val Lg = 10.dp
    val Xl = 12.dp
    val SheetTop = 18.dp
    val Pill = 999.dp
}

@Immutable
data class DvPalette(
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgElevated: Color,
    val bgHover: Color,
    val hairline: Color,
    val gridLine: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val bull: Color,
    val bullSoft: Color,
    val bullMid: Color,
    val bear: Color,
    val bearSoft: Color,
    val bearMid: Color,
    val purpleRsi: Color,
    val orangeFast: Color,
    val ema20: Color,
    val ema50: Color,
    val ema200: Color,
    val goldPattern: Color,
    val neutralTag: Color,
)

// Flat Obsidian Dark Palette (zero blue accents; WCAG AA textMuted across surfaces)
val DarkDvPalette = DvPalette(
    isDark = true,
    bgCanvas = Color(0xFF0E1116),
    bgSurface = Color(0xFF14181F),
    bgElevated = Color(0xFF1B2029),
    bgHover = Color(0xFF242A35),
    hairline = Color(0xFF2F3644),
    gridLine = Color(0xFF1D222D),
    textPrimary = Color(0xFFEAECEF),
    textSecondary = Color(0xFFA0A8B4),
    textMuted = Color(0xFF818A96),
    bull = Color(0xFF089981),
    bullSoft = Color(0x36089981),
    bullMid = Color(0x88089981),
    bear = Color(0xFFF23645),
    bearSoft = Color(0x36F23645),
    bearMid = Color(0x88F23645),
    purpleRsi = Color(0xFF9C6ADE),
    orangeFast = Color(0xFFF59E0B),
    ema20 = Color(0xFFF59E0B),
    ema50 = Color(0xFFA78BFA),
    ema200 = Color(0xFFE2E8F0),
    goldPattern = Color(0xFFEAB308),
    neutralTag = Color(0xFF394150),
)

// True-Black OLED Palette (zero blue accents; crisp hairlines; WCAG AA textMuted)
val OledDvPalette = DvPalette(
    isDark = true,
    bgCanvas = Color(0xFF000000),
    bgSurface = Color(0xFF0A0B0E),
    bgElevated = Color(0xFF14161A),
    bgHover = Color(0xFF1D2026),
    hairline = Color(0xFF2C313A),
    gridLine = Color(0xFF191C22),
    textPrimary = Color(0xFFEAECEF),
    textSecondary = Color(0xFFA0A8B4),
    textMuted = Color(0xFF7E8691),
    bull = Color(0xFF089981),
    bullSoft = Color(0x38089981),
    bullMid = Color(0x8C089981),
    bear = Color(0xFFF23645),
    bearSoft = Color(0x38F23645),
    bearMid = Color(0x8CF23645),
    purpleRsi = Color(0xFF9C6ADE),
    orangeFast = Color(0xFFF59E0B),
    ema20 = Color(0xFFF59E0B),
    ema50 = Color(0xFFA78BFA),
    ema200 = Color(0xFFE2E8F0),
    goldPattern = Color(0xFFEAB308),
    neutralTag = Color(0xFF394150),
)

// Flat Light Palette (zero blue accents; neutral surfaces; WCAG AA textMuted)
val LightDvPalette = DvPalette(
    isDark = false,
    bgCanvas = Color(0xFFF5F6F7),
    bgSurface = Color(0xFFFFFFFF),
    bgElevated = Color(0xFFECEDF0),
    bgHover = Color(0xFFE1E3E7),
    hairline = Color(0xFFC7CBD1),
    gridLine = Color(0xFFE4E6EB),
    textPrimary = Color(0xFF13161B),
    textSecondary = Color(0xFF4B525E),
    textMuted = Color(0xFF616873),
    bull = Color(0xFF067A66),
    bullSoft = Color(0x28067A66),
    bullMid = Color(0x7A067A66),
    bear = Color(0xFFC92332),
    bearSoft = Color(0x26C92332),
    bearMid = Color(0x7AC92332),
    purpleRsi = Color(0xFF7E49C6),
    orangeFast = Color(0xFFD97706),
    ema20 = Color(0xFFD97706),
    ema50 = Color(0xFF7C3AED),
    ema200 = Color(0xFF374151),
    goldPattern = Color(0xFFB45309),
    neutralTag = Color(0xFFC5C9D1),
)

// Observable theme token facade so screens, sheets, and Canvas redraw cleanly on theme switch.
object DvColors {
    var active by mutableStateOf(DarkDvPalette)

    val BgCanvas: Color get() = active.bgCanvas
    val BgSurface: Color get() = active.bgSurface
    val BgElevated: Color get() = active.bgElevated
    val BgHover: Color get() = active.bgHover
    val Hairline: Color get() = active.hairline
    val GridLine: Color get() = active.gridLine

    val TextPrimary: Color get() = active.textPrimary
    val TextSecondary: Color get() = active.textSecondary
    val TextMuted: Color get() = active.textMuted

    val Bull: Color get() = active.bull
    val BullSoft: Color get() = active.bullSoft
    val BullMid: Color get() = active.bullMid

    val Bear: Color get() = active.bear
    val BearSoft: Color get() = active.bearSoft
    val BearMid: Color get() = active.bearMid

    val PurpleRsi: Color get() = active.purpleRsi
    val OrangeFast: Color get() = active.orangeFast
    val Ema20: Color get() = active.ema20
    val Ema50: Color get() = active.ema50
    val Ema200: Color get() = active.ema200
    val GoldPattern: Color get() = active.goldPattern
    val NeutralTag: Color get() = active.neutralTag
}
