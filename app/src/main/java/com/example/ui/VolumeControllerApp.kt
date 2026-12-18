package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AudioStreamType
import com.example.data.BubbleSize
import com.example.ui.components.ButtonCustomizationCard
import com.example.ui.components.DndNoticeBanner
import com.example.ui.components.HeroFloatingControlCard
import com.example.ui.components.OfflinePrivacyCard
import com.example.ui.components.QuickControlsBar
import com.example.ui.components.StatusPill
import com.example.ui.components.VolumeMixerCard
import kotlinx.coroutines.flow.SharedFlow

@Composable
fun VolumeControllerApp(
    state: VolumeUiState,
    messages: SharedFlow<UserMessage>,
    onToggleFloating: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onVolumeChange: (AudioStreamType, Int) -> Unit,
    onStepMediaVolume: (Int) -> Unit,
    onToggleMute: (AudioStreamType) -> Unit,
    onBubbleSizeChange: (BubbleSize) -> Unit,
    onIdleOpacityChange: (Float) -> Unit,
    onSnapToEdgeChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onResetPosition: () -> Unit,
    onDismissDndBanner: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(messages) {
        messages.collect { msg ->
            val actionLabel = if (msg.isActionableDnd) {
                context.getString(R.string.action_open_dnd_settings)
            } else {
                null
            }
            val result = snackbarHostState.showSnackbar(
                message = context.getString(msg.messageRes),
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && msg.isActionableDnd) {
                onOpenDndSettings()
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.surface,
                    actionColor = MaterialTheme.colorScheme.primaryContainer
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val isExpanded = maxWidth >= 720.dp
            val scrollState = rememberScrollState()
            val media = state.mediaState

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isExpanded) 1040.dp else 600.dp)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        isActive = state.isFloatingActive,
                        needsPermission = !state.canDrawOverlays
                    )
                }

                DndNoticeBanner(
                    visible = state.showDndBanner,
                    onOpenSettings = onOpenDndSettings,
                    onDismiss = onDismissDndBanner
                )

                if (isExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            HeroFloatingControlCard(
                                isFloatingActive = state.isFloatingActive,
                                canDrawOverlays = state.canDrawOverlays,
                                bubbleSize = state.settings.bubbleSize,
                                mediaFraction = media?.fraction ?: 0.5f,
                                isMediaMuted = media?.isMuted ?: false,
                                idleOpacity = state.settings.idleOpacity,
                                onToggleFloating = onToggleFloating,
                                onRequestOverlayPermission = onRequestOverlayPermission,
                                onPreviewTapMute = { onToggleMute(AudioStreamType.MEDIA) }
                            )
                            QuickControlsBar(
                                isMuted = media?.isMuted ?: false,
                                mediaPercent = media?.percent ?: 0,
                                onVolumeDown = { onStepMediaVolume(-1) },
                                onToggleMute = { onToggleMute(AudioStreamType.MEDIA) },
                                onVolumeUp = { onStepMediaVolume(+1) }
                            )
                            ButtonCustomizationCard(
                                settings = state.settings,
                                onBubbleSizeChange = onBubbleSizeChange,
                                onIdleOpacityChange = onIdleOpacityChange,
                                onSnapToEdgeChange = onSnapToEdgeChange,
                                onHapticChange = onHapticChange,
                                onResetPosition = onResetPosition
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            VolumeMixerCard(
                                streams = state.streams,
                                onVolumeChange = onVolumeChange,
                                onToggleMute = onToggleMute
                            )
                            OfflinePrivacyCard()
                        }
                    }
                } else {
                    HeroFloatingControlCard(
                        isFloatingActive = state.isFloatingActive,
                        canDrawOverlays = state.canDrawOverlays,
                        bubbleSize = state.settings.bubbleSize,
                        mediaFraction = media?.fraction ?: 0.5f,
                        isMediaMuted = media?.isMuted ?: false,
                        idleOpacity = state.settings.idleOpacity,
                        onToggleFloating = onToggleFloating,
                        onRequestOverlayPermission = onRequestOverlayPermission,
                        onPreviewTapMute = { onToggleMute(AudioStreamType.MEDIA) }
                    )

                    QuickControlsBar(
                        isMuted = media?.isMuted ?: false,
                        mediaPercent = media?.percent ?: 0,
                        onVolumeDown = { onStepMediaVolume(-1) },
                        onToggleMute = { onToggleMute(AudioStreamType.MEDIA) },
                        onVolumeUp = { onStepMediaVolume(+1) }
                    )

                    VolumeMixerCard(
                        streams = state.streams,
                        onVolumeChange = onVolumeChange,
                        onToggleMute = onToggleMute
                    )

                    ButtonCustomizationCard(
                        settings = state.settings,
                        onBubbleSizeChange = onBubbleSizeChange,
                        onIdleOpacityChange = onIdleOpacityChange,
                        onSnapToEdgeChange = onSnapToEdgeChange,
                        onHapticChange = onHapticChange,
                        onResetPosition = onResetPosition
                    )

                    OfflinePrivacyCard()
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
