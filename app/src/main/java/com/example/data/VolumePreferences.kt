package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight synchronous SharedPreferences repository storing floating button coordinates,
 * continuous size/opacity, popup panel transparency, Battery Saver backup opacity, and
 * pre-mute audio levels.
 */
class VolumePreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<OverlaySettings> = _settings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val updated = readSettings()
        if (updated != _settings.value) {
            _settings.value = updated
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun readSettings(): OverlaySettings {
        val migratedSizeDp = if (prefs.contains(KEY_BUBBLE_SIZE_DP)) {
            prefs.getInt(KEY_BUBBLE_SIZE_DP, OverlaySettings.DEFAULT_BUBBLE_SIZE_DP)
        } else {
            BubbleSize.fromPrefValue(prefs.getString(KEY_BUBBLE_SIZE, null)).dp
        }
        val rawOpacity = prefs.getFloat(KEY_IDLE_OPACITY, OverlaySettings.DEFAULT_IDLE_OPACITY)
        val rawPanelOpacity = prefs.getFloat(KEY_PANEL_OPACITY, OverlaySettings.DEFAULT_PANEL_OPACITY)
        val batterySaver = prefs.getBoolean(KEY_BATTERY_SAVER, false)
        val rawPreBattery = prefs.getFloat(
            KEY_PRE_BATTERY_SAVER_OPACITY,
            OverlaySettings.DEFAULT_IDLE_OPACITY
        ).coerceIn(0f, 1f)

        return OverlaySettings(
            isEnabled = prefs.getBoolean(KEY_ENABLED, false),
            posX = prefs.getInt(KEY_POS_X, OverlaySettings.UNSET_POSITION),
            posY = prefs.getInt(KEY_POS_Y, OverlaySettings.UNSET_POSITION),
            bubbleSizeDp = migratedSizeDp.coerceIn(
                OverlaySettings.MIN_BUBBLE_SIZE_DP,
                OverlaySettings.MAX_BUBBLE_SIZE_DP
            ),
            idleOpacity = if (batterySaver) {
                rawOpacity.coerceIn(0f, 1f)
            } else {
                rawOpacity.coerceIn(0f, 1f)
            },
            panelOpacity = rawPanelOpacity.coerceIn(
                OverlaySettings.MIN_PANEL_OPACITY,
                OverlaySettings.MAX_PANEL_OPACITY
            ),
            snapToEdge = prefs.getBoolean(KEY_SNAP_TO_EDGE, true),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
            batterySaverEnabled = batterySaver,
            preBatterySaverOpacity = rawPreBattery
        )
    }

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _settings.value = readSettings()
    }

    fun savePosition(x: Int, y: Int) {
        prefs.edit()
            .putInt(KEY_POS_X, x.coerceAtLeast(0))
            .putInt(KEY_POS_Y, y.coerceAtLeast(0))
            .apply()
        _settings.value = readSettings()
    }

    fun resetPosition() {
        prefs.edit()
            .remove(KEY_POS_X)
            .remove(KEY_POS_Y)
            .apply()
        _settings.value = readSettings()
    }

    fun setBubbleSize(size: BubbleSize) {
        setBubbleSizeDp(size.dp)
    }

    fun setBubbleSizeDp(sizeDp: Int) {
        val clamped = sizeDp.coerceIn(
            OverlaySettings.MIN_BUBBLE_SIZE_DP,
            OverlaySettings.MAX_BUBBLE_SIZE_DP
        )
        prefs.edit()
            .putInt(KEY_BUBBLE_SIZE_DP, clamped)
            .putString(
                KEY_BUBBLE_SIZE,
                when {
                    clamped <= 44 -> BubbleSize.COMPACT.prefValue
                    clamped <= 60 -> BubbleSize.STANDARD.prefValue
                    else -> BubbleSize.LARGE.prefValue
                }
            )
            .apply()
        _settings.value = readSettings()
    }

    fun setIdleOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0f, 1f)
        val editor = prefs.edit().putFloat(KEY_IDLE_OPACITY, clamped)
        if (!prefs.getBoolean(KEY_BATTERY_SAVER, false)) {
            editor.putFloat(KEY_PRE_BATTERY_SAVER_OPACITY, clamped)
        }
        editor.apply()
        _settings.value = readSettings()
    }

    fun setPanelOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(
            OverlaySettings.MIN_PANEL_OPACITY,
            OverlaySettings.MAX_PANEL_OPACITY
        )
        prefs.edit().putFloat(KEY_PANEL_OPACITY, clamped).apply()
        _settings.value = readSettings()
    }

    /**
     * Real Battery Saver toggle: remembers exact prior button opacity before dropping it to 10%,
     * and restores the exact prior value when disabled.
     */
    fun setBatterySaverEnabled(enabled: Boolean) {
        val currentEnabled = prefs.getBoolean(KEY_BATTERY_SAVER, false)
        if (currentEnabled == enabled) return

        val editor = prefs.edit()
        if (enabled) {
            val currentOpacity = prefs.getFloat(
                KEY_IDLE_OPACITY,
                OverlaySettings.DEFAULT_IDLE_OPACITY
            ).coerceIn(0f, 1f)
            editor.putFloat(KEY_PRE_BATTERY_SAVER_OPACITY, currentOpacity)
            editor.putFloat(KEY_IDLE_OPACITY, OverlaySettings.BATTERY_SAVER_OPACITY)
            editor.putBoolean(KEY_BATTERY_SAVER, true)
        } else {
            val restoreOpacity = prefs.getFloat(
                KEY_PRE_BATTERY_SAVER_OPACITY,
                OverlaySettings.DEFAULT_IDLE_OPACITY
            ).coerceIn(0f, 1f)
            editor.putFloat(KEY_IDLE_OPACITY, restoreOpacity)
            editor.putBoolean(KEY_BATTERY_SAVER, false)
        }
        editor.apply()
        _settings.value = readSettings()
    }

    fun setSnapToEdge(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SNAP_TO_EDGE, enabled).apply()
        _settings.value = readSettings()
    }

    fun setHapticFeedback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC_FEEDBACK, enabled).apply()
        _settings.value = readSettings()
    }

    fun saveLastNonZeroVolume(stream: AudioStreamType, level: Int) {
        if (level > 0) {
            prefs.edit().putInt(stream.prefKeyLastNonZero, level).apply()
        }
    }

    fun getLastNonZeroVolume(stream: AudioStreamType, fallback: Int): Int {
        val stored = prefs.getInt(stream.prefKeyLastNonZero, -1)
        return if (stored > 0) stored else fallback.coerceAtLeast(1)
    }

    companion object {
        private const val PREFS_NAME = "volume_controller_prefs"
        private const val KEY_ENABLED = "floating_enabled"
        private const val KEY_POS_X = "floating_pos_x"
        private const val KEY_POS_Y = "floating_pos_y"
        private const val KEY_BUBBLE_SIZE = "floating_bubble_size"
        private const val KEY_BUBBLE_SIZE_DP = "floating_bubble_size_dp"
        private const val KEY_IDLE_OPACITY = "floating_idle_opacity"
        private const val KEY_PANEL_OPACITY = "floating_panel_opacity"
        private const val KEY_BATTERY_SAVER = "battery_saver_enabled"
        private const val KEY_PRE_BATTERY_SAVER_OPACITY = "pre_battery_saver_opacity"
        private const val KEY_SNAP_TO_EDGE = "floating_snap_to_edge"
        private const val KEY_HAPTIC_FEEDBACK = "floating_haptics"

        @Volatile
        private var instance: VolumePreferences? = null

        fun getInstance(context: Context): VolumePreferences {
            return instance ?: synchronized(this) {
                instance ?: VolumePreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}
