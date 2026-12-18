package com.example.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.VolumeActionResult
import com.example.audio.VolumeController
import com.example.data.AudioStreamType
import com.example.data.OverlaySettings
import com.example.data.StreamVolumeState
import com.example.data.VolumePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Foreground overlay service displaying the draggable floating speaker button and
 * smooth expandable Material 3 white volume mixer panel over other applications.
 */
class FloatingVolumeService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var preferences: VolumePreferences
    private lateinit var volumeController: VolumeController

    private var bubbleView: FloatingBubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var panelBackdrop: FrameLayout? = null
    private var panelCard: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var isPanelVisible = false

    private var snapAnimator: ValueAnimator? = null
    private var currentSettings: OverlaySettings = OverlaySettings()
    private var currentStreams: Map<AudioStreamType, StreamVolumeState> = emptyMap()

    // Cached references inside the expanded volume panel for instant live updates
    private val streamSeekBars = mutableMapOf<AudioStreamType, SeekBar>()
    private val streamPercentTexts = mutableMapOf<AudioStreamType, TextView>()
    private val streamMuteButtons = mutableMapOf<AudioStreamType, ImageButton>()
    private var activeDraggingStream: AudioStreamType? = null
    private var masterMuteChip: TextView? = null

    private val idleDimRunnable = Runnable {
        if (!isPanelVisible) {
            bubbleView?.animate()
                ?.alpha(currentSettings.idleOpacity)
                ?.setDuration(260L)
                ?.start()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        preferences = VolumePreferences.getInstance(this)
        volumeController = VolumeController(this, preferences)
        currentSettings = preferences.settings.value

        createNotificationChannel()
        startForegroundSafe()

        if (!Settings.canDrawOverlays(this)) {
            preferences.setEnabled(false)
            stopSelf()
            return
        }

        _isRunning.value = true
        showFloatingBubble()
        observeState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                preferences.setEnabled(false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RESET_POSITION -> {
                preferences.resetPosition()
                moveBubbleToDefaultPosition(animate = true)
            }
            ACTION_TOGGLE_PANEL -> {
                if (isPanelVisible) hidePanel() else showPanel()
            }
            ACTION_SHOW_PANEL -> showPanel()
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        clampBubbleWithinBounds()
        if (isPanelVisible) {
            hidePanel(immediate = true)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        mainHandler.removeCallbacks(idleDimRunnable)
        snapAnimator?.cancel()
        hidePanel(immediate = true)
        removeFloatingBubble()
        serviceScope.cancel()
    }

    private fun observeState() {
        serviceScope.launch {
            volumeController.observeVolumeChanges().collect { streams ->
                currentStreams = streams
                updateBubbleVisual()
                updatePanelViews()
            }
        }
        serviceScope.launch {
            preferences.settings.collect { settings ->
                val sizeChanged = settings.bubbleSize != currentSettings.bubbleSize
                val posReset = currentSettings.hasCustomPosition && !settings.hasCustomPosition
                currentSettings = settings
                if (sizeChanged) {
                    applyBubbleSize(settings.bubbleSize.dp)
                }
                if (posReset) {
                    moveBubbleToDefaultPosition(animate = true)
                }
                if (!isPanelVisible) {
                    scheduleIdleDim()
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, FloatingVolumeService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            REQ_STOP_SERVICE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_volume_notif)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.notif_action_open), openPending)
            .addAction(0, getString(R.string.notif_action_stop), stopPending)
            .build()
    }

    private fun startForegroundSafe() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun getUsableScreenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).roundToInt()

    private fun bubbleViewSizePx(): Int = dp(currentSettings.bubbleSize.dp)

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingBubble() {
        if (bubbleView != null) return

        val view = FloatingBubbleView(this)
        val sizePx = bubbleViewSizePx()
        val (screenW, screenH) = getUsableScreenSize()

        val initialX = if (currentSettings.hasCustomPosition) {
            currentSettings.posX.coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
        } else {
            (screenW - sizePx - dp(8)).coerceAtLeast(0)
        }
        val initialY = if (currentSettings.hasCustomPosition) {
            currentSettings.posY.coerceIn(dp(28), (screenH - sizePx - dp(48)).coerceAtLeast(dp(28)))
        } else {
            (screenH * 0.42f).roundToInt().coerceIn(dp(28), (screenH - sizePx - dp(48)).coerceAtLeast(dp(28)))
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    mainHandler.removeCallbacks(idleDimRunnable)
                    v.animate().alpha(1f).setDuration(100L).start()
                    view.setBubblePressed(true)
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    isDragging = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        if (isPanelVisible) hidePanel(immediate = true)
                    }
                    if (isDragging) {
                        val (w, h) = getUsableScreenSize()
                        params.x = (startX + dx.roundToInt()).coerceIn(0, (w - params.width).coerceAtLeast(0))
                        params.y = (startY + dy.roundToInt()).coerceIn(
                            dp(24),
                            (h - params.height - dp(24)).coerceAtLeast(dp(24))
                        )
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.setBubblePressed(false)
                    if (isDragging) {
                        val (w, _) = getUsableScreenSize()
                        if (currentSettings.snapToEdge) {
                            val targetX = if (params.x + params.width / 2 < w / 2) {
                                dp(4)
                            } else {
                                (w - params.width - dp(4)).coerceAtLeast(0)
                            }
                            animateBubbleX(targetX)
                        } else {
                            preferences.savePosition(params.x, params.y)
                        }
                        scheduleIdleDim()
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        performHaptic(view)
                        v.performClick()
                        if (isPanelVisible) hidePanel() else showPanel()
                    }
                    true
                }

                else -> false
            }
        }

        bubbleView = view
        bubbleParams = params
        runCatching { windowManager.addView(view, params) }
        updateBubbleVisual()
        scheduleIdleDim()
    }

    private fun animateBubbleX(targetX: Int) {
        val view = bubbleView ?: return
        val params = bubbleParams ?: return
        snapAnimator?.cancel()
        val startX = params.x
        snapAnimator = ValueAnimator.ofInt(startX, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                runCatching { windowManager.updateViewLayout(view, params) }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    preferences.savePosition(params.x, params.y)
                }
            })
            start()
        }
    }

    private fun moveBubbleToDefaultPosition(animate: Boolean) {
        val view = bubbleView ?: return
        val params = bubbleParams ?: return
        val (w, h) = getUsableScreenSize()
        val targetX = (w - params.width - dp(8)).coerceAtLeast(0)
        val targetY = (h * 0.42f).roundToInt().coerceIn(dp(28), (h - params.height - dp(48)).coerceAtLeast(dp(28)))
        if (animate) {
            snapAnimator?.cancel()
            val startX = params.x
            val startY = params.y
            snapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 240L
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    val f = anim.animatedValue as Float
                    params.x = (startX + (targetX - startX) * f).roundToInt()
                    params.y = (startY + (targetY - startY) * f).roundToInt()
                    runCatching { windowManager.updateViewLayout(view, params) }
                }
                start()
            }
        } else {
            params.x = targetX
            params.y = targetY
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    private fun applyBubbleSize(sizeDp: Int) {
        val view = bubbleView ?: return
        val params = bubbleParams ?: return
        val newPx = dp(sizeDp)
        if (params.width == newPx && params.height == newPx) return
        params.width = newPx
        params.height = newPx
        clampBubbleWithinBounds()
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun clampBubbleWithinBounds() {
        val view = bubbleView ?: return
        val params = bubbleParams ?: return
        val (w, h) = getUsableScreenSize()
        params.x = params.x.coerceIn(0, (w - params.width).coerceAtLeast(0))
        params.y = params.y.coerceIn(dp(24), (h - params.height - dp(24)).coerceAtLeast(dp(24)))
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun scheduleIdleDim() {
        mainHandler.removeCallbacks(idleDimRunnable)
        mainHandler.postDelayed(idleDimRunnable, 2600L)
    }

    private fun removeFloatingBubble() {
        bubbleView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        bubbleView = null
        bubbleParams = null
    }

    private fun updateBubbleVisual() {
        val media = currentStreams[AudioStreamType.MEDIA] ?: return
        bubbleView?.updateVolumeState(media.fraction, media.isMuted)
    }

    private fun showPanel() {
        if (isPanelVisible) return
        mainHandler.removeCallbacks(idleDimRunnable)
        bubbleView?.animate()?.alpha(1f)?.setDuration(120L)?.start()

        val (screenW, screenH) = getUsableScreenSize()
        val panelWidth = (screenW - dp(32)).coerceAtMost(dp(344))

        val backdrop = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    hidePanel()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(Color.argb(38, 15, 23, 42))
            alpha = 0f
            setOnClickListener { hidePanel() }
        }

        val card = buildPanelCard(panelWidth)
        val anchorY = bubbleParams?.y ?: (screenH / 3)
        val anchorCenterY = anchorY + (bubbleParams?.height ?: dp(68)) / 2
        val cardEstimatedHeight = dp(370)
        val topMargin = (anchorCenterY - cardEstimatedHeight / 2)
            .coerceIn(dp(48), (screenH - cardEstimatedHeight - dp(48)).coerceAtLeast(dp(48)))

        val cardLayoutParams = FrameLayout.LayoutParams(
            panelWidth,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            this.topMargin = topMargin
        }
        backdrop.addView(card, cardLayoutParams)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )

        panelBackdrop = backdrop
        panelCard = card
        panelParams = params
        isPanelVisible = true

        runCatching { windowManager.addView(backdrop, params) }
        updatePanelViews()

        card.alpha = 0f
        card.scaleX = 0.88f
        card.scaleY = 0.88f
        backdrop.animate().alpha(1f).setDuration(180L).start()
        card.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(240L)
            .setInterpolator(OvershootInterpolator(0.9f))
            .start()
    }

    private fun hidePanel(immediate: Boolean = false) {
        val backdrop = panelBackdrop ?: return
        val card = panelCard
        isPanelVisible = false
        streamSeekBars.clear()
        streamPercentTexts.clear()
        streamMuteButtons.clear()
        masterMuteChip = null
        panelBackdrop = null
        panelCard = null
        panelParams = null

        if (immediate) {
            runCatching { windowManager.removeView(backdrop) }
            scheduleIdleDim()
            return
        }

        card?.animate()
            ?.alpha(0f)
            ?.scaleX(0.9f)
            ?.scaleY(0.9f)
            ?.setDuration(150L)
            ?.start()
        backdrop.animate()
            .alpha(0f)
            .setDuration(160L)
            .withEndAction {
                runCatching { windowManager.removeView(backdrop) }
                scheduleIdleDim()
            }
            .start()
    }

    private fun buildPanelCard(panelWidth: Int): LinearLayout {
        val headingTypeface = ResourcesCompat.getFont(this, R.font.plus_jakarta_sans)
            ?: Typeface.DEFAULT
        val monoTypeface = ResourcesCompat.getFont(this, R.font.jetbrains_mono)
            ?: Typeface.MONOSPACE

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(this@FloatingVolumeService, R.drawable.overlay_panel_bg)
            elevation = dp(18).toFloat()
            setPadding(dp(20), dp(16), dp(20), dp(18))
            isClickable = true
            isFocusable = true

            // Header row: title + Mute chip + Close button
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }

                val titleView = TextView(context).apply {
                    text = getString(R.string.overlay_panel_title)
                    setTextColor(Color.parseColor("#FF111827"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                    typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }

                val muteChip = TextView(context).apply {
                    text = getString(R.string.btn_mute)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    minHeight = dp(36)
                    gravity = Gravity.CENTER
                    setOnClickListener {
                        performHaptic(it)
                        val result = volumeController.toggleMute(AudioStreamType.MEDIA)
                        handleVolumeResult(result)
                    }
                }
                masterMuteChip = muteChip

                val closeBtn = ImageButton(context).apply {
                    setImageResource(R.drawable.ic_close)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#FFF3F5F9"))
                    }
                    contentDescription = getString(R.string.overlay_cd_close_panel)
                    val s = dp(40)
                    layoutParams = LinearLayout.LayoutParams(s, s).apply { marginStart = dp(8) }
                    setOnClickListener {
                        performHaptic(it)
                        hidePanel()
                    }
                }

                addView(titleView)
                addView(muteChip)
                addView(closeBtn)
            }
            addView(header)

            // Quick Volume Down / Mute / Up buttons
            val quickRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(14) }

                val downBtn = buildQuickStepButton(R.drawable.ic_remove, R.string.overlay_cd_volume_down) {
                    performHaptic(it)
                    handleVolumeResult(volumeController.adjustStreamVolume(AudioStreamType.MEDIA, -1))
                }
                val upBtn = buildQuickStepButton(R.drawable.ic_add, R.string.overlay_cd_volume_up) {
                    performHaptic(it)
                    handleVolumeResult(volumeController.adjustStreamVolume(AudioStreamType.MEDIA, +1))
                }
                (downBtn.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(10)
                addView(downBtn)
                addView(upBtn)
            }
            addView(quickRow)

            // Four real audio stream sliders
            AudioStreamType.entries.forEachIndexed { index, stream ->
                val row = buildStreamRow(stream, headingTypeface, monoTypeface)
                if (index < AudioStreamType.entries.lastIndex) {
                    (row.layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(10)
                }
                addView(row)
            }
        }
    }

    private fun buildQuickStepButton(
        iconRes: Int,
        contentDescRes: Int,
        onClick: (View) -> Unit
    ): FrameLayout {
        return FrameLayout(this).apply {
            background = ContextCompat.getDrawable(this@FloatingVolumeService, R.drawable.overlay_action_btn_bg)
            layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
            contentDescription = getString(contentDescRes)
            isClickable = true
            isFocusable = true
            setOnClickListener(onClick)

            val icon = ImageView(context).apply {
                setImageResource(iconRes)
                layoutParams = FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER)
            }
            addView(icon)
        }
    }

    private fun buildStreamRow(
        stream: AudioStreamType,
        headingTypeface: Typeface,
        monoTypeface: Typeface
    ): LinearLayout {
        val iconRes = when (stream) {
            AudioStreamType.MEDIA -> R.drawable.ic_stream_media
            AudioStreamType.RINGTONE -> R.drawable.ic_stream_ring
            AudioStreamType.ALARM -> R.drawable.ic_stream_alarm
            AudioStreamType.NOTIFICATION -> R.drawable.ic_stream_notification
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            val labelRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                val streamMuteBtn = ImageButton(context).apply {
                    setImageResource(iconRes)
                    background = null
                    contentDescription = "${getString(stream.labelRes)} ${getString(R.string.overlay_cd_mute_toggle)}"
                    val s = dp(36)
                    layoutParams = LinearLayout.LayoutParams(s, s)
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setOnClickListener {
                        performHaptic(it)
                        val result = volumeController.toggleMute(stream)
                        handleVolumeResult(result)
                    }
                }
                streamMuteButtons[stream] = streamMuteBtn

                val label = TextView(context).apply {
                    text = getString(stream.labelRes)
                    setTextColor(Color.parseColor("#FF1F2937"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(4)
                    }
                }

                val pct = TextView(context).apply {
                    setTextColor(Color.parseColor("#FF2563EB"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    typeface = Typeface.create(monoTypeface, Typeface.BOLD)
                    text = "0%"
                }
                streamPercentTexts[stream] = pct

                addView(streamMuteBtn)
                addView(label)
                addView(pct)
            }

            val seekBar = SeekBar(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(32)
                )
                progressDrawable = ContextCompat.getDrawable(context, R.drawable.overlay_slider_progress)
                thumb = ContextCompat.getDrawable(context, R.drawable.overlay_slider_thumb)
                splitTrack = false
                setPadding(dp(10), 0, dp(10), 0)

                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) {
                            val state = currentStreams[stream] ?: return
                            val target = state.min + progress
                            val result = volumeController.setStreamVolume(stream, target)
                            if (result is VolumeActionResult.DndRestricted) {
                                handleVolumeResult(result)
                            } else {
                                val pct = ((progress.toFloat() / (state.max - state.min).coerceAtLeast(1)) * 100f).roundToInt()
                                streamPercentTexts[stream]?.text = "$pct%"
                            }
                        }
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) {
                        activeDraggingStream = stream
                    }

                    override fun onStopTrackingTouch(bar: SeekBar?) {
                        activeDraggingStream = null
                        updatePanelViews()
                    }
                })
            }
            streamSeekBars[stream] = seekBar

            addView(labelRow)
            addView(seekBar)
        }
    }

    private fun updatePanelViews() {
        if (!isPanelVisible) return

        val media = currentStreams[AudioStreamType.MEDIA]
        masterMuteChip?.let { chip ->
            val muted = media?.isMuted == true
            chip.text = getString(if (muted) R.string.btn_unmute else R.string.btn_mute)
            chip.setTextColor(
                Color.parseColor(if (muted) "#FFFFFFFF" else "#FF4F46E5")
            )
            chip.background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor(if (muted) "#FFEF4444" else "#FFEEF2FF"))
            }
        }

        AudioStreamType.entries.forEach { stream ->
            val state = currentStreams[stream] ?: return@forEach
            val range = (state.max - state.min).coerceAtLeast(1)
            val bar = streamSeekBars[stream]
            if (bar != null && activeDraggingStream != stream) {
                bar.max = range
                bar.progress = (state.current - state.min).coerceIn(0, range)
            }
            streamPercentTexts[stream]?.apply {
                text = if (state.isMuted) "0%" else "${state.percent}%"
                setTextColor(
                    Color.parseColor(if (state.isMuted) "#FFEF4444" else "#FF4F46E5")
                )
            }
            streamMuteButtons[stream]?.setColorFilter(
                Color.parseColor(if (state.isMuted) "#FFEF4444" else "#FF111827")
            )
        }
    }

    private fun handleVolumeResult(result: VolumeActionResult) {
        if (result is VolumeActionResult.DndRestricted) {
            Toast.makeText(this, R.string.overlay_dnd_required, Toast.LENGTH_SHORT).show()
        }
        currentStreams = volumeController.readAllStreams()
        updateBubbleVisual()
        updatePanelViews()
    }

    private fun performHaptic(view: View) {
        if (!currentSettings.hapticFeedback) return
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "volume_controller_floating"
        private const val NOTIFICATION_ID = 4102
        private const val REQ_OPEN_APP = 101
        private const val REQ_STOP_SERVICE = 102

        const val ACTION_START = "com.example.action.START_FLOATING"
        const val ACTION_STOP = "com.example.action.STOP_FLOATING"
        const val ACTION_RESET_POSITION = "com.example.action.RESET_POSITION"
        const val ACTION_TOGGLE_PANEL = "com.example.action.TOGGLE_PANEL"
        const val ACTION_SHOW_PANEL = "com.example.action.SHOW_PANEL"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, FloatingVolumeService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
            return true
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingVolumeService::class.java)
            context.stopService(intent)
        }

        fun resetPosition(context: Context) {
            VolumePreferences.getInstance(context).resetPosition()
            if (_isRunning.value) {
                val intent = Intent(context, FloatingVolumeService::class.java).apply {
                    action = ACTION_RESET_POSITION
                }
                context.startService(intent)
            }
        }
    }
}
