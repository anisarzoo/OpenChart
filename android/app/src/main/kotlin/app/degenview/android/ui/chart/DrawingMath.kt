package app.degenview.android.ui.chart

import app.degenview.android.data.Candle

/** Converts between candle timestamps and fractional bar indices for time-anchored drawings. */
object DrawingMath {
    fun timeToBarFloat(timeMs: Long, candles: List<Candle>, timeframeMs: Long): Float {
        if (candles.isEmpty()) return 0f
        val tfMs = timeframeMs.coerceAtLeast(1_000L).toDouble()
        val firstTime = candles.first().openTime
        if (timeMs <= firstTime) {
            return ((timeMs - firstTime) / tfMs).toFloat()
        }
        val lastIdx = candles.lastIndex
        val lastTime = candles[lastIdx].openTime
        if (timeMs >= lastTime) {
            return (lastIdx + (timeMs - lastTime) / tfMs).toFloat()
        }
        var lo = 0
        var hi = lastIdx
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val mt = candles[mid].openTime
            when {
                mt == timeMs -> return mid.toFloat()
                mt < timeMs -> lo = mid + 1
                else -> hi = mid - 1
            }
        }
        val leftIdx = hi.coerceIn(0, lastIdx - 1)
        val rightIdx = leftIdx + 1
        val span = (candles[rightIdx].openTime - candles[leftIdx].openTime).coerceAtLeast(1L).toDouble()
        return (leftIdx + (timeMs - candles[leftIdx].openTime) / span).toFloat()
    }

    fun barFloatToTimeMs(barFloat: Float, candles: List<Candle>, timeframeMs: Long): Long {
        if (candles.isEmpty()) return 0L
        val tfMs = timeframeMs.coerceAtLeast(1_000L)
        if (barFloat <= 0f) {
            return candles.first().openTime + (barFloat * tfMs).toLong()
        }
        val lastIdx = candles.lastIndex
        if (barFloat >= lastIdx) {
            return candles[lastIdx].openTime + ((barFloat - lastIdx) * tfMs).toLong()
        }
        val lo = barFloat.toInt().coerceIn(0, lastIdx - 1)
        val frac = barFloat - lo
        val span = (candles[lo + 1].openTime - candles[lo].openTime).coerceAtLeast(1L)
        return candles[lo].openTime + (frac * span).toLong()
    }
}

