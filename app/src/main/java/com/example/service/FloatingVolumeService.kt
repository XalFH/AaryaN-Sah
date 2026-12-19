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
import android.os.HandlerThread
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Foreground overlay service providing:
 * - Ultra-smooth hardware-accelerated draggable floating speaker button (32dp-80dp, 0-100% opacity)
 * - Genuine Battery Saver Mode (10% opacity, skips Settings.System ContentObserver, disables extra animations/haptics)
 * - Translucent frosted-glass popup volume panel with background HandlerThread AudioManager IPC (no slider lag/flicker)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FloatingVolumeService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var ipcThread: HandlerThread
    private lateinit var ipcHandler: Handler

    private lateinit var windowManager: WindowManager
    private lateinit var preferences: VolumePreferences
    private lateinit var volumeController: VolumeController

    private var bubbleView: FloatingBubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var panelBackdrop: FrameLayout? = null
    private var panelCard: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var isPanelVisible = false
    private var isPanelAnimating = false

    private var snapAnimator: ValueAnimator? = null
    private var currentSettings: OverlaySettings = OverlaySettings()
    private var currentStreams: Map<AudioStreamType, StreamVolumeState> = emptyMap()

    // Cached panel views for instant zero-lag updates
    private val streamSeekBars = mutableMapOf<AudioStreamType, SeekBar>()
    private val streamPercentTexts = mutableMapOf<AudioStreamType, TextView>()
    private val streamLabelTexts = mutableMapOf<AudioStreamType, TextView>()
    private val streamMuteButtons = mutableMapOf<AudioStreamType, ImageButton>()
    private val streamLastTouchMs = mutableMapOf<AudioStreamType, Long>()
    private val pendingPanelWrites = mutableMapOf<AudioStreamType, Runnable>()

    private var panelTitleText: TextView? = null
    private var panelCloseBtn: ImageButton? = null
    private var quickDownBtn: FrameLayout? = null
    private var quickUpBtn: FrameLayout? = null
    private var masterMuteChip: TextView? = null
    private var activeDraggingStream: AudioStreamType? = null

    private val idleDimRunnable = Runnable {
        if (!isPanelVisible) {
            val targetAlpha = currentSettings.idleOpacity.coerceIn(0f, 1f)
            if (currentSettings.batterySaverEnabled) {
                bubbleView?.alpha = targetAlpha
            } else {
                bubbleView?.animate()?.cancel()
                bubbleView?.animate()
                    ?.alpha(targetAlpha)
                    ?.setDuration(240L)
                    ?.start()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        preferences = VolumePreferences.getInstance(this)
        volumeController = VolumeController(this, preferences)
        currentSettings = preferences.settings.value

        ipcThread = HandlerThread("FoxxyVolumeIPC").apply { start() }
        ipcHandler = Handler(ipcThread.looper)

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
                moveBubbleToDefaultPosition(animate = !currentSettings.batterySaverEnabled)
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
        pendingPanelWrites.values.forEach { ipcHandler.removeCallbacks(it) }
        pendingPanelWrites.clear()
        snapAnimator?.cancel()
        hidePanel(immediate = true)
        removeFloatingBubble()
        ipcThread.quitSafely()
        serviceScope.cancel()
    }

    private fun enqueueStreamVolumeWrite(stream: AudioStreamType, targetVolume: Int, immediate: Boolean = false) {
        streamLastTouchMs[stream] = System.currentTimeMillis()
        pendingPanelWrites.remove(stream)?.let { ipcHandler.removeCallbacks(it) }
        val writeRunnable = Runnable {
            val result = volumeController.setStreamVolume(stream, targetVolume)
            if (result is VolumeActionResult.DndRestricted) {
                mainHandler.post {
                    Toast.makeText(this, R.string.overlay_dnd_required, Toast.LENGTH_SHORT).show()
                }
            }
        }
        pendingPanelWrites[stream] = writeRunnable
        if (immediate) {
            ipcHandler.post(writeRunnable)
        } else {
            ipcHandler.postDelayed(writeRunnable, PANEL_IPC_COALESCE_MS)
        }
    }

    private fun observeState() {
        serviceScope.launch {
            preferences.settings
                .map { it.batterySaverEnabled }
                .distinctUntilChanged()
                .flatMapLatest { lowPower ->
                    volumeController.observeVolumeChanges(lowPowerMode = lowPower)
                }
                .collect { streams ->
                    currentStreams = streams
                    updateBubbleVisual()
                    updatePanelViews()
                }
        }

        serviceScope.launch {
            preferences.settings.collect { settings ->
                val prev = currentSettings
                currentSettings = settings

                if (settings.bubbleSizeDp != prev.bubbleSizeDp) {
                    applyBubbleSize(settings.bubbleSizeDp)
                }
                if (prev.hasCustomPosition && !settings.hasCustomPosition) {
                    moveBubbleToDefaultPosition(animate = !settings.batterySaverEnabled)
                }
                if (settings.batterySaverEnabled != prev.batterySaverEnabled) {
                    bubbleView?.setLowPowerMode(settings.batterySaverEnabled)
                    updateNotificationText(settings.batterySaverEnabled)
                    if (isPanelVisible) {
                        applyPanelBlurAndOpacity()
                    }
                }
                if (settings.idleOpacity != prev.idleOpacity && !isPanelVisible) {
                    applyBubbleIdleAlphaImmediate()
                }
                if (settings.panelOpacity != prev.panelOpacity && isPanelVisible) {
                    applyPanelBlurAndOpacity()
                }
            }
        }
    }

    private fun applyBubbleIdleAlphaImmediate() {
        mainHandler.removeCallbacks(idleDimRunnable)
        val view = bubbleView ?: return
        view.animate().cancel()
        view.alpha = currentSettings.idleOpacity.coerceIn(0f, 1f)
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

    private fun buildNotification(batterySaver: Boolean): Notification {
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

        val contentText = getString(
            if (batterySaver) R.string.notif_text_battery_saver else R.string.notif_text
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_volume_notif)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.notif_action_open), openPending)
            .addAction(0, getString(R.string.notif_action_stop), stopPending)
            .build()
    }

    private fun updateNotificationText(batterySaver: Boolean) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(batterySaver))
    }

    private fun startForegroundSafe() {
        val notification = buildNotification(currentSettings.batterySaverEnabled)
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

    private fun bubbleViewSizePx(): Int = dp(currentSettings.bubbleSizeDp)

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingBubble() {
        if (bubbleView != null) return

        val view = FloatingBubbleView(this).apply {
            setLowPowerMode(currentSettings.batterySaverEnabled)
            alpha = currentSettings.idleOpacity.coerceIn(0f, 1f)
        }
        val sizePx = bubbleViewSizePx()
        val (screenW, screenH) = getUsableScreenSize()

        val initialX = if (currentSettings.hasCustomPosition) {
            currentSettings.posX.coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
        } else {
            (screenW - sizePx - dp(6)).coerceAtLeast(0)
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
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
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
                    val wakeAlpha = maxOf(currentSettings.idleOpacity, 0.85f)
                    if (currentSettings.batterySaverEnabled) {
                        v.alpha = wakeAlpha
                    } else {
                        v.animate().cancel()
                        v.animate().alpha(wakeAlpha).setDuration(90L).start()
                    }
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
                        val nextX = (startX + dx.roundToInt()).coerceIn(0, (w - params.width).coerceAtLeast(0))
                        val nextY = (startY + dy.roundToInt()).coerceIn(
                            dp(24),
                            (h - params.height - dp(24)).coerceAtLeast(dp(24))
                        )
                        if (nextX != params.x || nextY != params.y) {
                            params.x = nextX
                            params.y = nextY
                            runCatching { windowManager.updateViewLayout(view, params) }
                        }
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
                            if (currentSettings.batterySaverEnabled) {
                                params.x = targetX
                                runCatching { windowManager.updateViewLayout(view, params) }
                                preferences.savePosition(params.x, params.y)
                            } else {
                                animateBubbleX(targetX)
                            }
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
            duration = 200L
            interpolator = DecelerateInterpolator(1.7f)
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
        val targetX = (w - params.width - dp(6)).coerceAtLeast(0)
        val targetY = (h * 0.42f).roundToInt().coerceIn(dp(28), (h - params.height - dp(48)).coerceAtLeast(dp(28)))
        if (animate) {
            snapAnimator?.cancel()
            val startX = params.x
            val startY = params.y
            snapAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 220L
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
        val centerX = params.x + params.width / 2
        val centerY = params.y + params.height / 2
        params.width = newPx
        params.height = newPx
        params.x = centerX - newPx / 2
        params.y = centerY - newPx / 2
        clampBubbleWithinBounds()
        view.invalidateOutline()
        view.invalidate()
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
        val delayMs = if (currentSettings.batterySaverEnabled) 1200L else 2400L
        mainHandler.postDelayed(idleDimRunnable, delayMs)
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
        if (isPanelVisible || isPanelAnimating) return
        mainHandler.removeCallbacks(idleDimRunnable)
        bubbleView?.animate()?.cancel()
        bubbleView?.alpha = maxOf(currentSettings.idleOpacity, 0.9f)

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
            setOnClickListener { hidePanel() }
        }

        val card = buildPanelCard()
        val anchorY = bubbleParams?.y ?: (screenH / 3)
        val anchorCenterY = anchorY + (bubbleParams?.height ?: dp(52)) / 2
        val cardEstimatedHeight = dp(385)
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
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )

        panelBackdrop = backdrop
        panelCard = card
        panelParams = params
        isPanelVisible = true

        applyPanelBlurAndOpacity()
        runCatching { windowManager.addView(backdrop, params) }
        updatePanelViews()

        if (currentSettings.batterySaverEnabled) {
            backdrop.alpha = 1f
            card.alpha = 1f
            card.scaleX = 1f
            card.scaleY = 1f
            isPanelAnimating = false
        } else {
            isPanelAnimating = true
            backdrop.alpha = 0f
            card.alpha = 0f
            card.scaleX = 0.90f
            card.scaleY = 0.90f
            card.translationY = dp(10).toFloat()
            backdrop.animate().alpha(1f).setDuration(170L).start()
            card.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .withLayer()
                .setDuration(220L)
                .setInterpolator(OvershootInterpolator(0.8f))
                .withEndAction { isPanelAnimating = false }
                .start()
        }
    }

    private fun applyPanelBlurAndOpacity() {
        val backdrop = panelBackdrop ?: return
        val card = panelCard ?: return
        val params = panelParams ?: return
        val opacity = currentSettings.panelOpacity.coerceIn(
            OverlaySettings.MIN_PANEL_OPACITY,
            OverlaySettings.MAX_PANEL_OPACITY
        )

        val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !currentSettings.batterySaverEnabled &&
            runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (supportsHardwareBlur) {
                params.flags = params.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                params.blurBehindRadius = dp((14 + (1f - opacity) * 18f).roundToInt())
            } else {
                params.flags = params.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                params.blurBehindRadius = 0
            }
            if (backdrop.isAttachedToWindow) {
                runCatching { windowManager.updateViewLayout(backdrop, params) }
            }
        }

        val scrimAlpha = (28 + (1f - opacity) * 62f).roundToInt().coerceIn(24, 92)
        backdrop.setBackgroundColor(Color.argb(scrimAlpha, 12, 16, 36))

        val effectiveFillAlpha = (opacity * 255f).roundToInt().coerceIn(48, 255)
        val topGlass = Color.argb(effectiveFillAlpha, 255, 255, 255)
        val bottomGlass = Color.argb(
            (effectiveFillAlpha * 0.96f).roundToInt().coerceIn(46, 255),
            245,
            247,
            255
        )
        val borderAlpha = if (opacity < 0.65f) 150 else 210
        val borderColor = Color.argb(borderAlpha, 255, 255, 255)

        card.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(topGlass, bottomGlass)
        ).apply {
            cornerRadius = dp(28).toFloat()
            setStroke(dp(1), borderColor)
        }
        card.elevation = if (currentSettings.batterySaverEnabled) dp(8).toFloat() else dp(18).toFloat()

        val isVerySheer = opacity < 0.56f
        val primaryInk = if (isVerySheer) Color.parseColor("#FFFFFFFF") else Color.parseColor("#FF0F172A")
        val shadowColor = if (isVerySheer) Color.argb(145, 0, 0, 0) else Color.TRANSPARENT
        val shadowR = if (isVerySheer) dp(3).toFloat() else 0f

        panelTitleText?.apply {
            setTextColor(primaryInk)
            setShadowLayer(shadowR, 0f, if (isVerySheer) 1f else 0f, shadowColor)
        }
        streamLabelTexts.values.forEach { tv ->
            tv.setTextColor(primaryInk)
            tv.setShadowLayer(shadowR, 0f, if (isVerySheer) 1f else 0f, shadowColor)
        }

        val btnBgColor = if (isVerySheer) {
            Color.argb(150, 255, 255, 255)
        } else {
            Color.argb((190 + opacity * 55).roundToInt().coerceAtMost(245), 241, 244, 252)
        }
        listOfNotNull(quickDownBtn, quickUpBtn).forEach { btn ->
            btn.background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(btnBgColor)
                setStroke(dp(1), Color.argb(95, 255, 255, 255))
            }
        }
        panelCloseBtn?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(btnBgColor)
        }
        updatePanelViews()
    }

    private fun hidePanel(immediate: Boolean = false) {
        val backdrop = panelBackdrop ?: return
        val card = panelCard
        if (isPanelAnimating && !immediate) return

        isPanelVisible = false
        streamSeekBars.clear()
        streamPercentTexts.clear()
        streamLabelTexts.clear()
        streamMuteButtons.clear()
        panelTitleText = null
        panelCloseBtn = null
        quickDownBtn = null
        quickUpBtn = null
        masterMuteChip = null
        panelBackdrop = null
        panelCard = null
        panelParams = null

        if (immediate || currentSettings.batterySaverEnabled) {
            isPanelAnimating = false
            runCatching { windowManager.removeView(backdrop) }
            scheduleIdleDim()
            return
        }

        isPanelAnimating = true
        card?.animate()
            ?.alpha(0f)
            ?.scaleX(0.92f)
            ?.scaleY(0.92f)
            ?.translationY(dp(8).toFloat())
            ?.withLayer()
            ?.setDuration(140L)
            ?.start()
        backdrop.animate()
            .alpha(0f)
            .setDuration(150L)
            .withEndAction {
                isPanelAnimating = false
                runCatching { windowManager.removeView(backdrop) }
                scheduleIdleDim()
            }
            .start()
    }

    private fun buildPanelCard(): LinearLayout {
        val headingTypeface = ResourcesCompat.getFont(this, R.font.plus_jakarta_sans)
            ?: Typeface.DEFAULT
        val monoTypeface = ResourcesCompat.getFont(this, R.font.jetbrains_mono)
            ?: Typeface.MONOSPACE

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(20))
            isClickable = true
            isFocusable = true

            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(14) }

                val titleView = TextView(context).apply {
                    text = getString(R.string.overlay_panel_title)
                    setTextColor(Color.parseColor("#FF0F172A"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                    typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                panelTitleText = titleView

                val muteChip = TextView(context).apply {
                    text = getString(R.string.btn_mute)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    minHeight = dp(36)
                    gravity = Gravity.CENTER
                    setOnClickListener {
                        performHaptic(it)
                        ipcHandler.post {
                            val result = volumeController.toggleMute(AudioStreamType.MEDIA)
                            mainHandler.post { handleVolumeResult(result) }
                        }
                    }
                }
                masterMuteChip = muteChip

                val closeBtn = ImageButton(context).apply {
                    setImageResource(R.drawable.ic_close)
                    contentDescription = getString(R.string.overlay_cd_close_panel)
                    val s = dp(38)
                    layoutParams = LinearLayout.LayoutParams(s, s).apply { marginStart = dp(8) }
                    setOnClickListener {
                        performHaptic(it)
                        hidePanel()
                    }
                }
                panelCloseBtn = closeBtn

                addView(titleView)
                addView(muteChip)
                addView(closeBtn)
            }
            addView(header)

            val quickRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(14) }

                val downBtn = buildQuickStepButton(R.drawable.ic_remove, R.string.overlay_cd_volume_down) {
                    performHaptic(it)
                    val media = currentStreams[AudioStreamType.MEDIA] ?: volumeController.readStream(AudioStreamType.MEDIA)
                    enqueueStreamVolumeWrite(AudioStreamType.MEDIA, (media.current - 1).coerceAtLeast(media.min), immediate = true)
                    updateOptimisticStream(AudioStreamType.MEDIA, (media.current - 1).coerceAtLeast(media.min))
                }
                val upBtn = buildQuickStepButton(R.drawable.ic_add, R.string.overlay_cd_volume_up) {
                    performHaptic(it)
                    val media = currentStreams[AudioStreamType.MEDIA] ?: volumeController.readStream(AudioStreamType.MEDIA)
                    enqueueStreamVolumeWrite(AudioStreamType.MEDIA, (media.current + 1).coerceAtMost(media.max), immediate = true)
                    updateOptimisticStream(AudioStreamType.MEDIA, (media.current + 1).coerceAtMost(media.max))
                }
                quickDownBtn = downBtn
                quickUpBtn = upBtn
                (downBtn.layoutParams as LinearLayout.LayoutParams).marginEnd = dp(10)
                addView(downBtn)
                addView(upBtn)
            }
            addView(quickRow)

            AudioStreamType.entries.forEachIndexed { index, stream ->
                val row = buildStreamRow(stream, headingTypeface, monoTypeface)
                if (index < AudioStreamType.entries.lastIndex) {
                    (row.layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(12)
                }
                addView(row)
            }
        }
    }

    private fun updateOptimisticStream(stream: AudioStreamType, newLevel: Int) {
        val prev = currentStreams[stream] ?: return
        val clamped = newLevel.coerceIn(prev.min, prev.max)
        currentStreams = currentStreams.toMutableMap().apply {
            put(stream, prev.copy(current = clamped, isMuted = clamped <= prev.min))
        }
        updateBubbleVisual()
        updatePanelViews()
    }

    private fun buildQuickStepButton(
        iconRes: Int,
        contentDescRes: Int,
        onClick: (View) -> Unit
    ): FrameLayout {
        return FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f)
            contentDescription = getString(contentDescRes)
            isClickable = true
            isFocusable = true
            setOnClickListener(onClick)

            val icon = ImageView(context).apply {
                setImageResource(iconRes)
                setColorFilter(Color.parseColor("#FF0F172A"))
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
                    setPadding(dp(7), dp(7), dp(7), dp(7))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setOnClickListener {
                        performHaptic(it)
                        ipcHandler.post {
                            val result = volumeController.toggleMute(stream)
                            mainHandler.post { handleVolumeResult(result) }
                        }
                    }
                }
                streamMuteButtons[stream] = streamMuteBtn

                val label = TextView(context).apply {
                    text = getString(stream.labelRes)
                    setTextColor(Color.parseColor("#FF0F172A"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
                    typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(4)
                    }
                }
                streamLabelTexts[stream] = label

                val pct = TextView(context).apply {
                    setTextColor(Color.parseColor("#FF4F46E5"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    typeface = Typeface.create(monoTypeface, Typeface.BOLD)
                    setPadding(dp(9), dp(3), dp(9), dp(3))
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
                    dp(34)
                )
                progressDrawable = ContextCompat.getDrawable(context, R.drawable.overlay_slider_progress)
                thumb = ContextCompat.getDrawable(context, R.drawable.overlay_slider_thumb)
                splitTrack = false
                setPadding(dp(11), 0, dp(11), 0)

                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) {
                            val state = currentStreams[stream] ?: return
                            val target = state.min + progress
                            val pct = ((progress.toFloat() / (state.max - state.min).coerceAtLeast(1)) * 100f).roundToInt()
                            streamPercentTexts[stream]?.text = "$pct%"
                            enqueueStreamVolumeWrite(stream, target, immediate = false)
                        }
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) {
                        activeDraggingStream = stream
                        streamLastTouchMs[stream] = System.currentTimeMillis()
                    }

                    override fun onStopTrackingTouch(bar: SeekBar?) {
                        val state = currentStreams[stream]
                        val finalProgress = bar?.progress ?: 0
                        activeDraggingStream = null
                        streamLastTouchMs[stream] = System.currentTimeMillis()
                        if (state != null) {
                            val target = state.min + finalProgress
                            enqueueStreamVolumeWrite(stream, target, immediate = true)
                            updateOptimisticStream(stream, target)
                        }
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
        val isVerySheer = currentSettings.panelOpacity < 0.56f
        val now = System.currentTimeMillis()

        val media = currentStreams[AudioStreamType.MEDIA]
        masterMuteChip?.let { chip ->
            val muted = media?.isMuted == true
            chip.text = getString(if (muted) R.string.btn_unmute else R.string.btn_mute)
            chip.setTextColor(
                Color.parseColor(if (muted) "#FFFFFFFF" else "#FF4F46E5")
            )
            chip.background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(
                    if (muted) Color.parseColor("#FFEF4444")
                    else Color.argb(if (isVerySheer) 215 else 240, 238, 242, 255)
                )
            }
        }

        AudioStreamType.entries.forEach { stream ->
            val state = currentStreams[stream] ?: return@forEach
            val range = (state.max - state.min).coerceAtLeast(1)
            val bar = streamSeekBars[stream]
            val recentlyTouched = (now - (streamLastTouchMs[stream] ?: 0L)) < ECHO_GRACE_MS

            if (bar != null && activeDraggingStream != stream && !recentlyTouched) {
                if (bar.max != range) bar.max = range
                val desiredProgress = (state.current - state.min).coerceIn(0, range)
                if (bar.progress != desiredProgress) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !currentSettings.batterySaverEnabled) {
                        bar.setProgress(desiredProgress, true)
                    } else {
                        bar.progress = desiredProgress
                    }
                }
            }
            val pctColor = if (state.isMuted) Color.parseColor("#FFDC2626") else Color.parseColor("#FF4338CA")
            if (activeDraggingStream != stream && !recentlyTouched) {
                streamPercentTexts[stream]?.apply {
                    text = if (state.isMuted) "0%" else "${state.percent}%"
                    setTextColor(pctColor)
                    background = GradientDrawable().apply {
                        cornerRadius = dp(9).toFloat()
                        setColor(
                            if (state.isMuted) Color.argb(225, 254, 242, 242)
                            else Color.argb(if (isVerySheer) 215 else 235, 238, 242, 255)
                        )
                    }
                }
            }
            val iconColor = when {
                state.isMuted -> Color.parseColor("#FFEF4444")
                isVerySheer -> Color.WHITE
                else -> Color.parseColor("#FF0F172A")
            }
            streamMuteButtons[stream]?.apply {
                setColorFilter(iconColor)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(
                        if (state.isMuted) Color.argb(210, 254, 242, 242)
                        else Color.argb(if (isVerySheer) 115 else 220, 255, 255, 255)
                    )
                }
            }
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
        if (!currentSettings.hapticFeedback || currentSettings.batterySaverEnabled) return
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
                vibrator.vibrate(VibrationEffect.createOneShot(16L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "volume_controller_floating"
        private const val NOTIFICATION_ID = 4102
        private const val REQ_OPEN_APP = 101
        private const val REQ_STOP_SERVICE = 102
        private const val PANEL_IPC_COALESCE_MS = 22L
        private const val ECHO_GRACE_MS = 220L

        const val ACTION_START = "volume.foxxylabs.app.action.START_FLOATING"
        const val ACTION_STOP = "volume.foxxylabs.app.action.STOP_FLOATING"
        const val ACTION_RESET_POSITION = "volume.foxxylabs.app.action.RESET_POSITION"
        const val ACTION_TOGGLE_PANEL = "volume.foxxylabs.app.action.TOGGLE_PANEL"
        const val ACTION_SHOW_PANEL = "volume.foxxylabs.app.action.SHOW_PANEL"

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
