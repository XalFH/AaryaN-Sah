package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewOutlineProvider
import androidx.core.content.ContextCompat
import com.example.R

/**
 * Hardware-accelerated floating speaker medallion rendered over other apps.
 * Uses native circular elevation outlines instead of software shadow layers for silky
 * 60/120fps drag performance across Small (38dp), Medium (54dp), and Large (68dp) sizes.
 */
class FloatingBubbleView(context: Context) : View(context) {

    private var volumeFraction: Float = 0.5f
    private var isMuted: Boolean = false
    private var isPressedState: Boolean = false

    private val density = context.resources.displayMetrics.density
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE4E8F5")
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFEAF0FA")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF2563EB")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcBounds = RectF()
    private val iconHigh: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_speaker_high)
    private val iconLow: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_speaker_low)
    private val iconMuted: Drawable? = ContextCompat.getDrawable(context, R.drawable.ic_speaker_muted)

    private var lastGradientRadius = -1f

    init {
        contentDescription = context.getString(R.string.overlay_cd_floating_button)
        isClickable = true
        isFocusable = true
        elevation = 8f * density
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        clipToOutline = true
    }

    fun updateVolumeState(fraction: Float, muted: Boolean) {
        val clamped = fraction.coerceIn(0f, 1f)
        if (volumeFraction != clamped || isMuted != muted) {
            volumeFraction = clamped
            isMuted = muted
            bgPaint.color = if (muted) Color.parseColor("#FFFFF8F8") else Color.WHITE
            lastGradientRadius = -1f
            invalidate()
        }
    }

    fun setBubblePressed(pressed: Boolean) {
        if (isPressedState != pressed) {
            isPressedState = pressed
            animate().cancel()
            animate()
                .scaleX(if (pressed) 0.90f else 1f)
                .scaleY(if (pressed) 0.90f else 1f)
                .setDuration(100L)
                .start()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        lastGradientRadius = -1f
        invalidateOutline()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) / 2f
        if (radius <= 0f) return

        // Scale ring stroke cleanly so extra-compact 38dp buttons stay crisp and airy
        val ringStroke = (radius * 0.105f).coerceIn(2f * density, 3.6f * density)
        trackPaint.strokeWidth = ringStroke
        progressPaint.strokeWidth = ringStroke

        // Pure white hardware-clipped circle surface
        canvas.drawCircle(cx, cy, radius, bgPaint)
        canvas.drawCircle(cx, cy, radius - (borderPaint.strokeWidth / 2f), borderPaint)

        // Subtle live progress ring
        val ringRadius = (radius - ringStroke * 1.45f).coerceAtLeast(1f)
        arcBounds.set(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)
        canvas.drawArc(arcBounds, -90f, 360f, false, trackPaint)

        if (isMuted) {
            progressPaint.shader = null
            progressPaint.color = Color.parseColor("#FFEF4444")
            progressPaint.alpha = 85
            canvas.drawArc(arcBounds, -90f, 360f, false, progressPaint)
            progressPaint.alpha = 255
        } else if (volumeFraction > 0.001f) {
            if (lastGradientRadius != radius) {
                progressPaint.shader = SweepGradient(
                    cx,
                    cy,
                    intArrayOf(
                        Color.parseColor("#FF2563EB"),
                        Color.parseColor("#FF6366F1"),
                        Color.parseColor("#FF7C3AED"),
                        Color.parseColor("#FF2563EB")
                    ),
                    floatArrayOf(0f, 0.35f, 0.7f, 1f)
                )
                lastGradientRadius = radius
            }
            canvas.drawArc(arcBounds, -90f, 360f * volumeFraction, false, progressPaint)
        }

        // Centered speaker icon scaled harmoniously with button size
        val icon = when {
            isMuted || volumeFraction <= 0.001f -> iconMuted
            volumeFraction < 0.45f -> iconLow
            else -> iconHigh
        } ?: return

        val iconSize = (radius * 0.94f).toInt().coerceAtLeast((16f * density).toInt())
        val left = (cx - iconSize / 2f).toInt()
        val top = (cy - iconSize / 2f).toInt()
        icon.setBounds(left, top, left + iconSize, top + iconSize)
        icon.draw(canvas)
    }
}
