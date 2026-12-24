package app.openchart.android.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.openchart.android.MainActivity
import app.openchart.android.data.AlertNotifier
import app.openchart.android.data.MarketDiskCache
import app.openchart.android.data.RustBridge
import app.openchart.android.data.WatchlistEntry
import app.openchart.android.data.WatchlistQuote
import app.openchart.android.data.WatchlistStore
import app.openchart.android.ui.chart.Formatters
import java.util.Locale

private val BgCanvas = Color(0xFF0F131A)
private val BgRow = Color(0xFF151A23)
private val Hairline = Color(0xFF262D3B)
private val TextPrimary = Color(0xFFE8ECF2)
private val TextSecondary = Color(0xFF8C96A6)
private val Bull = Color(0xFF089981)
private val Bear = Color(0xFFF23645)

private data class WidgetRowData(
    val entry: WatchlistEntry,
    val quote: WatchlistQuote?,
)

class OpenChartWatchlistWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = WatchlistStore(context)
        val cache = MarketDiskCache(context)
        val allItems = store.loadLists().flatMap { it.items }.distinctBy { it.key }
        val prioritized = (allItems.filter { it.flagged } + allItems.filter { !it.flagged })
            .take(5)
        val quotes = cache.loadQuotes()
        val rows = prioritized.map { WidgetRowData(it, quotes[it.key]) }

        provideContent {
            WidgetContent(context = context, rows = rows)
        }
    }

    companion object {
        suspend fun refreshSafely(context: Context) {
            runCatching {
                OpenChartWatchlistWidget().updateAll(context.applicationContext)
            }
        }
    }
}

@Composable
private fun WidgetContent(
    context: Context,
    rows: List<WidgetRowData>,
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(BgCanvas)
            .cornerRadius(14.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "OpenChart",
                style = TextStyle(
                    color = ColorProvider(TextPrimary),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "↻",
                style = TextStyle(
                    color = ColorProvider(TextSecondary),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = GlanceModifier
                    .clickable(actionRunCallback<WidgetRefreshAction>())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(modifier = GlanceModifier.fillMaxWidth().height(1.dp).background(Hairline))
        Spacer(modifier = GlanceModifier.height(4.dp))

        if (rows.isEmpty()) {
            Text(
                text = "Add tickers in OpenChart",
                style = TextStyle(
                    color = ColorProvider(TextSecondary),
                    fontSize = 11.sp,
                ),
                modifier = GlanceModifier.padding(top = 10.dp),
            )
        } else {
            rows.forEachIndexed { idx, row ->
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(AlertNotifier.EXTRA_SOURCE, row.entry.sourceSlug)
                    putExtra(AlertNotifier.EXTRA_SYMBOL, row.entry.symbol)
                }
                val q = row.quote
                val chg = q?.change ?: 0.0
                val chgCol = if (q == null) TextSecondary else if (chg >= 0.0) Bull else Bear
                val priceStr = q?.let { Formatters.formatPrice(it.price, it.decimals, it.quotedInUnits) } ?: "—"
                val pctStr = q?.changePct?.let { p ->
                    val sign = if (p >= 0.0) "+" else ""
                    String.format(Locale.US, "%s%.2f%%", sign, p)
                } ?: ""

                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(BgRow)
                        .cornerRadius(7.dp)
                        .clickable(actionStartActivity(intent))
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = row.entry.symbol,
                            style = TextStyle(
                                color = ColorProvider(TextPrimary),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = row.entry.sourceName,
                            style = TextStyle(
                                color = ColorProvider(TextSecondary),
                                fontSize = 9.sp,
                            ),
                            maxLines = 1,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = priceStr,
                            style = TextStyle(
                                color = ColorProvider(TextPrimary),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                        if (pctStr.isNotEmpty()) {
                            Text(
                                text = pctStr,
                                style = TextStyle(
                                    color = ColorProvider(chgCol),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (idx < rows.lastIndex) {
                    Spacer(modifier = GlanceModifier.height(4.dp))
                }
            }
        }
    }
}

class WidgetRefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val store = WatchlistStore(context)
        val cache = MarketDiskCache(context)
        val allItems = store.loadLists().flatMap { it.items }.distinctBy { it.key }
        val targets = (allItems.filter { it.flagged } + allItems.filter { !it.flagged }).take(8)
        if (targets.isNotEmpty()) {
            runCatching {
                RustBridge.initEngine()
                RustBridge.fetchWatchlistQuotes(targets).onSuccess { fresh ->
                    cache.saveQuotes(cache.loadQuotes() + fresh)
                }
            }
        }
        OpenChartWatchlistWidget().updateAll(context)
    }
}

class OpenChartWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OpenChartWatchlistWidget()
}

