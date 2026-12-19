package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Ultra-smooth, low-overhead custom volume slider engineered for 60/120fps drag responsiveness:
 * - Single unified `awaitEachGesture` loop eliminates slop delay & gesture competition.
 * - Direct local float tracking while dragging (zero animation fighting with user touch).
 * - Smooth spring transition only on external system changes (hardware volume keys / other apps).
 * - Reads progress exclusively in the Canvas draw phase to prevent parent recomposition churn.
 * - Post-drag grace lock prevents trailing AudioManager echo broadcasts from snapping the thumb back.
 */
@Composable
fun SmoothVolumeSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeColorStart: Color,
    activeColorEnd: Color = activeColorStart,
    inactiveTrackColor: Color = Color(0xFFE7ECF5),
    reduceAnimations: Boolean = false,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val externalFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val density = LocalDensity.current
    val horizontalPadPx = remember(density) { with(density) { 14.dp.toPx() } }
    val trackHeightPx = remember(density) { with(density) { 7.dp.toPx() } }
    val haloExtraPx = remember(density) { with(density) { 7.dp.toPx() } }
    val shadowExtraPx = remember(density) { with(density) { 0.8.dp.toPx() } }
    val shadowOffsetYPx = remember(density) { with(density) { 1.4.dp.toPx() } }

    var isDragging by remember { mutableStateOf(false) }
    var lastDragEndMs by remember { mutableStateOf(0L) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val visualFraction = remember { Animatable(externalFraction) }
    val scope = rememberCoroutineScope()

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)
    val currentSpan by rememberUpdatedState(span)
    val currentReduceAnim by rememberUpdatedState(reduceAnimations)

    // Smoothly animate strictly on EXTERNAL updates; never fight user dragging or recent echo!
    LaunchedEffect(externalFraction, isDragging, reduceAnimations) {
        if (isDragging) return@LaunchedEffect
        val sinceDragEnd = System.currentTimeMillis() - lastDragEndMs
        if (sinceDragEnd < 190L) return@LaunchedEffect

        if (reduceAnimations) {
            visualFraction.snapTo(externalFraction)
        } else {
            visualFraction.animateTo(
                targetValue = externalFraction,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging && !reduceAnimations) 12.5.dp else 10.5.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "slider_thumb_radius"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (isDragging && !reduceAnimations) 0.22f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "slider_halo_alpha"
    )

    // Cached brush stops recomputation churn when track size hasn't changed
    val activeBrush = remember(activeColorStart, activeColorEnd, trackWidthPx, horizontalPadPx) {
        Brush.horizontalGradient(
            colors = listOf(activeColorStart, activeColorEnd),
            startX = horizontalPadPx,
            endX = (trackWidthPx - horizontalPadPx).coerceAtLeast(horizontalPadPx + 1f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
                setProgress { target ->
                    val clamped = target.coerceIn(currentRange.start, currentRange.endInclusive)
                    val targetFrac = ((clamped - currentRange.start) / currentSpan).coerceIn(0f, 1f)
                    scope.launch { visualFraction.snapTo(targetFrac) }
                    currentOnValueChange(clamped)
                    currentOnFinished?.invoke(clamped)
                    true
                }
            }
            .pointerInput(horizontalPadPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true

                    fun fractionForX(x: Float): Float {
                        val usable = (trackWidthPx - horizontalPadPx * 2f).coerceAtLeast(1f)
                        return ((x - horizontalPadPx) / usable).coerceIn(0f, 1f)
                    }

                    val initialFrac = fractionForX(down.position.x)
                    scope.launch { visualFraction.snapTo(initialFrac) }
                    var latestValue = currentRange.start + initialFrac * currentSpan
                    currentOnValueChange(latestValue)

                    drag(down.id) { change ->
                        if (change.positionChange() != Offset.Zero) {
                            change.consume()
                        }
                        val nextFrac = fractionForX(change.position.x)
                        scope.launch { visualFraction.snapTo(nextFrac) }
                        latestValue = currentRange.start + nextFrac * currentSpan
                        currentOnValueChange(latestValue)
                    }

                    lastDragEndMs = System.currentTimeMillis()
                    isDragging = false
                    if (!currentReduceAnim) {
                        currentOnFinished?.invoke(latestValue)
                    } else {
                        currentOnFinished?.invoke(latestValue)
                    }
                }
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        ) {
            val centerY = size.height / 2f
            val trackTop = centerY - trackHeightPx / 2f
            val usableWidth = (size.width - horizontalPadPx * 2f).coerceAtLeast(1f)
            val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)
            val frac = visualFraction.value.coerceIn(0f, 1f)

            // Inactive rounded pill track
            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(horizontalPadPx, trackTop),
                size = Size(usableWidth, trackHeightPx),
                cornerRadius = corner
            )

            // Active gradient pill fill
            val thumbCenterX = horizontalPadPx + usableWidth * frac
            val activeWidth = (thumbCenterX - horizontalPadPx).coerceAtLeast(0f)
            if (activeWidth > 0.5f) {
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(horizontalPadPx, trackTop),
                    size = Size(activeWidth, trackHeightPx),
                    cornerRadius = corner
                )
            }

            // Soft focus halo when dragging
            val thumbR = thumbRadiusDp.toPx()
            if (haloAlpha > 0.01f) {
                drawCircle(
                    color = activeColorEnd.copy(alpha = haloAlpha),
                    radius = thumbR + haloExtraPx,
                    center = Offset(thumbCenterX, centerY)
                )
            }

            // Subtle thumb drop shadow
            drawCircle(
                color = Color.Black.copy(alpha = 0.14f),
                radius = thumbR + shadowExtraPx,
                center = Offset(thumbCenterX, centerY + shadowOffsetYPx)
            )

            // Pure white circular outer ring
            drawCircle(
                color = Color.White,
                radius = thumbR,
                center = Offset(thumbCenterX, centerY)
            )

            // Colored inner core dot
            drawCircle(
                color = activeColorEnd,
                radius = thumbR * 0.56f,
                center = Offset(thumbCenterX, centerY)
            )
        }
    }
}

