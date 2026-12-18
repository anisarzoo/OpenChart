package app.degenview.android.ui.theme

import androidx.compose.ui.graphics.Color

// Flat Obsidian DegenView Dark Palette (zero blue accents; color reserved for market state & data)
object DvColors {
    val BgCanvas = Color(0xFF0F131A)
    val BgSurface = Color(0xFF151A23)
    val BgElevated = Color(0xFF1C222D)
    val BgHover = Color(0xFF232A37)
    val Hairline = Color(0xFF262D3B)
    val GridLine = Color(0xFF1C222E)

    val TextPrimary = Color(0xFFE8ECF2)
    val TextSecondary = Color(0xFF8C96A6)
    val TextMuted = Color(0xFF5D6675)

    // State & chart series colors
    val Bull = Color(0xFF089981)
    val BullSoft = Color(0x36089981)
    val BullMid = Color(0x88089981)

    val Bear = Color(0xFFF23645)
    val BearSoft = Color(0x36F23645)
    val BearMid = Color(0x88F23645)

    val PurpleRsi = Color(0xFF9C6ADE)
    val OrangeFast = Color(0xFFF59E0B)
    val Ema20 = Color(0xFFF59E0B)
    val Ema50 = Color(0xFFA78BFA)
    val Ema200 = Color(0xFFE2E8F0)
    val GoldPattern = Color(0xFFEAB308)
    val NeutralTag = Color(0xFF394150)
}
