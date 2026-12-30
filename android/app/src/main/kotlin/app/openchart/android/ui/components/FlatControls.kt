package app.openchart.android.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.DvRadius
import app.openchart.android.ui.theme.DvSpacing
import kotlinx.coroutines.launch
import kotlin.math.ln

/**
 * Unified bottom sheet replacing Material 3 ModalBottomSheet.
 * Scrollable body content owns 100% of vertical scroll/fling gestures so fast swipes
 * never accidentally collapse or bounce the sheet; dragging DOWN on the top handle
 * dismisses smoothly (with rubber-band resistance upward), tapping the scrim or pressing
 * Back dismisses cleanly, and max height/width adapt to portrait, landscape, and IME.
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
    var sheetHeightPx by remember { mutableFloatStateOf(with(density) { 480.dp.toPx() }) }
    val dragOffsetAnim = remember { Animatable(0f) }
    var activeDragY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val entryProgress = remember { Animatable(0f) }
    var dismissing by remember { mutableStateOf(false) }

    val cornerRadiusPx = with(density) { DvRadius.SheetTop.toPx() }
    val topHairlineStrokePx = with(density) { 1.dp.toPx() }
    val rubberBandPx = with(density) { 26.dp.toPx() }
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    val velocityDismissPxPerSec = with(density) { 680.dp.toPx() }
    val topEdgePath = remember { Path() }

    LaunchedEffect(Unit) {
        entryProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        )
    }

    fun animateDismiss(fromDrag: Boolean = false) {
        if (dismissing) return
        dismissing = true
        val startOffset = if (fromDrag) activeDragY.coerceAtLeast(0f) else dragOffsetAnim.value.coerceAtLeast(0f)
        scope.launch {
            if (fromDrag && sheetHeightPx > 1f) {
                dragOffsetAnim.snapTo(startOffset)
                isDragging = false
                dragOffsetAnim.animateTo(
                    targetValue = sheetHeightPx,
                    animationSpec = tween(durationMillis = 175, easing = FastOutSlowInEasing),
                )
            } else {
                isDragging = false
                entryProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 165, easing = FastOutSlowInEasing),
                )
            }
            curOnDismiss()
        }
    }

    val sheetShape = remember { RoundedCornerShape(topStart = DvRadius.SheetTop, topEnd = DvRadius.SheetTop) }

    Dialog(
        onDismissRequest = { animateDismiss(fromDrag = false) },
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
            val isWide = maxWidth >= 600.dp
            val effectiveMaxFrac = if (isCompactH) 0.94f else maxHeightFraction.coerceIn(0.45f, 0.94f)
            val sheetMaxHeight = (maxHeight * effectiveMaxFrac).coerceAtLeast(240.dp)
            val currentDragPx = if (isDragging) activeDragY else dragOffsetAnim.value
            val dragFrac = (currentDragPx / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val scrimAlpha = (0.56f * entryProgress.value * (1f - dragFrac)).coerceIn(0f, 0.56f)
            val handleTopBottomPad = if (isCompactH) 8.dp else 10.dp
            val topHairlineColor = DvColors.Hairline

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { animateDismiss(fromDrag = false) },
                    ),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (isWide) Modifier.widthIn(max = 560.dp) else Modifier)
                    .fillMaxWidth()
                    .heightIn(max = sheetMaxHeight)
                    .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height.toFloat() }
                    .graphicsLayer {
                        val enterShift = (1f - entryProgress.value) * sheetHeightPx
                        val dragShift = if (isDragging) activeDragY else dragOffsetAnim.value
                        translationY = enterShift + dragShift
                        alpha = if (dismissing && dragShift > 0f) {
                            (1f - (dragShift / sheetHeightPx.coerceAtLeast(1f)) * 0.35f).coerceIn(0f, 1f)
                        } else {
                            entryProgress.value.coerceIn(0f, 1f)
                        }
                    }
                    .clip(sheetShape)
                    .background(DvColors.BgSurface)
                    .drawWithContent {
                        drawContent()
                        val half = topHairlineStrokePx * 0.5f
                        val r = cornerRadiusPx
                            .coerceAtMost(size.width * 0.5f)
                            .coerceAtMost(size.height)
                            .coerceAtLeast(topHairlineStrokePx)
                        topEdgePath.reset()
                        topEdgePath.moveTo(half, r)
                        topEdgePath.arcTo(
                            rect = Rect(half, half, r * 2f - half, r * 2f - half),
                            startAngleDegrees = 180f,
                            sweepAngleDegrees = 90f,
                            forceMoveTo = false,
                        )
                        topEdgePath.lineTo(size.width - r, half)
                        topEdgePath.arcTo(
                            rect = Rect(size.width - r * 2f + half, half, size.width - half, r * 2f - half),
                            startAngleDegrees = 270f,
                            sweepAngleDegrees = 90f,
                            forceMoveTo = false,
                        )
                        drawPath(
                            path = topEdgePath,
                            color = topHairlineColor,
                            style = Stroke(width = topHairlineStrokePx),
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .navigationBarsPadding(),
            ) {
                // Dedicated drag-handle zone (pulls down to dismiss; rubber-band resistance upward)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(rubberBandPx, dismissThresholdPx, velocityDismissPxPerSec) {
                            val tracker = VelocityTracker()
                            var rawY = 0f
                            detectVerticalDragGestures(
                                onDragStart = {
                                    tracker.resetTracking()
                                    rawY = dragOffsetAnim.value
                                    activeDragY = rawY
                                    isDragging = true
                                    scope.launch { dragOffsetAnim.stop() }
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    rawY += dragAmount
                                    activeDragY = if (rawY >= 0f) {
                                        rawY
                                    } else {
                                        // Smooth asymptotic rubber-band resistance on upward pulls
                                        -(ln(1f + (-rawY) / rubberBandPx) * rubberBandPx).coerceAtMost(rubberBandPx)
                                    }
                                },
                                onDragEnd = {
                                    val vy = tracker.calculateVelocity().y
                                    val endY = activeDragY
                                    if (endY > dismissThresholdPx || (vy > velocityDismissPxPerSec && endY > 12f)) {
                                        animateDismiss(fromDrag = true)
                                    } else {
                                        scope.launch {
                                            dragOffsetAnim.snapTo(endY)
                                            isDragging = false
                                            dragOffsetAnim.animateTo(
                                                targetValue = 0f,
                                                initialVelocity = vy,
                                                animationSpec = spring(
                                                    dampingRatio = 0.82f,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    val endY = activeDragY
                                    scope.launch {
                                        dragOffsetAnim.snapTo(endY)
                                        isDragging = false
                                        dragOffsetAnim.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = 0.84f,
                                                stiffness = Spring.StiffnessMedium,
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                        .padding(top = handleTopBottomPad, bottom = handleTopBottomPad),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(DvColors.TextMuted.copy(alpha = 0.52f)),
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
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DvSpacing.MinTouchTarget),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = DvColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Box(
            modifier = Modifier
                .widthIn(min = DvSpacing.MinTouchTarget)
                .heightIn(min = DvSpacing.MinTouchTarget)
                .clip(RoundedCornerShape(DvRadius.Sm))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = actionLabel,
                color = DvColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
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
    val isDark = DvColors.active.isDark
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> DvColors.Bull
            isDark -> DvColors.BgHover
            else -> DvColors.Hairline
        },
        animationSpec = tween(150),
        label = "toggleTrack",
    )
    val thumbColor by animateColorAsState(
        targetValue = when {
            !isDark -> DvColors.BgSurface
            checked -> DvColors.BgCanvas
            else -> DvColors.TextPrimary
        },
        animationSpec = tween(150),
        label = "toggleThumbColor",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 620f),
        label = "toggleThumb",
    )
    Box(
        modifier = Modifier
            .widthIn(min = 48.dp)
            .heightIn(min = DvSpacing.MinTouchTarget)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(22.dp)
                .clip(CircleShape)
                .background(trackColor),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(thumbColor),
            )
        }
    }
}

/**
 * Minimal flat slider (3dp track + 14dp circular thumb) with a full 44dp vertical touch target
 * and subtle tactile scale on drag.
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
    val haptic = LocalHapticFeedback.current
    val curOnChange by rememberUpdatedState(onValueChange)
    var dragging by remember { mutableStateOf(false) }
    var lastEdgeHit by remember { mutableStateOf(-1) }
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.24f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 600f),
        label = "sliderThumbScale",
    )

    fun maybeHapticEdge(ratio: Float) {
        val edge = when {
            ratio <= 0.001f -> 0
            ratio >= 0.999f -> 1
            else -> -1
        }
        if (edge != -1 && edge != lastEdgeHit) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastEdgeHit = edge
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(DvSpacing.MinTouchTarget)
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    maybeHapticEdge(ratio)
                    curOnChange(valueRange.start + ratio * span)
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragging = true
                        lastEdgeHit = -1
                    },
                    onDragEnd = {
                        dragging = false
                        lastEdgeHit = -1
                    },
                    onDragCancel = {
                        dragging = false
                        lastEdgeHit = -1
                    },
                ) { change, _ ->
                    change.consume()
                    val ratio = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    maybeHapticEdge(ratio)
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
                .graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .clip(CircleShape)
                .background(DvColors.TextPrimary),
        )
    }
}

/**
 * Subtle flat tonal loading placeholder (solid pulse, zero gradients).
 */
