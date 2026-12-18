package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.content.ContextCompat
import com.example.R

/**
 * Custom lightweight floating speaker button rendered over other apps.
 * Displays a crisp white rounded medallion, subtle border, live circular volume ring,
 * and dynamic speaker icon matching the active media level / mute state.
 */
class FloatingBubbleView(context: Context) : View(context) {

    private var volumeFraction: Float = 0.5f
    private var isMuted: Boolean = false
    private var isPressedState: Boolean = false

    private val density = context.resources.displayMetrics.density
    private val ringStrokePx = 3f * density
    private val borderStrokePx = 1f * density
    private val shadowPadPx = 6f * density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
        setShadowLayer(5f * density, 0f, 2f * density, Color.argb(46, 15, 23, 42))
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE2E8F0")
        style = Paint.Style.STROKE
        strokeWidth = borderStrokePx
    }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE8EDF5")
        style = Paint.Style.STROKE
        strokeWidth = ringStrokePx
        strokeCap = Paint.Cap.ROUND
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF2563EB")
        style = Paint.Style.STROKE
        strokeWidth = ringStrokePx
        strokeCap = Paint.Cap.ROUND
    }

    private val arcBounds = RectF()
    private val iconHigh: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_speaker_high)
    private val iconLow: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_speaker_low)
    private val iconMuted: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_speaker_muted)

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        contentDescription = context.getString(R.string.overlay_cd_floating_button)
        isClickable = true
        isFocusable = true
    }

    fun updateVolumeState(fraction: Float, muted: Boolean) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (volumeFraction != clamped || isMuted != muted) {
            volumeFraction = clamped
            isMuted = muted
            progressPaint.color = if (muted) {
                Color.parseColor("#FFEF4444")
            } else {
                Color.parseColor("#FF2563EB")
            }
            bgPaint.color = if (muted) {
                Color.parseColor("#FFFFFBFB")
            } else {
                Color.WHITE
            }
            invalidate()
        }
    }

    fun setBubblePressed(pressed: Boolean) {
        if (isPressedState != pressed) {
            isPressedState = pressed
            animate()
                .scaleX(if (pressed) 0.92f else 1f)
                .scaleY(if (pressed) 0.92f else 1f)
                .setDuration(110L)
                .start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) / 2f) - shadowPadPx

        // White medallion surface
        canvas.drawCircle(cx, cy, radius, bgPaint)
        canvas.drawCircle(cx, cy, radius, borderPaint)

        // Subtle live progress ring
        val ringRadius = radius - (ringStrokePx * 1.15f)
        arcBounds.set(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)
        canvas.drawArc(arcBounds, -90f, 360f, false, trackPaint)

        if (!isMuted && volumeFraction > 0f) {
            canvas.drawArc(arcBounds, -90f, 360f * volumeFraction, false, progressPaint)
        } else if (isMuted) {
            canvas.drawArc(arcBounds, -90f, 360f, false, progressPaint.apply { alpha = 70 })
            progressPaint.alpha = 255
        }

        // Center speaker drawable
        val icon = when {
            isMuted || volumeFraction <= 0.001f -> iconMuted
            volumeFraction < 0.45f -> iconLow
            else -> iconHigh
        } ?: return

        val iconSize = (radius * 0.95f).toInt().coerceAtLeast(18)
        val left = (cx - iconSize / 2f).toInt()
        val top = (cy - iconSize / 2f).toInt()
        icon.setBounds(left, top, left + iconSize, top + iconSize)
        icon.draw(canvas)
    }
}
