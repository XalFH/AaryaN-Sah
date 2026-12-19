package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.VolumeControllerApp
import com.example.ui.VolumeViewModel
import com.example.ui.components.AnimatedSplashScreen
import com.example.ui.theme.VolumeControllerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: VolumeViewModel by viewModels()

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Floating overlay service works cleanly even if notification permission is declined.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            var showSplash by rememberSaveable { mutableStateOf(true) }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.onAppResumed()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            VolumeControllerTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    VolumeControllerApp(
                        state = state,
                        messages = viewModel.messages,
                        onToggleFloating = { enable ->
                            if (enable) {
                                requestNotificationPermissionIfNeeded()
                                val started = viewModel.setFloatingEnabled(true)
                                if (!started && !Settings.canDrawOverlays(this@MainActivity)) {
                                    openOverlayPermissionSettings()
                                }
                            } else {
                                viewModel.setFloatingEnabled(false)
                            }
                        },
                        onRequestOverlayPermission = {
                            viewModel.markPendingOverlayPermission()
                            openOverlayPermissionSettings()
                        },
                        onOpenDndSettings = { openDndPolicySettings() },
                        onVolumeChange = { stream, value ->
                            viewModel.setStreamVolume(stream, value, flushImmediately = false)
                        },
                        onVolumeFinished = { stream, value ->
                            viewModel.setStreamVolume(stream, value, flushImmediately = true)
                        },
                        onStepMediaVolume = viewModel::stepMediaVolume,
                        onToggleMute = viewModel::toggleMute,
                        onBubbleSizeChange = viewModel::setBubbleSize,
                        onBubbleSizeDpChange = viewModel::setBubbleSizeDp,
                        onIdleOpacityChange = viewModel::setIdleOpacity,
                        onPanelOpacityChange = viewModel::setPanelOpacity,
                        onBatterySaverChange = viewModel::setBatterySaverEnabled,
                        onSnapToEdgeChange = viewModel::setSnapToEdge,
                        onHapticChange = viewModel::setHapticFeedback,
                        onResetPosition = viewModel::resetFloatingPosition,
                        onDismissDndBanner = viewModel::dismissDndBanner
                    )

                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(animationSpec = tween(260)) +
                            scaleOut(targetScale = 1.04f, animationSpec = tween(260))
                    ) {
                        AnimatedSplashScreen(
                            onFinished = { showSplash = false }
                        )
                    }
                }
            }
        }
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) }
        }
    }

    private fun openDndPolicySettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        runCatching { startActivity(intent) }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
