package com.example

import android.content.Context
import android.media.AudioManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.audio.VolumeActionResult
import com.example.audio.VolumeController
import com.example.data.AudioStreamType
import com.example.data.BubbleSize
import com.example.data.OverlaySettings
import com.example.data.StreamVolumeState
import com.example.data.VolumePreferences
import com.example.ui.UserMessage
import com.example.ui.VolumeControllerApp
import com.example.ui.VolumeUiState
import com.example.ui.theme.VolumeControllerTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class VolumeControllerRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var prefs: VolumePreferences
    private lateinit var controller: VolumeController

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs = VolumePreferences.getInstance(context)
        prefs.resetPosition()
        prefs.setEnabled(false)
        prefs.setBubbleSize(BubbleSize.STANDARD)
        prefs.setIdleOpacity(0.85f)
        prefs.setSnapToEdge(true)
        prefs.setHapticFeedback(true)
        controller = VolumeController(context, prefs)
    }

    @Test
    fun `preferences persist and reset floating button position and style`() {
        assertFalse(prefs.settings.value.hasCustomPosition)

        prefs.savePosition(120, 460)
        prefs.setBubbleSize(BubbleSize.LARGE)
        prefs.setIdleOpacity(0.6f)
        prefs.setSnapToEdge(false)
        prefs.setEnabled(true)

        val updated = prefs.settings.value
        assertTrue(updated.hasCustomPosition)
        assertEquals(120, updated.posX)
        assertEquals(460, updated.posY)
        assertEquals(BubbleSize.LARGE, updated.bubbleSize)
        assertEquals(0.6f, updated.idleOpacity, 0.001f)
        assertFalse(updated.snapToEdge)
        assertTrue(updated.isEnabled)

        prefs.resetPosition()
        assertFalse(prefs.settings.value.hasCustomPosition)
    }

    @Test
    fun `audio controller reads adjusts mutes and restores media volume`() {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxMedia = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(10)
        val initialLevel = (maxMedia / 2).coerceAtLeast(2)

        assertEquals(
            VolumeActionResult.Success,
            controller.setStreamVolume(AudioStreamType.MEDIA, initialLevel)
        )
        assertEquals(initialLevel, controller.readStream(AudioStreamType.MEDIA).current)

        assertEquals(
            VolumeActionResult.Success,
            controller.adjustStreamVolume(AudioStreamType.MEDIA, 1)
        )
        assertEquals(initialLevel + 1, controller.readStream(AudioStreamType.MEDIA).current)

        assertEquals(
            VolumeActionResult.Success,
            controller.toggleMute(AudioStreamType.MEDIA)
        )
        assertTrue(controller.readStream(AudioStreamType.MEDIA).isMuted)

        assertEquals(
            VolumeActionResult.Success,
            controller.toggleMute(AudioStreamType.MEDIA)
        )
        val restored = controller.readStream(AudioStreamType.MEDIA)
        assertFalse(restored.isMuted)
        assertEquals(initialLevel + 1, restored.current)
    }

    @Test
    fun `main screen renders four streams and responds to quick controls`() {
        var upClicked = false
        var downClicked = false
        var muteClicked = false

        val fakeState = VolumeUiState(
            streams = mapOf(
                AudioStreamType.MEDIA to StreamVolumeState(AudioStreamType.MEDIA, 8, 0, 15, false),
                AudioStreamType.RINGTONE to StreamVolumeState(AudioStreamType.RINGTONE, 5, 0, 7, false),
                AudioStreamType.ALARM to StreamVolumeState(AudioStreamType.ALARM, 6, 1, 7, false),
                AudioStreamType.NOTIFICATION to StreamVolumeState(AudioStreamType.NOTIFICATION, 4, 0, 7, false)
            ),
            settings = OverlaySettings(isEnabled = true),
            canDrawOverlays = true,
            isServiceRunning = true
        )

        composeRule.setContent {
            VolumeControllerTheme {
                VolumeControllerApp(
                    state = fakeState,
                    messages = MutableSharedFlow<UserMessage>(),
                    onToggleFloating = {},
                    onRequestOverlayPermission = {},
                    onOpenDndSettings = {},
                    onVolumeChange = { _, _ -> },
                    onStepMediaVolume = { delta ->
                        if (delta > 0) upClicked = true else downClicked = true
                    },
                    onToggleMute = { muteClicked = true },
                    onBubbleSizeChange = {},
                    onIdleOpacityChange = {},
                    onSnapToEdgeChange = {},
                    onHapticChange = {},
                    onResetPosition = {},
                    onDismissDndBanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Volume Controller").assertIsDisplayed()
        composeRule.onNodeWithTag("status_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("stream_row_media").assertIsDisplayed()
        composeRule.onNodeWithTag("stream_row_ringtone").assertIsDisplayed()
        composeRule.onNodeWithTag("stream_row_alarm").assertIsDisplayed()
        composeRule.onNodeWithTag("stream_row_notification").assertIsDisplayed()

        composeRule.onNodeWithTag("quick_volume_up_button").performClick()
        composeRule.onNodeWithTag("quick_volume_down_button").performClick()
        composeRule.onNodeWithTag("quick_mute_button").performClick()

        assertTrue(upClicked)
        assertTrue(downClicked)
        assertTrue(muteClicked)
    }
}
