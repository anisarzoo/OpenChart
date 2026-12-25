package app.openchart.android.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.openchart.android.R
import app.openchart.android.data.DrawToolType
import app.openchart.android.data.MagnetMode
import app.openchart.android.ui.theme.DvColors

@Composable
private fun VectorGlyph(
    @DrawableRes resId: Int,
    color: Color,
    size: Dp,
    contentDescription: String? = null,
) {
    Icon(
        painter = painterResource(resId),
        contentDescription = contentDescription,
        tint = color,
        modifier = Modifier.size(size),
    )
}

@Composable
fun WatchlistNavIcon(color: Color, size: Dp = 20.dp) = VectorGlyph(R.drawable.ic_nav_watchlist, color, size)

@Composable
fun ChartNavIcon(color: Color, size: Dp = 20.dp) = VectorGlyph(R.drawable.ic_nav_chart, color, size)

@Composable
fun ExploreNavIcon(color: Color, size: Dp = 20.dp, contentDescription: String? = null) =
    VectorGlyph(R.drawable.ic_nav_explore, color, size, contentDescription)

@Composable
fun ProfileNavIcon(color: Color, size: Dp = 20.dp) = VectorGlyph(R.drawable.ic_nav_profile, color, size)

@Composable
fun BackArrowIcon(color: Color, size: Dp = 20.dp, contentDescription: String? = "Back") =
    VectorGlyph(R.drawable.ic_back_arrow, color, size, contentDescription)

@Composable
fun ListsMenuIcon(color: Color, size: Dp = 16.dp, contentDescription: String? = "Manage lists") =
    VectorGlyph(R.drawable.ic_lists_menu, color, size, contentDescription)

@Composable
fun RefreshIcon(color: Color, size: Dp = 18.dp, contentDescription: String? = "Refresh quotes") =
    VectorGlyph(R.drawable.ic_refresh, color, size, contentDescription)

@Composable
fun StarIcon(filled: Boolean, color: Color, size: Dp = 18.dp, contentDescription: String? = null) =
    VectorGlyph(if (filled) R.drawable.ic_star_filled else R.drawable.ic_star_outline, color, size, contentDescription)

@Composable
fun CloseIcon(color: Color, size: Dp = 16.dp, contentDescription: String? = "Clear") =
    VectorGlyph(R.drawable.ic_close, color, size, contentDescription)

@Composable
fun MoreVertIcon(color: Color, size: Dp = 16.dp, contentDescription: String? = "More options") =
    VectorGlyph(R.drawable.ic_more_vert, color, size, contentDescription)

@Composable
fun MoreHorizIcon(color: Color, size: Dp = 18.dp, contentDescription: String? = "Chart settings") =
    VectorGlyph(R.drawable.ic_more_horiz, color, size, contentDescription)

@Composable
fun CrosshairIcon(color: Color, size: Dp = 18.dp, contentDescription: String? = "Crosshair") =
    VectorGlyph(R.drawable.ic_crosshair, color, size, contentDescription)

@Composable
fun PencilToolIcon(color: Color, size: Dp = 18.dp, contentDescription: String? = "Drawing tools") =
    VectorGlyph(R.drawable.ic_pencil, color, size, contentDescription)

@Composable
fun IndicatorsIcon(color: Color, size: Dp = 19.dp, contentDescription: String? = "Indicators") =
    VectorGlyph(R.drawable.ic_indicators, color, size, contentDescription)

@Composable
fun UndoIcon(color: Color, size: Dp = 18.dp, contentDescription: String? = "Undo") =
    VectorGlyph(R.drawable.ic_undo, color, size, contentDescription)

@Composable
fun RedoIcon(color: Color, size: Dp = 18.dp, contentDescription: String? = "Redo") =
    VectorGlyph(R.drawable.ic_redo, color, size, contentDescription)

@Composable
fun FlagBookmarkIcon(filled: Boolean, color: Color, size: Dp = 16.dp, contentDescription: String? = null) =
    VectorGlyph(if (filled) R.drawable.ic_flag_filled else R.drawable.ic_flag_outline, color, size, contentDescription)

@Composable
fun MagnetIcon(mode: MagnetMode, color: Color, size: Dp = 18.dp, contentDescription: String? = null) {
    val label = contentDescription ?: mode.label
    if (mode == MagnetMode.STRONG) {
        Box(
            modifier = Modifier
                .size(size)
                .semantics { this.contentDescription = label },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_magnet),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(size),
            )
            // Minimal bare accent dot inside the magnet gap to distinguish STRONG vs WEAK.
            Canvas(modifier = Modifier.size(size)) {
                drawCircle(
                    color = color,
                    radius = this.size.minDimension * 0.11f,
                    center = Offset(this.size.width * 0.5f, this.size.height * 0.25f),
                )
            }
        }
    } else {
        VectorGlyph(R.drawable.ic_magnet, color, size, label)
    }
}

@Composable
fun EyeToggleIcon(hidden: Boolean, color: Color, size: Dp = 18.dp, contentDescription: String? = null) =
    VectorGlyph(
        if (hidden) R.drawable.ic_eye_off else R.drawable.ic_eye,
        color,
        size,
        contentDescription ?: if (hidden) "Show" else "Hide",
    )

@Composable
fun LockIcon(locked: Boolean, color: Color, size: Dp = 18.dp, contentDescription: String? = null) =
    VectorGlyph(
        if (locked) R.drawable.ic_lock else R.drawable.ic_unlock,
        color,
        size,
        contentDescription ?: if (locked) "Locked" else "Unlocked",
    )

