package com.switchlanez08.lunarmusic.ui.screens.nowplaying

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.LayoutInflater
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.switchlanez08.lunarmusic.PlayerManager
import com.switchlanez08.lunarmusic.R
import com.switchlanez08.lunarmusic.PackableIcon
import kotlin.time.Duration.Companion.milliseconds

/**
 * The video surface. It is inflated from XML because `surface_type="texture_view"` can only be set
 * from XML. A TextureView (unlike the default SurfaceView) respects rounded-corner clipping,
 * graphicsLayer scaling, alpha fades and the swipe-down drag, which is what the Now Playing screen needs.
 *
 * Pass `player = null` to detach the video (used while the fullscreen player owns the surface).
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoSurface(
    player: Player?,
    modifier: Modifier = Modifier,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.np_video_player_view, null, false) as PlayerView).apply {
                useController = false
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                setKeepContentOnPlayerReset(true)
            }
        },
        update = { view ->
            view.resizeMode = resizeMode
            if (view.player !== player) view.player = player
        },
        onRelease = { view -> view.player = null }
    )
}

/** Live width / height of the current video (falls back to 16:9 until the size is known). */
@Composable
fun rememberVideoAspectRatio(player: Player?): Float {
    var ratio by remember(player) { mutableFloatStateOf(videoRatioOf(player?.videoSize)) }
    DisposableEffect(player) {
        if (player == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                ratio = videoRatioOf(videoSize)
            }
        }
        player.addListener(listener)
        ratio = videoRatioOf(player.videoSize)
        onDispose { player.removeListener(listener) }
    }
    return ratio
}

private fun videoRatioOf(size: VideoSize?): Float {
    if (size == null || size.width <= 0 || size.height <= 0) return 16f / 9f
    val w = size.width * size.pixelWidthHeightRatio
    val h = size.height.toFloat()
    val rotated = size.unappliedRotationDegrees % 180 != 0
    return (if (rotated) h / w else w / h).coerceIn(0.5f, 2.4f)
}

