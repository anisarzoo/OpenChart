package app.openchart.android.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.widget.OpenChartWatchlistWidget
import java.util.concurrent.TimeUnit

/**
 * Opt-in background alert checker scheduled via WorkManager (15-min minimum interval).
 * Runs only when the user enables Background Checks inside Profile -> Notifications.
 */
class AlertCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val store = WatchlistStore(applicationContext)
        val prefs = store.loadNotificationPrefs()
        val activePriceAlerts = store.loadPriceAlerts().filter { !it.triggered }
        if (!prefs.backgroundChecksEnabled || (activePriceAlerts.isEmpty() && !prefs.anySignalEnabled)) {
            return Result.success()
        }

        RustBridge.initEngine()
        for (provider in listOf("cmc", "tiingo", "alpaca", "oanda")) {
            val (a, b) = store.loadApiKey(provider)
            if (a.isNotBlank()) RustBridge.setApiKey(provider, a, b)
        }

        val nowMs = System.currentTimeMillis()
        val allItems = store.loadLists().flatMap { it.items }.distinctBy { it.key }
        val newHistory = mutableListOf<AlertHistoryEntry>()

        // 1. Check manual Price Alerts across watched symbols + alert symbols.
        if (activePriceAlerts.isNotEmpty()) {
            val queryItems = (allItems + activePriceAlerts.map {
                WatchlistEntry(it.sourceSlug, it.sourceSlug, it.symbol, it.symbol)
            }).distinctBy { it.key }
            RustBridge.fetchWatchlistQuotes(queryItems).onSuccess { quotes ->
                val diskCache = MarketDiskCache(applicationContext)
                diskCache.saveQuotes(diskCache.loadQuotes() + quotes)
                val (updated, fired) = PriceAlertEvaluator.evaluate(
                    alerts = store.loadPriceAlerts(),
                    pricesByKey = quotes.mapValues { it.value.price },
                    nowMs = nowMs,
                )
                if (fired.isNotEmpty()) {
                    store.savePriceAlerts(updated)
                    val activeTf = store.loadActiveSelection().third
                    fired.forEach { alert ->
                        val dir = if (alert.above) "crossed above" else "crossed below"
                        val entry = AlertHistoryEntry(
                            id = "price_${alert.id}_$nowMs",
                            type = SignalAlertType.PRICE,
                            sourceSlug = alert.sourceSlug,
                            symbol = alert.symbol,
                            timeframe = activeTf,
                            title = "${alert.symbol} Price Alert",
                            message = "${alert.symbol} (${alert.sourceSlug}) $dir ${Formatters.formatPrice(alert.targetPrice)}",
                            price = alert.targetPrice,
                            timestampMs = nowMs,
                        )
                        newHistory.add(entry)
                        AlertNotifier.notifyEvent(applicationContext, entry)
                    }
                }
            }
        }

        // 2. Check closed-bar technical signals (capped at 6 symbols per pass for battery hygiene).
        if (prefs.anySignalEnabled) {
            val candidates = if (prefs.flaggedOnly) allItems.filter { it.flagged } else allItems
            val activeSel = store.loadActiveSelection()
            val tf = activeSel.third
            val indParams = store.loadIndicatorSettings().params
            var dedup = store.loadSignalDedup()

            candidates.take(6).forEach { item ->
                RustBridge.analyzeChart(item.sourceSlug, item.symbol, tf, limit = 180, params = indParams)
                    .onSuccess { analysis ->
                        val res = SignalNotificationEvaluator.evaluate(
                            analysis = analysis,
                            prefs = prefs,
                            isFlagged = item.flagged,
                            dedupState = dedup,
                            nowMs = nowMs,
                        )
                        dedup = res.updatedDedup
                        res.events.forEach { ev ->
                            newHistory.add(ev)
                            AlertNotifier.notifyEvent(applicationContext, ev)
                        }
                    }
            }
            store.saveSignalDedup(dedup)
        }

        if (newHistory.isNotEmpty()) {
            val merged = (newHistory + store.loadAlertHistory()).take(100)
            store.saveAlertHistory(merged)
        }
        OpenChartWatchlistWidget.refreshSafely(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "openchart_alert_check_periodic"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<AlertCheckWorker>(15L, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}

