package app.openchart.android.ui.sheets

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import app.openchart.android.data.ChartDrawing
import app.openchart.android.data.DEFAULT_FIB_LEVELS
import app.openchart.android.data.DrawCategory
import app.openchart.android.data.DrawToolType
import app.openchart.android.data.DrawingPreferences
import app.openchart.android.data.EXTENDED_FIB_LEVELS
import app.openchart.android.data.LinePattern
import app.openchart.android.data.MagnetMode
import app.openchart.android.data.SymbolMeta
import app.openchart.android.data.TimeframeParser
import app.openchart.android.data.WatchlistEntry
import app.openchart.android.data.WatchlistList
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.EyeToggleIcon
import app.openchart.android.ui.components.FlatSheet
import app.openchart.android.ui.components.LayersObjectTreeIcon
import app.openchart.android.ui.components.LockIcon
import app.openchart.android.ui.components.MagnetIcon
import app.openchart.android.ui.components.SheetHeader
import app.openchart.android.ui.components.SheetSectionLabel
import app.openchart.android.ui.components.ToolGlyph
import app.openchart.android.ui.components.TrashIcon
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono

private val ToolTabularMono = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

val DRAW_COLOR_PALETTE = listOf(
    0xFFE8ECF2L,
    0xFF089981L,
    0xFFF23645L,
    0xFFF59E0BL,
    0xFF9C6ADEL,
    0xFFD4A373L,
)

private val TIMEFRAME_GROUPS = listOf(
    "Seconds" to listOf("1s", "5s", "15s", "30s"),
    "Minutes" to listOf("1m", "5m", "15m", "30m"),
    "Hours" to listOf("1h", "2h", "4h", "8h", "12h"),
    "Days & Up" to listOf("1D", "3D", "1W", "1M"),
)

private val CUSTOM_UNIT_OPTIONS = listOf(
    "s" to "Seconds",
    "m" to "Minutes",
    "h" to "Hours",
    "D" to "Days",
    "W" to "Weeks",
    "M" to "Months",
    "Y" to "Years",
)

@Composable
fun TimeframePickerSheet(
    currentTimeframe: String,
    customTimeframes: List<String> = emptyList(),
    supportsSeconds: Boolean = true,
    onSelect: (String) -> Unit,
    onAddCustom: (String) -> Unit = {},
    onRemoveCustom: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val visibleGroups = remember(supportsSeconds) {
        if (supportsSeconds) TIMEFRAME_GROUPS else TIMEFRAME_GROUPS.filterNot { it.first == "Seconds" }
    }

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 22.dp),
        ) {
            SheetHeader(title = "Timeframe", onAction = onDismiss)
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                visibleGroups.forEach { (groupName, choices) ->
                    SheetSectionLabel(groupName.uppercase())
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        choices.forEach { tf ->
                            // Exact case match so "1m" (minute) never highlights "1M" (month).
                            val selected = currentTimeframe == tf
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) DvColors.TextPrimary else DvColors.BgElevated)
                                    .clickable {
                                        onSelect(tf)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tf,
                                    color = if (selected) DvColors.BgCanvas else DvColors.TextPrimary,
                                    style = ToolTabularMono.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                )
                            }
                        }
                    }
                }

                if (customTimeframes.isNotEmpty()) {
                    SheetSectionLabel("CUSTOM")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        customTimeframes.forEach { tf ->
                            val selected = currentTimeframe == tf
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) DvColors.TextPrimary else DvColors.BgElevated)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) Color.Transparent else DvColors.Hairline,
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .clickable {
                                        onSelect(tf)
                                        onDismiss()
                                    }
                                    .padding(start = 12.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = tf,
                                    color = if (selected) DvColors.BgCanvas else DvColors.TextPrimary,
                                    style = ToolTabularMono.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onRemoveCustom(tf) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "×",
                                        color = if (selected) DvColors.BgCanvas.copy(alpha = 0.7f) else DvColors.TextMuted,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DvColors.TextPrimary)
                        .clickable { showAddDialog = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Add custom interval",
                        color = DvColors.BgCanvas,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddCustomIntervalDialog(
            supportsSeconds = supportsSeconds,
            onAdd = { canonical ->
                showAddDialog = false
                onAddCustom(canonical)
                onSelect(canonical)
                onDismiss()
            },
            onDismiss = { showAddDialog = false },
        )
    }
}

