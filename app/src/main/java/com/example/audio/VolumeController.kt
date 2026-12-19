package com.example.audio

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.AudioStreamType
import com.example.data.StreamVolumeState
import com.example.data.VolumePreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

sealed interface VolumeActionResult {
    data object Success : VolumeActionResult
    data class DndRestricted(val stream: AudioStreamType) : VolumeActionResult
    data class Error(val message: String?) : VolumeActionResult
}

/**
 * Native Android AudioManager wrapper handling real system volume reads/writes,
 * safe DND checks, pre-mute level restoration, and hardware button live observation.
 */
class VolumeController(
    context: Context,
    private val preferences: VolumePreferences = VolumePreferences.getInstance(context)
) {
    private val appContext = context.applicationContext
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun readAllStreams(): Map<AudioStreamType, StreamVolumeState> {
        val dndAccess = hasDndAccess()
        val ringerMode = audioManager.ringerMode
        return AudioStreamType.entries.associateWith { type ->
            val min = getMinVolume(type)
            val max = audioManager.getStreamMaxVolume(type.streamConstant).coerceAtLeast(min + 1)
            val current = audioManager.getStreamVolume(type.streamConstant).coerceIn(min, max)
            val systemMuted = isStreamMutedSafely(type)
            val isMuted = current <= min || systemMuted
            val isDndRestricted = !dndAccess &&
                (type == AudioStreamType.RINGTONE || type == AudioStreamType.NOTIFICATION) &&
                ringerMode != AudioManager.RINGER_MODE_NORMAL
            if (!isMuted && current > min) {
                preferences.saveLastNonZeroVolume(type, current)
            }
            StreamVolumeState(
                type = type,
                current = current,
                min = min,
                max = max,
                isMuted = isMuted,
                isDndRestricted = isDndRestricted
            )
        }
    }

    fun readStream(type: AudioStreamType): StreamVolumeState {
        return readAllStreams().getValue(type)
    }

    fun setStreamVolume(
        type: AudioStreamType,
        targetVolume: Int,
        showSystemUi: Boolean = false
    ): VolumeActionResult {
        val min = getMinVolume(type)
        val max = audioManager.getStreamMaxVolume(type.streamConstant).coerceAtLeast(min + 1)
        val clamped = targetVolume.coerceIn(min, max)
        val flags = if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0
        return try {
            if (clamped > min) {
                preferences.saveLastNonZeroVolume(type, clamped)
                if (isStreamMutedSafely(type)) {
                    audioManager.adjustStreamVolume(
                        type.streamConstant,
                        AudioManager.ADJUST_UNMUTE,
                        0
                    )
                }
            }
            audioManager.setStreamVolume(type.streamConstant, clamped, flags)
            VolumeActionResult.Success
        } catch (_: SecurityException) {
            VolumeActionResult.DndRestricted(type)
        } catch (e: RuntimeException) {
            VolumeActionResult.Error(e.message)
        }
    }

    fun adjustStreamVolume(
        type: AudioStreamType,
        delta: Int,
        showSystemUi: Boolean = false
    ): VolumeActionResult {
        val state = readStream(type)
        val next = (state.current + delta).coerceIn(state.min, state.max)
        return setStreamVolume(type, next, showSystemUi)
    }

    fun toggleMute(type: AudioStreamType): VolumeActionResult {
        val state = readStream(type)
        return if (!state.isMuted && state.current > state.min) {
            preferences.saveLastNonZeroVolume(type, state.current)
            muteStream(type, state.min)
        } else {
            val defaultRestore = ((state.max - state.min) * 0.5f).toInt().coerceAtLeast(state.min + 1)
            val restoreLevel = preferences.getLastNonZeroVolume(type, defaultRestore)
                .coerceIn(state.min + 1, state.max)
            unmuteStream(type, restoreLevel)
        }
    }

    private fun muteStream(type: AudioStreamType, min: Int): VolumeActionResult {
        return try {
            if (type == AudioStreamType.ALARM && min > 0) {
                // On devices where Alarm min volume is 1, lower cleanly to min
                audioManager.setStreamVolume(type.streamConstant, min, 0)
            } else {
                audioManager.setStreamVolume(type.streamConstant, min, 0)
                if (min == 0) {
                    runCatching {
                        audioManager.adjustStreamVolume(
                            type.streamConstant,
                            AudioManager.ADJUST_MUTE,
                            0
                        )
                    }
                }
            }
            VolumeActionResult.Success
        } catch (_: SecurityException) {
            VolumeActionResult.DndRestricted(type)
        } catch (e: RuntimeException) {
            VolumeActionResult.Error(e.message)
        }
    }

    private fun unmuteStream(type: AudioStreamType, restoreLevel: Int): VolumeActionResult {
        return try {
            if (isStreamMutedSafely(type)) {
                runCatching {
                    audioManager.adjustStreamVolume(
                        type.streamConstant,
                        AudioManager.ADJUST_UNMUTE,
                        0
                    )
                }
            }
            audioManager.setStreamVolume(type.streamConstant, restoreLevel, 0)
            VolumeActionResult.Success
        } catch (_: SecurityException) {
            VolumeActionResult.DndRestricted(type)
        } catch (e: RuntimeException) {
            VolumeActionResult.Error(e.message)
        }
    }

    fun getRingerMode(): Int = audioManager.ringerMode

    fun hasDndAccess(): Boolean = notificationManager.isNotificationPolicyAccessGranted

    fun getMinVolume(type: AudioStreamType): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(type.streamConstant)
        } else {
            if (type == AudioStreamType.ALARM) 1 else 0
        }
    }

    private fun isStreamMutedSafely(type: AudioStreamType): Boolean {
        return runCatching {
            audioManager.isStreamMute(type.streamConstant)
        }.getOrDefault(false)
    }

    /**
     * Emits immediately with current state and whenever physical volume buttons or ringer switch
     * alter an Android audio stream.
     * When [lowPowerMode] is true (Battery Saver), skips the broad Settings.System ContentObserver
     * that wakes on unrelated OS setting changes, relying purely on targeted audio broadcasts.
     */
    fun observeVolumeChanges(lowPowerMode: Boolean = false): Flow<Map<AudioStreamType, StreamVolumeState>> = callbackFlow {
        var lastSnapshot = readAllStreams()
        trySend(lastSnapshot)

        fun emitIfChanged() {
            val next = readAllStreams()
            if (next != lastSnapshot) {
                lastSnapshot = next
                trySend(next)
            }
        }

        val handler = Handler(Looper.getMainLooper())
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                emitIfChanged()
            }
        }
        val filter = IntentFilter().apply {
            addAction(ACTION_VOLUME_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        }
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val contentObserver = if (!lowPowerMode) {
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) {
                    emitIfChanged()
                }
            }.also { observer ->
                appContext.contentResolver.registerContentObserver(
                    Settings.System.CONTENT_URI,
                    true,
                    observer
                )
            }
        } else {
            null
        }

        awaitClose {
            runCatching { appContext.unregisterReceiver(receiver) }
            if (contentObserver != null) {
                runCatching { appContext.contentResolver.unregisterContentObserver(contentObserver) }
            }
        }
    }

    companion object {
        const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
    }
}