/**
 * Convenience overload for integer AudioManager streams:
 * - Tracks continuous float position locally without jumping or animation fighting.
 * - Fires [onStepChange] only when the rounded integer step changes (no spammy IPC).
 * - Flushes the final exact step on release via [onStepFinished].
 */
@Composable
fun SmoothIntVolumeSlider(
    current: Int,
    min: Int,
    max: Int,
    activeColorStart: Color,
    activeColorEnd: Color = activeColorStart,
    inactiveTrackColor: Color = Color(0xFFE7ECF5),
    reduceAnimations: Boolean = false,
    onStepChange: (Int) -> Unit,
    onLivePercentChange: ((Int) -> Unit)? = null,
    onStepFinished: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val safeMax = max.coerceAtLeast(min + 1)
    val span = (safeMax - min).coerceAtLeast(1)
    var lastEmittedStep by remember(min, safeMax) { mutableStateOf(current) }
    val currentOnStep by rememberUpdatedState(onStepChange)
    val currentOnLivePct by rememberUpdatedState(onLivePercentChange)
    val currentOnFinished by rememberUpdatedState(onStepFinished)

    LaunchedEffect(current) {
        lastEmittedStep = current
    }

    SmoothVolumeSlider(
        value = current.toFloat(),
        valueRange = min.toFloat()..safeMax.toFloat(),
        activeColorStart = activeColorStart,
        activeColorEnd = activeColorEnd,
        inactiveTrackColor = inactiveTrackColor,
        reduceAnimations = reduceAnimations,
        onValueChange = { raw ->
            val pct = (((raw - min) / span.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
            currentOnLivePct?.invoke(pct)
            val stepped = raw.roundToInt().coerceIn(min, safeMax)
            if (stepped != lastEmittedStep) {
                lastEmittedStep = stepped
                currentOnStep(stepped)
            }
        },
        onValueChangeFinished = { raw ->
            val stepped = raw.roundToInt().coerceIn(min, safeMax)
            lastEmittedStep = stepped
            currentOnFinished?.invoke(stepped)
        },
        modifier = modifier
    )
}
