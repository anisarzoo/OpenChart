package app.openchart.android.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.openchart.android.MainActivity
import app.openchart.android.R
import app.openchart.android.ui.chart.Formatters

object AlertNotifier {
    private const val CHANNEL_ID = "openchart_price_alerts"

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Price Alerts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Notifies when a watched symbol crosses your target price."
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyTriggered(context: Context, alert: PriceAlert) {
        if (!hasPermission(context)) return
        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            alert.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val direction = if (alert.above) "crossed above" else "crossed below"
        val priceText = Formatters.formatPrice(alert.targetPrice)
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle("${alert.symbol} Price Alert")
            .setContentText("${alert.symbol} (${alert.sourceSlug}) $direction $priceText")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(alert.id.hashCode(), notif)
        }
    }
}

