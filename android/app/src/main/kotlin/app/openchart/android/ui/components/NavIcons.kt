package app.openchart.android.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.openchart.android.R
import app.openchart.android.data.DrawToolType
import app.openchart.android.data.MagnetMode

@Composable
private fun VectorGlyph(@DrawableRes resId: Int, color: Color, size: Dp) {
    Icon(
        painter = painterResource(resId),
        contentDescription = null,
        tint = color,
        modifier = Modifier.size(size),
    )
}

@Composable
fun WatchlistNavIcon(color: Color, size: Dp = 20.dp) = VectorGlyph(R.drawable.ic_nav_watchlist, color, size)

@Composable
fun ChartNavIcon(color: Color, size: Dp = 20.dp) = VectorGlyph(R.drawable.ic_nav_chart, color, size)

@Composable
fun ExploreNavIcon(color: Color, size: Dp = 20.dp) = VectorGlyph(R.drawable.ic_nav_explore, color, size)

@Composable
fun ProfileNavIcon(color: Color, size: Dp = 20.dp) = VectorGlyph(R.drawable.ic_nav_profile, color, size)

@Composable
fun BackArrowIcon(color: Color, size: Dp = 20.dp) = VectorGlyph(R.drawable.ic_back_arrow, color, size)

@Composable
fun ListsMenuIcon(color: Color, size: Dp = 16.dp) = VectorGlyph(R.drawable.ic_lists_menu, color, size)

@Composable
fun RefreshIcon(color: Color, size: Dp = 18.dp) = VectorGlyph(R.drawable.ic_refresh, color, size)

@Composable
fun StarIcon(filled: Boolean, color: Color, size: Dp = 18.dp) =
    VectorGlyph(if (filled) R.drawable.ic_star_filled else R.drawable.ic_star_outline, color, size)

@Composable
fun CloseIcon(color: Color, size: Dp = 16.dp) = VectorGlyph(R.drawable.ic_close, color, size)

@Composable
fun MoreVertIcon(color: Color, size: Dp = 16.dp) = VectorGlyph(R.drawable.ic_more_vert, color, size)

@Composable
fun MoreHorizIcon(color: Color, size: Dp = 18.dp) = VectorGlyph(R.drawable.ic_more_horiz, color, size)

@Composable
fun CrosshairIcon(color: Color, size: Dp = 18.dp) = VectorGlyph(R.drawable.ic_crosshair, color, size)

@Composable
fun PencilToolIcon(color: Color, size: Dp = 18.dp) = VectorGlyph(R.drawable.ic_pencil, color, size)

@Composable
fun UndoIcon(color: Color, size: Dp = 18.dp) = VectorGlyph(R.drawable.ic_undo, color, size)

@Composable
fun RedoIcon(color: Color, size: Dp = 18.dp) = VectorGlyph(R.drawable.ic_redo, color, size)

@Composable
fun FlagBookmarkIcon(filled: Boolean, color: Color, size: Dp = 16.dp) =
    VectorGlyph(if (filled) R.drawable.ic_flag_filled else R.drawable.ic_flag_outline, color, size)

@Composable
fun MagnetIcon(mode: MagnetMode, color: Color, size: Dp = 18.dp) =
    VectorGlyph(R.drawable.ic_magnet, color, size)

@Composable
fun EyeToggleIcon(hidden: Boolean, color: Color, size: Dp = 18.dp) =
    VectorGlyph(if (hidden) R.drawable.ic_eye_off else R.drawable.ic_eye, color, size)

@Composable
fun LockIcon(locked: Boolean, color: Color, size: Dp = 18.dp) =
    VectorGlyph(if (locked) R.drawable.ic_lock else R.drawable.ic_unlock, color, size)

@Composable
fun LayersObjectTreeIcon(color: Color, size: Dp = 18.dp) = VectorGlyph(R.drawable.ic_layers, color, size)

@Composable
fun TrashIcon(color: Color, size: Dp = 18.dp) = VectorGlyph(R.drawable.ic_trash, color, size)

@Composable
fun SettingsGearIcon(color: Color, size: Dp = 18.dp) = VectorGlyph(R.drawable.ic_settings_gear, color, size)

@Composable
fun FullscreenIcon(isFullscreen: Boolean, color: Color, size: Dp = 18.dp) =
    VectorGlyph(if (isFullscreen) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen, color, size)

@Composable
fun ToolGlyph(tool: DrawToolType, color: Color, size: Dp = 20.dp) {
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
        contentDescription = null,
        tint = if (tool == DrawToolType.LONG_POSITION || tool == DrawToolType.SHORT_POSITION) Color.Unspecified else color,
        modifier = Modifier.size(size),
    )
}
