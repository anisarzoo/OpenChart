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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.data.ChartDrawing
import app.openchart.android.data.DEFAULT_FIB_LEVELS
import app.openchart.android.data.DrawCategory
import app.openchart.android.data.DrawToolType
import app.openchart.android.data.DrawingPreferences
import app.openchart.android.data.EXTENDED_FIB_LEVELS
import app.openchart.android.data.LinePattern
import app.openchart.android.data.MagnetMode
import app.openchart.android.data.SymbolMeta
import app.openchart.android.data.WatchlistEntry
import app.openchart.android.data.WatchlistList
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.EyeToggleIcon
import app.openchart.android.ui.components.LayersObjectTreeIcon
import app.openchart.android.ui.components.LockIcon
import app.openchart.android.ui.components.MagnetIcon
import app.openchart.android.ui.components.ToolGlyph
import app.openchart.android.ui.components.TrashIcon
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono

val DRAW_COLOR_PALETTE = listOf(
    0xFFE8ECF2L,
    0xFF089981L,
    0xFFF23645L,
    0xFFF59E0BL,
    0xFF9C6ADEL,
    0xFF00BCD4L,
)

private val TIMEFRAME_GROUPS = listOf(
    "Minutes" to listOf("1m", "5m", "15m", "30m"),
    "Hours" to listOf("1h", "2h", "4h", "8h", "12h"),
    "Days & Up" to listOf("1D", "3D", "1W", "1M"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeframePickerSheet(
    currentTimeframe: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Timeframe",
                    color = DvColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Close",
                    color = DvColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            TIMEFRAME_GROUPS.forEach { (groupName, choices) ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = groupName,
                        color = DvColors.TextSecondary,
                        fontSize = 11.5.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        choices.forEach { tf ->
                            val selected = currentTimeframe.equals(tf, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (selected) DvColors.BgHover else DvColors.BgElevated)
                                    .border(
                                        1.dp,
                                        if (selected) DvColors.TextPrimary else DvColors.Hairline,
                                        RoundedCornerShape(7.dp),
                                    )
                                    .clickable {
                                        onSelect(tf)
                                        onDismiss()
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tf,
                                    color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Cursor",
                        color = if (activeTool == DrawToolType.NONE) DvColors.TextPrimary else DvColors.TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (activeTool == DrawToolType.NONE) DvColors.BgHover else DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                            .clickable {
                                onSelectTool(DrawToolType.NONE)
                                onDismiss()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        text = "Done",
                        color = DvColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }

            // Search box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(DvColors.BgElevated)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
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
                        Text(
                            text = tab,
                            color = if (selected) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (selected) DvColors.BgHover else DvColors.BgElevated)
                                .border(1.dp, if (selected) DvColors.TextPrimary else DvColors.Hairline, RoundedCornerShape(7.dp))
                                .clickable { selectedTab = tab }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DRAW_COLOR_PALETTE.forEach { argb ->
                        val selected = argb == activeColorArgb
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    if (selected) 2.2.dp else 1.dp,
                                    if (selected) DvColors.TextPrimary else DvColors.Hairline,
                                    CircleShape,
                                )
                                .clickable { onSelectColor(argb) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionButton("Undo", enabled = canUndo, modifier = Modifier.padding(horizontal = 2.dp), onClick = onUndo)
                    ActionButton("Redo", enabled = canRedo, modifier = Modifier.padding(horizontal = 2.dp), onClick = onRedo)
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
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) DvColors.BgHover else DvColors.BgElevated)
                            .border(
                                1.dp,
                                if (selected) DvColors.TextPrimary else DvColors.Hairline,
                                RoundedCornerShape(8.dp),
                            )
                            .clickable { onSelectTool(tool) }
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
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
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Text(
                            text = if (isFav) "★" else "☆",
                            color = if (isFav) DvColors.GoldPattern else DvColors.TextMuted,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clickable { onToggleFavorite(tool) }
                                .padding(horizontal = 3.dp),
                        )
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
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) DvColors.BgHover else DvColors.BgElevated)
            .border(1.dp, if (selected) DvColors.TextPrimary else DvColors.Hairline, RoundedCornerShape(8.dp))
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

@OptIn(ExperimentalMaterial3Api::class)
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
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Object Tree (${drawings.size})", color = DvColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (drawings.isNotEmpty()) {
                        Text(
                            text = "Clear All",
                            color = DvColors.Bear,
                            fontSize = 12.5.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    onClearAll()
                                    onDismiss()
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "Done",
                        color = DvColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            if (drawings.isEmpty()) {
                Text("No drawings on this chart.", color = DvColors.TextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 16.dp))
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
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
                                .border(1.dp, if (isSel) DvColors.TextPrimary else DvColors.Hairline, RoundedCornerShape(8.dp))
                                .clickable {
                                    onSelect(d.id)
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                ToolGlyph(d.tool, Color(d.colorArgb), 18.dp)
                                Column {
                                    Text(d.tool.label, color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(detail, color = DvColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.clickable { onToggleVisibility(d.id) }.padding(4.dp)) {
                                    EyeToggleIcon(!d.visible, if (d.visible) DvColors.TextSecondary else DvColors.TextMuted, 17.dp)
                                }
                                Box(modifier = Modifier.clickable { onToggleLock(d.id) }.padding(4.dp)) {
                                    LockIcon(d.locked, if (d.locked) DvColors.GoldPattern else DvColors.TextSecondary, 17.dp)
                                }
                                Box(modifier = Modifier.clickable { onDelete(d.id) }.padding(4.dp)) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawingPropertiesSheet(
    drawing: ChartDrawing,
    onUpdate: (ChartDrawing) -> Unit,
    onClone: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var textBuf by remember(drawing.id) { mutableStateOf(drawing.labelText) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${drawing.tool.label} Settings", color = DvColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("Done", color = DvColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onDismiss).padding(6.dp))
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            // Colors
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Color", color = DvColors.TextSecondary, fontSize = 12.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DRAW_COLOR_PALETTE.forEach { argb ->
                        val sel = drawing.colorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(if (sel) 2.2.dp else 1.dp, if (sel) DvColors.TextPrimary else DvColors.Hairline, CircleShape)
                                .clickable { onUpdate(drawing.copy(colorArgb = argb)) },
                        )
                    }
                }
            }

            // Width
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Thickness", color = DvColors.TextSecondary, fontSize = 12.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1f, 2f, 3f, 4f).forEach { w ->
                        val sel = drawing.lineWidthDp == w
                        Text(
                            text = "${w.toInt()}px",
                            color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) DvColors.BgHover else DvColors.BgElevated)
                                .border(1.dp, if (sel) DvColors.TextPrimary else DvColors.Hairline, RoundedCornerShape(6.dp))
                                .clickable { onUpdate(drawing.copy(lineWidthDp = w)) }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Pattern
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Line Style", color = DvColors.TextSecondary, fontSize = 12.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinePattern.entries.forEach { pat ->
                        val sel = drawing.linePattern == pat
                        Text(
                            text = pat.label,
                            color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) DvColors.BgHover else DvColors.BgElevated)
                                .border(1.dp, if (sel) DvColors.TextPrimary else DvColors.Hairline, RoundedCornerShape(6.dp))
                                .clickable { onUpdate(drawing.copy(linePattern = pat)) }
                                .padding(horizontal = 9.dp, vertical = 5.dp),
                        )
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
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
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
            Spacer(modifier = Modifier.height(6.dp))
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
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) DvColors.BgHover else DvColors.BgElevated)
            .border(1.dp, if (active) DvColors.TextPrimary else DvColors.Hairline, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (active) DvColors.TextPrimary else DvColors.TextSecondary, fontSize = 12.sp)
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
            .clip(RoundedCornerShape(7.dp))
            .background(DvColors.BgElevated)
            .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Watchlist Lists & Categories",
                    color = DvColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Done",
                    color = DvColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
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
                        .clip(RoundedCornerShape(7.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                        .padding(horizontal = 10.dp, vertical = 10.dp),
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
                Text(
                    text = "+ Create",
                    color = if (newListName.isNotBlank()) DvColors.Bull else DvColors.TextMuted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                        .clickable(enabled = newListName.isNotBlank()) {
                            onCreateList(newListName.trim())
                            newListName = ""
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }

            lists.forEach { list ->
                val isSelected = list.id == selectedListId
                val isEditing = editingId == list.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) DvColors.BgHover else DvColors.BgElevated)
                        .border(
                            1.dp,
                            if (isSelected) DvColors.TextSecondary else DvColors.Hairline,
                            RoundedCornerShape(8.dp),
                        )
                        .clickable {
                            if (!isEditing) {
                                onSelectList(list.id)
                                onDismiss()
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        Text(
                            text = "Save",
                            color = DvColors.Bull,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .clickable {
                                    if (editBuffer.isNotBlank()) {
                                        onRenameList(list.id, editBuffer.trim())
                                    }
                                    editingId = null
                                }
                                .padding(horizontal = 8.dp),
                        )
                    } else {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = list.name,
                                color = DvColors.TextPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "${list.items.size} symbols",
                                color = DvColors.TextSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Rename",
                                color = DvColors.TextSecondary,
                                fontSize = 11.5.sp,
                                modifier = Modifier
                                    .clickable {
                                        editingId = list.id
                                        editBuffer = list.name
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                            if (lists.size > 1) {
                                Text(
                                    text = "Delete",
                                    color = DvColors.Bear,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier
                                        .clickable { onDeleteList(list.id) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    onOpenPriceAlert: () -> Unit = {},
    onAddToList: (targetListId: String) -> Unit,
    onRemoveFromCurrent: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "${entry.symbol} · ${entry.sourceName}",
                color = DvColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (entry.flagged) "Remove Flag" else "Flag Symbol",
                    color = DvColors.Bear,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .clickable {
                            onToggleFlag()
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                )
                Text(
                    text = "+ Price Alert",
                    color = DvColors.OrangeFast,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .clickable {
                            onDismiss()
                            onOpenPriceAlert()
                        }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                )
            }

            if (currentListId != "FLAGGED" && (canMoveUp || canMoveDown)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "↑ Move Up",
                        color = if (canMoveUp) DvColors.TextPrimary else DvColors.TextMuted,
                        fontSize = 12.5.sp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(DvColors.BgElevated)
                            .clickable(enabled = canMoveUp) {
                                onMoveUp()
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                    Text(
                        text = "↓ Move Down",
                        color = if (canMoveDown) DvColors.TextPrimary else DvColors.TextMuted,
                        fontSize = 12.5.sp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(DvColors.BgElevated)
                            .clickable(enabled = canMoveDown) {
                                onMoveDown()
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }

            Text(
                text = "Copy to List",
                color = DvColors.TextSecondary,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
            allLists.filter { it.id != currentListId }.forEach { list ->
                val alreadyIn = list.items.any { it.key == entry.key }
                Text(
                    text = if (alreadyIn) "${list.name} (Added)" else "+ ${list.name}",
                    color = if (alreadyIn) DvColors.TextMuted else DvColors.TextPrimary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(DvColors.BgElevated)
                        .clickable(enabled = !alreadyIn) {
                            onAddToList(list.id)
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }

            if (currentListId != "FLAGGED") {
                Text(
                    text = "Remove from Current List",
                    color = DvColors.Bear,
                    fontSize = 13.5.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BearSoft)
                        .clickable {
                            onRemoveFromCurrent()
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Price Alert · $symbol ($sourceSlug)",
                color = DvColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(true to "Crosses Above ▲", false to "Crosses Below ▼").forEach { (isAbove, label) ->
                    val sel = above == isAbove
                    Text(
                        text = label,
                        color = if (sel) (if (isAbove) DvColors.Bull else DvColors.Bear) else DvColors.TextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (sel) (if (isAbove) DvColors.BullSoft else DvColors.BearSoft) else DvColors.BgElevated)
                            .border(
                                1.dp,
                                if (sel) (if (isAbove) DvColors.BullMid else DvColors.BearMid) else DvColors.Hairline,
                                RoundedCornerShape(7.dp),
                            )
                            .clickable { above = isAbove }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = "Target Price", color = DvColors.TextSecondary, fontSize = 11.5.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                ) {
                    if (inputText.isEmpty()) {
                        Text(text = "Enter target price...", color = DvColors.TextMuted, fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        singleLine = true,
                        cursorBrush = SolidColor(DvColors.TextPrimary),
                        textStyle = TextStyle(color = DvColors.TextPrimary, fontSize = 14.sp, fontFamily = OpenChartMono),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Cancel",
                    color = DvColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (valid) DvColors.OrangeFast else DvColors.BgElevated)
                        .clickable(enabled = valid) {
                            onCreate(parsed!!, above)
                            onDismiss()
                        }
                        .padding(vertical = 10.dp),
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
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

