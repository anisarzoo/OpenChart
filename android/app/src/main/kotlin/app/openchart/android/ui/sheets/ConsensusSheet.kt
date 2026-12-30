package app.openchart.android.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.data.ActivePineScript
import app.openchart.android.data.BundledPineScript
import app.openchart.android.data.CustomMaConfig
import app.openchart.android.data.CustomMaType
import app.openchart.android.data.IndicatorParams
import app.openchart.android.data.IndicatorSettings
import app.openchart.android.data.PineRunOutput
import app.openchart.android.data.UserPineScript
import app.openchart.android.ui.components.CloseIcon
import app.openchart.android.ui.components.CompactToggle
import app.openchart.android.ui.components.FlatIconTap
import app.openchart.android.ui.components.FlatPillTap
import app.openchart.android.ui.components.FlatSheet
import app.openchart.android.ui.components.SettingsGearIcon
import app.openchart.android.ui.components.SheetHeader
import app.openchart.android.ui.components.SheetSectionLabel
import app.openchart.android.ui.components.StarIcon
import app.openchart.android.ui.components.flatClickable
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import java.util.UUID
import kotlin.math.roundToInt

private val IndicatorTabularMono = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

// Non-blue palette for user-added custom moving averages
private val CUSTOM_MA_COLORS = listOf(
    0xFFD4A373L,
    0xFFF59E0BL,
    0xFFA78BFAL,
    0xFF089981L,
    0xFFF23645L,
    0xFFA0A8B4L,
    0xFFE8ECF2L,
)

private val CATALOG_CATEGORIES = listOf(
    "ALL" to "All",
    "ACTIVE" to "Active",
    "FAV" to "Favorites",
    "PINE" to "Scripts",
    "TREND" to "Trend",
    "MOMENTUM" to "Momentum",
    "VOLATILITY" to "Volatility",
    "VOLUME" to "Volume",
    "SMART" to "Smart Money",
)

private data class CatalogEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val category: String,
    val isPane: Boolean = false,
    val maType: CustomMaType? = null,
    val gearKey: String? = null,
)

