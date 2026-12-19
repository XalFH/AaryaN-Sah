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
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

    private var pendingAutoStartAfterPermission = false

    init {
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
                VolumeUiState(
                    streams = streams,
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

    fun setStreamVolume(stream: AudioStreamType, value: Int) {
        handleActionResult(volumeController.setStreamVolume(stream, value))
    }

    fun stepMediaVolume(delta: Int) {
        handleActionResult(volumeController.adjustStreamVolume(AudioStreamType.MEDIA, delta))
    }

    fun toggleMute(stream: AudioStreamType) {
        val wasMuted = _uiState.value.streams[stream]?.isMuted == true
        val result = volumeController.toggleMute(stream)
        handleActionResult(result)
        if (result is VolumeActionResult.Success && stream == AudioStreamType.MEDIA) {
            _messages.tryEmit(
                UserMessage(if (wasMuted) R.string.msg_unmuted_all else R.string.msg_muted_all)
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

    private fun handleActionResult(result: VolumeActionResult) {
        if (result is VolumeActionResult.DndRestricted) {
            _showDndBanner.value = true
            _messages.tryEmit(UserMessage(R.string.msg_dnd_blocked, isActionableDnd = true))
        }
        val latest = volumeController.readAllStreams()
        _uiState.value = _uiState.value.copy(
            streams = latest,
            ringerMode = volumeController.getRingerMode()
        )
    }

    private data class PermissionSnapshot(
        val canDrawOverlays: Boolean,
        val hasDndAccess: Boolean
    )
}
