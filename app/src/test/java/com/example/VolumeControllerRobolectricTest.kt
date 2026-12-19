package com.example

import android.content.Context
import android.media.AudioManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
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
import com.example.ui.components.AnimatedSplashScreen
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
        prefs.setBatterySaverEnabled(false)
        prefs.resetPosition()
        prefs.setEnabled(false)
        prefs.setBubbleSizeDp(OverlaySettings.DEFAULT_BUBBLE_SIZE_DP)
        prefs.setIdleOpacity(0.85f)
        prefs.setPanelOpacity(OverlaySettings.DEFAULT_PANEL_OPACITY)
        prefs.setSnapToEdge(true)
        prefs.setHapticFeedback(true)
        controller = VolumeController(context, prefs)
    }

    @Test
    fun `package name is updated to volume foxxylabs app`() {
        assertEquals("volume.foxxylabs.app", context.packageName)
    }

    @Test
    fun `preferences persist continuous size opacity panel opacity and position`() {
        assertFalse(prefs.settings.value.hasCustomPosition)

        prefs.savePosition(120, 460)
        prefs.setBubbleSizeDp(34)
        prefs.setIdleOpacity(0.0f)
        prefs.setPanelOpacity(0.45f)
        prefs.setSnapToEdge(false)
        prefs.setEnabled(true)

        val updated = prefs.settings.value
        assertTrue(updated.hasCustomPosition)
        assertEquals(120, updated.posX)
        assertEquals(460, updated.posY)
        assertEquals(34, updated.bubbleSizeDp)
        assertEquals(BubbleSize.COMPACT, updated.bubbleSize)
        assertEquals(0.0f, updated.idleOpacity, 0.001f)
        assertEquals(0.45f, updated.panelOpacity, 0.001f)
        assertFalse(updated.snapToEdge)
        assertTrue(updated.isEnabled)

        // Clamping check
        prefs.setBubbleSizeDp(10)
        assertEquals(OverlaySettings.MIN_BUBBLE_SIZE_DP, prefs.settings.value.bubbleSizeDp)
        prefs.setBubbleSizeDp(200)
        assertEquals(OverlaySettings.MAX_BUBBLE_SIZE_DP, prefs.settings.value.bubbleSizeDp)

        prefs.resetPosition()
        assertFalse(prefs.settings.value.hasCustomPosition)
    }

    @Test
    fun `battery saver drops opacity to 10 percent and restores previous opacity`() {
        prefs.setIdleOpacity(0.78f)
        assertEquals(0.78f, prefs.settings.value.idleOpacity, 0.001f)
        assertFalse(prefs.settings.value.batterySaverEnabled)

        prefs.setBatterySaverEnabled(true)
        assertTrue(prefs.settings.value.batterySaverEnabled)
        assertEquals(0.10f, prefs.settings.value.idleOpacity, 0.001f)
        assertEquals(0.78f, prefs.settings.value.preBatterySaverOpacity, 0.001f)

        prefs.setBatterySaverEnabled(false)
        assertFalse(prefs.settings.value.batterySaverEnabled)
        assertEquals(0.78f, prefs.settings.value.idleOpacity, 0.001f)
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
    fun `main screen renders smooth sliders battery saver panel opacity and disclaimer`() {
        var upClicked = false
        var downClicked = false
        var muteClicked = false
        var batterySaverToggled = false

        val fakeState = VolumeUiState(
            streams = mapOf(
                AudioStreamType.MEDIA to StreamVolumeState(AudioStreamType.MEDIA, 8, 0, 15, false),
                AudioStreamType.RINGTONE to StreamVolumeState(AudioStreamType.RINGTONE, 5, 0, 7, false),
                AudioStreamType.ALARM to StreamVolumeState(AudioStreamType.ALARM, 6, 1, 7, false),
                AudioStreamType.NOTIFICATION to StreamVolumeState(AudioStreamType.NOTIFICATION, 4, 0, 7, false)
            ),
            settings = OverlaySettings(isEnabled = true, bubbleSizeDp = 38, panelOpacity = 0.72f),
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
                    onBubbleSizeDpChange = {},
                    onIdleOpacityChange = {},
                    onPanelOpacityChange = {},
                    onBatterySaverChange = { batterySaverToggled = it },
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
        composeRule.onNodeWithTag("stream_row_media").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("stream_row_ringtone").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("stream_row_alarm").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("stream_row_notification").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("battery_saver_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("bubble_size_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("opacity_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("panel_opacity_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("disclaimer_footer").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("quick_volume_up_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("quick_volume_down_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("quick_mute_button").performScrollTo().performClick()

        assertTrue(batterySaverToggled)
        assertTrue(upClicked)
        assertTrue(downClicked)
        assertTrue(muteClicked)
    }

    @Test
    fun `animated splash screen shows app name Foxxy Labs and completes quickly`() {
        var finished = false
        composeRule.setContent {
            VolumeControllerTheme {
                AnimatedSplashScreen(onFinished = { finished = true })
            }
        }
        composeRule.onNodeWithTag("animated_splash_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("splash_brand_footer").assertIsDisplayed()
        composeRule.onNodeWithTag("splash_from_label").assertIsDisplayed()
        composeRule.onNodeWithText("from").assertIsDisplayed()
        composeRule.onNodeWithTag("splash_foxxy_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("splash_foxxy_labs_name").assertIsDisplayed()
        composeRule.onNodeWithText("Foxxy Labs").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(1200L)
        composeRule.waitForIdle()
        assertTrue(finished)
    }

    @Test
    fun `smooth volume slider updates steps on drag and flushes final value`() {
        val steps = mutableListOf<Int>()
        val livePercents = mutableListOf<Int>()
        var flushedValue: Int? = null

        composeRule.setContent {
            VolumeControllerTheme {
                com.example.ui.components.SmoothIntVolumeSlider(
                    current = 2,
                    min = 0,
                    max = 15,
                    activeColorStart = androidx.compose.ui.graphics.Color(0xFF3949AB),
                    onStepChange = { steps.add(it) },
                    onLivePercentChange = { livePercents.add(it) },
                    onStepFinished = { flushedValue = it },
                    modifier = Modifier.testTag("test_smooth_slider")
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_smooth_slider").performTouchInput {
            swipeRight()
        }
        composeRule.waitForIdle()

        assertTrue("Expected live percentage callbacks during drag", livePercents.isNotEmpty())
        assertTrue("Expected integer step updates during drag", steps.isNotEmpty())
        assertTrue("Expected final flush callback on drag end", flushedValue != null)
        assertTrue("Expected slider to move up from 2, got $flushedValue", (flushedValue ?: 0) > 2)
    }
}
