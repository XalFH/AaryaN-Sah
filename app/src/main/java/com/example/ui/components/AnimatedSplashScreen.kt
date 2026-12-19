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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AccentCobalt
import com.example.ui.theme.AccentIceContainer
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.InkMuted
import com.example.ui.theme.SpaceGrotesk
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Clean, fast animated white splash screen featuring the custom blue-purple Foxxy Labs
 * speaker logo, gentle concentric pulse rings, app name, smooth loading sweep, and a
 * stylish "Foxxy Labs" signature wordmark at the bottom.
 */
@Composable
fun AnimatedSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.78f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(12f) }
    val brandAlpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    val pulseTransition = rememberInfiniteTransition(label = "splash_pulse")
    val ring1Progress by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1"
    )
    val ring2Progress by pulseTransition.animateFloat(
        initialValue = 0.48f,
        targetValue = 1.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2"
    )

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing)) }
        launch { logoScale.animateTo(1f, spring(dampingRatio = 0.70f, stiffness = 380f)) }
        launch {
            delay(95L)
            textAlpha.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        }
        launch {
            delay(95L)
            textOffsetY.animateTo(0f, tween(260, easing = FastOutSlowInEasing))
        }
        launch {
            delay(160L)
            brandAlpha.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        }
        launch {
            progress.animateTo(1f, tween(780, easing = FastOutSlowInEasing))
        }
        delay(880L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("animated_splash_screen")
    ) {
        // Center hero lockup
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            // Soft ambient blue-lavender halo on pure white
            Box(
                modifier = Modifier
                    .size(280.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                AccentIceContainer.copy(alpha = 0.9f),
                                Color.White
                            )
                        ),
                        shape = CircleShape
                    )
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(168.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val r2 = ring2Progress % 1f
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .graphicsLayer {
                                val s = 1f + ring1Progress * 0.6f
                                scaleX = s
                                scaleY = s
                                alpha = (1f - ring1Progress) * 0.28f
                            }
                            .background(
                                Brush.linearGradient(listOf(AccentCobalt, AccentViolet)),
                                shape = CircleShape
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .graphicsLayer {
                                val s = 1f + r2 * 0.6f
                                scaleX = s
                                scaleY = s
                                alpha = (1f - r2) * 0.22f
                            }
                            .background(
                                Brush.linearGradient(listOf(AccentIndigo, AccentCobalt)),
                                shape = CircleShape
                            )
                    )

                    Surface(
                        modifier = Modifier
                            .size(96.dp)
                            .graphicsLayer {
                                scaleX = logoScale.value
                                scaleY = logoScale.value
                                alpha = logoAlpha.value
                            },
                        shape = RoundedCornerShape(30.dp),
                        shadowElevation = 14.dp,
                        color = Color(0xFF19194B)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.volume_speaker_icon_clean),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(30.dp))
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

                Spacer(modifier = Modifier.height(26.dp))

                // Sleek pill progress bar
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(AccentIceContainer)
                        .graphicsLayer { alpha = textAlpha.value }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = progress.value.coerceIn(0.06f, 1f)
                                transformOrigin = TransformOrigin(0f, 0.5f)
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

        // Stylish Foxxy Labs signature footer at the bottom
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .graphicsLayer { alpha = brandAlpha.value }
                .testTag("splash_brand_footer"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            Brush.linearGradient(listOf(AccentCobalt, AccentViolet)),
                            shape = CircleShape
                        )
                )
                Text(
                    text = stringResource(R.string.brand_foxxy_labs).uppercase(),
                    fontFamily = SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    letterSpacing = 3.2.sp,
                    style = MaterialTheme.typography.labelLarge.copy(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF1E1B4B), AccentIndigo, AccentViolet)
                        )
                    )
                )
            }
        }
    }
}