@Composable
fun LayersObjectTreeIcon(color: Color, size: Dp = 18.dp, contentDescription: String? = "Object tree") =
    VectorGlyph(R.drawable.ic_layers, color, size, contentDescription)

@Composable
fun TrashIcon(color: Color, size: Dp = 18.dp, contentDescription: String? = "Delete") =
    VectorGlyph(R.drawable.ic_trash, color, size, contentDescription)

@Composable
fun SettingsGearIcon(color: Color, size: Dp = 18.dp, contentDescription: String? = "Settings") =
    VectorGlyph(R.drawable.ic_settings_gear, color, size, contentDescription)

@Composable
fun FullscreenIcon(isFullscreen: Boolean, color: Color, size: Dp = 18.dp, contentDescription: String? = null) =
    VectorGlyph(
        if (isFullscreen) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen,
        color,
        size,
        contentDescription ?: if (isFullscreen) "Exit fullscreen" else "Fullscreen",
    )

@Composable
private fun PositionToolGlyph(
    isLong: Boolean,
    entryColor: Color,
    size: Dp,
    label: String,
) {
    val topColor = (if (isLong) DvColors.Bull else DvColors.Bear).copy(alpha = 0.36f)
    val bottomColor = (if (isLong) DvColors.Bear else DvColors.Bull).copy(alpha = 0.36f)
    val topEdge = if (isLong) DvColors.Bull else DvColors.Bear
    val bottomEdge = if (isLong) DvColors.Bear else DvColors.Bull
    Canvas(
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = label },
    ) {
        val w = this.size.width
        val h = this.size.height
        val left = w * (4f / 24f)
        val right = w * (20f / 24f)
        val top = h * (4f / 24f)
        val bottom = h * (20f / 24f)
        val entryY = h * (if (isLong) 13f / 24f else 11f / 24f)
        val edgeStroke = (w * (1.25f / 24f)).coerceAtLeast(1f)
        val entryStroke = (w * (1.9f / 24f)).coerceAtLeast(1.5f)

        drawRect(
            color = topColor,
            topLeft = Offset(left, top),
            size = Size(right - left, entryY - top),
        )
        drawRect(
            color = bottomColor,
            topLeft = Offset(left, entryY),
            size = Size(right - left, bottom - entryY),
        )
        drawLine(
            color = topEdge.copy(alpha = 0.72f),
            start = Offset(left, top),
            end = Offset(right, top),
            strokeWidth = edgeStroke,
        )
        drawLine(
            color = bottomEdge.copy(alpha = 0.72f),
            start = Offset(left, bottom),
            end = Offset(right, bottom),
            strokeWidth = edgeStroke,
        )
        drawLine(
            color = entryColor,
            start = Offset(w * (3f / 24f), entryY),
            end = Offset(w * (21f / 24f), entryY),
            strokeWidth = entryStroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun ToolGlyph(tool: DrawToolType, color: Color, size: Dp = 20.dp) {
    if (tool == DrawToolType.LONG_POSITION || tool == DrawToolType.SHORT_POSITION) {
        PositionToolGlyph(
            isLong = tool == DrawToolType.LONG_POSITION,
            entryColor = color,
            size = size,
            label = tool.label,
        )
        return
    }
    val res = when (tool) {
        DrawToolType.NONE -> R.drawable.ic_tool_cursor
        DrawToolType.ERASER -> R.drawable.ic_tool_eraser
        DrawToolType.HORIZONTAL_LINE -> R.drawable.ic_tool_hline
        DrawToolType.HORIZONTAL_RAY -> R.drawable.ic_tool_hray
        DrawToolType.VERTICAL_LINE -> R.drawable.ic_tool_vline
        DrawToolType.CROSS_LINE -> R.drawable.ic_tool_crossline
        DrawToolType.TREND_LINE, DrawToolType.INFO_LINE -> R.drawable.ic_tool_trend
        DrawToolType.RAY -> R.drawable.ic_tool_ray
        DrawToolType.EXTENDED_LINE -> R.drawable.ic_tool_extline
        DrawToolType.PARALLEL_CHANNEL -> R.drawable.ic_tool_channel
        DrawToolType.FIB_RETRACEMENT, DrawToolType.FIB_EXTENSION -> R.drawable.ic_tool_fib
        DrawToolType.LONG_POSITION -> R.drawable.ic_tool_long
        DrawToolType.SHORT_POSITION -> R.drawable.ic_tool_short
        DrawToolType.PRICE_RANGE, DrawToolType.DATE_RANGE, DrawToolType.DATE_PRICE_RANGE, DrawToolType.MEASURE -> R.drawable.ic_tool_range
        DrawToolType.RECTANGLE -> R.drawable.ic_tool_rect
        DrawToolType.CIRCLE -> R.drawable.ic_tool_circle
        DrawToolType.ELLIPSE -> R.drawable.ic_tool_ellipse
        DrawToolType.ARROW -> R.drawable.ic_tool_arrow
        DrawToolType.BRUSH -> R.drawable.ic_tool_brush
        DrawToolType.HIGHLIGHTER -> R.drawable.ic_tool_highlighter
        DrawToolType.TEXT, DrawToolType.CALLOUT, DrawToolType.PRICE_LABEL -> R.drawable.ic_tool_text
    }
    Icon(
        painter = painterResource(res),
        contentDescription = tool.label,
        tint = color,
        modifier = Modifier.size(size),
    )
}
