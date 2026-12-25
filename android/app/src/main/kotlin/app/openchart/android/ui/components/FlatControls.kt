package app.openchart.android.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.openchart.android.ui.theme.DvColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Unified bottom sheet replacing Material 3 ModalBottomSheet.
 * Scrollable body content owns 100% of vertical scroll/fling gestures so fast swipes
 * never accidentally collapse or bounce the sheet; dragging DOWN on the top handle
 * dismisses smoothly, tapping the scrim or pressing Back dismisses cleanly, and max
 * height adapts automatically to portrait, landscape, and the soft keyboard (IME).
 */
@Composable
fun FlatSheet(
    onDismiss: () -> Unit,
    maxHeightFraction: Float = 0.88f,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val curOnDismiss by rememberUpdatedState(onDismiss)
    var sheetHeightPx by remember { mutableStateOf(with(density) { 480.dp.toPx() }) }
    val dragOffsetY = remember { Animatable(0f) }
    val entryProgress = remember { Animatable(0f) }
    var dismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        entryProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
        )
    }

    fun animateDismiss() {
        if (dismissing) return
        dismissing = true
        scope.launch {
            entryProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
            )
            curOnDismiss()
        }
    }

    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    val velocityDismissPxPerSec = with(density) { 680.dp.toPx() }

    Dialog(
        onDismissRequest = ::animateDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            val isCompactH = maxHeight < 520.dp
            val effectiveMaxFrac = if (isCompactH) 0.94f else maxHeightFraction.coerceIn(0.45f, 0.94f)
            val sheetMaxHeight = (maxHeight * effectiveMaxFrac).coerceAtLeast(240.dp)
            val scrimAlpha = (0.56f * entryProgress.value * (1f - (dragOffsetY.value / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)))
                .coerceIn(0f, 0.56f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::animateDismiss,
                    ),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(max = sheetMaxHeight)
                    .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height.toFloat() }
                    .offset {
                        val enterShift = ((1f - entryProgress.value) * sheetHeightPx).roundToInt()
                        IntOffset(0, enterShift + dragOffsetY.value.roundToInt())
                    }
                    .graphicsLayer { alpha = entryProgress.value.coerceIn(0f, 1f) }
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(DvColors.BgSurface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding(),
            ) {
                HorizontalDivider(color = DvColors.Hairline.copy(alpha = 0.7f), thickness = 1.dp)
                // Dedicated drag-handle zone (pulls DOWN only; upward drags never collapse or overshoot)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            val tracker = VelocityTracker()
                            detectVerticalDragGestures(
                                onDragStart = { tracker.resetTracking() },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                    scope.launch { dragOffsetY.snapTo(next) }
                                },
                                onDragEnd = {
                                    val vy = tracker.calculateVelocity().y
                                    if (dragOffsetY.value > dismissThresholdPx || vy > velocityDismissPxPerSec) {
                                        animateDismiss()
                                    } else {
                                        scope.launch { dragOffsetY.animateTo(0f, spring(stiffness = 520f)) }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { dragOffsetY.animateTo(0f, spring(stiffness = 520f)) }
                                },
                            )
                        }
                        .padding(top = 10.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(DvColors.TextMuted.copy(alpha = 0.48f)),
                    )
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun SheetHeader(
    title: String,
    actionLabel: String = "Done",
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = DvColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = actionLabel,
            color = DvColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun SheetSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = DvColors.TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.7.sp,
        modifier = modifier.padding(top = 14.dp, bottom = 5.dp),
    )
}

@Composable
fun CompactToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) DvColors.Bull else DvColors.BgHover,
        animationSpec = tween(150),
        label = "toggleTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 2.dp,
        animationSpec = tween(150),
        label = "toggleThumb",
    )
    Box(
        modifier = Modifier
            .width(40.dp)
            .height(22.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(18.dp)
                .clip(CircleShape)
                .background(if (checked) DvColors.BgCanvas else DvColors.TextPrimary),
        )
    }
}

/**
 * Minimal flat slider (3dp track + 14dp circular thumb) replacing Material 3's vertical-bar slider.
 */
@Composable
fun FlatSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = DvColors.Bull,
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
    val frac = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val density = LocalDensity.current
    val curOnChange by rememberUpdatedState(onValueChange)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    curOnChange(valueRange.start + ratio * span)
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val ratio = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    curOnChange(valueRange.start + ratio * span)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val totalW = with(density) { constraints.maxWidth.toDp() }
        val thumbSize = 14.dp
        val travelW = (totalW - thumbSize).coerceAtLeast(0.dp)
        val thumbX = travelW * frac

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(DvColors.BgHover),
        )
        Box(
            modifier = Modifier
                .width(thumbX + thumbSize * 0.5f)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(activeColor),
        )
        Box(
            modifier = Modifier
                .offset(x = thumbX)
                .size(thumbSize)
                .clip(CircleShape)
                .background(DvColors.TextPrimary),
        )
    }
}

