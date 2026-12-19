package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AudioStreamType
import com.example.data.BubbleSize
import com.example.data.OverlaySettings
import com.example.data.StreamVolumeState
import com.example.ui.theme.AccentCobalt
import com.example.ui.theme.AccentIceBorder
import com.example.ui.theme.AccentIceContainer
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.InkMuted
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OutlineHairline
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusAmberBorder
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.StatusMuteRed
import com.example.ui.theme.StatusMuteRedBg
import com.example.ui.theme.StreamAlarmBg
import com.example.ui.theme.StreamAlarmTint
import com.example.ui.theme.StreamMediaBg
import com.example.ui.theme.StreamMediaTint
import com.example.ui.theme.StreamNotifBg
import com.example.ui.theme.StreamNotifTint
import com.example.ui.theme.StreamRingBg
import com.example.ui.theme.StreamRingTint
import kotlin.math.roundToInt

@Composable
fun BrandHeader(
    isActive: Boolean,
    needsPermission: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(46.dp),
            shape = RoundedCornerShape(15.dp),
            shadowElevation = 4.dp,
            color = Color(0xFF19194B)
        ) {
            Image(
                painter = painterResource(id = R.drawable.volume_speaker_icon_clean),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.clip(RoundedCornerShape(15.dp))
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        StatusPill(
            isActive = isActive,
            needsPermission = needsPermission
        )
    }
}

