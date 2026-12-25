package app.openchart.android.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.ui.theme.DvColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

// Zero-blue neutral & warm badge palette (all >= 5.9:1 contrast vs white monogram).
private val BADGE_COLORS = listOf(
    Color(0xFF2D6A4F), // forest
    Color(0xFF6B3A8A), // plum
    Color(0xFF8F2D2D), // crimson
    Color(0xFF5A6332), // olive
    Color(0xFF6B4C35), // umber
    Color(0xFF4E4D4B), // warm charcoal
    Color(0xFF8A5A19), // deep ochre
)

private val QUOTE_SUFFIXES = listOf("USDT.P", "USDC.P", "USD.P", "PERP", "USDT", "USDC", "BUSD", "FDUSD", "USD", "EUR", "BTC")

internal object TickerLogoCache {
    private val memory = LruCache<String, ImageBitmap>(120)
    private val misses = ConcurrentHashMap<String, Long>()
    private const val MISS_TTL_MS = 6L * 3600_000L

    fun candidateUrls(sourceSlug: String, symbol: String): List<String> {
        val src = sourceSlug.uppercase()
        val sym = symbol.trim()
        if (sym.isEmpty() || sym.startsWith("^") || src == "CRYPTOCAP" || src == "POLYMARKET" || src == "KALSHI" || src == "OANDA") {
            return emptyList()
        }
        return if (src == "YAHOO" || src == "ALPACA" || src == "TIINGO") {
            val ticker = sym.uppercase().substringBefore(".")
            if (ticker.isBlank() || ticker.length > 8) return emptyList()
            listOf(
                "https://financialmodelingprep.com/image-stock/$ticker.png",
                "https://raw.githubusercontent.com/nvstly/icons/main/ticker_icons/$ticker.png",
            )
        } else {
            val base = extractCryptoBase(sym).lowercase()
            if (base.isBlank() || base.length > 10) return emptyList()
            listOf(
                "https://raw.githubusercontent.com/spothq/cryptocurrency-icons/master/128/color/$base.png",
                "https://assets.coincap.io/assets/icons/${base}@2x.png",
            )
        }
    }

    internal fun extractCryptoBase(symbol: String): String {
        var upper = symbol.trim().uppercase().removePrefix("1000").removePrefix("K")
        if (upper.contains("/")) return upper.substringBefore("/")
        if (upper.contains("-")) return upper.substringBefore("-")
        for (suffix in QUOTE_SUFFIXES) {
            if (upper.endsWith(suffix) && upper.length > suffix.length + 1) {
                upper = upper.removeSuffix(suffix)
                break
            }
        }
        return upper.trimEnd('.', '_', '-')
    }

    fun getMemory(key: String): ImageBitmap? = memory.get(key)

    suspend fun load(context: Context, sourceSlug: String, symbol: String): ImageBitmap? {
        val key = "${sourceSlug.uppercase()}:${symbol.uppercase()}"
        memory.get(key)?.let { return it }
        val missAt = misses[key]
        if (missAt != null && System.currentTimeMillis() - missAt < MISS_TTL_MS) return null
        val urls = candidateUrls(sourceSlug, symbol)
        if (urls.isEmpty()) return null

        return withContext(Dispatchers.IO) {
            val cacheDir = File(context.cacheDir, "logos").apply { mkdirs() }
            val safeName = key.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".png"
            val diskFile = File(cacheDir, safeName)
            if (diskFile.isFile && diskFile.length() > 100L) {
                decodeBitmap(diskFile.readBytes())?.let { img ->
                    memory.put(key, img)
                    return@withContext img
                }
            }
            for (urlStr in urls) {
                val bytes = downloadBytes(urlStr) ?: continue
                val img = decodeBitmap(bytes) ?: continue
                runCatching { diskFile.writeBytes(bytes) }
                memory.put(key, img)
                return@withContext img
            }
            misses[key] = System.currentTimeMillis()
            null
        }
    }

    private fun downloadBytes(urlStr: String): ByteArray? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4_000
            readTimeout = 4_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "OpenChart-Android/1.0")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun decodeBitmap(bytes: ByteArray): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / (sample * 2) >= 128) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inSampleSize = sample
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
    }.getOrNull()
}

@Composable
fun TickerLogo(
    sourceSlug: String,
    symbol: String,
    size: Dp = 34.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val key = "${sourceSlug.uppercase()}:${symbol.uppercase()}"
    var bitmap by remember(key) { mutableStateOf(TickerLogoCache.getMemory(key)) }

    LaunchedEffect(key) {
        if (bitmap == null) {
            bitmap = TickerLogoCache.load(context, sourceSlug, symbol)
        }
    }

    val cleanTicker = remember(symbol) {
        symbol.trimStart('^', '$', '.').ifBlank { symbol }
    }
    val badgeColor = remember(cleanTicker) {
        BADGE_COLORS[abs(cleanTicker.hashCode()) % BADGE_COLORS.size]
    }
    val monogram = remember(cleanTicker) {
        cleanTicker.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (bitmap != null) DvColors.BgElevated else badgeColor)
            .border(
                width = 0.5.dp,
                color = DvColors.Hairline.copy(alpha = if (bitmap != null) 0.9f else 0.35f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = symbol,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape),
            )
        } else {
            Text(
                text = monogram,
                color = Color.White,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

