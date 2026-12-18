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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
            modifier = Modifier.size(44.dp),
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 3.dp,
            color = AccentIndigo
        ) {
            Image(
                painter = painterResource(id = R.drawable.volume_speaker_icon_clean),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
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
    bubbleSize: BubbleSize,
    mediaFraction: Float,
    isMediaMuted: Boolean,
    idleOpacity: Float,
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
        shadowElevation = if (isFloatingActive) 4.dp else 1.dp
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
                        bubbleSize = bubbleSize,
                        idleOpacity = if (isFloatingActive) 1f else idleOpacity,
                        isActive = isFloatingActive,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
    bubbleSize: BubbleSize,
    idleOpacity: Float,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val animatedFraction by animateFloatAsState(
        targetValue = if (isMuted) 0f else fraction,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "preview_arc"
    )
    // Shows true proportional jump between extra-compact Small (38dp), Medium (54dp), Large (68dp)
    val animatedDiameter by animateDpAsState(
        targetValue = bubbleSize.dp.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "preview_size"
    )
    val iconColor by animateColorAsState(
        targetValue = if (isMuted) StatusMuteRed else AccentIndigo,
        label = "preview_ring_color"
    )
    val trackColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surface
    val alphaValue = if (isActive) 1f else idleOpacity.coerceAtLeast(0.65f)

    val iconVector = when {
        isMuted || fraction <= 0.001f -> Icons.AutoMirrored.Rounded.VolumeOff
        fraction < 0.45f -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .graphicsLayer { alpha = alphaValue }
            .testTag("preview_floating_bubble"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(animatedDiameter),
            shape = CircleShape,
            color = surfaceColor,
            shadowElevation = if (isActive) 7.dp else 2.dp,
            border = BorderStroke(1.dp, OutlineHairline)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(animatedDiameter - 4.dp)) {
                    val strokeWidth = (size.minDimension * 0.082f).coerceIn(2.dp.toPx(), 3.4.dp.toPx())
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
                    } else if (animatedFraction > 0.001f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(AccentCobalt, AccentIndigo, AccentViolet, AccentCobalt)
                            ),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedFraction,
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
                    modifier = Modifier.size((animatedDiameter * 0.42f).coerceAtLeast(16.dp))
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
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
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
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
    onVolumeChange: (AudioStreamType, Int) -> Unit,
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
                            onValueChange = { onVolumeChange(type, it) },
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
    onValueChange: (Int) -> Unit,
    onToggleMute: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val (baseIcon, activeTint, activeBg) = when (state.type) {
        AudioStreamType.MEDIA -> Triple(Icons.Rounded.MusicNote, StreamMediaTint, StreamMediaBg)
        AudioStreamType.RINGTONE -> Triple(Icons.Rounded.Call, StreamRingTint, StreamRingBg)
        AudioStreamType.ALARM -> Triple(Icons.Rounded.Alarm, StreamAlarmTint, StreamAlarmBg)
        AudioStreamType.NOTIFICATION -> Triple(Icons.Rounded.Notifications, StreamNotifTint, StreamNotifBg)
    }

    val iconBg by animateColorAsState(
        targetValue = if (state.isMuted) StatusMuteRedBg else activeBg,
        label = "stream_icon_bg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (state.isMuted) StatusMuteRed else activeTint,
        label = "stream_icon_tint"
    )
    val streamLabel = stringResource(state.type.labelRes)
    val sliderMin = state.min.toFloat()
    val sliderMax = state.max.toFloat().coerceAtLeast(sliderMin + 1f)
    val sliderValue = state.current.toFloat().coerceIn(sliderMin, sliderMax)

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
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                        imageVector = if (state.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else baseIcon,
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
                color = if (state.isMuted) StatusMuteRedBg else activeBg
            ) {
                Text(
                    text = if (state.isMuted) "0%" else "${state.percent}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (state.isMuted) StatusMuteRed else activeTint,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("percent_stream_${state.type.name.lowercase()}")
                )
            }
        }

        Slider(
            value = sliderValue,
            onValueChange = { raw ->
                val rounded = raw.roundToInt()
                if (rounded != state.current) {
                    onValueChange(rounded)
                }
            },
            valueRange = sliderMin..sliderMax,
            colors = SliderDefaults.colors(
                thumbColor = if (state.isMuted) StatusMuteRed else activeTint,
                activeTrackColor = if (state.isMuted) StatusMuteRed.copy(alpha = 0.45f) else activeTint,
                inactiveTrackColor = MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .semantics { contentDescription = streamLabel }
                .testTag("slider_stream_${state.type.name.lowercase()}")
        )
    }
}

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
    onIdleOpacityChange: (Float) -> Unit,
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
                    text = "${settings.bubbleSize.dp} dp",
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Size selector with visual circle scale + hint text
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.setting_size),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp))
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
                            val dotSize = when (sizeOption) {
                                BubbleSize.COMPACT -> 10.dp
                                BubbleSize.STANDARD -> 14.dp
                                BubbleSize.LARGE -> 18.dp
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp)
                                    .testTag("size_option_${sizeOption.prefValue}"),
                                shape = RoundedCornerShape(12.dp),
                                color = bg,
                                border = if (selected) BorderStroke(1.dp, AccentIceBorder) else null,
                                shadowElevation = if (selected) 1.dp else 0.dp,
                                onClick = { onBubbleSizeChange(sizeOption) }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(dotSize)
                                                .background(
                                                    color = fg.copy(alpha = if (selected) 0.2f else 0.14f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(dotSize * 0.5f)
                                                    .background(fg, CircleShape)
                                            )
                                        }
                                    }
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
                }

                // Idle opacity slider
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
                            color = AccentIndigo
                        )
                    }
                    Slider(
                        value = settings.idleOpacity,
                        onValueChange = onIdleOpacityChange,
                        valueRange = 0.45f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = AccentIndigo,
                            activeTrackColor = AccentIndigo,
                            inactiveTrackColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("opacity_slider")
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
