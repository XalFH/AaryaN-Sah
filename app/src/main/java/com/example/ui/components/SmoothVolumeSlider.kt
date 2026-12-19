package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Custom lag-free smooth volume slider featuring a rounded pill gradient track
 * and a refined circular white-ringed thumb (replaces M3 Expressive's tall vertical bar thumb).
 * Supports continuous float dragging while emitting clean integer callbacks only when changed.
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
    onValueChangeFinished: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val externalFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(externalFraction) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)
    val currentSpan by rememberUpdatedState(span)

    val displayedFraction = if (isDragging) {
        dragFraction
    } else if (reduceAnimations) {
        externalFraction
    } else {
        animateFloatAsState(
            targetValue = externalFraction,
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = Spring.StiffnessMedium
            ),
            label = "slider_fraction"
        ).value
    }

    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging && !reduceAnimations) 12.5.dp else 10.5.dp,
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "slider_thumb_radius"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (isDragging && !reduceAnimations) 0.22f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "slider_halo_alpha"
    )

    fun updateFromPx(xPx: Float, horizontalPadPx: Float) {
        val usable = (trackWidthPx - horizontalPadPx * 2f).coerceAtLeast(1f)
        val frac = ((xPx - horizontalPadPx) / usable).coerceIn(0f, 1f)
        dragFraction = frac
        val mapped = currentRange.start + frac * currentSpan
        currentOnValueChange(mapped)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
                setProgress { target ->
                    val clamped = target.coerceIn(valueRange.start, valueRange.endInclusive)
                    currentOnValueChange(clamped)
                    currentOnFinished?.invoke()
                    true
                }
            }
            .pointerInput(Unit) {
                val padPx = 14.dp.toPx()
                detectTapGestures(
                    onPress = { offset ->
                        isDragging = true
                        updateFromPx(offset.x, padPx)
                        val released = tryAwaitRelease()
                        isDragging = false
                        if (released) {
                            currentOnFinished?.invoke()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                val padPx = 14.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        updateFromPx(offset.x, padPx)
                    },
                    onDragEnd = {
                        isDragging = false
                        currentOnFinished?.invoke()
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        updateFromPx(change.position.x, padPx)
                    }
                )
            }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
        ) {
            val padPx = 14.dp.toPx()
            val trackHeight = 7.dp.toPx()
            val centerY = size.height / 2f
            val trackTop = centerY - trackHeight / 2f
            val usableWidth = (size.width - padPx * 2f).coerceAtLeast(1f)
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            // Inactive rounded pill track
            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(padPx, trackTop),
                size = Size(usableWidth, trackHeight),
                cornerRadius = corner
            )

            // Active gradient pill fill
            val thumbCenterX = padPx + usableWidth * displayedFraction
            val activeWidth = (thumbCenterX - padPx).coerceAtLeast(0f)
            if (activeWidth > 0.5f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(activeColorStart, activeColorEnd),
                        startX = padPx,
                        endX = padPx + usableWidth
                    ),
                    topLeft = Offset(padPx, trackTop),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = corner
                )
            }

            // Soft focus halo when dragging
            val thumbR = thumbRadiusDp.toPx()
            if (haloAlpha > 0.01f) {
                drawCircle(
                    color = activeColorEnd.copy(alpha = haloAlpha),
                    radius = thumbR + 7.dp.toPx(),
                    center = Offset(thumbCenterX, centerY)
                )
            }

            // Subtle thumb drop shadow
            drawCircle(
                color = Color.Black.copy(alpha = 0.14f),
                radius = thumbR + 0.8.dp.toPx(),
                center = Offset(thumbCenterX, centerY + 1.4.dp.toPx())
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
 * Convenience overload for integer AudioManager streams that only fires [onStepChange]
 * when the rounded step actually changes, avoiding redundant Binder IPC calls while keeping
 * visual dragging continuous and ultra-smooth.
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
    modifier: Modifier = Modifier
) {
    val safeMax = max.coerceAtLeast(min + 1)
    var lastEmitted by remember { mutableStateOf(current) }
    val currentOnStep by rememberUpdatedState(onStepChange)

    SmoothVolumeSlider(
        value = current.toFloat(),
        valueRange = min.toFloat()..safeMax.toFloat(),
        activeColorStart = activeColorStart,
        activeColorEnd = activeColorEnd,
        inactiveTrackColor = inactiveTrackColor,
        reduceAnimations = reduceAnimations,
        onValueChange = { raw ->
            val stepped = raw.roundToInt().coerceIn(min, safeMax)
            if (stepped != lastEmitted || stepped != current) {
                lastEmitted = stepped
                currentOnStep(stepped)
            }
        },
        modifier = modifier
    )
}