@Composable
private fun AddCustomIntervalDialog(
    supportsSeconds: Boolean = true,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var countText by remember { mutableStateOf("1") }
    var unitCode by remember { mutableStateOf("m") }
    var unitMenuOpen by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val focusRequester = remember { FocusRequester() }
    val unitOptions = remember(supportsSeconds) {
        if (supportsSeconds) CUSTOM_UNIT_OPTIONS else CUSTOM_UNIT_OPTIONS.filterNot { it.first == "s" }
    }
    val unitLabel = unitOptions.firstOrNull { it.first == unitCode }?.second ?: "Minutes"

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    fun submit() {
        TimeframeParser.parseCustom(countText, unitCode)
            .onSuccess { canonical ->
                errorText = null
                onAdd(canonical)
            }
            .onFailure { err ->
                errorText = err.message ?: "Invalid interval"
            }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(DvColors.BgElevated)
                .border(1.dp, DvColors.Hairline, RoundedCornerShape(14.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Add custom interval",
                color = DvColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgSurface)
                        .border(
                            width = 1.dp,
                            color = if (errorText != null) DvColors.Bear else DvColors.Hairline,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = countText,
                        onValueChange = { next ->
                            if (next.length <= 4 && next.all { it.isDigit() }) {
                                countText = next
                                if (errorText != null) errorText = null
                            }
                        },
                        singleLine = true,
                        textStyle = ToolTabularMono.copy(
                            color = DvColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(DvColors.TextPrimary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgSurface)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                            .clickable { unitMenuOpen = true }
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = unitLabel,
                            color = DvColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        Text(
                            text = "⌄",
                            color = DvColors.TextSecondary,
                            fontSize = 14.sp,
                        )
                    }
                    DropdownMenu(
                        expanded = unitMenuOpen,
                        onDismissRequest = { unitMenuOpen = false },
                        containerColor = DvColors.BgSurface,
                    ) {
                        unitOptions.forEach { (code, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        color = if (code == unitCode) DvColors.TextPrimary else DvColors.TextSecondary,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (code == unitCode) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    unitCode = code
                                    errorText = null
                                    unitMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText ?: "",
                    color = DvColors.Bear,
                    fontSize = 12.sp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            countText = "1"
                            unitCode = "m"
                            errorText = null
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Reset",
                        color = DvColors.TextMuted,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Cancel",
                            color = DvColors.TextSecondary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.TextPrimary)
                            .clickable(onClick = ::submit)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Add",
                            color = DvColors.BgCanvas,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DrawingToolsSheet(
    activeTool: DrawToolType,
    activeColorArgb: Long,
    drawingPrefs: DrawingPreferences,
    drawingCount: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelectTool: (DrawToolType) -> Unit,
    onSelectColor: (Long) -> Unit,
    onToggleFavorite: (DrawToolType) -> Unit,
    onCycleMagnet: () -> Unit,
    onToggleKeepDrawing: () -> Unit,
    onToggleHideAll: () -> Unit,
    onToggleLockAll: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onOpenObjectTree: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf("Favorites") }
    val tabs = listOf("Favorites", "Tools") + DrawCategory.entries.map { it.label }

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Drawings",
                    color = DvColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable {
                                onSelectTool(DrawToolType.NONE)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Cursor",
                            color = if (activeTool == DrawToolType.NONE) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (activeTool == DrawToolType.NONE) DvColors.BgHover else DvColors.BgElevated)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Done",
                            color = DvColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Search box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(DvColors.BgElevated)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
            ) {
                if (searchQuery.isEmpty()) {
                    Text("Search drawing tools (trend, fib, long, ray)...", color = DvColors.TextMuted, fontSize = 12.5.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    cursorBrush = SolidColor(DvColors.TextPrimary),
                    textStyle = TextStyle(color = DvColors.TextPrimary, fontSize = 13.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Category pills
            if (searchQuery.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabs.forEach { tab ->
                        val selected = tab == selectedTab
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clickable { selectedTab = tab },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab,
                                color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) DvColors.BgHover else Color.Transparent)
                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Scrollable grid content
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val allTools = DrawToolType.entries.filter { it.category != null }
                if (searchQuery.isNotBlank()) {
                    val matches = allTools.filter { it.label.contains(searchQuery.trim(), ignoreCase = true) }
                    ToolTileGrid(
                        tools = matches,
                        activeTool = activeTool,
                        activeColorArgb = activeColorArgb,
                        favorites = drawingPrefs.favorites,
                        onSelectTool = {
                            onSelectTool(it)
                            onDismiss()
                        },
                        onToggleFavorite = onToggleFavorite,
                    )
                } else if (selectedTab == "Tools") {
                    ToolsUtilityGrid(
                        activeTool = activeTool,
                        drawingPrefs = drawingPrefs,
                        drawingCount = drawingCount,
                        onSelectMeasure = {
                            onSelectTool(DrawToolType.MEASURE)
                            onDismiss()
                        },
                        onSelectEraser = {
                            onSelectTool(DrawToolType.ERASER)
                            onDismiss()
                        },
                        onToggleKeep = onToggleKeepDrawing,
                        onToggleHide = onToggleHideAll,
                        onToggleLock = onToggleLockAll,
                        onCycleMagnet = onCycleMagnet,
                        onZoomIn = {
                            onZoomIn()
                            onDismiss()
                        },
                        onZoomOut = {
                            onZoomOut()
                            onDismiss()
                        },
                        onOpenObjectTree = {
                            onDismiss()
                            onOpenObjectTree()
                        },
                        onClearAll = {
                            onClearAll()
                            onDismiss()
                        },
                    )
                } else if (selectedTab == "Favorites") {
                    val favTools = drawingPrefs.favorites
                    if (favTools.isEmpty()) {
                        Text(
                            text = "No favorite tools yet. Tap ★ in Trend, Fib, Forecast, or Shapes.",
                            color = DvColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    } else {
                        DrawCategory.entries.forEach { cat ->
                            val inCat = favTools.filter { it.category == cat }
                            if (inCat.isNotEmpty()) {
                                Text(
                                    text = cat.label.uppercase(),
                                    color = DvColors.TextMuted,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                ToolTileGrid(
                                    tools = inCat,
                                    activeTool = activeTool,
                                    activeColorArgb = activeColorArgb,
                                    favorites = favTools,
                                    onSelectTool = {
                                        onSelectTool(it)
                                        onDismiss()
                                    },
                                    onToggleFavorite = onToggleFavorite,
                                )
                            }
                        }
                    }
                } else {
                    val cat = DrawCategory.entries.first { it.label == selectedTab }
                    val catTools = allTools.filter { it.category == cat }
                    ToolTileGrid(
                        tools = catTools,
                        activeTool = activeTool,
                        activeColorArgb = activeColorArgb,
                        favorites = drawingPrefs.favorites,
                        onSelectTool = {
                            onSelectTool(it)
                            onDismiss()
                        },
                        onToggleFavorite = onToggleFavorite,
                    )
                }
            }

            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            // Bottom Stroke Color + Undo / Redo row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DRAW_COLOR_PALETTE.forEach { argb ->
                        val selected = argb == activeColorArgb
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .clickable { onSelectColor(argb) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 26.dp else 20.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) DvColors.TextPrimary else Color.Transparent)
                                    .padding(if (selected) 2.5.dp else 0.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb)),
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionButton("Undo", enabled = canUndo, onClick = onUndo)
                    ActionButton("Redo", enabled = canRedo, onClick = onRedo)
                }
            }
        }
    }
}

@Composable
private fun ToolTileGrid(
    tools: List<DrawToolType>,
    activeTool: DrawToolType,
    activeColorArgb: Long,
    favorites: List<DrawToolType>,
    onSelectTool: (DrawToolType) -> Unit,
    onToggleFavorite: (DrawToolType) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tools.chunked(3).forEach { rowTools ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowTools.forEach { tool ->
                    val selected = tool == activeTool
                    val isFav = tool in favorites
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 66.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) DvColors.BgHover else DvColors.BgElevated)
                            .clickable { onSelectTool(tool) },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ToolGlyph(
                                tool = tool,
                                color = if (selected) Color(activeColorArgb) else DvColors.TextPrimary,
                                size = 20.dp,
                            )
                            Text(
                                text = tool.label,
                                color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(34.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onToggleFavorite(tool) },
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            Text(
                                text = if (isFav) "★" else "☆",
                                color = if (isFav) DvColors.GoldPattern else DvColors.TextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 5.dp, end = 6.dp),
                            )
                        }
                    }
                }
                repeat(3 - rowTools.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ToolsUtilityGrid(
    activeTool: DrawToolType,
    drawingPrefs: DrawingPreferences,
    drawingCount: Int,
    onSelectMeasure: () -> Unit,
    onSelectEraser: () -> Unit,
    onToggleKeep: () -> Unit,
    onToggleHide: () -> Unit,
    onToggleLock: () -> Unit,
    onCycleMagnet: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onOpenObjectTree: () -> Unit,
    onClearAll: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UtilityTile(
                label = "Measure",
                selected = activeTool == DrawToolType.MEASURE,
                modifier = Modifier.weight(1f),
                onClick = onSelectMeasure,
            ) { ToolGlyph(DrawToolType.MEASURE, DvColors.TextPrimary, 19.dp) }
            UtilityTile(
                label = "Eraser",
                selected = activeTool == DrawToolType.ERASER,
                modifier = Modifier.weight(1f),
                onClick = onSelectEraser,
            ) { ToolGlyph(DrawToolType.ERASER, DvColors.TextPrimary, 19.dp) }
            UtilityTile(
                label = if (drawingPrefs.keepDrawing) "Keep: ON" else "Keep Draw",
                selected = drawingPrefs.keepDrawing,
                modifier = Modifier.weight(1f),
                onClick = onToggleKeep,
            ) { ToolGlyph(DrawToolType.TREND_LINE, if (drawingPrefs.keepDrawing) DvColors.Bull else DvColors.TextPrimary, 19.dp) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UtilityTile(
                label = drawingPrefs.magnetMode.label,
                selected = drawingPrefs.magnetMode != MagnetMode.OFF,
                modifier = Modifier.weight(1f),
                onClick = onCycleMagnet,
            ) { MagnetIcon(drawingPrefs.magnetMode, if (drawingPrefs.magnetMode != MagnetMode.OFF) DvColors.GoldPattern else DvColors.TextPrimary, 19.dp) }
            UtilityTile(
                label = if (drawingPrefs.hideAllDrawings) "Hidden" else "Hide All",
                selected = drawingPrefs.hideAllDrawings,
                modifier = Modifier.weight(1f),
                onClick = onToggleHide,
            ) { EyeToggleIcon(drawingPrefs.hideAllDrawings, if (drawingPrefs.hideAllDrawings) DvColors.Bear else DvColors.TextPrimary, 19.dp) }
            UtilityTile(
                label = if (drawingPrefs.lockAllDrawings) "Locked All" else "Lock All",
                selected = drawingPrefs.lockAllDrawings,
                modifier = Modifier.weight(1f),
                onClick = onToggleLock,
            ) { LockIcon(drawingPrefs.lockAllDrawings, if (drawingPrefs.lockAllDrawings) DvColors.GoldPattern else DvColors.TextPrimary, 19.dp) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UtilityTile(
                label = "Objects ($drawingCount)",
                selected = false,
                modifier = Modifier.weight(1f),
                onClick = onOpenObjectTree,
            ) { LayersObjectTreeIcon(DvColors.TextPrimary, 19.dp) }
            UtilityTile(
                label = "Zoom In",
                selected = false,
                modifier = Modifier.weight(1f),
                onClick = onZoomIn,
            ) {
                Box(modifier = Modifier.size(19.dp), contentAlignment = Alignment.Center) {
                    Text("+", color = DvColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
            }
            UtilityTile(
                label = "Clear ($drawingCount)",
                selected = false,
                destructive = true,
                modifier = Modifier.weight(1f),
                onClick = onClearAll,
            ) { TrashIcon(DvColors.Bear, 19.dp) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UtilityTile(
                label = "Zoom Out",
                selected = false,
                modifier = Modifier.weight(1f),
                onClick = onZoomOut,
            ) {
                Box(modifier = Modifier.size(19.dp), contentAlignment = Alignment.Center) {
                    Text("−", color = DvColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun UtilityTile(
    label: String,
    selected: Boolean,
    destructive: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) DvColors.BgHover else DvColors.BgElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon()
        Text(
            text = label,
            color = when {
                destructive -> DvColors.Bear
                selected -> DvColors.TextPrimary
                else -> DvColors.TextSecondary
            },
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ObjectTreeSheet(
    drawings: List<ChartDrawing>,
    selectedId: String?,
    meta: SymbolMeta?,
    onSelect: (String) -> Unit,
    onToggleVisibility: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Object Tree (${drawings.size})",
                    color = DvColors.TextPrimary,
                    style = TextStyle(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (drawings.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .clickable {
                                    onClearAll()
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Clear All",
                                color = DvColors.Bear,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Done",
                            color = DvColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            if (drawings.isEmpty()) {
                Text("No drawings on this chart.", color = DvColors.TextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 16.dp))
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    drawings.reversed().forEach { d ->
                        val isSel = d.id == selectedId
                        val detail = when {
                            d.labelText.isNotBlank() -> d.labelText
                            meta != null && d.points.isNotEmpty() -> Formatters.formatPrice(d.points.first().price, meta)
                            else -> "${d.points.size} anchors"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSel) DvColors.BgHover else DvColors.BgElevated)
                                .clickable {
                                    onSelect(d.id)
                                    onDismiss()
                                }
                                .padding(start = 11.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                ToolGlyph(d.tool, Color(d.colorArgb), 18.dp)
                                Column {
                                    Text(d.tool.label, color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = detail,
                                        color = DvColors.TextSecondary,
                                        style = ToolTabularMono.copy(fontSize = 11.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable { onToggleVisibility(d.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EyeToggleIcon(!d.visible, if (d.visible) DvColors.TextSecondary else DvColors.TextMuted, 17.dp)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable { onToggleLock(d.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LockIcon(d.locked, if (d.locked) DvColors.GoldPattern else DvColors.TextSecondary, 17.dp)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .clickable { onDelete(d.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TrashIcon(DvColors.Bear, 17.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DrawingPropertiesSheet(
    drawing: ChartDrawing,
    onUpdate: (ChartDrawing) -> Unit,
    onClone: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var textBuf by remember(drawing.id) { mutableStateOf(drawing.labelText) }

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetHeader(title = "${drawing.tool.label} Settings", onAction = onDismiss)
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {

            // Colors
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Color", color = DvColors.TextSecondary, fontSize = 12.5.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DRAW_COLOR_PALETTE.forEach { argb ->
                        val sel = drawing.colorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .clickable { onUpdate(drawing.copy(colorArgb = argb)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (sel) 28.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(if (sel) DvColors.TextPrimary else Color.Transparent)
                                    .padding(if (sel) 2.5.dp else 0.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb)),
                                )
                            }
                        }
                    }
                }
            }

            // Width
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Thickness", color = DvColors.TextSecondary, fontSize = 12.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1f, 2f, 3f, 4f).forEach { w ->
                        val sel = drawing.lineWidthDp == w
                        Box(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) DvColors.BgHover else DvColors.BgElevated)
                                .clickable { onUpdate(drawing.copy(lineWidthDp = w)) }
                                .padding(horizontal = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${w.toInt()}px",
                                color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                style = ToolTabularMono.copy(fontSize = 12.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal),
                            )
                        }
                    }
                }
            }

            // Pattern
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Line Style", color = DvColors.TextSecondary, fontSize = 12.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinePattern.entries.forEach { pat ->
                        val sel = drawing.linePattern == pat
                        Box(
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) DvColors.BgHover else DvColors.BgElevated)
                                .clickable { onUpdate(drawing.copy(linePattern = pat)) }
                                .padding(horizontal = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = pat.label,
                                color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            // Label / Note input
            if (drawing.tool.supportsText) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Text Label", color = DvColors.TextSecondary, fontSize = 12.sp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        if (textBuf.isEmpty()) Text("Optional label on drawing...", color = DvColors.TextMuted, fontSize = 12.5.sp)
                        BasicTextField(
                            value = textBuf,
                            onValueChange = {
                                textBuf = it
                                onUpdate(drawing.copy(labelText = it))
                            },
                            singleLine = true,
                            cursorBrush = SolidColor(DvColors.TextPrimary),
                            textStyle = TextStyle(color = DvColors.TextPrimary, fontSize = 13.sp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Extend left/right
            if (drawing.tool.supportsExtend) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleChip(
                        text = "Extend Left",
                        active = drawing.extendLeft,
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdate(drawing.copy(extendLeft = !drawing.extendLeft)) },
                    )
                    ToggleChip(
                        text = "Extend Right",
                        active = drawing.extendRight,
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdate(drawing.copy(extendRight = !drawing.extendRight)) },
                    )
                }
            }

            // Background fill / Extended Fib levels
            if (drawing.tool.supportsFill) {
                ToggleChip(
                    text = if (drawing.showFill) "Background Fill: ON" else "Background Fill: OFF",
                    active = drawing.showFill,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onUpdate(drawing.copy(showFill = !drawing.showFill)) },
                )
            }
            if (drawing.tool == DrawToolType.FIB_RETRACEMENT || drawing.tool == DrawToolType.FIB_EXTENSION) {
                val hasExt = drawing.fibLevels.size > DEFAULT_FIB_LEVELS.size
                ToggleChip(
                    text = if (hasExt) "Fib Targets 1.272 / 1.618: ON" else "Show Fib Targets 1.272 / 1.618",
                    active = hasExt,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onUpdate(drawing.copy(fibLevels = if (hasExt) DEFAULT_FIB_LEVELS else EXTENDED_FIB_LEVELS))
                    },
                )
            }

            }

            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(if (drawing.locked) "Unlock" else "Lock", enabled = true, modifier = Modifier.weight(1f)) {
                    onUpdate(drawing.copy(locked = !drawing.locked))
                }
                ActionButton("Clone", enabled = true, modifier = Modifier.weight(1f)) {
                    onClone()
                    onDismiss()
                }
                ActionButton("Delete", enabled = true, destructive = true, modifier = Modifier.weight(1f)) {
                    onDelete()
                    onDismiss()
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ToggleChip(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) DvColors.BgHover else DvColors.BgElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (active) DvColors.TextPrimary else DvColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun ActionButton(
    text: String,
    enabled: Boolean,
    destructive: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val fg = when {
        !enabled -> DvColors.TextMuted
        destructive -> DvColors.Bear
        else -> DvColors.TextPrimary
    }
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(DvColors.BgElevated)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = fg, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ManageListsSheet(
    lists: List<WatchlistList>,
    selectedListId: String,
    onSelectList: (String) -> Unit,
    onCreateList: (String) -> Unit,
    onRenameList: (id: String, name: String) -> Unit,
    onDeleteList: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newListName by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editBuffer by remember { mutableStateOf("") }

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetHeader(title = "Watchlist Lists", onAction = onDismiss)
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            // Create new list bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (newListName.isEmpty()) {
                        Text("New list name (e.g. Swing, Forex)...", color = DvColors.TextMuted, fontSize = 12.5.sp)
                    }
                    BasicTextField(
                        value = newListName,
                        onValueChange = { newListName = it },
                        singleLine = true,
                        cursorBrush = SolidColor(DvColors.TextPrimary),
                        textStyle = TextStyle(color = DvColors.TextPrimary, fontSize = 13.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .clickable(enabled = newListName.isNotBlank()) {
                            onCreateList(newListName.trim())
                            newListName = ""
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+ Create",
                        color = if (newListName.isNotBlank()) DvColors.Bull else DvColors.TextMuted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
            lists.forEach { list ->
                val isSelected = list.id == selectedListId
                val isEditing = editingId == list.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) DvColors.BgHover else DvColors.BgElevated)
                        .clickable {
                            if (!isEditing) {
                                onSelectList(list.id)
                                onDismiss()
                            }
                        }
                        .padding(start = 12.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isEditing) {
                        BasicTextField(
                            value = editBuffer,
                            onValueChange = { editBuffer = it },
                            singleLine = true,
                            cursorBrush = SolidColor(DvColors.TextPrimary),
                            textStyle = TextStyle(color = DvColors.TextPrimary, fontSize = 13.sp),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    if (editBuffer.isNotBlank()) {
                                        onRenameList(list.id, editBuffer.trim())
                                    }
                                    editingId = null
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Save",
                                color = DvColors.Bull,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } else {
                        Column(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                            Text(
                                text = list.name,
                                color = DvColors.TextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                            Text(
                                text = "${list.items.size} symbols",
                                color = DvColors.TextSecondary,
                                style = ToolTabularMono.copy(fontSize = 11.sp),
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        editingId = list.id
                                        editBuffer = list.name
                                    }
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Rename",
                                    color = DvColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (lists.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onDeleteList(list.id) }
                                        .padding(horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Delete",
                                        color = DvColors.Bear,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
fun EntryActionsSheet(
    entry: WatchlistEntry,
    currentListId: String,
    allLists: List<WatchlistList>,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onToggleFlag: () -> Unit,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onMoveToTop: () -> Unit = {},
    onMoveToBottom: () -> Unit = {},
    onOpenPriceAlert: () -> Unit = {},
    onAddToList: (targetListId: String) -> Unit,
    onMoveToList: (targetListId: String) -> Unit = onAddToList,
    onRemoveFromCurrent: () -> Unit,
    onDismiss: () -> Unit,
) {
    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "${entry.symbol} · ${entry.sourceName}",
                color = DvColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .clickable {
                            onToggleFlag()
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (entry.flagged) "Remove Flag" else "Flag Symbol",
                        color = DvColors.Bear,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .clickable {
                            onDismiss()
                            onOpenPriceAlert()
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "+ Price Alert",
                        color = DvColors.OrangeFast,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            if (currentListId != "FLAGGED" && (canMoveUp || canMoveDown)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable(enabled = canMoveUp) {
                                onMoveUp()
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "↑ Move Up",
                            color = if (canMoveUp) DvColors.TextPrimary else DvColors.TextMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable(enabled = canMoveDown) {
                                onMoveDown()
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "↓ Move Down",
                            color = if (canMoveDown) DvColors.TextPrimary else DvColors.TextMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable(enabled = canMoveUp) {
                                onMoveToTop()
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "⤒ Top",
                            color = if (canMoveUp) DvColors.TextPrimary else DvColors.TextMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable(enabled = canMoveDown) {
                                onMoveToBottom()
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "⤓ Bottom",
                            color = if (canMoveDown) DvColors.TextPrimary else DvColors.TextMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Text(
                text = if (currentListId == "FLAGGED") "Add to List" else "Move or Copy to List",
                color = DvColors.TextSecondary,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
            allLists.filter { it.id != currentListId }.forEach { list ->
                val alreadyIn = list.items.any { it.key == entry.key }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable(enabled = !alreadyIn || currentListId != "FLAGGED") {
                                if (currentListId == "FLAGGED") onAddToList(list.id) else onMoveToList(list.id)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = when {
                                currentListId == "FLAGGED" && alreadyIn -> "${list.name} (Added)"
                                currentListId == "FLAGGED" -> "+ ${list.name}"
                                alreadyIn -> "Move to ${list.name} (already there)"
                                else -> "Move to ${list.name}"
                            },
                            color = if (alreadyIn && currentListId == "FLAGGED") DvColors.TextMuted else DvColors.TextPrimary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (currentListId != "FLAGGED") {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(DvColors.BgElevated)
                                .clickable(enabled = !alreadyIn) {
                                    onAddToList(list.id)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (alreadyIn) "Added" else "Copy",
                                color = if (alreadyIn) DvColors.TextMuted else DvColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            if (currentListId != "FLAGGED") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BearSoft)
                        .clickable {
                            onRemoveFromCurrent()
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Remove from Current List",
                        color = DvColors.Bear,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
fun PriceAlertSheet(
    symbol: String,
    sourceSlug: String,
    currentPrice: Double?,
    onCreate: (targetPrice: Double, above: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var inputText by remember(symbol, currentPrice) {
        mutableStateOf(
            currentPrice?.takeIf { it.isFinite() && it > 0.0 }?.toBigDecimal()?.stripTrailingZeros()?.toPlainString().orEmpty(),
        )
    }
    var above by remember { mutableStateOf(true) }
    val parsed = inputText.replace(",", "").toDoubleOrNull()
    val valid = parsed != null && parsed.isFinite() && parsed > 0.0

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetHeader(title = "Price Alert · $symbol ($sourceSlug)", onAction = onDismiss)
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "Crosses Above ▲", false to "Crosses Below ▼").forEach { (isAbove, label) ->
                        val sel = above == isAbove
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) (if (isAbove) DvColors.BullSoft else DvColors.BearSoft) else DvColors.BgElevated)
                                .clickable { above = isAbove }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (sel) (if (isAbove) DvColors.Bull else DvColors.Bear) else DvColors.TextSecondary,
                                fontSize = 12.5.sp,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(text = "Target Price", color = DvColors.TextSecondary, fontSize = 11.5.sp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (inputText.isEmpty()) {
                            Text(text = "Enter target price...", color = DvColors.TextMuted, fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done,
                            ),
                            cursorBrush = SolidColor(DvColors.TextPrimary),
                            textStyle = ToolTabularMono.copy(color = DvColors.TextPrimary, fontSize = 14.5.sp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Cancel",
                        color = DvColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (valid) DvColors.OrangeFast else DvColors.BgElevated)
                        .clickable(enabled = valid) {
                            onCreate(parsed!!, above)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Create Alert",
                        color = if (valid) Color(0xFF0F131A) else DvColors.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

