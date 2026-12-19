package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.SpaceGrotesk
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Clean pure-white splash screen featuring the Volume Controller app icon centered
 * and a refined bottom "from [Orange Logo] Foxxy Labs" branding lockup inspired by
 * classic minimal messenger launch screens.
 * Uses the exact uploaded orange Foxxy Labs logo without altering its shape or color.
 */
@Composable
fun AnimatedSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconScale = remember { Animatable(0.86f) }
    val iconAlpha = remember { Animatable(0f) }
    val brandAlpha = remember { Animatable(0f) }
    val brandTranslateY = remember { Animatable(10f) }

    LaunchedEffect(Unit) {
        launch {
            iconAlpha.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
        }
        launch {
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f)
            )
        }
        launch {
            delay(140L)
            brandAlpha.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
        launch {
            delay(140L)
            brandTranslateY.animateTo(0f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
        delay(860L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .testTag("animated_splash_screen")
    ) {
        // Centered Volume Controller icon
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 36.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .size(98.dp)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                        alpha = iconAlpha.value
                    },
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 10.dp,
                color = Color(0xFF19194B)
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

        // Bottom "from [FOXYY LOGO] Foxxy Labs" branding lockup
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 34.dp)
                .graphicsLayer {
                    alpha = brandAlpha.value
                    translationY = brandTranslateY.value
                }
                .testTag("splash_brand_footer"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.splash_from),
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                letterSpacing = 0.6.sp,
                color = Color(0xFF8A94A6),
                modifier = Modifier.testTag("splash_from_label")
            )

            Spacer(modifier = Modifier.height(5.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.foxxy_labs_logo),
                    contentDescription = stringResource(R.string.brand_foxxy_labs),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(width = 26.dp, height = 23.dp)
                        .testTag("splash_foxxy_logo")
                )
                Text(
                    text = stringResource(R.string.brand_foxxy_labs),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 19.sp,
                        letterSpacing = 0.2.sp
                    ),
                    color = Color(0xFF1F2430),
                    modifier = Modifier.testTag("splash_foxxy_labs_name")
                )
            }
        }
    }
}
