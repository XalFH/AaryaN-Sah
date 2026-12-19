package com.example.ui

import android.app.Application
import android.media.AudioManager
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.VolumeActionResult
import com.example.audio.VolumeController
import com.example.data.AudioStreamType
import com.example.data.BubbleSize
import com.example.data.OverlaySettings
import com.example.data.StreamVolumeState
import com.example.data.VolumePreferences
import com.example.service.FloatingVolumeService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class VolumeUiState(
    val streams: Map<AudioStreamType, StreamVolumeState> = emptyMap(),
    val settings: OverlaySettings = OverlaySettings(),
    val canDrawOverlays: Boolean = false,
    val hasDndAccess: Boolean = false,
    val isServiceRunning: Boolean = false,
    val ringerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    val showDndBanner: Boolean = false
) {
    val mediaState: StreamVolumeState?
        get() = streams[AudioStreamType.MEDIA]

    val isFloatingActive: Boolean
        get() = canDrawOverlays && (isServiceRunning || settings.isEnabled)
}

data class UserMessage(
    @StringRes val messageRes: Int,
    val isActionableDnd: Boolean = false
)

/**
 * Coordinates real AudioManager writes on a background conflated IPC worker so rapid slider
 * drags never block the UI thread and trailing system broadcasts never fight user input.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VolumeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferences = VolumePreferences.getInstance(appContext)
    private val volumeController = VolumeController(appContext, preferences)

    private val _permissionsState = MutableStateFlow(
        PermissionSnapshot(
            canDrawOverlays = Settings.canDrawOverlays(appContext),
            hasDndAccess = volumeController.hasDndAccess()
        )
    )
    private val _showDndBanner = MutableStateFlow(false)
    private val _uiState = MutableStateFlow(buildInitialState())
    val uiState: StateFlow<VolumeUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<UserMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<UserMessage> = _messages.asSharedFlow()

    // Per-stream optimistic IPC queue prevents main-thread Binder blocking & echo flicker
    private data class PendingVolumeWrite(val stream: AudioStreamType, val value: Int, val immediate: Boolean)
    private val pendingWriteChannel = Channel<PendingVolumeWrite>(capacity = Channel.CONFLATED)
    private val lastUserWriteMs = ConcurrentHashMap<AudioStreamType, Long>()
    private val optimisticTargets = ConcurrentHashMap<AudioStreamType, Int>()

    private var pendingAutoStartAfterPermission = false

    init {
        // Dedicated background worker coalescing rapid drags without noticeable lag
        viewModelScope.launch(Dispatchers.IO) {
            for (first in pendingWriteChannel) {
                var latest = first
                if (!latest.immediate) {
                    delay(IPC_COALESCE_MS)
                    // Drain any newer write that arrived during the tiny coalescing window
                    while (true) {
                        val next = pendingWriteChannel.tryReceive().getOrNull() ?: break
                        latest = next
                    }
                }
                val result = volumeController.setStreamVolume(latest.stream, latest.value)
                if (result is VolumeActionResult.DndRestricted) {
                    _showDndBanner.value = true
                    _messages.tryEmit(UserMessage(R.string.msg_dnd_blocked, isActionableDnd = true))
                }
                // Release optimistic override slightly after Binder write finishes
                if (latest.immediate) {
                    optimisticTargets.remove(latest.stream)
                }
            }
        }

        val streamFlow = preferences.settings
            .map { it.batterySaverEnabled }
            .distinctUntilChanged()
            .flatMapLatest { lowPower ->
                volumeController.observeVolumeChanges(lowPowerMode = lowPower)
            }

        viewModelScope.launch {
            combine(
                streamFlow,
                preferences.settings,
                FloatingVolumeService.isRunning,
                _permissionsState,
                _showDndBanner
            ) { streams, settings, serviceRunning, perms, showDnd ->
                val mergedStreams = mergeWithOptimisticTargets(streams)
                VolumeUiState(
                    streams = mergedStreams,
                    settings = settings,
                    canDrawOverlays = perms.canDrawOverlays,
                    hasDndAccess = perms.hasDndAccess,
                    isServiceRunning = serviceRunning,
                    ringerMode = volumeController.getRingerMode(),
                    showDndBanner = showDnd && !perms.hasDndAccess
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    private fun mergeWithOptimisticTargets(
        systemStreams: Map<AudioStreamType, StreamVolumeState>
    ): Map<AudioStreamType, StreamVolumeState> {
        val now = System.currentTimeMillis()
        return systemStreams.mapValues { (stream, state) ->
            val writeTime = lastUserWriteMs[stream] ?: 0L
            val target = optimisticTargets[stream]
            if (target != null && (now - writeTime) < ECHO_GRACE_MS) {
                state.copy(
                    current = target.coerceIn(state.min, state.max),
                    isMuted = target <= state.min
                )
            } else {
                optimisticTargets.remove(stream)
                state
            }
        }
    }

    private fun buildInitialState(): VolumeUiState {
        val perms = _permissionsState.value
        return VolumeUiState(
            streams = volumeController.readAllStreams(),
            settings = preferences.settings.value,
            canDrawOverlays = perms.canDrawOverlays,
            hasDndAccess = perms.hasDndAccess,
            isServiceRunning = FloatingVolumeService.isRunning.value,
            ringerMode = volumeController.getRingerMode()
        )
    }

    fun onAppResumed() {
        val canOverlay = Settings.canDrawOverlays(appContext)
        val hasDnd = volumeController.hasDndAccess()
        _permissionsState.value = PermissionSnapshot(canOverlay, hasDnd)
        if (hasDnd) {
            _showDndBanner.value = false
        }

        if (canOverlay && pendingAutoStartAfterPermission) {
            pendingAutoStartAfterPermission = false
            setFloatingEnabled(true)
        } else if (canOverlay && preferences.settings.value.isEnabled && !FloatingVolumeService.isRunning.value) {
            FloatingVolumeService.start(appContext)
        } else if (!canOverlay && preferences.settings.value.isEnabled) {
            preferences.setEnabled(false)
            FloatingVolumeService.stop(appContext)
        }
    }

    fun markPendingOverlayPermission() {
        pendingAutoStartAfterPermission = true
    }

    fun setFloatingEnabled(enabled: Boolean): Boolean {
        if (enabled && !Settings.canDrawOverlays(appContext)) {
            pendingAutoStartAfterPermission = true
            _messages.tryEmit(UserMessage(R.string.msg_overlay_denied))
            return false
        }
        preferences.setEnabled(enabled)
        if (enabled) {
            val started = FloatingVolumeService.start(appContext)
            if (started) {
                _messages.tryEmit(UserMessage(R.string.msg_floating_enabled))
            }
            return started
        } else {
            FloatingVolumeService.stop(appContext)
            _messages.tryEmit(UserMessage(R.string.msg_floating_disabled))
            return true
        }
    }

    /**
     * Immediate optimistic UI update + async background AudioManager write (zero main-thread lag).
     */
    fun setStreamVolume(stream: AudioStreamType, value: Int, flushImmediately: Boolean = false) {
        val currentMap = _uiState.value.streams
        val current = currentMap[stream] ?: return
        val clamped = value.coerceIn(current.min, current.max)
        lastUserWriteMs[stream] = System.currentTimeMillis()
        optimisticTargets[stream] = clamped

        _uiState.value = _uiState.value.copy(
            streams = currentMap.toMutableMap().apply {
                put(stream, current.copy(current = clamped, isMuted = clamped <= current.min))
            }
        )
        pendingWriteChannel.trySend(PendingVolumeWrite(stream, clamped, immediate = flushImmediately))
    }

    fun stepMediaVolume(delta: Int) {
        val current = _uiState.value.streams[AudioStreamType.MEDIA] ?: volumeController.readStream(AudioStreamType.MEDIA)
        setStreamVolume(AudioStreamType.MEDIA, current.current + delta, flushImmediately = true)
    }

    fun toggleMute(stream: AudioStreamType) {
        val wasMuted = _uiState.value.streams[stream]?.isMuted == true
        lastUserWriteMs[stream] = System.currentTimeMillis()
        optimisticTargets.remove(stream)
        viewModelScope.launch(Dispatchers.IO) {
            val result = volumeController.toggleMute(stream)
            if (result is VolumeActionResult.DndRestricted) {
                _showDndBanner.value = true
                _messages.tryEmit(UserMessage(R.string.msg_dnd_blocked, isActionableDnd = true))
            } else if (result is VolumeActionResult.Success && stream == AudioStreamType.MEDIA) {
                _messages.tryEmit(
                    UserMessage(if (wasMuted) R.string.msg_unmuted_all else R.string.msg_muted_all)
                )
            }
            val latest = volumeController.readAllStreams()
            _uiState.value = _uiState.value.copy(
                streams = mergeWithOptimisticTargets(latest),
                ringerMode = volumeController.getRingerMode()
            )
        }
    }

    fun setBubbleSize(size: BubbleSize) {
        preferences.setBubbleSize(size)
    }

    fun setBubbleSizeDp(sizeDp: Int) {
        preferences.setBubbleSizeDp(sizeDp)
    }

    fun setIdleOpacity(opacity: Float) {
        preferences.setIdleOpacity(opacity)
    }

    fun setPanelOpacity(opacity: Float) {
        preferences.setPanelOpacity(opacity)
    }

    fun setBatterySaverEnabled(enabled: Boolean) {
        preferences.setBatterySaverEnabled(enabled)
        _messages.tryEmit(
            UserMessage(if (enabled) R.string.msg_battery_saver_on else R.string.msg_battery_saver_off)
        )
    }

    fun setSnapToEdge(enabled: Boolean) {
        preferences.setSnapToEdge(enabled)
    }

    fun setHapticFeedback(enabled: Boolean) {
        preferences.setHapticFeedback(enabled)
    }

    fun resetFloatingPosition() {
        FloatingVolumeService.resetPosition(appContext)
        _messages.tryEmit(UserMessage(R.string.msg_position_reset))
    }

    fun dismissDndBanner() {
        _showDndBanner.value = false
    }

    private data class PermissionSnapshot(
        val canDrawOverlays: Boolean,
        val hasDndAccess: Boolean
    )

    companion object {
        private const val IPC_COALESCE_MS = 24L
        private const val ECHO_GRACE_MS = 220L
    }
}
