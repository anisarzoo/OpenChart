package app.degenview.android.ui.chart

import app.degenview.android.data.SymbolMeta
import java.util.Locale
import kotlin.math.abs

object Formatters {
    fun formatPrice(value: Double, meta: SymbolMeta? = null): String =
        formatPrice(value, meta?.decimals, meta?.quotedInUnits == true)

    fun formatPrice(value: Double, decimals: Int?, quotedInUnits: Boolean): String {
        if (!value.isFinite()) return "-"
        if (quotedInUnits) {
            return formatCompactCurrency(value)
        }
        if (decimals != null) {
            return String.format(Locale.US, "%.${decimals.coerceIn(0, 8)}f", value)
        }
        val mag = abs(value)
        val digits = when {
            mag == 0.0 -> 2
            mag >= 1000.0 -> 2
            mag >= 10.0 -> 2
            mag >= 1.0 -> 3
            mag >= 0.05 -> 4
            mag >= 0.001 -> 5
            else -> 7
        }
        return String.format(Locale.US, "%.${digits}f", value)
    }

    fun formatCompactCurrency(value: Double): String {
        val absVal = abs(value)
        return when {
            absVal >= 1e12 -> String.format(Locale.US, "%.2fT", value / 1e12)
            absVal >= 1e9 -> String.format(Locale.US, "%.2fB", value / 1e9)
            absVal >= 1e6 -> String.format(Locale.US, "%.2fM", value / 1e6)
            absVal >= 1e3 -> String.format(Locale.US, "%.1fK", value / 1e3)
            else -> String.format(Locale.US, "%.2f", value)
        }
    }

    fun formatVolume(volume: Double): String {
        if (!volume.isFinite() || volume <= 0.0) return "0"
        return when {
            volume >= 1e9 -> String.format(Locale.US, "%.2fB", volume / 1e9)
            volume >= 1e6 -> String.format(Locale.US, "%.2fM", volume / 1e6)
            volume >= 1e3 -> String.format(Locale.US, "%.1fK", volume / 1e3)
            else -> String.format(Locale.US, "%.0f", volume)
        }
    }

    fun formatCountdown(closeTimeMs: Long, nowMs: Long): String? {
        val remMs = closeTimeMs - nowMs
        if (remMs <= 0L || remMs > 7L * 86_400_000L) return null
        val totalSec = remMs / 1000L
        val days = totalSec / 86_400L
        val hours = (totalSec % 86_400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return when {
            days > 0 -> String.format(Locale.US, "%dd %02dh", days, hours)
            hours > 0 -> String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
            else -> String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatChangePct(open: Double, close: Double): String {
        if (open == 0.0 || !open.isFinite() || !close.isFinite()) return "0.00%"
        val pct = ((close - open) / abs(open)) * 100.0
        val sign = if (pct >= 0.0) "+" else ""
        return String.format(Locale.US, "%s%.2f%%", sign, pct)
    }
}