@Composable
fun StatusPill(
    isActive: Boolean,
    needsPermission: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            needsPermission -> StatusAmberBg
            isActive -> StatusEmeraldBg
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        label = "status_bg"
    )
    val dotColor by animateColorAsState(
        targetValue = when {
            needsPermission -> StatusAmber
            isActive -> StatusEmerald
            else -> InkMuted
        },
        label = "status_dot"
    )
    val labelText = when {
        needsPermission -> stringResource(R.string.status_permission_needed)
        isActive -> stringResource(R.string.status_active)
        else -> stringResource(R.string.status_inactive)
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                needsPermission -> StatusAmberBorder
                isActive -> StatusEmerald.copy(alpha = 0.25f)
                else -> OutlineHairline
            }
        ),
        modifier = modifier.testTag("status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelMedium,
                color = dotColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun HeroFloatingControlCard(
    isFloatingActive: Boolean,
    canDrawOverlays: Boolean,
    bubbleSizeDp: Int,
    mediaFraction: Float,
    isMediaMuted: Boolean,
    idleOpacity: Float,
    batterySaverEnabled: Boolean,
    onToggleFloating: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onPreviewTapMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val borderColor by animateColorAsState(
        targetValue = if (isFloatingActive) AccentIceBorder else OutlineHairline,
        label = "hero_border"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (isFloatingActive && !batterySaverEnabled) 4.dp else 1.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = if (isFloatingActive) {
                            listOf(
                                AccentIceContainer.copy(alpha = 0.85f),
                                MaterialTheme.colorScheme.surface,
                                StreamMediaBg.copy(alpha = 0.4f)
                            )
                        } else {
                            listOf(
                                MaterialTheme.colorScheme.surface,
                                MaterialTheme.colorScheme.surface
                            )
                        }
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    FloatingMedallionPreview(
                        fraction = mediaFraction,
                        isMuted = isMediaMuted,
                        bubbleSizeDp = bubbleSizeDp,
                        idleOpacity = idleOpacity,
                        isActive = isFloatingActive,
                        reduceAnimations = batterySaverEnabled,
                        onClick = {
                            if (!batterySaverEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onPreviewTapMute()
                        }
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.floating_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (batterySaverEnabled) {
                                Surface(
                                    shape = CircleShape,
                                    color = StatusEmeraldBg,
                                    border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.25f))
                                ) {
                                    Text(
                                        text = stringResource(R.string.setting_battery_saver_active_badge),
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                        color = StatusEmerald,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = when {
                                !canDrawOverlays -> stringResource(R.string.floating_card_subtitle_perm)
                                isFloatingActive -> stringResource(R.string.floating_card_subtitle_on)
                                else -> stringResource(R.string.floating_card_subtitle_off)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (canDrawOverlays) {
                        Switch(
                            checked = isFloatingActive,
                            onCheckedChange = { enabled ->
                                if (!batterySaverEnabled) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onToggleFloating(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = AccentIndigo,
                                uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                                uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("floating_toggle_switch")
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !canDrawOverlays,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(AccentCobalt, AccentIndigo, AccentViolet)
                                )
                            )
                            .clickable(onClick = onRequestOverlayPermission)
                            .testTag("grant_overlay_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_grant_overlay),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = canDrawOverlays,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Button(
                        onClick = {
                            if (!batterySaverEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onToggleFloating(!isFloatingActive)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("floating_primary_action_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFloatingActive) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                AccentIndigo
                            },
                            contentColor = if (isFloatingActive) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            }
                        ),
                        border = if (isFloatingActive) BorderStroke(1.dp, OutlineHairline) else null,
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isFloatingActive) R.string.action_disable_floating
                                else R.string.action_enable_floating
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingMedallionPreview(
    fraction: Float,
    isMuted: Boolean,
    bubbleSizeDp: Int,
    idleOpacity: Float,
    isActive: Boolean,
    reduceAnimations: Boolean,
    onClick: () -> Unit
) {
    val targetFraction = if (isMuted) 0f else fraction
    val displayedFraction = if (reduceAnimations) {
        targetFraction
    } else {
        animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "preview_arc"
        ).value
    }
    val displayedDiameter = if (reduceAnimations) {
        bubbleSizeDp.dp
    } else {
        animateDpAsState(
            targetValue = bubbleSizeDp.dp,
            animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
            label = "preview_size"
        ).value
    }
    val iconColor by animateColorAsState(
        targetValue = if (isMuted) StatusMuteRed else AccentIndigo,
        label = "preview_ring_color"
    )
    val trackColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surface
    // Keep preview subtly legible inside the app card even if idle opacity is dialed all the way to 0%
    val previewAlpha = idleOpacity.coerceIn(0.18f, 1f)

    val iconVector = when {
        isMuted || fraction <= 0.001f -> Icons.AutoMirrored.Rounded.VolumeOff
        fraction < 0.45f -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    Box(
        modifier = Modifier
            .size(84.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .graphicsLayer { alpha = previewAlpha }
            .testTag("preview_floating_bubble"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(displayedDiameter),
            shape = CircleShape,
            color = surfaceColor,
            shadowElevation = if (isActive && !reduceAnimations) 7.dp else 2.dp,
            border = BorderStroke(1.dp, OutlineHairline)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size((displayedDiameter - 3.dp).coerceAtLeast(24.dp))) {
                    val strokeWidth = (size.minDimension * 0.088f).coerceIn(1.8.dp.toPx(), 3.6.dp.toPx())
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                    val arcSize = Size(diameter, diameter)
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    if (isMuted) {
                        drawArc(
                            color = StatusMuteRed.copy(alpha = 0.28f),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    } else if (displayedFraction > 0.001f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(AccentCobalt, AccentIndigo, AccentViolet, AccentCobalt)
                            ),
                            startAngle = -90f,
                            sweepAngle = 360f * displayedFraction,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }
                Icon(
                    imageVector = iconVector,
                    contentDescription = stringResource(R.string.overlay_cd_floating_button),
                    tint = iconColor,
                    modifier = Modifier.size((displayedDiameter * 0.42f).coerceAtLeast(14.dp))
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        trailing?.invoke()
    }
}

@Composable
fun QuickControlsBar(
    isMuted: Boolean,
    mediaPercent: Int,
    reduceAnimations: Boolean,
    onVolumeDown: () -> Unit,
    onToggleMute: () -> Unit,
    onVolumeUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val muteBg by animateColorAsState(
        targetValue = if (isMuted) StatusMuteRed else AccentIceContainer,
        label = "mute_btn_bg"
    )
    val muteFg by animateColorAsState(
        targetValue = if (isMuted) Color.White else AccentIndigo,
        label = "mute_btn_fg"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(
            title = stringResource(R.string.section_quick_controls),
            trailing = {
                Text(
                    text = if (isMuted) "0%" else "$mediaPercent%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = if (isMuted) StatusMuteRed else AccentIndigo,
                    modifier = Modifier.testTag("media_quick_percent")
                )
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionButton(
                icon = Icons.Rounded.Remove,
                label = stringResource(R.string.btn_volume_down),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                borderColor = OutlineHairline,
                onClick = {
                    if (!reduceAnimations) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onVolumeDown()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_volume_down_button")
            )

            QuickActionButton(
                icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeMute,
                label = stringResource(if (isMuted) R.string.btn_unmute else R.string.btn_mute),
                containerColor = muteBg,
                contentColor = muteFg,
                borderColor = if (isMuted) StatusMuteRed else AccentIceBorder,
                onClick = {
                    if (!reduceAnimations) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onToggleMute()
                },
                modifier = Modifier
                    .weight(1.18f)
                    .testTag("quick_mute_button")
            )

            QuickActionButton(
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.btn_volume_up),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                borderColor = OutlineHairline,
                onClick = {
                    if (!reduceAnimations) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onVolumeUp()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_volume_up_button")
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.8.dp,
        onClick = onClick
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun VolumeMixerCard(
    streams: Map<AudioStreamType, StreamVolumeState>,
    reduceAnimations: Boolean,
    onVolumeChange: (AudioStreamType, Int) -> Unit,
    onVolumeFinished: ((AudioStreamType, Int) -> Unit)? = null,
    onToggleMute: (AudioStreamType) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(title = stringResource(R.string.section_volume_mixer))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, OutlineHairline),
            shadowElevation = 1.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AudioStreamType.entries.forEachIndexed { index, type ->
                    val state = streams[type]
                    if (state != null) {
                        StreamSliderRow(
                            state = state,
                            reduceAnimations = reduceAnimations,
                            onValueChange = { onVolumeChange(type, it) },
                            onValueFinished = { onVolumeFinished?.invoke(type, it) },
                            onToggleMute = { onToggleMute(type) }
                        )
                        if (index < AudioStreamType.entries.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                thickness = 1.dp,
                                color = OutlineHairline
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamSliderRow(
    state: StreamVolumeState,
    reduceAnimations: Boolean,
    onValueChange: (Int) -> Unit,
    onValueFinished: (Int) -> Unit,
    onToggleMute: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var liveDragPercent by remember { mutableStateOf<Int?>(null) }
    val (baseIcon, activeTint, activeEndTint, activeBg) = when (state.type) {
        AudioStreamType.MEDIA -> StreamStyle(Icons.Rounded.MusicNote, StreamMediaTint, AccentIndigo, StreamMediaBg)
        AudioStreamType.RINGTONE -> StreamStyle(Icons.Rounded.Call, StreamRingTint, AccentViolet, StreamRingBg)
        AudioStreamType.ALARM -> StreamStyle(Icons.Rounded.Alarm, StreamAlarmTint, Color(0xFFEA580C), StreamAlarmBg)
        AudioStreamType.NOTIFICATION -> StreamStyle(Icons.Rounded.Notifications, StreamNotifTint, Color(0xFF0284C7), StreamNotifBg)
    }

    val displayedPercent = liveDragPercent ?: if (state.isMuted) 0 else state.percent
    val showMutedTint = state.isMuted && (liveDragPercent == null || liveDragPercent == 0)

    val iconBg by animateColorAsState(
        targetValue = if (showMutedTint) StatusMuteRedBg else activeBg,
        label = "stream_icon_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (showMutedTint) StatusMuteRed else activeTint,
        label = "stream_icon_tint"
    )
    val streamLabel = stringResource(state.type.labelRes)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("stream_row_${state.type.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (!reduceAnimations) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    liveDragPercent = null
                    onToggleMute()
                },
                modifier = Modifier.testTag("mute_stream_${state.type.name.lowercase()}")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(iconBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (showMutedTint) Icons.AutoMirrored.Rounded.VolumeOff else baseIcon,
                        contentDescription = "$streamLabel ${stringResource(R.string.overlay_cd_mute_toggle)}",
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = streamLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(state.type.descriptionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (showMutedTint) StatusMuteRedBg else activeBg
            ) {
                Text(
                    text = "$displayedPercent%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (showMutedTint) StatusMuteRed else activeTint,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("percent_stream_${state.type.name.lowercase()}")
                )
            }
        }

        SmoothIntVolumeSlider(
            current = state.current,
            min = state.min,
            max = state.max,
            activeColorStart = if (showMutedTint) StatusMuteRed.copy(alpha = 0.65f) else activeTint,
            activeColorEnd = if (showMutedTint) StatusMuteRed else activeEndTint,
            inactiveTrackColor = MaterialTheme.colorScheme.outline,
            reduceAnimations = reduceAnimations,
            onStepChange = onValueChange,
            onLivePercentChange = { liveDragPercent = it },
            onStepFinished = { finalStep ->
                liveDragPercent = null
                onValueFinished(finalStep)
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = streamLabel }
                .testTag("slider_stream_${state.type.name.lowercase()}")
        )
    }
}

private data class StreamStyle(
    val icon: ImageVector,
    val startColor: Color,
    val endColor: Color,
    val containerBg: Color
)

@Composable
fun DndNoticeBanner(
    visible: Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = StatusAmberBg,
            border = BorderStroke(1.dp, StatusAmberBorder)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DoNotDisturbOn,
                        contentDescription = null,
                        tint = StatusAmber,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dnd_banner_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = StatusAmber
                        )
                        Text(
                            text = stringResource(R.string.dnd_banner_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dismiss_dnd_banner")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.overlay_cd_close_panel),
                            tint = StatusAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusAmberBorder),
                    modifier = Modifier.testTag("open_dnd_settings_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_open_dnd_settings),
                        color = StatusAmber,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = StatusAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ButtonCustomizationCard(
    settings: OverlaySettings,
    onBubbleSizeChange: (BubbleSize) -> Unit,
    onBubbleSizeDpChange: (Int) -> Unit,
    onIdleOpacityChange: (Float) -> Unit,
    onPanelOpacityChange: (Float) -> Unit,
    onBatterySaverChange: (Boolean) -> Unit,
    onSnapToEdgeChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onResetPosition: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(
            title = stringResource(R.string.section_button_style),
            trailing = {
                Text(
                    text = "${settings.bubbleSizeDp} dp",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                    color = AccentIndigo,
                    modifier = Modifier.testTag("selected_bubble_size_dp")
                )
            }
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, OutlineHairline),
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dedicated Battery Saver Mode highlight card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (settings.batterySaverEnabled) StatusEmeraldBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        if (settings.batterySaverEnabled) StatusEmerald.copy(alpha = 0.35f) else OutlineHairline
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onBatterySaverChange(!settings.batterySaverEnabled) }
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    if (settings.batterySaverEnabled) StatusEmerald else MaterialTheme.colorScheme.surface,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BatterySaver,
                                contentDescription = null,
                                tint = if (settings.batterySaverEnabled) Color.White else StatusEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.setting_battery_saver),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.setting_battery_saver_desc),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp, lineHeight = 16.sp),
                                color = InkMuted
                            )
                        }
                        Switch(
                            checked = settings.batterySaverEnabled,
                            onCheckedChange = onBatterySaverChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = StatusEmerald,
                                uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                                uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("battery_saver_switch")
                        )
                    }
                }

                // Size preset chips + continuous Size slider (32dp - 80dp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.setting_size),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${settings.bubbleSizeDp} dp",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = AccentIndigo
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BubbleSize.entries.forEach { sizeOption ->
                            val selected = settings.bubbleSize == sizeOption
                            val bg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                label = "size_chip_bg"
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) AccentIndigo else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "size_chip_fg"
                            )
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("size_option_${sizeOption.prefValue}"),
                                shape = RoundedCornerShape(11.dp),
                                color = bg,
                                border = if (selected) BorderStroke(1.dp, AccentIceBorder) else null,
                                shadowElevation = if (selected) 1.dp else 0.dp,
                                onClick = { onBubbleSizeChange(sizeOption) }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = stringResource(sizeOption.labelRes),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = fg
                                    )
                                    Text(
                                        text = stringResource(sizeOption.hintRes),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp),
                                        color = InkMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    SmoothIntVolumeSlider(
                        current = settings.bubbleSizeDp,
                        min = OverlaySettings.MIN_BUBBLE_SIZE_DP,
                        max = OverlaySettings.MAX_BUBBLE_SIZE_DP,
                        activeColorStart = AccentCobalt,
                        activeColorEnd = AccentIndigo,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline,
                        reduceAnimations = settings.batterySaverEnabled,
                        onStepChange = onBubbleSizeDpChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bubble_size_slider")
                    )
                }

                HorizontalDivider(color = OutlineHairline)

                // Button Opacity slider (0% - 100%)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.setting_opacity),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${(settings.idleOpacity * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = if (settings.batterySaverEnabled) StatusEmerald else AccentIndigo,
                            modifier = Modifier.testTag("button_opacity_percent")
                        )
                    }
                    SmoothVolumeSlider(
                        value = settings.idleOpacity,
                        valueRange = 0f..1f,
                        activeColorStart = if (settings.batterySaverEnabled) StatusEmerald else AccentCobalt,
                        activeColorEnd = if (settings.batterySaverEnabled) StatusEmerald else AccentViolet,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline,
                        reduceAnimations = settings.batterySaverEnabled,
                        onValueChange = onIdleOpacityChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("opacity_slider")
                    )
                    if (settings.idleOpacity <= 0.02f) {
                        Text(
                            text = stringResource(R.string.setting_opacity_zero_hint),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                            color = InkMuted
                        )
                    }
                }

                HorizontalDivider(color = OutlineHairline)

                // Panel Opacity slider (20% - 100%) with mini frosted glass swatch preview
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BlurOn,
                                contentDescription = null,
                                tint = AccentIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.setting_panel_opacity),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${(settings.panelOpacity * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = AccentIndigo,
                            modifier = Modifier.testTag("panel_opacity_percent")
                        )
                    }
                    Text(
                        text = stringResource(R.string.setting_panel_opacity_desc),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = InkMuted
                    )

                    // Mini translucent glass preview strip over a rich dark-to-light backdrop
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF1E1B4B), AccentIndigo, Color(0xFF7C3AED), Color(0xFFDBEAFE))
                                )
                            )
                            .padding(5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().height(32.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = settings.panelOpacity),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Glass Preview · ${(settings.panelOpacity * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (settings.panelOpacity < 0.52f) Color.White else Color(0xFF0F172A)
                                )
                            }
                        }
                    }

                    SmoothVolumeSlider(
                        value = settings.panelOpacity,
                        valueRange = OverlaySettings.MIN_PANEL_OPACITY..OverlaySettings.MAX_PANEL_OPACITY,
                        activeColorStart = AccentIndigo,
                        activeColorEnd = AccentViolet,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline,
                        reduceAnimations = settings.batterySaverEnabled,
                        onValueChange = onPanelOpacityChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("panel_opacity_slider")
                    )
                }

                HorizontalDivider(color = OutlineHairline)

                SettingToggleRow(
                    title = stringResource(R.string.setting_snap_edge),
                    subtitle = stringResource(R.string.setting_snap_edge_desc),
                    checked = settings.snapToEdge,
                    onCheckedChange = onSnapToEdgeChange,
                    testTag = "snap_edge_switch"
                )

                HorizontalDivider(color = OutlineHairline)

                SettingToggleRow(
                    icon = Icons.Rounded.Vibration,
                    title = stringResource(R.string.setting_haptics),
                    subtitle = stringResource(R.string.setting_haptics_desc),
                    checked = settings.hapticFeedback,
                    onCheckedChange = onHapticChange,
                    testTag = "haptics_switch"
                )

                HorizontalDivider(color = OutlineHairline)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (settings.hasCustomPosition) {
                            stringResource(R.string.setting_position_saved, settings.posX, settings.posY)
                        } else {
                            stringResource(R.string.setting_position_default)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onResetPosition,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OutlineHairline),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("reset_position_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_reset_position),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    icon: ImageVector? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = AccentIndigo,
                uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                uncheckedTrackColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun OfflinePrivacyCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, OutlineHairline)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = StatusEmerald,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.section_privacy_note),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.privacy_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AppDisclaimerFooter(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("disclaimer_footer"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = InkMuted.copy(alpha = 0.75f),
            modifier = Modifier
                .padding(top = 2.dp)
                .size(14.dp)
        )
        Text(
            text = stringResource(R.string.disclaimer_text),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            ),
            color = InkMuted.copy(alpha = 0.88f)
        )
    }
}
