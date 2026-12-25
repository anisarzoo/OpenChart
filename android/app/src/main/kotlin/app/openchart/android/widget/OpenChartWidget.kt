package app.openchart.android.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.openchart.android.MainActivity
import app.openchart.android.R
import app.openchart.android.data.AlertNotifier
import app.openchart.android.data.MarketDiskCache
import app.openchart.android.data.RustBridge
import app.openchart.android.data.WatchlistEntry
import app.openchart.android.data.WatchlistQuote
import app.openchart.android.data.WatchlistStore
import app.openchart.android.ui.chart.Formatters
import java.util.Locale

// Day/Night flat neutral palettes (zero blue accents; color reserved for market direction)
private val WidgetBgCanvas = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF0F131A))
private val WidgetBgRow = ColorProvider(day = Color(0xFFF3F5F8), night = Color(0xFF161C26))
private val WidgetHairline = ColorProvider(day = Color(0xFFD5DCE6), night = Color(0xFF262D3B))
private val WidgetTextPrimary = ColorProvider(day = Color(0xFF141923), night = Color(0xFFE8ECF2))
private val WidgetTextSecondary = ColorProvider(day = Color(0xFF4F5969), night = Color(0xFF98A2B3))
private val WidgetBull = ColorProvider(day = Color(0xFF067A66), night = Color(0xFF089981))
private val WidgetBear = ColorProvider(day = Color(0xFFD32836), night = Color(0xFFF23645))

private val COMPACT_SIZE = DpSize(120.dp, 100.dp)
private val SMALL_WIDE_SIZE = DpSize(220.dp, 110.dp)
private val MEDIUM_SIZE = DpSize(220.dp, 175.dp)
private val LARGE_SIZE = DpSize(220.dp, 240.dp)
private val XLARGE_SIZE = DpSize(220.dp, 310.dp)

private data class WidgetRowData(
    val entry: WatchlistEntry,
    val quote: WatchlistQuote?,
)

class OpenChartWatchlistWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, SMALL_WIDE_SIZE, MEDIUM_SIZE, LARGE_SIZE, XLARGE_SIZE),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = WatchlistStore(context)
        val cache = MarketDiskCache(context)
        val allItems = store.loadLists().flatMap { it.items }.distinctBy { it.key }
        val prioritized = (allItems.filter { it.flagged } + allItems.filter { !it.flagged })
            .take(7)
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
    val size = LocalSize.current
    val isNarrow = size.width < 175.dp
    val isCompactHeight = size.height < 145.dp
    val maxRows = when {
        size.height < 145.dp -> 2
        size.height < 210.dp -> 4
        size.height < 280.dp -> 5
        else -> 7
    }
    val visibleRows = rows.take(maxRows)
    val allQuotesMissing = visibleRows.isNotEmpty() && visibleRows.all { it.quote == null }
    val horizontalPad = if (isNarrow) 9.dp else 12.dp
    val verticalPad = if (isCompactHeight) 6.dp else 8.dp
    val rowSpacing = if (isCompactHeight) 3.dp else 4.dp

    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetBgCanvas)
            .cornerRadius(16.dp)
            .padding(horizontal = horizontalPad, vertical = verticalPad),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(bottom = if (isCompactHeight) 2.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openAppIntent))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "OpenChart",
                    style = TextStyle(
                        color = WidgetTextPrimary,
                        fontSize = if (isNarrow) 11.5.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                if (allQuotesMissing && !isNarrow) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = "Tap refresh",
                        style = TextStyle(
                            color = WidgetTextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = GlanceModifier
                    .size(if (isCompactHeight) 32.dp else 36.dp)
                    .cornerRadius(8.dp)
                    .clickable(actionRunCallback<WidgetRefreshAction>()),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_refresh),
                    contentDescription = "Refresh quotes",
                    colorFilter = ColorFilter.tint(WidgetTextSecondary),
                    modifier = GlanceModifier.size(16.dp),
                )
            }
        }
        Spacer(modifier = GlanceModifier.fillMaxWidth().height(1.dp).background(WidgetHairline))
        Spacer(modifier = GlanceModifier.height(if (isCompactHeight) 4.dp else 6.dp))

        if (visibleRows.isEmpty()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity(openAppIntent))
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (isNarrow) "No tickers" else "Your watchlist is empty",
                    style = TextStyle(
                        color = WidgetTextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = if (isNarrow) "Tap to add" else "Tap to add tickers in OpenChart",
                    style = TextStyle(
                        color = WidgetTextSecondary,
                        fontSize = 10.sp,
                    ),
                    maxLines = 1,
                )
            }
        } else {
            visibleRows.forEachIndexed { idx, row ->
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(AlertNotifier.EXTRA_SOURCE, row.entry.sourceSlug)
                    putExtra(AlertNotifier.EXTRA_SYMBOL, row.entry.symbol)
                }
                val q = row.quote
                val chg = q?.change ?: 0.0
                val chgCol = when {
                    q == null -> WidgetTextSecondary
                    chg >= 0.0 -> WidgetBull
                    else -> WidgetBear
                }
                val priceStr = q?.let { Formatters.formatPrice(it.price, it.decimals, it.quotedInUnits) } ?: "—"
                val pctStr = q?.changePct?.let { p ->
                    val sign = if (p >= 0.0) "+" else ""
                    String.format(Locale.US, "%s%.2f%%", sign, p)
                }.orEmpty()

                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(WidgetBgRow)
                        .cornerRadius(8.dp)
                        .clickable(actionStartActivity(intent))
                        .padding(
                            horizontal = if (isNarrow) 7.dp else 9.dp,
                            vertical = if (isCompactHeight) 4.dp else 6.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = row.entry.symbol,
                            style = TextStyle(
                                color = WidgetTextPrimary,
                                fontSize = if (isNarrow) 11.sp else 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                        if (!isNarrow && !isCompactHeight) {
                            Text(
                                text = row.entry.sourceName,
                                style = TextStyle(
                                    color = WidgetTextSecondary,
                                    fontSize = 9.5.sp,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = priceStr,
                            style = TextStyle(
                                color = WidgetTextPrimary,
                                fontSize = if (isNarrow) 10.5.sp else 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Monospace,
                            ),
                            maxLines = 1,
                        )
                        if (pctStr.isNotEmpty()) {
                            Text(
                                text = pctStr,
                                style = TextStyle(
                                    color = chgCol,
                                    fontSize = if (isNarrow) 9.sp else 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = FontFamily.Monospace,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (idx < visibleRows.lastIndex) {
                    Spacer(modifier = GlanceModifier.height(rowSpacing))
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
        val targets = (allItems.filter { it.flagged } + allItems.filter { !it.flagged }).take(10)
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
