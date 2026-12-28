package app.openchart.android.data

/** Client-side validator & canonicalizer matching `crates/market-core`'s `Timeframe::parse`. */
object TimeframeParser {
    val PRESET_TIMEFRAMES: Set<String> = linkedSetOf(
        "1s", "5s", "15s", "30s",
        "1m", "5m", "15m", "30m",
        "1h", "2h", "4h", "8h", "12h",
        "1D", "3D", "1W", "1M",
    )

    val CUSTOM_UNITS: List<String> = listOf("s", "m", "h", "D", "W", "M", "Y")

    fun parseCustom(rawCount: String, unit: String): Result<String> {
        val trimmed = rawCount.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a number first"))
        }
        val combined = if (trimmed.any { it.isLetter() }) trimmed else "$trimmed$unit"
        return parse(combined)
    }

    fun parse(text: String): Result<String> {
        val trimmed = text.trim()
        val digitsEnd = trimmed.indexOfFirst { !it.isDigit() }.let { if (it < 0) trimmed.length else it }
        val digits = trimmed.substring(0, digitsEnd)
        val rest = trimmed.substring(digitsEnd).trimStart()
        if (digits.isEmpty() || rest.length > 1) {
            return Result.failure(IllegalArgumentException("Type a number and a unit: 30s, 22m, 3h, 2D, 1W, 3M"))
        }
        val count = digits.toIntOrNull() ?: Int.MAX_VALUE
        if (count == 0) {
            return Result.failure(IllegalArgumentException("A timeframe can't be zero"))
        }
        val unitChar = rest.firstOrNull()
        return when (unitChar) {
            's', 'S' -> checkRange(count, 59, "Seconds", "${count}s")
            null, 'm' -> {
                if (count > 1440) {
                    Result.failure(IllegalArgumentException("Minutes go from 1 to 1440"))
                } else if (count % 60 == 0) {
                    Result.success("${count / 60}h")
                } else {
                    Result.success("${count}m")
                }
            }
            'h', 'H' -> checkRange(count, 24, "Hours", "${count}h")
            'd', 'D' -> checkRange(count, 365, "Days", "${count}D")
            'w', 'W' -> checkRange(count, 52, "Weeks", "${count}W")
            'M' -> {
                if (count > 12) {
                    Result.failure(IllegalArgumentException("Months go from 1 to 12"))
                } else if (count == 12) {
                    Result.success("1Y")
                } else {
                    Result.success("${count}M")
                }
            }
            'y', 'Y' -> if (count == 1) {
                Result.success("1Y")
            } else {
                Result.failure(IllegalArgumentException("Only 1Y is a year; use up to 12M for anything shorter"))
            }
            else -> Result.failure(IllegalArgumentException("Type a number and a unit: 30s, 22m, 3h, 2D, 1W, 3M"))
        }
    }

    fun isSubminute(timeframe: String): Boolean = timeframe.endsWith("s", ignoreCase = true)

    fun pollIntervalMs(timeframe: String): Long = if (isSubminute(timeframe)) 200L else 650L

    private fun checkRange(count: Int, max: Int, plural: String, canonical: String): Result<String> =
        if (count > max) {
            Result.failure(IllegalArgumentException("$plural go from 1 to $max"))
        } else {
            Result.success(canonical)
        }
}

