package com.creed.music.ui.screens.nowplaying

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creed.music.PlayerManager
import com.creed.music.PackableIcon
import com.creed.music.StaticOriginalImage

@Composable
fun MiniPlayerHeader(
    title: String,
    artist: String,
    artUrl: String?,
    onExpand: () -> Unit,
    onCollapse: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HPad, vertical = 10.dp)
            .clickable(onClick = onExpand)
    ) {
        StaticOriginalImage(
            imageUrl = artUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(MiniArtSize)
                .clip(RoundedCornerShape(8.dp))
                .background(Ink.copy(alpha = 0.08f))
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = artist,
                fontSize = 13.sp,
                color = SoftInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        CircleIconButton(
            iconKey = "nav_chevron_down",
            fallbackVector = Icons.Filled.KeyboardArrowDown,
            description = "Show cover",
            tint = Ink,
            onClick = onCollapse
        )
    }
}

@Composable
fun PlayerControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    durationMs: Long,
    positionMs: Long,
    audioCodec: String?,
    audioBitrateKbps: Int?,
    audioSampleRateHz: Int?,
    audioBitDepth: Int?,
    isLossless: Boolean,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onQualityClick: () -> Unit
) {
    val qualityLabel = remember(audioCodec, audioBitrateKbps, audioSampleRateHz, audioBitDepth, isLossless) {
        formatAudioQuality(
            codec = audioCodec,
            bitrateKbps = audioBitrateKbps,
            sampleRateHz = audioSampleRateHz,
            bitDepth = audioBitDepth,
            isLossless = isLossless
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HPad)
    ) {
        ScrubBar(
            durationMs = durationMs,
            positionMs = positionMs,
            onSeekFraction = onSeekFraction
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            TransportButton(size = 56.dp, onClick = onPrev) {
                PackableIcon(
                    iconKey = "playback_previous",
                    contentDescription = "Previous",
                    tint = Ink,
                    fallbackVector = Icons.Filled.SkipPrevious,
                    modifier = Modifier.size(34.dp)
                )
            }
            TransportButton(size = 64.dp, onClick = onTogglePlay) {
                PackableIcon(
                    iconKey = if (isPlaying) "playback_pause" else "playback_play",
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Ink,
                    fallbackVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    modifier = Modifier.size(42.dp)
                )
            }
            TransportButton(size = 56.dp, onClick = onNext) {
                PackableIcon(
                    iconKey = "playback_next",
                    contentDescription = "Next",
                    tint = Ink,
                    fallbackVector = Icons.Filled.SkipNext,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
        ) {
            if (isBuffering) {
                Text(
                    text = "Buffering...",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = FaintInk,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (qualityLabel != null) {
                Text(
                    text = qualityLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    color = FaintInk,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onQualityClick)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private fun formatAudioQuality(
    codec: String?,
    bitrateKbps: Int?,
    sampleRateHz: Int?,
    bitDepth: Int?,
    isLossless: Boolean
): String? {
    val cleanCodec = codec?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
    val rateStr = sampleRateHz?.takeIf { it > 0 }?.let { hz ->
        if (hz % 1000 == 0) "${hz / 1000} kHz" else "%.1f kHz".format(hz / 1000.0)
    }
    val depthOrRate = when {
        isLossless && bitDepth != null && bitDepth > 0 && rateStr != null -> "$bitDepth-bit · $rateStr"
        isLossless && rateStr != null -> rateStr
        isLossless && bitDepth != null && bitDepth > 0 -> "$bitDepth-bit"
        bitrateKbps != null && bitrateKbps > 0 -> "$bitrateKbps kbps"
        rateStr != null -> rateStr
        else -> null
    }
    return when {
        cleanCodec != null && depthOrRate != null -> "$cleanCodec · $depthOrRate"
        cleanCodec != null -> cleanCodec
        depthOrRate != null -> depthOrRate
        else -> null
    }
}

@Composable
private fun ScrubBar(
    durationMs: Long,
    positionMs: Long,
    onSeekFraction: (Float) -> Unit
) {
    val progressFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    if (!isDragging) {
        scrubFraction = progressFraction
    }

    var barWidthPx by remember { mutableIntStateOf(1) }
    val barHeight by animateDpAsState(
        targetValue = if (isDragging) 11.dp else 7.dp,
        animationSpec = tween(durationMillis = 150),
        label = "bar_height"
    )
    val shownPos = if (isDragging) (scrubFraction * durationMs).toLong() else positionMs

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val f = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        scrubFraction = f
                        onSeekFraction(f)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val f = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            scrubFraction = f
                        },
                        onDragEnd = {
                            onSeekFraction(scrubFraction)
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(CircleShape)
                    .background(Ink.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(scrubFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Ink)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = formatMillis(shownPos),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = FaintInk
            )
            Text(
                text = "-${formatMillis((durationMs - shownPos).coerceAtLeast(0L))}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = FaintInk
            )
        }
    }
}

@Composable
private fun TransportButton(
    size: Dp,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "transport_scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
    ) {
        content()
    }
}

@Composable
fun ModeButton(
    label: String,
    active: Boolean,
    icon: ImageVector,
    iconKey: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color by animateFloatAsState(
        targetValue = if (active) 1f else 0.56f,
        animationSpec = tween(durationMillis = 160),
        label = "mode_alpha"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        if (iconKey != null) {
            PackableIcon(
                iconKey = iconKey,
                contentDescription = label,
                tint = Ink.copy(alpha = color),
                fallbackVector = icon,
                modifier = Modifier.size(19.dp)
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Ink.copy(alpha = color),
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = Ink.copy(alpha = color),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun AudioQualityDialog(
    codec: String?,
    bitrateKbps: Int?,
    sampleRateHz: Int?,
    bitDepth: Int?,
    isLossless: Boolean,
    onDismiss: () -> Unit
) {
    val cleanCodec = codec?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "Unknown"
    val rateStr = sampleRateHz?.takeIf { it > 0 }?.let { hz ->
        if (hz % 1000 == 0) "${hz / 1000} kHz" else "%.1f kHz".format(hz / 1000.0)
    } ?: "Unknown"
    val depthStr = bitDepth?.takeIf { it > 0 }?.let { "$it-bit" } ?: if (isLossless) "Lossless" else "—"
    val bitrateStr = bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" } ?: if (isLossless) "Lossless stream" else "—"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ScreenBackground,
        titleContentColor = Ink,
        textContentColor = Ink,
        title = {
            Text("Audio Quality", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Codec", fontSize = 14.sp, color = SoftInk)
                    Text(cleanCodec, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Sample Rate", fontSize = 14.sp, color = SoftInk)
                    Text(rateStr, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Bit Depth", fontSize = 14.sp, color = SoftInk)
                    Text(depthStr, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Bitrate", fontSize = 14.sp, color = SoftInk)
                    Text(bitrateStr, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = Ink, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}