@Composable
fun IndicatorsSheet(
    settings: IndicatorSettings,
    onSettingsChange: (IndicatorSettings) -> Unit,
    onApplyParams: (IndicatorParams) -> Unit = { p -> onSettingsChange(settings.copy(params = p)) },
    onOpenConsensus: () -> Unit,
    onOpenPriceAlert: () -> Unit,
    compareSymbol: String? = null,
    onOpenCompare: () -> Unit = {},
    onClearCompare: () -> Unit = {},
    bundledPineScripts: List<BundledPineScript> = emptyList(),
    userPineScripts: List<UserPineScript> = emptyList(),
    activePineScripts: List<ActivePineScript> = emptyList(),
    pineOutputs: Map<String, PineRunOutput> = emptyMap(),
    onToggleBundledScript: (BundledPineScript) -> Unit = {},
    onToggleUserScript: (UserPineScript) -> Unit = {},
    onOpenNewScript: () -> Unit = {},
    onEditUserScript: (UserPineScript) -> Unit = {},
    onConfigureActiveScript: (ActivePineScript) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var editingSection by remember { mutableStateOf<String?>(null) }
    var editingMaId by remember { mutableStateOf<String?>(null) }
    var draftParams by remember(settings.params) { mutableStateOf(settings.params) }
    val p = settings.params

    val catalog = remember(p) {
        listOf(
            CatalogEntry(
                id = "sma_custom",
                title = "SMA (Simple Moving Average)",
                subtitle = "Add one or more custom lengths",
                keywords = "sma simple moving average ma line overlay trend",
                category = "TREND",
                maType = CustomMaType.SMA,
            ),
            CatalogEntry(
                id = "ema_custom",
                title = "EMA (Exponential Moving Average)",
                subtitle = "Add one or more custom lengths",
                keywords = "ema exponential moving average ma fast slow trend",
                category = "TREND",
                maType = CustomMaType.EMA,
            ),
            CatalogEntry(
                id = "wma_custom",
                title = "WMA (Weighted Moving Average)",
                subtitle = "Add one or more custom lengths",
                keywords = "wma weighted moving average ma trend",
                category = "TREND",
                maType = CustomMaType.WMA,
            ),
            CatalogEntry(
                id = "ema_ribbon",
                title = "EMA ${p.emaFast} / ${p.emaMid} / ${p.emaSlow}",
                subtitle = "Moving average trend ribbon",
                keywords = "ema ribbon 20 50 200 exponential trend",
                category = "TREND",
                gearKey = "ema",
            ),
            CatalogEntry(
                id = "supertrend",
                title = "Supertrend (${p.supertrendPeriod}, ${p.supertrendMult})",
                subtitle = "ATR trailing stop line",
                keywords = "supertrend st atr stop trend",
                category = "TREND",
                gearKey = "st",
            ),
            CatalogEntry(
                id = "ichimoku",
                title = "Ichimoku Cloud (9, 26, 52)",
                subtitle = "Tenkan, Kijun, cloud & Chikou span",
                keywords = "ichimoku cloud tenkan kijun senkou chikou trend",
                category = "TREND",
            ),
            CatalogEntry(
                id = "vwap",
                title = "VWAP (Session)",
                subtitle = "UTC-day anchored volume-weighted price",
                keywords = "vwap session anchored volume weighted average price",
                category = "TREND",
            ),
            CatalogEntry(
                id = "ob",
                title = "Order Blocks (${p.obSwingLength}·${p.obBullLimit}·${p.obBearLimit} ${if (p.obUseBody) "Close" else "Wick"})",
                subtitle = "Volume-pivot supply & demand zones",
                keywords = "ob order block smart money supply demand zones smc",
                category = "SMART",
                gearKey = "ob",
            ),
            CatalogEntry(
                id = "patterns",
                title = "Major Patterns",
                subtitle = "Double Top/Bottom, Triangles, Wedges",
                keywords = "chart patterns double top bottom triangle wedge head shoulders",
                category = "SMART",
            ),
            CatalogEntry(
                id = "consensus",
                title = "16-Indicator Consensus",
                subtitle = "Signals & header status dot",
                keywords = "consensus signals buy sell score verdict",
                category = "SMART",
            ),
            CatalogEntry(
                id = "bb",
                title = "Bollinger Bands (20, 2.0)",
                subtitle = "SMA basis & 2σ volatility envelope",
                keywords = "bb bollinger bands volatility squeeze envelope",
                category = "VOLATILITY",
            ),
            CatalogEntry(
                id = "keltner",
                title = "Keltner Channels (20, 2.0)",
                subtitle = "EMA 20 ± 2×ATR(10) envelope",
                keywords = "kc keltner channels atr envelope volatility",
                category = "VOLATILITY",
            ),
            CatalogEntry(
                id = "donchian",
                title = "Donchian Channels (20)",
                subtitle = "20-bar breakout high/low/mid band",
                keywords = "dc donchian channels breakout turtle volatility",
                category = "VOLATILITY",
            ),
            CatalogEntry(
                id = "atr",
                title = "ATR (14)",
                subtitle = "Average True Range volatility pane",
                keywords = "atr average true range volatility stop",
                category = "VOLATILITY",
                isPane = true,
            ),
            CatalogEntry(
                id = "rsi_multi",
                title = "RSI Multi (${p.rsiLength}·${p.rsiSteps}·${p.rsiOverbought.toInt()}·${p.rsiOversold.toInt()})",
                subtitle = "Multi-period oscillator & OB/OS shading",
                keywords = "rsi relative strength oscillator divergence momentum",
                category = "MOMENTUM",
                isPane = true,
                gearKey = "rsi",
            ),
            CatalogEntry(
                id = "macd",
                title = "MACD (12, 26, 9)",
                subtitle = "Line, signal & histogram pane",
                keywords = "macd moving average convergence divergence momentum histogram",
                category = "MOMENTUM",
                isPane = true,
            ),
            CatalogEntry(
                id = "stoch_rsi",
                title = "Stochastic RSI (14, 14, 3, 3)",
                subtitle = "Fast %K / %D momentum oscillator",
                keywords = "stoch rsi stochastic oscillator k d momentum",
                category = "MOMENTUM",
                isPane = true,
            ),
            CatalogEntry(
                id = "volume",
                title = "Volume",
                subtitle = "Lower bar histogram",
                keywords = "vol volume bars histogram",
                category = "VOLUME",
            ),
            CatalogEntry(
                id = "obv",
                title = "OBV (On-Balance Volume)",
                subtitle = "Cumulative directional volume pane",
                keywords = "obv on balance volume flow accumulation",
                category = "VOLUME",
                isPane = true,
            ),
        )
    }

    fun isEnabled(id: String): Boolean = when (id) {
        "ob" -> settings.showOrderBlocks
        "patterns" -> settings.showPatterns
        "ema_ribbon" -> settings.showEmas
        "supertrend" -> settings.showSupertrend
        "bb" -> settings.showBollinger
        "vwap" -> settings.showVwap
        "ichimoku" -> settings.showIchimoku
        "keltner" -> settings.showKeltner
        "donchian" -> settings.showDonchian
        "volume" -> settings.showVolume
        "rsi_multi" -> settings.showRsiMulti
        "macd" -> settings.showMacd
        "stoch_rsi" -> settings.showStochRsi
        "atr" -> settings.showAtr
        "obv" -> settings.showObv
        "consensus" -> settings.showConsensusSignals
        "sma_custom" -> settings.customMas.any { it.type == CustomMaType.SMA }
        "ema_custom" -> settings.customMas.any { it.type == CustomMaType.EMA }
        "wma_custom" -> settings.customMas.any { it.type == CustomMaType.WMA }
        else -> false
    }

    fun setEnabled(id: String, checked: Boolean) {
        val next = when (id) {
            "ob" -> settings.copy(showOrderBlocks = checked)
            "patterns" -> settings.copy(showPatterns = checked)
            "ema_ribbon" -> settings.copy(showEmas = checked)
            "supertrend" -> settings.copy(showSupertrend = checked)
            "bb" -> settings.copy(showBollinger = checked)
            "vwap" -> settings.copy(showVwap = checked)
            "ichimoku" -> settings.copy(showIchimoku = checked)
            "keltner" -> settings.copy(showKeltner = checked)
            "donchian" -> settings.copy(showDonchian = checked)
            "volume" -> settings.copy(showVolume = checked)
            "rsi_multi" -> settings.copy(showRsiMulti = checked)
            "macd" -> settings.copy(showMacd = checked)
            "stoch_rsi" -> settings.copy(showStochRsi = checked)
            "atr" -> settings.copy(showAtr = checked)
            "obv" -> settings.copy(showObv = checked)
            "consensus" -> settings.copy(showConsensusSignals = checked)
            else -> settings
        }
        onSettingsChange(next)
    }

    fun addCustomMa(type: CustomMaType) {
        val existingPeriods = settings.customMas.filter { it.type == type }.mapTo(HashSet()) { it.period }
        val suggestedPeriods = when (type) {
            CustomMaType.EMA -> listOf(9, 21, 55, 100, 200, 12, 26)
            CustomMaType.SMA -> listOf(20, 50, 100, 200, 10, 30)
            CustomMaType.WMA -> listOf(14, 21, 50, 9, 34)
        }
        val period = suggestedPeriods.firstOrNull { it !in existingPeriods } ?: 30
        val color = CUSTOM_MA_COLORS[settings.customMas.size % CUSTOM_MA_COLORS.size]
        val newMa = CustomMaConfig(
            id = UUID.randomUUID().toString(),
            type = type,
            period = period,
            colorArgb = color,
        )
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onSettingsChange(settings.copy(customMas = settings.customMas + newMa))
        editingMaId = newMa.id
    }

    fun toggleFavorite(id: String) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val cur = settings.favoriteIndicators
        val next = if (id in cur) cur - id else cur + id
        onSettingsChange(settings.copy(favoriteIndicators = next))
    }

    val singleActiveCount = listOf(
        settings.showOrderBlocks,
        settings.showPatterns,
        settings.showEmas,
        settings.showSupertrend,
        settings.showBollinger,
        settings.showVwap,
        settings.showIchimoku,
        settings.showKeltner,
        settings.showDonchian,
        settings.showVolume,
        settings.showRsiMulti,
        settings.showMacd,
        settings.showStochRsi,
        settings.showAtr,
        settings.showObv,
        settings.showConsensusSignals,
    ).count { it }
    val totalActiveCount = singleActiveCount + settings.customMas.size + activePineScripts.size

    val trimmedQ = query.trim().lowercase()
    val filteredEntries = remember(catalog, trimmedQ, selectedCategory, settings) {
        if (selectedCategory == "PINE") return@remember emptyList()
        catalog.filter { entry ->
            val catOk = when (selectedCategory) {
                "ALL" -> true
                "ACTIVE" -> isEnabled(entry.id)
                "FAV" -> entry.id in settings.favoriteIndicators
                else -> entry.category == selectedCategory
            }
            if (!catOk) return@filter false
            if (trimmedQ.isEmpty()) return@filter true
            entry.title.lowercase().contains(trimmedQ) ||
                entry.subtitle.lowercase().contains(trimmedQ) ||
                entry.keywords.contains(trimmedQ)
        }
    }

    val filteredUserScripts = remember(userPineScripts, trimmedQ, selectedCategory, activePineScripts, settings.favoriteIndicators) {
        userPineScripts.filter { s ->
            val fullId = "user:${s.id}"
            val catOk = when (selectedCategory) {
                "ALL", "PINE" -> true
                "ACTIVE" -> activePineScripts.any { it.id == fullId }
                "FAV" -> fullId in settings.favoriteIndicators
                else -> false
            }
            catOk && (trimmedQ.isEmpty() || s.name.lowercase().contains(trimmedQ) || s.source.lowercase().contains(trimmedQ))
        }
    }

    val filteredBundledScripts = remember(bundledPineScripts, trimmedQ, selectedCategory, activePineScripts, settings.favoriteIndicators) {
        bundledPineScripts.filter { s ->
            val fullId = "builtin:${s.id}"
            val catOk = when (selectedCategory) {
                "ALL", "PINE" -> true
                "ACTIVE" -> activePineScripts.any { it.id == fullId }
                "FAV" -> fullId in settings.favoriteIndicators
                else -> s.category == selectedCategory
            }
            catOk && (
                trimmedQ.isEmpty() ||
                    s.name.lowercase().contains(trimmedQ) ||
                    s.summary.lowercase().contains(trimmedQ) ||
                    s.aliases.any { it.lowercase().contains(trimmedQ) }
                )
        }
    }

    val showCustomMaSection = settings.customMas.isNotEmpty() && (
        selectedCategory == "ALL" || selectedCategory == "ACTIVE" || selectedCategory == "TREND" ||
            trimmedQ.contains("ma") || trimmedQ.contains("moving") || trimmedQ.contains("ema") ||
            trimmedQ.contains("sma") || trimmedQ.contains("wma")
        )

    FlatSheet(onDismiss = onDismiss, maxHeightFraction = 0.90f) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
        ) {
            SheetHeader(title = "Indicators", onAction = onDismiss)

            // Instant search box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DvColors.BgElevated)
                    .padding(start = 12.dp, end = if (query.isNotEmpty()) 2.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search EMA, BB, Ichimoku, OBV...",
                            color = DvColors.TextMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        cursorBrush = SolidColor(DvColors.TextPrimary),
                        textStyle = TextStyle(color = DvColors.TextPrimary, fontSize = 13.5.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    FlatIconTap(
                        onClick = { query = "" },
                        size = 40.dp,
                        visualSize = 28.dp,
                    ) {
                        CloseIcon(color = DvColors.TextSecondary, size = 13.dp)
                    }
                }
            }

            // Category filter strip (zero square ripples)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CATALOG_CATEGORIES.forEach { (key, label) ->
                    val selected = selectedCategory == key
                    val displayLabel = when (key) {
                        "ACTIVE" -> "Active ($totalActiveCount)"
                        "FAV" -> if (settings.favoriteIndicators.isNotEmpty()) "Favorites (${settings.favoriteIndicators.size})" else "Favorites"
                        else -> label
                    }
                    FlatPillTap(
                        onClick = { selectedCategory = key },
                        backgroundColor = if (selected) DvColors.BgHover else Color.Transparent,
                        pressedBackgroundColor = if (selected) DvColors.BgHover else DvColors.BgElevated,
                        pillPaddingHorizontal = 10.dp,
                        pillPaddingVertical = 6.dp,
                    ) {
                        Text(
                            text = displayLabel,
                            color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }

            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (showCustomMaSection) {
                    SheetSectionLabel("CUSTOM MOVING AVERAGES (${settings.customMas.size})")
                    settings.customMas.forEachIndexed { idx, ma ->
                        val isExpanded = editingMaId == ma.id
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .flatClickable { editingMaId = if (isExpanded) null else ma.id }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(ma.colorArgb)),
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = ma.label,
                                            color = DvColors.TextPrimary,
                                            style = IndicatorTabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                        )
                                        Text(
                                            text = if (isExpanded) "Tap to collapse" else "Tap to adjust length or color",
                                            color = DvColors.TextMuted,
                                            fontSize = 10.5.sp,
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FlatIconTap(
                                        onClick = { editingMaId = if (isExpanded) null else ma.id },
                                        size = 40.dp,
                                        visualSize = 30.dp,
                                    ) {
                                        SettingsGearIcon(color = DvColors.TextSecondary, size = 15.dp)
                                    }
                                    FlatIconTap(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSettingsChange(settings.copy(customMas = settings.customMas.filterNot { it.id == ma.id }))
                                            if (editingMaId == ma.id) editingMaId = null
                                        },
                                        size = 40.dp,
                                        visualSize = 30.dp,
                                    ) {
                                        CloseIcon(color = DvColors.Bear, size = 13.dp)
                                    }
                                }
                            }
                            if (isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(DvColors.BgElevated)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    IntStepper(
                                        label = "Length",
                                        value = ma.period,
                                        minVal = 2,
                                        maxVal = 500,
                                        onChange = { nextLen ->
                                            val updated = settings.customMas.map { if (it.id == ma.id) it.copy(period = nextLen) else it }
                                            onSettingsChange(settings.copy(customMas = updated))
                                        },
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        listOf(9, 20, 21, 50, 100, 200).forEach { preset ->
                                            val sel = ma.period == preset
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 34.dp)
                                                    .flatClickable {
                                                        val updated = settings.customMas.map { if (it.id == ma.id) it.copy(period = preset) else it }
                                                        onSettingsChange(settings.copy(customMas = updated))
                                                    }
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (sel) DvColors.BgHover else DvColors.BgSurface),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = preset.toString(),
                                                    color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                                    style = IndicatorTabularMono.copy(fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal),
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Color", color = DvColors.TextSecondary, fontSize = 12.sp)
                                        CUSTOM_MA_COLORS.forEach { argb ->
                                            val sel = ma.colorArgb == argb
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .flatClickable {
                                                        val updated = settings.customMas.map { if (it.id == ma.id) it.copy(colorArgb = argb) else it }
                                                        onSettingsChange(settings.copy(customMas = updated))
                                                    }
                                                    .clip(CircleShape)
                                                    .background(Color(argb))
                                                    .then(if (sel) Modifier.border(2.dp, DvColors.TextPrimary, CircleShape) else Modifier),
                                            )
                                        }
                                    }
                                }
                            }
                            if (idx < settings.customMas.lastIndex) {
                                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                            }
                        }
                    }
                    HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
                }

                if (selectedCategory == "PINE" || (trimmedQ.isNotEmpty() && filteredUserScripts.isNotEmpty())) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "PINE SCRIPTS · MY SCRIPTS (${filteredUserScripts.size})",
                            color = DvColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.7.sp,
                        )
                        FlatPillTap(
                            onClick = {
                                onDismiss()
                                onOpenNewScript()
                            },
                            minHeight = 34.dp,
                            backgroundColor = DvColors.BgElevated,
                            pressedBackgroundColor = DvColors.BgHover,
                            pillPaddingHorizontal = 10.dp,
                            pillPaddingVertical = 5.dp,
                        ) {
                            Text(
                                text = "+ New Script",
                                color = DvColors.TextPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (filteredUserScripts.isEmpty() && selectedCategory == "PINE") {
                        Text(
                            text = "Paste or write any Pine v6 script to run it natively on your chart.",
                            color = DvColors.TextSecondary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    } else {
                        filteredUserScripts.forEachIndexed { idx, s ->
                            val fullId = "user:${s.id}"
                            val activeEntry = activePineScripts.firstOrNull { it.id == fullId }
                            val runOut = pineOutputs[fullId]
                            CatalogRow(
                                title = s.name,
                                subtitle = if (runOut != null && !runOut.ok) {
                                    "Compile error · tap edit"
                                } else {
                                    "Custom Pine script"
                                },
                                isPane = !s.overlay,
                                isFavorite = fullId in settings.favoriteIndicators,
                                checked = activeEntry != null,
                                isAddableMa = false,
                                maInstanceCount = 0,
                                onFavoriteClick = { toggleFavorite(fullId) },
                                onGearClick = {
                                    onDismiss()
                                    if (activeEntry != null && runOut?.inputs?.isNotEmpty() == true) {
                                        onConfigureActiveScript(activeEntry)
                                    } else {
                                        onEditUserScript(s)
                                    }
                                },
                                onAddMa = null,
                                onCheckedChange = { onToggleUserScript(s) },
                            )
                            if (idx < filteredUserScripts.lastIndex) {
                                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                            }
                        }
                    }
                    HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
                }

                if (filteredBundledScripts.isNotEmpty() && (selectedCategory == "PINE" || selectedCategory == "FAV" || selectedCategory == "ACTIVE" || trimmedQ.isNotEmpty())) {
                    SheetSectionLabel("BUNDLED PINE LIBRARY (${filteredBundledScripts.size})")
                    filteredBundledScripts.forEachIndexed { idx, s ->
                        val fullId = "builtin:${s.id}"
                        val activeEntry = activePineScripts.firstOrNull { it.id == fullId }
                        CatalogRow(
                            title = s.name,
                            subtitle = s.summary,
                            isPane = !s.overlay,
                            isFavorite = fullId in settings.favoriteIndicators,
                            checked = activeEntry != null,
                            isAddableMa = false,
                            maInstanceCount = 0,
                            onFavoriteClick = { toggleFavorite(fullId) },
                            onGearClick = activeEntry?.let { ae -> { onDismiss(); onConfigureActiveScript(ae) } },
                            onAddMa = null,
                            onCheckedChange = { onToggleBundledScript(s) },
                        )
                        if (idx < filteredBundledScripts.lastIndex) {
                            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                        }
                    }
                    HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
                }

                if (filteredEntries.isEmpty() && filteredUserScripts.isEmpty() && filteredBundledScripts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (selectedCategory == "FAV") "No favorite indicators yet" else "No matching indicators",
                            color = DvColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (selectedCategory == "FAV") "Go to All and tap the ☆ star on any indicator to pin it here." else "Try searching EMA, BB, RSI, MACD, Ichimoku, Aroon, or OBV.",
                            color = DvColors.TextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                if (filteredEntries.isNotEmpty()) {
                    SheetSectionLabel(
                        if (trimmedQ.isNotEmpty()) "BUILT-IN (${filteredEntries.size})" else "LIBRARY (${filteredEntries.size})",
                    )
                    filteredEntries.forEachIndexed { idx, entry ->
                        val isFav = entry.id in settings.favoriteIndicators
                        val checked = isEnabled(entry.id)
                        CatalogRow(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            isPane = entry.isPane,
                            isFavorite = isFav,
                            checked = checked,
                            isAddableMa = entry.maType != null,
                            maInstanceCount = if (entry.maType != null) settings.customMas.count { it.type == entry.maType } else 0,
                            onFavoriteClick = { toggleFavorite(entry.id) },
                            onGearClick = entry.gearKey?.let { gk -> { editingSection = if (editingSection == gk) null else gk } },
                            onAddMa = entry.maType?.let { t -> { addCustomMa(t) } },
                            onCheckedChange = { setEnabled(entry.id, it) },
                        )

                        if (entry.gearKey != null && editingSection == entry.gearKey) {
                            when (entry.gearKey) {
                                "ob" -> ParamEditorPanel(
                                    onApply = { onApplyParams(draftParams); editingSection = null },
                                    onReset = { draftParams = draftParams.copy(obSwingLength = 5, obBullLimit = 3, obBearLimit = 3, obUseBody = false, showMitigatedObs = false) },
                                ) {
                                    IntStepper("Swing Length", draftParams.obSwingLength, 2, 20) { draftParams = draftParams.copy(obSwingLength = it) }
                                    IntStepper("Bullish Limit", draftParams.obBullLimit, 1, 10) { draftParams = draftParams.copy(obBullLimit = it) }
                                    IntStepper("Bearish Limit", draftParams.obBearLimit, 1, 10) { draftParams = draftParams.copy(obBearLimit = it) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .flatClickable { draftParams = draftParams.copy(showMitigatedObs = !draftParams.showMitigatedObs) },
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Show Mitigated (S/R flip)", color = DvColors.TextSecondary, fontSize = 12.sp)
                                        CompactToggle(checked = draftParams.showMitigatedObs) { draftParams = draftParams.copy(showMitigatedObs = it) }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(DvColors.BgSurface)
                                            .padding(3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        listOf(false to "Wick", true to "Close").forEach { (useBody, lbl) ->
                                            val sel = draftParams.obUseBody == useBody
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 38.dp)
                                                    .flatClickable { draftParams = draftParams.copy(obUseBody = useBody) }
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (sel) DvColors.BgHover else Color.Transparent),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = lbl,
                                                    color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                                )
                                            }
                                        }
                                    }
                                }
                                "ema" -> ParamEditorPanel(
                                    onApply = { onApplyParams(draftParams); editingSection = null },
                                    onReset = { draftParams = draftParams.copy(emaFast = 20, emaMid = 50, emaSlow = 200) },
                                ) {
                                    IntStepper("Fast", draftParams.emaFast, 2, 100) { draftParams = draftParams.copy(emaFast = it) }
                                    IntStepper("Mid", draftParams.emaMid, 5, 200) { draftParams = draftParams.copy(emaMid = it) }
                                    IntStepper("Slow", draftParams.emaSlow, 20, 400) { draftParams = draftParams.copy(emaSlow = it) }
                                }
                                "st" -> ParamEditorPanel(
                                    onApply = { onApplyParams(draftParams); editingSection = null },
                                    onReset = { draftParams = draftParams.copy(supertrendPeriod = 10, supertrendMult = 3.0) },
                                ) {
                                    IntStepper("ATR Period", draftParams.supertrendPeriod, 2, 50) { draftParams = draftParams.copy(supertrendPeriod = it) }
                                    DoubleStepper("Multiplier", draftParams.supertrendMult, 0.5, 10.0, 0.5) { draftParams = draftParams.copy(supertrendMult = it) }
                                }
                                "rsi" -> ParamEditorPanel(
                                    onApply = { onApplyParams(draftParams); editingSection = null },
                                    onReset = { draftParams = draftParams.copy(rsiLength = 21, rsiSteps = 7, rsiOverbought = 80.0, rsiOversold = 20.0) },
                                ) {
                                    IntStepper("Length", draftParams.rsiLength, 2, 100) { draftParams = draftParams.copy(rsiLength = it) }
                                    IntStepper("Steps", draftParams.rsiSteps, 2, 20) { draftParams = draftParams.copy(rsiSteps = it) }
                                    IntStepper("Overbought", draftParams.rsiOverbought.toInt(), 55, 95) { draftParams = draftParams.copy(rsiOverbought = it.toDouble()) }
                                    IntStepper("Oversold", draftParams.rsiOversold.toInt(), 5, 45) { draftParams = draftParams.copy(rsiOversold = it.toDouble()) }
                                }
                            }
                        }

                        if (entry.id == "consensus" && settings.showConsensusSignals) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DvColors.BgElevated)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                listOf("balanced" to "Balanced", "trend" to "Trend", "reversal" to "Reversal").forEach { (key, lbl) ->
                                    val sel = p.consensusMode.equals(key, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp)
                                            .flatClickable {
                                                if (!sel) onApplyParams(p.copy(consensusMode = key))
                                            }
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (sel) DvColors.BgSurface else Color.Transparent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = lbl,
                                            color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .flatClickable {
                                        onDismiss()
                                        onOpenConsensus()
                                    },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Open consensus breakdown", color = DvColors.TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                                Text("View →", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        if (idx < filteredEntries.lastIndex) {
                            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                        }
                    }
                }

                SheetSectionLabel("QUICK ACTIONS")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .flatClickable {
                                if (compareSymbol != null) {
                                    onClearCompare()
                                } else {
                                    onDismiss()
                                    onOpenCompare()
                                }
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (compareSymbol != null) "vs $compareSymbol" else "Compare",
                            color = DvColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (compareSymbol != null) "Clear" else "+ Add",
                            color = if (compareSymbol != null) DvColors.Bear else DvColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .flatClickable {
                                onDismiss()
                                onOpenPriceAlert()
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "Price Alert", color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(text = "+ Add", color = DvColors.OrangeFast, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun CatalogRow(
    title: String,
    subtitle: String,
    isPane: Boolean,
    isFavorite: Boolean,
    checked: Boolean,
    isAddableMa: Boolean,
    maInstanceCount: Int,
    onFavoriteClick: () -> Unit,
    onGearClick: (() -> Unit)?,
    onAddMa: (() -> Unit)?,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .flatClickable(pressedScale = 0.99f, pressedAlpha = 0.88f) {
                if (isAddableMa && onAddMa != null) onAddMa() else onCheckedChange(!checked)
            }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlatIconTap(
            onClick = onFavoriteClick,
            size = 38.dp,
            visualSize = 30.dp,
        ) {
            StarIcon(
                filled = isFavorite,
                color = if (isFavorite) DvColors.OrangeFast else DvColors.TextMuted,
                size = 15.dp,
                contentDescription = if (isFavorite) "Remove favorite" else "Favorite indicator",
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    color = DvColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isPane) {
                    Text(
                        text = "PANE",
                        color = DvColors.TextMuted,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            Text(
                text = subtitle,
                color = DvColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (onGearClick != null) {
                FlatIconTap(
                    onClick = onGearClick,
                    size = 40.dp,
                    visualSize = 30.dp,
                ) {
                    SettingsGearIcon(color = DvColors.TextSecondary, size = 15.dp)
                }
            }
            if (isAddableMa && onAddMa != null) {
                FlatPillTap(
                    onClick = onAddMa,
                    backgroundColor = DvColors.BgElevated,
                    pressedBackgroundColor = DvColors.BgHover,
                    pillPaddingHorizontal = 10.dp,
                    pillPaddingVertical = 6.dp,
                ) {
                    Text(
                        text = if (maInstanceCount > 0) "+ Add ($maInstanceCount)" else "+ Add",
                        color = DvColors.TextPrimary,
                        style = IndicatorTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    )
                }
            } else {
                CompactToggle(checked = checked, onCheckedChange = onCheckedChange)
            }
        }
    }
}

@Composable
private fun ParamEditorPanel(
    onApply: () -> Unit,
    onReset: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DvColors.BgElevated)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        content()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .flatClickable(onClick = onReset)
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "Reset", color = DvColors.TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .flatClickable(onClick = onApply)
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.TextPrimary),
                contentAlignment = Alignment.Center,
            ) {
                Text("Apply", color = DvColors.BgCanvas, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun IntStepper(label: String, value: Int, minVal: Int, maxVal: Int, onChange: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = DvColors.TextSecondary, fontSize = 12.5.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 40.dp)
                    .flatClickable(enabled = value > minVal) { onChange(value - 1) }
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "−", color = if (value > minVal) DvColors.TextPrimary else DvColors.TextMuted, fontSize = 16.sp)
            }
            Text(
                text = value.toString(),
                color = DvColors.TextPrimary,
                style = IndicatorTabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.sizeIn(minWidth = 34.dp),
                textAlign = TextAlign.Center,
            )
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 40.dp)
                    .flatClickable(enabled = value < maxVal) { onChange(value + 1) }
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "+", color = if (value < maxVal) DvColors.TextPrimary else DvColors.TextMuted, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun DoubleStepper(label: String, value: Double, minVal: Double, maxVal: Double, step: Double, onChange: (Double) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, color = DvColors.TextSecondary, fontSize = 12.5.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 40.dp)
                    .flatClickable(enabled = value > minVal + 1e-6) {
                        val next = ((value - step) * 10.0).roundToInt() / 10.0
                        if (next >= minVal) onChange(next)
                    }
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "−", color = if (value > minVal + 1e-6) DvColors.TextPrimary else DvColors.TextMuted, fontSize = 16.sp)
            }
            Text(
                text = String.format(java.util.Locale.US, "%.1f", value),
                color = DvColors.TextPrimary,
                style = IndicatorTabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.sizeIn(minWidth = 34.dp),
                textAlign = TextAlign.Center,
            )
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 44.dp, minHeight = 40.dp)
                    .flatClickable(enabled = value < maxVal - 1e-6) {
                        val next = ((value + step) * 10.0).roundToInt() / 10.0
                        if (next <= maxVal) onChange(next)
                    }
                    .clip(RoundedCornerShape(7.dp))
                    .background(DvColors.BgSurface),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "+", color = if (value < maxVal - 1e-6) DvColors.TextPrimary else DvColors.TextMuted, fontSize = 16.sp)
            }
        }
    }
}
