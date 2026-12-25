package app.openchart.android.ui.chart

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.openchart.android.R
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

/**
 * Captures the current screen/chart via PixelCopy (hardware-accelerated Compose safe),
 * adds a clean minimal OpenChart watermark footer, saves PNG to cacheDir, and opens share sheet.
 */
object ChartSnapshotter {
    suspend fun captureAndShare(
        activity: Activity,
        rootView: View,
        symbol: String,
        sourceName: String,
        timeframe: String,
        priceText: String,
        isDark: Boolean,
    ): Result<Unit> = runCatching {
        val w = rootView.width.coerceAtLeast(1)
        val h = rootView.height.coerceAtLeast(1)
        val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val copied = suspendCancellableCoroutine<Boolean> { cont ->
            val window = activity.window
            if (window != null) {
                PixelCopy.request(
                    window,
                    raw,
                    { result -> if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS) },
                    Handler(Looper.getMainLooper()),
                )
            } else {
                cont.resume(false)
            }
        }
        val base = if (copied) {
            raw
        } else {
            val canvas = Canvas(raw)
            rootView.draw(canvas)
            raw
        }

        val footerH = (rootView.resources.displayMetrics.density * 44f).toInt().coerceAtLeast(48)
        val out = Bitmap.createBitmap(w, h + footerH, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(base, 0f, 0f, null)
        base.recycle()

        val bg = if (isDark) Color.parseColor("#151A23") else Color.parseColor("#FFFFFF")
        val fg = if (isDark) Color.parseColor("#E8ECF2") else Color.parseColor("#141923")
        val muted = if (isDark) Color.parseColor("#8C96A6") else Color.parseColor("#4F5969")
        val line = if (isDark) Color.parseColor("#262D3B") else Color.parseColor("#D5DCE6")
        val d = rootView.resources.displayMetrics.density

        val sansBold = runCatching { ResourcesCompat.getFont(activity, R.font.inter_semibold) }.getOrNull()
            ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val monoReg = runCatching { ResourcesCompat.getFont(activity, R.font.jetbrains_mono_regular) }.getOrNull()
            ?: Typeface.MONOSPACE

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = bg
        c.drawRect(0f, h.toFloat(), w.toFloat(), (h + footerH).toFloat(), p)
        p.color = line
        c.drawRect(0f, h.toFloat(), w.toFloat(), h + d, p)

        p.color = fg
        p.textSize = 13f * d
        p.typeface = sansBold
        p.fontFeatureSettings = "tnum"
        c.drawText("OpenChart  ·  $symbol ($timeframe)", 16f * d, h + footerH * 0.62f, p)

        p.color = muted
        p.textSize = 12f * d
        p.typeface = monoReg
        p.fontFeatureSettings = "tnum"
        val rightTxt = "$sourceName  $priceText"
        val tw = p.measureText(rightTxt)
        c.drawText(rightTxt, (w - 16f * d - tw).coerceAtLeast(w * 0.45f), h + footerH * 0.62f, p)

        val dir = File(activity.cacheDir, "snapshots").apply { mkdirs() }
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
        val safeSym = symbol.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val file = File(dir, "openchart_${safeSym}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { stream ->
            out.compress(Bitmap.CompressFormat.PNG, 95, stream)
        }
        out.recycle()

        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "$symbol ($timeframe) · $priceText — OpenChart")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(Intent.createChooser(shareIntent, "Share Chart Snapshot"))
    }
}