/** The four-corner "expand" glyph shown in the top-left of the inline video. */
@Composable
fun FullscreenGlyphButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(6.dp)
            .size(32.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        PackableIcon(
            iconKey = "interface_overscan",
            contentDescription = "Fullscreen",
            tint = Color.White,
            fallbackVector = Icons.Filled.Fullscreen,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun VideoRoundButton(
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clickable(onClick = onClick)
    ) { content() }
}

/** What the expanded video asks the activity for. */
private const val VIDEO_ORIENT_AUTO = 0
private const val VIDEO_ORIENT_LANDSCAPE = 1
private const val VIDEO_ORIENT_PORTRAIT = 2

/** true = expanding a wide video turns the screen to landscape straight away. false = opens vertically by default. */
private const val VideoExpandsToLandscape = true

/**
 * Fullscreen video layout:
 *   ✕ (top-left) · mute (top-right) · ⟲10 / play-pause / 10⟳ (centre)
 *   artist + title and a lyrics button (bottom), then scrubber with elapsed / remaining time.
 * Tap anywhere to show / hide the controls; they also hide by themselves while playing.
 * Hides the system bars while it is open. A wide video opens in landscape (see [VideoExpandsToLandscape]);
 * the rotate button in the top bar switches between landscape and portrait.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoFullscreen(
    player: Player?,
    title: String,
    artist: String,
    isPlaying: Boolean,
    onClose: () -> Unit,
    onLyricsClick: () -> Unit
) {
    val view = LocalView.current
    val activity = remember(view) { view.context.findActivity() }

    // Capture the orientation before opening fullscreen so we can cleanly restore it on exit
    val originalOrientation = rememberSaveable {
        activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    val videoAspect = rememberVideoAspectRatio(player)
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Match the phone's current orientation on expand; user can toggle via the top-right rotate button
    var orientMode by rememberSaveable {
        mutableIntStateOf(
            if (isLandscape) {
                VIDEO_ORIENT_LANDSCAPE
            } else {
                VIDEO_ORIENT_PORTRAIT
            }
        )
    }

    // Apply requested orientation immediately whenever orientMode changes
    DisposableEffect(activity, orientMode) {
        activity?.requestedOrientation = when (orientMode) {
            VIDEO_ORIENT_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            VIDEO_ORIENT_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
        onDispose { }
    }

    // Hide system bars while fullscreen, restore system bars + original orientation on exit
    DisposableEffect(view, activity) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        val previousBehavior = controller?.systemBarsBehavior
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (controller != null && previousBehavior != null) {
                controller.systemBarsBehavior = previousBehavior
            }
            activity?.requestedOrientation = if (com.switchlanez08.lunarmusic.AppSettingsManager.disableLandscapeMode) {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            } else {
                originalOrientation
            }
        }
    }

    // Mute only affects this video; previous volume is restored on exit
    val restoreVolume = remember(player) { (player?.volume ?: 1f).takeIf { it > 0f } ?: 1f }
    var muted by remember { mutableStateOf(false) }
    LaunchedEffect(muted, player) { player?.volume = if (muted) 0f else restoreVolume }
    DisposableEffect(player) { onDispose { player?.volume = restoreVolume } }

    // Auto-hide controls 3.5s after the last interaction while playing
    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    LaunchedEffect(controlsVisible, isPlaying, interaction) {
        if (controlsVisible && isPlaying) {
            delay(3500.milliseconds)
            controlsVisible = false
        }
    }

    fun seekBy(deltaMs: Long) {
        val dur = PlayerManager.durationMs
        if (dur <= 0L) return
        val target = (PlayerManager.currentPositionMs + deltaMs).coerceIn(0L, dur)
        PlayerManager.seekToFraction(target.toFloat() / dur.toFloat())
        PlayerManager.syncProgress()
        interaction++
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { controlsVisible = !controlsVisible } }
    ) {
        VideoSurface(player = player, modifier = Modifier.fillMaxSize())

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Scrims keep the white controls legible over bright frames
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(if (isLandscape) 96.dp else 140.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(if (isLandscape) 150.dp else 220.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
                )

                Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    // Top bar: Close · Orientation toggle · Mute
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        VideoRoundButton(size = 40.dp, onClick = onClose) {
                            PackableIcon(
                                iconKey = "nav_close",
                                contentDescription = "Close",
                                tint = Color.White,
                                fallbackVector = Icons.Filled.Close,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            VideoRoundButton(
                                size = 40.dp,
                                onClick = {
                                    orientMode = if (isLandscape) {
                                        VIDEO_ORIENT_PORTRAIT
                                    } else {
                                        VIDEO_ORIENT_LANDSCAPE
                                    }
                                    interaction++
                                }
                            ) {
                                PackableIcon(
                                    iconKey = "interface_overscan",
                                    contentDescription = if (isLandscape) "Switch to portrait" else "Switch to landscape",
                                    tint = Color.White,
                                    fallbackVector = if (isLandscape) {
                                        Icons.Filled.StayCurrentPortrait
                                    } else {
                                        Icons.Filled.StayCurrentLandscape
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            VideoRoundButton(size = 40.dp, onClick = { muted = !muted; interaction++ }) {
                                PackableIcon(
                                    iconKey = "playback_volume",
                                    contentDescription = if (muted) "Unmute" else "Mute",
                                    tint = Color.White,
                                    fallbackVector = if (muted) Icons.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Center transport: ⟲10 · play / pause · 10⟳
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        VideoRoundButton(size = if (isLandscape) 56.dp else 64.dp, onClick = { seekBy(-10_000L) }) {
                            PackableIcon(
                                iconKey = "playback_replay10",
                                contentDescription = "Back 10 seconds",
                                tint = Color.White,
                                fallbackVector = Icons.Filled.Replay10,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        VideoRoundButton(
                            size = if (isLandscape) 76.dp else 88.dp,
                            onClick = {
                                PlayerManager.togglePlayPause()
                                interaction++
                            }
                        ) {
                            PackableIcon(
                                iconKey = if (isPlaying) "playback_pause" else "playback_play",
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                fallbackVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                        VideoRoundButton(size = if (isLandscape) 56.dp else 64.dp, onClick = { seekBy(10_000L) }) {
                            PackableIcon(
                                iconKey = "playback_forward10",
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White,
                                fallbackVector = Icons.Filled.Forward10,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    // Bottom metadata + lyrics + scrubber
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = artist,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = title,
                                fontSize = 24.sp,
                                fontWeight = FontWeight(760),
                                letterSpacing = (-0.4).sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        VideoScrubBar(onInteract = { interaction++ })
                    }
                }
            }
        }
    }
}

/** White scrubber + elapsed / remaining labels for the fullscreen video. */
@Composable
private fun VideoScrubBar(onInteract: () -> Unit, modifier: Modifier = Modifier) {
    val currentOnInteract by rememberUpdatedState(onInteract)
    val totalDurMs = PlayerManager.durationMs
    val currentPosMs = PlayerManager.currentPositionMs
    val progressFraction = if (totalDurMs > 0L) {
        (currentPosMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    if (!isDragging) scrubFraction = progressFraction
    var barWidthPx by remember { mutableIntStateOf(1) }
    val barHeight by animateDpAsState(if (isDragging) 10.dp else 6.dp, label = "video_bar_height")
    val shownPos = if (isDragging) (scrubFraction * totalDurMs).toLong() else currentPosMs

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val f = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        scrubFraction = f
                        PlayerManager.seekToFraction(f)
                        currentOnInteract()
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubFraction = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            currentOnInteract()
                        },
                        onDragEnd = {
                            PlayerManager.seekToFraction(scrubFraction)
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
                    .background(Color.White.copy(alpha = 0.3f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(scrubFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = formatMillis(shownPos), fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f))
            Text(
                text = "-${formatMillis((totalDurMs - shownPos).coerceAtLeast(0L))}",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.75f)
            )
        }
    }
}