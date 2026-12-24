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
    const val CHANNEL_PRICE = "openchart_price_alerts"
    const val CHANNEL_SIGNALS = "openchart_trade_signals"
    const val CHANNEL_EVENTS = "openchart_market_events"

    const val EXTRA_SOURCE = "open_source"
    const val EXTRA_SYMBOL = "open_symbol"
    const val EXTRA_TIMEFRAME = "open_timeframe"

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_PRICE) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_PRICE, "Price Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Notifies when a watched symbol crosses your target price."
                },
            )
        }
        if (manager.getNotificationChannel(CHANNEL_SIGNALS) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_SIGNALS, "Buy / Sell Signals", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Optional confirmed bar-close consensus Buy/Sell notifications."
                },
            )
        }
        if (manager.getNotificationChannel(CHANNEL_EVENTS) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_EVENTS, "RSI, Order Blocks & Patterns", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Optional alerts for RSI extremes, OB zone taps, and pattern breakouts."
                },
            )
        }
    }

    fun parseDeepLink(intent: Intent?): ChartOpenTarget? {
        if (intent == null) return null
        val src = intent.getStringExtra(EXTRA_SOURCE)?.takeIf { it.isNotBlank() } ?: return null
        val sym = intent.getStringExtra(EXTRA_SYMBOL)?.takeIf { it.isNotBlank() } ?: return null
        val tf = intent.getStringExtra(EXTRA_TIMEFRAME)?.takeIf { it.isNotBlank() }
        return ChartOpenTarget(sourceSlug = src, symbol = sym, timeframe = tf)
    }

    fun notifyTriggered(context: Context, alert: PriceAlert, timeframe: String? = null) {
        val direction = if (alert.above) "crossed above" else "crossed below"
        val priceText = Formatters.formatPrice(alert.targetPrice)
        val entry = AlertHistoryEntry(
            id = "price_${alert.id}_${System.currentTimeMillis()}",
            type = SignalAlertType.PRICE,
            sourceSlug = alert.sourceSlug,
            symbol = alert.symbol,
            timeframe = timeframe.orEmpty(),
            title = "${alert.symbol} Price Alert",
            message = "${alert.symbol} (${alert.sourceSlug}) $direction $priceText",
            price = alert.targetPrice,
            timestampMs = System.currentTimeMillis(),
        )
        notifyEvent(context, entry)
    }

    fun notifyEvent(context: Context, entry: AlertHistoryEntry) {
        if (!hasPermission(context)) return
        ensureChannels(context)
        val channelId = when (entry.type) {
            SignalAlertType.PRICE -> CHANNEL_PRICE
            SignalAlertType.CONSENSUS_BUY, SignalAlertType.CONSENSUS_SELL -> CHANNEL_SIGNALS
            else -> CHANNEL_EVENTS
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SOURCE, entry.sourceSlug)
            putExtra(EXTRA_SYMBOL, entry.symbol)
            if (entry.timeframe.isNotBlank()) putExtra(EXTRA_TIMEFRAME, entry.timeframe)
        }
        val pi = PendingIntent.getActivity(
            context,
            entry.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(entry.title)
            .setContentText(entry.message)
            .setPriority(if (entry.type == SignalAlertType.PRICE) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(entry.id.hashCode(), notif)
        }
    }
}
