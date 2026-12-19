package com.example.data

import androidx.annotation.StringRes
import com.example.R

enum class AudioStreamType(
    val streamConstant: Int,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
    val prefKeyLastNonZero: String
) {
    MEDIA(
        streamConstant = android.media.AudioManager.STREAM_MUSIC,
        labelRes = R.string.stream_media,
        descriptionRes = R.string.stream_media_desc,
        prefKeyLastNonZero = "last_non_zero_media"
    ),
    RINGTONE(
        streamConstant = android.media.AudioManager.STREAM_RING,
        labelRes = R.string.stream_ringtone,
        descriptionRes = R.string.stream_ringtone_desc,
        prefKeyLastNonZero = "last_non_zero_ringtone"
    ),
    ALARM(
        streamConstant = android.media.AudioManager.STREAM_ALARM,
        labelRes = R.string.stream_alarm,
        descriptionRes = R.string.stream_alarm_desc,
        prefKeyLastNonZero = "last_non_zero_alarm"
    ),
    NOTIFICATION(
        streamConstant = android.media.AudioManager.STREAM_NOTIFICATION,
        labelRes = R.string.stream_notification,
        descriptionRes = R.string.stream_notification_desc,
        prefKeyLastNonZero = "last_non_zero_notification"
    );

    companion object {
        fun fromStreamConstant(constant: Int): AudioStreamType? =
            entries.firstOrNull { it.streamConstant == constant }
    }
}

enum class BubbleSize(
    val dp: Int,
    val prefValue: String,
    @StringRes val labelRes: Int,
    @StringRes val hintRes: Int
) {
    COMPACT(dp = 38, prefValue = "compact", labelRes = R.string.size_compact, hintRes = R.string.size_compact_hint),
    STANDARD(dp = 54, prefValue = "standard", labelRes = R.string.size_standard, hintRes = R.string.size_standard_hint),
    LARGE(dp = 68, prefValue = "large", labelRes = R.string.size_large, hintRes = R.string.size_large_hint);

    companion object {
        fun fromPrefValue(value: String?): BubbleSize =
            entries.firstOrNull { it.prefValue == value } ?: STANDARD
    }
}

data class StreamVolumeState(
    val type: AudioStreamType,
    val current: Int,
    val min: Int,
    val max: Int,
    val isMuted: Boolean,
    val isDndRestricted: Boolean = false
) {
    val fraction: Float
        get() {
            val range = (max - min).coerceAtLeast(1)
            return ((current - min).toFloat() / range.toFloat()).coerceIn(0f, 1f)
        }

    val percent: Int
        get() = (fraction * 100f).toInt().coerceIn(0, 100)
}

data class OverlaySettings(
    val isEnabled: Boolean = false,
    val posX: Int = UNSET_POSITION,
    val posY: Int = UNSET_POSITION,
    val bubbleSizeDp: Int = DEFAULT_BUBBLE_SIZE_DP,
    val idleOpacity: Float = DEFAULT_IDLE_OPACITY,
    val panelOpacity: Float = DEFAULT_PANEL_OPACITY,
    val snapToEdge: Boolean = true,
    val hapticFeedback: Boolean = true,
    val batterySaverEnabled: Boolean = false,
    val preBatterySaverOpacity: Float = DEFAULT_IDLE_OPACITY
) {
    val hasCustomPosition: Boolean
        get() = posX != UNSET_POSITION && posY != UNSET_POSITION

    val bubbleSize: BubbleSize
        get() = when {
            bubbleSizeDp <= 44 -> BubbleSize.COMPACT
            bubbleSizeDp <= 60 -> BubbleSize.STANDARD
            else -> BubbleSize.LARGE
        }

    companion object {
        const val UNSET_POSITION = -1
        const val MIN_BUBBLE_SIZE_DP = 32
        const val MAX_BUBBLE_SIZE_DP = 80
        const val DEFAULT_BUBBLE_SIZE_DP = 52
        const val DEFAULT_IDLE_OPACITY = 0.85f
        const val BATTERY_SAVER_OPACITY = 0.10f
        const val MIN_PANEL_OPACITY = 0.20f
        const val MAX_PANEL_OPACITY = 1.0f
        const val DEFAULT_PANEL_OPACITY = 0.72f
    }
}
