package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight, synchronous SharedPreferences repository so the floating overlay service can
 * restore saved coordinates on the very first frame without any async flicker.
 */
class VolumePreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<OverlaySettings> = _settings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = readSettings()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun readSettings(): OverlaySettings {
        val rawOpacity = prefs.getFloat(KEY_IDLE_OPACITY, 0.85f)
        return OverlaySettings(
            isEnabled = prefs.getBoolean(KEY_ENABLED, false),
            posX = prefs.getInt(KEY_POS_X, OverlaySettings.UNSET_POSITION),
            posY = prefs.getInt(KEY_POS_Y, OverlaySettings.UNSET_POSITION),
            bubbleSize = BubbleSize.fromPrefValue(prefs.getString(KEY_BUBBLE_SIZE, null)),
            idleOpacity = rawOpacity.coerceIn(0.45f, 1.0f),
            snapToEdge = prefs.getBoolean(KEY_SNAP_TO_EDGE, true),
            hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true)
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
        prefs.edit().putString(KEY_BUBBLE_SIZE, size.prefValue).apply()
        _settings.value = readSettings()
    }

    fun setIdleOpacity(opacity: Float) {
        prefs.edit().putFloat(KEY_IDLE_OPACITY, opacity.coerceIn(0.45f, 1.0f)).apply()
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
        private const val KEY_IDLE_OPACITY = "floating_idle_opacity"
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
