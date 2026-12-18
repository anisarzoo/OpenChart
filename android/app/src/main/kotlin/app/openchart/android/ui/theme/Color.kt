package app.openchart.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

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

// Flat Obsidian Dark Palette (zero blue accents; color reserved for market state & data)
val DarkDvPalette = DvPalette(
    isDark = true,
    bgCanvas = Color(0xFF0F131A),
    bgSurface = Color(0xFF151A23),
    bgElevated = Color(0xFF1C222D),
    bgHover = Color(0xFF232A37),
    hairline = Color(0xFF262D3B),
    gridLine = Color(0xFF1C222E),
    textPrimary = Color(0xFFE8ECF2),
    textSecondary = Color(0xFF8C96A6),
    textMuted = Color(0xFF5D6675),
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

// Flat Light Palette (zero blue accents; neutral slate surfaces)
val LightDvPalette = DvPalette(
    isDark = false,
    bgCanvas = Color(0xFFF6F7F9),
    bgSurface = Color(0xFFFFFFFF),
    bgElevated = Color(0xFFEEF1F5),
    bgHover = Color(0xFFE3E7EE),
    hairline = Color(0xFFD5DCE6),
    gridLine = Color(0xFFE6EAF0),
    textPrimary = Color(0xFF141923),
    textSecondary = Color(0xFF4F5969),
    textMuted = Color(0xFF7B8596),
    bull = Color(0xFF067A66),
    bullSoft = Color(0x28067A66),
    bullMid = Color(0x7A067A66),
    bear = Color(0xFFD32836),
    bearSoft = Color(0x26D32836),
    bearMid = Color(0x7AD32836),
    purpleRsi = Color(0xFF7E49C6),
    orangeFast = Color(0xFFD97706),
    ema20 = Color(0xFFD97706),
    ema50 = Color(0xFF7C3AED),
    ema200 = Color(0xFF374151),
    goldPattern = Color(0xFFB45309),
    neutralTag = Color(0xFFCBD5E1),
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
