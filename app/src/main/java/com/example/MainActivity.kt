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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.VolumeControllerApp
import com.example.ui.VolumeViewModel
import com.example.ui.theme.VolumeControllerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: VolumeViewModel by viewModels()

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Even if denied, the floating overlay service continues to work cleanly on Android 13+.
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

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
                VolumeControllerApp(
                    state = state,
                    messages = viewModel.messages,
                    onToggleFloating = { enable ->
                        if (enable) {
                            requestNotificationPermissionIfNeeded()
                            val started = viewModel.setFloatingEnabled(true)
                            if (!started && !Settings.canDrawOverlays(this)) {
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
                    onVolumeChange = viewModel::setStreamVolume,
                    onStepMediaVolume = viewModel::stepMediaVolume,
                    onToggleMute = viewModel::toggleMute,
                    onBubbleSizeChange = viewModel::setBubbleSize,
                    onIdleOpacityChange = viewModel::setIdleOpacity,
                    onSnapToEdgeChange = viewModel::setSnapToEdge,
                    onHapticChange = viewModel::setHapticFeedback,
                    onResetPosition = viewModel::resetFloatingPosition,
                    onDismissDndBanner = viewModel::dismissDndBanner
                )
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