@Composable
fun FlatShimmerPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(DvRadius.Xs),
) {
    val transition = rememberInfiniteTransition(label = "flatPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "flatPulseAlpha",
    )
    Box(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .clip(shape)
            .background(DvColors.BgElevated),
    )
}

/**
 * Gentle flat press feedback (subtle scale + alpha dip) driven by an existing [InteractionSource].
 */
fun Modifier.flatPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.97f,
    pressedAlpha: Float = 0.84f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 700f),
        label = "pressScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) pressedAlpha else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "pressAlpha",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}

/**
 * Clickable wrapper without rectangular Material ripple — uses crisp press scale and optional
 * alpha dip matching the bottom navigation bar. Keeps full touch target size without visual spill.
 */
fun Modifier.flatClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
    pressedAlpha: Float = 0.82f,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    this
        .flatPressScale(
            interactionSource = interactionSource,
            pressedScale = if (enabled) pressedScale else 1f,
            pressedAlpha = if (enabled) pressedAlpha else 1f,
        )
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick,
        )
}

/**
 * Generous >=44dp touch target wrapping a compact rounded pill with flat press feedback
 * (zero square ripple overflowing the pill bounds).
 */
@Composable
fun FlatPillTap(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minWidth: androidx.compose.ui.unit.Dp = 0.dp,
    minHeight: androidx.compose.ui.unit.Dp = DvSpacing.MinTouchTarget,
    horizontalPadding: androidx.compose.ui.unit.Dp = 0.dp,
    shape: Shape = RoundedCornerShape(DvRadius.Sm),
    backgroundColor: Color = Color.Transparent,
    pressedBackgroundColor: Color = DvColors.BgHover.copy(alpha = 0.75f),
    pillPaddingHorizontal: androidx.compose.ui.unit.Dp = 10.dp,
    pillPaddingVertical: androidx.compose.ui.unit.Dp = 6.dp,
    enabled: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "pillScale",
    )
    val bg by animateColorAsState(
        targetValue = if (pressed && enabled) pressedBackgroundColor else backgroundColor,
        animationSpec = tween(durationMillis = 90),
        label = "pillBg",
    )
    Box(
        modifier = modifier
            .widthIn(min = minWidth)
            .heightIn(min = minHeight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = horizontalPadding),
        contentAlignment = contentAlignment,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(bg)
                .padding(horizontal = pillPaddingHorizontal, vertical = pillPaddingVertical),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

/**
 * Icon button (>=44dp touch target) with flat circular/rounded press feedback and zero harsh box flash.
 */
@Composable
fun FlatIconTap(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = DvSpacing.MinTouchTarget,
    visualSize: androidx.compose.ui.unit.Dp = 34.dp,
    shape: Shape = RoundedCornerShape(DvRadius.Sm),
    backgroundColor: Color = Color.Transparent,
    pressedBackgroundColor: Color = DvColors.BgHover.copy(alpha = 0.72f),
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "iconTapScale",
    )
    val bg by animateColorAsState(
        targetValue = if (pressed && enabled) pressedBackgroundColor else backgroundColor,
        animationSpec = tween(durationMillis = 90),
        label = "iconTapBg",
    )
    Box(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

