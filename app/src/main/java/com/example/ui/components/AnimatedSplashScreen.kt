package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AccentCobalt
import com.example.ui.theme.AccentIceContainer
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.InkMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Clean, lightweight white animated splash screen displaying the custom speaker logo,
 * app name, gentle sound-wave pulse rings, and smooth loading indicator.
 * Finishes quickly (~900ms) so startup never feels delayed.
 */
@Composable
fun AnimatedSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.76f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(14f) }
    val progress = remember { Animatable(0f) }

    val pulseTransition = rememberInfiniteTransition(label = "splash_pulse")
    val ring1Progress by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1"
    )
    val ring2Progress by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2"
    )

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 360f))
        }
        launch {
            delay(110L)
            textAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        }
        launch {
            delay(110L)
            textOffsetY.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
        }
        launch {
            progress.animateTo(1f, tween(820, easing = FastOutSlowInEasing))
        }
        delay(920L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("animated_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle radial ambient glow behind the logo on pure white
        Box(
            modifier = Modifier
                .size(260.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            AccentIceContainer.copy(alpha = 0.85f),
                            Color.White
                        )
                    ),
                    shape = CircleShape
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            // Logo with expanding concentric wave rings (GPU graphicsLayer transforms)
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center
            ) {
                val r2 = ring2Progress % 1f
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .graphicsLayer {
                            val s = 1f + ring1Progress * 0.62f
                            scaleX = s
                            scaleY = s
                            alpha = (1f - ring1Progress) * 0.32f
                        }
                        .background(
                            Brush.linearGradient(listOf(AccentCobalt, AccentViolet)),
                            shape = CircleShape
                        )
                )
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .graphicsLayer {
                            val s = 1f + r2 * 0.62f
                            scaleX = s
                            scaleY = s
                            alpha = (1f - r2) * 0.24f
                        }
                        .background(
                            Brush.linearGradient(listOf(AccentIndigo, AccentCobalt)),
                            shape = CircleShape
                        )
                )

                Surface(
                    modifier = Modifier
                        .size(92.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        },
                    shape = RoundedCornerShape(28.dp),
                    shadowElevation = 12.dp,
                    color = AccentIndigo
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.volume_speaker_icon_clean),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(28.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textOffsetY.value
                }
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.splash_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Minimal GPU-friendly pill loading bar
            Box(
                modifier = Modifier
                    .width(128.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(AccentIceContainer)
                    .graphicsLayer { alpha = textAlpha.value }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = progress.value.coerceIn(0.05f, 1f)
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                        }
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(AccentCobalt, AccentIndigo, AccentViolet)
                            ),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}
