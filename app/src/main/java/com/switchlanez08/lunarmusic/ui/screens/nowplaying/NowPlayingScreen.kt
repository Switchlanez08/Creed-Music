package com.switchlanez08.lunarmusic.ui.screens.nowplaying

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.switchlanez08.lunarmusic.AnimatedCoverManager
import com.switchlanez08.lunarmusic.AppSettingsManager
import com.switchlanez08.lunarmusic.AudioQualityTier
import com.switchlanez08.lunarmusic.CustomIconPackManager
import com.switchlanez08.lunarmusic.DownloadManager
import com.switchlanez08.lunarmusic.JellyfinManager
import com.switchlanez08.lunarmusic.PackableIcon
import com.switchlanez08.lunarmusic.PcCastManager
import com.switchlanez08.lunarmusic.PlayerManager
import com.switchlanez08.lunarmusic.PlayingTrack
import com.switchlanez08.lunarmusic.RepeatMode
import com.switchlanez08.lunarmusic.SingleAnimatedCover
import com.switchlanez08.lunarmusic.SongMenuManager
import com.switchlanez08.lunarmusic.StaticOriginalImage
import com.switchlanez08.lunarmusic.formatArtistString
import com.switchlanez08.lunarmusic.rememberNowPlayingAdaptiveGradient
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import com.switchlanez08.lunarmusic.ui.theme.LocalAppColors
import java.util.UUID
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/* ════════════════════════════════════════════════════════════════════════════
 *  Lunar Music Now Playing screen
 *
 *  Tweak the constants here if something looks a few dp off on your device.
 * ════════════════════════════════════════════════════════════════════════════ */

internal val HPad = 30.dp // screen side padding
internal val MiniArtSize = 56.dp // artwork in the compact header (lyrics / queue)
internal val PillHeight = 35.dp // shuffle / repeat / autoplay pills
internal val HistoryHeaderHeight = 60.dp
internal val SectionHeaderHeight = 50.dp
internal val ScreenBackground: Color
    @Composable get() = AppTheme.colors.background
internal val Ink: Color
    @Composable get() = AppTheme.colors.ink
internal val SoftInk: Color
    @Composable get() = AppTheme.colors.softInk
internal val FaintInk: Color
    @Composable get() = AppTheme.colors.faintInk
internal val PillBg: Color
    @Composable get() = AppTheme.colors.pillFill

/** Default background colours (base, light blob, dark blob, mid blob). Pass colours taken from the artwork. */
val DefaultNowPlayingBackground = listOf(
    Color(0xFF85878E),
    Color(0xFFB7B8BB),
    Color(0xFF30323A),
    Color(0xFF5C5E66),
)

private enum class NpMode { Artwork, Lyrics, Queue }
private enum class QueueSection { History, Continue, Autoplay }
@Suppress("UnusedPrivateMember", "UNUSED")
private enum class Glyph { Play, Pause, Rewind, Forward }
private data class QueueEntry(val item: NowPlayingListItem, val originalIndex: Int)

/* ───────────────────────────────── Main screen ───────────────────────────────── */

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    songTitle: String = "Not Playing",
    artistName: String = "Select a track",
    coverColor: Color = Color(0xFFE5E5EA),
    isExplicit: Boolean = false,
    isLossless: Boolean = false,
    onDismiss: () -> Unit = {},
    onOpenAudioQualitySettings: () -> Unit = {},
    onGoToArtist: (artistName: String, artistId: UUID?) -> Unit = { _, _ -> },
    onGoToAlbum: (albumTitle: String, artistName: String, albumId: UUID?, imageUrl: String?) -> Unit = { _, _, _, _ -> },
    /** Time-synced lyrics. Use [parseLrc] if you have `.lrc` text. */
    lyrics: List<LyricLine> = emptyList(),
    /** "Similar music will keep playing" suggestions shown when Autoplay is on. */
    autoplayItems: List<NowPlayingListItem> = emptyList(),
    /** No longer used (the background is plain white); kept so existing callers still compile. */
    @Suppress("UNUSED_PARAMETER") backgroundColors: List<Color> = DefaultNowPlayingBackground,
    onShuffleChanged: (Boolean) -> Unit = {},
    onRepeatChanged: (Boolean) -> Unit = {},
    onAutoplayChanged: (Boolean) -> Unit = {},
    onAutoplayItemClick: (NowPlayingListItem) -> Unit = {},
    onHistoryItemClick: (NowPlayingListItem) -> Unit = {},
    /** If set, replaces the built-in "Cast to" dialog (e.g. open a real MediaRouteChooserDialog). */
    onCastClick: (() -> Unit)? = null
) {
    val track = PlayerManager.currentTrack
    val isPlaying = PlayerManager.isPlaying
    val totalDurMs = PlayerManager.durationMs
    val queueList = PlayerManager.queue
    var loadedLyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }

    LaunchedEffect(track?.id) {
        val currentId = track?.id
        loadedLyrics = if (currentId != null) {
            JellyfinManager.getTrackLyrics(currentId)
        } else {
            emptyList()
        }
    }

    val activeLyrics = lyrics.ifEmpty { loadedLyrics }

    val displayTitle = track?.title ?: songTitle
    val displayArtist = formatArtistString(track?.artist ?: artistName)
    val displayAlbum = track?.albumTitle ?: "Queue"
    val displayImageUrl = track?.imageUrl
    val displayIsVideo = track?.isVideo == true
    val context = LocalContext.current
    val isCachedOrDownloaded = remember(track?.id) {
        track?.id?.let {
            DownloadManager.isDownloaded(it) || PlayerManager.isTrackCachedInPlaybackCache(it)
        } == true
    }
    val activeStreamBitrate = AppSettingsManager.resolveActiveStreamBitrate(context)
    val isTranscodingActive = !displayIsVideo && !isCachedOrDownloaded && activeStreamBitrate != null

    var fetchedQualityInfo by remember(track?.id) { mutableStateOf<Pair<String?, String>?>(null) }
    LaunchedEffect(track?.id, displayIsVideo, isTranscodingActive) {
        val currentId = track?.id
        fetchedQualityInfo = if (currentId != null && !displayIsVideo && !isTranscodingActive) {
            JellyfinManager.getTrackAudioDetails(currentId)
        } else {
            null
        }
    }

    val liveAudioFormat = PlayerManager.exoPlayer?.audioFormat
    val liveSampleRate = liveAudioFormat?.sampleRate?.takeIf { it > 0 }
    val liveBitDepth = when (liveAudioFormat?.pcmEncoding) {
        C.ENCODING_PCM_8BIT -> 8
        C.ENCODING_PCM_16BIT -> 16
        C.ENCODING_PCM_24BIT -> 24
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 24
        else -> null
    }
    val liveIsHiRes = liveSampleRate != null && liveSampleRate > 48_000

    val resolvedLosslessLabel = when {
        fetchedQualityInfo?.first != null -> fetchedQualityInfo!!.first
        liveIsHiRes && (track?.isLossless == true || isLossless) -> "Hi-Res Lossless"
        else -> track?.losslessLabel
    }

    val liveFallbackDetails = remember(liveSampleRate, liveBitDepth, resolvedLosslessLabel) {
        val khz = liveSampleRate?.let { sr ->
            if (sr % 1000 == 0) "${sr / 1000} kHz"
            else String.format(java.util.Locale.US, "%.1f kHz", sr / 1000.0)
        }
        val spec = listOfNotNull(liveBitDepth?.let { "$it-bit" }, khz).joinToString("/")
        if (spec.isNotEmpty()) "$spec ${resolvedLosslessLabel ?: "Lossless"}" else null
    }

    val resolvedAudioDetails = track?.audioDetails
        ?: fetchedQualityInfo?.second
        ?: liveFallbackDetails

    val isDolbyAtmos = !isTranscodingActive && (
            resolvedLosslessLabel?.contains("Atmos", ignoreCase = true) == true ||
                    resolvedAudioDetails?.contains("Atmos", ignoreCase = true) == true ||
                    resolvedAudioDetails?.contains("Dolby", ignoreCase = true) == true
            )

    val displayLossless =
        !isTranscodingActive && !isDolbyAtmos && (
                (track?.isLossless ?: isLossless) ||
                        resolvedLosslessLabel?.contains("Lossless", ignoreCase = true) == true ||
                        liveIsHiRes
                )
    val displayExplicit = track?.isExplicit ?: isExplicit

    val qualityBadgeKey: String? = when {
        isTranscodingActive -> null
        isDolbyAtmos -> "spatial_audio"
        resolvedLosslessLabel?.startsWith("Hi-Res") == true || (displayLossless && liveIsHiRes) -> "hires_lossless"
        displayLossless -> "lossless"
        else -> null
    }

    val maxHeBitrate = AudioQualityTier.HIGH_EFFICIENCY.maxBitrate ?: 64_000
    val displayQualityLabel = when {
        isTranscodingActive -> {
            if (activeStreamBitrate <= maxHeBitrate) {
                "High Efficiency"
            } else {
                "High Quality"
            }
        }
        isDolbyAtmos -> CustomIconPackManager.getLabel("spatial_audio", "Spatial Audio")
        qualityBadgeKey != null -> CustomIconPackManager.getLabel(
            qualityBadgeKey,
            resolvedLosslessLabel ?: if (qualityBadgeKey == "hires_lossless") "Hi-Res Lossless" else "Lossless"
        )
        else -> resolvedLosslessLabel
    }

    val displayQualityDetails = when {
        isTranscodingActive -> {
            if (activeStreamBitrate <= maxHeBitrate) {
                "HE-AAC 64 kbps"
            } else {
                "AAC 256 kbps"
            }
        }
        isDolbyAtmos -> resolvedAudioDetails ?: "${displayQualityLabel ?: "Spatial Audio"} · Multichannel"
        else -> resolvedAudioDetails
            ?: when {
                displayLossless -> "Lossless"
                displayQualityLabel == "High Quality" -> "High Quality Audio"
                else -> "High Efficiency Audio"
            }
    }

    val screenBg = ScreenBackground
    var isVideoFullscreen by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = isVideoFullscreen) { isVideoFullscreen = false }

    var mode by remember { mutableStateOf(NpMode.Artwork) }

    LaunchedEffect(displayIsVideo) {
        if (!displayIsVideo) {
            isVideoFullscreen = false
        } else if (mode == NpMode.Lyrics) {
            mode = NpMode.Artwork
        }
    }

    val favoriteContext = LocalContext.current
    val favScope = rememberCoroutineScope()

    // Reading favoriteVersion makes this redraw whenever any favorite changes
    val isFavourite = remember(track?.id, JellyfinManager.favoriteVersion) {
        track?.id?.let { JellyfinManager.isTrackFavorite(it) } == true
    }

    LaunchedEffect(track?.id) {
        val currentId = track?.id ?: return@LaunchedEffect
        JellyfinManager.syncTrackFavoriteStatus(currentId)
    }

    val toggleFavorite: () -> Unit = {
        val currentId = track?.id
        if (currentId != null) {
            favScope.launch {
                val newState = !JellyfinManager.isTrackFavorite(currentId)
                val ok = JellyfinManager.setFavorite(currentId, newState)
                if (!ok) {
                    android.widget.Toast.makeText(
                        favoriteContext,
                        "Could not update favourite on server",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val shuffleOn = PlayerManager.isShuffleEnabled
    val repeatMode = PlayerManager.repeatMode
    val autoplayOn = PlayerManager.isAutoplayEnabled
    val fetchedAutoplayTracks = PlayerManager.autoplayQueue

    val effectiveAutoplayItems = autoplayItems.ifEmpty {
        fetchedAutoplayTracks.map {
            NowPlayingListItem(
                id = it.id.toString(),
                title = it.title,
                artist = it.artist,
                imageUrl = it.imageUrl,
                isExplicit = it.isExplicit
            )
        }
    }

    var showCastDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showGoToSheet by remember { mutableStateOf(false) }
    var resolvedArtists by remember { mutableStateOf<List<Triple<String, UUID?, String?>>>(emptyList()) }
    var resolvedAlbumId by remember { mutableStateOf<UUID?>(null) }

    LaunchedEffect(showGoToSheet, track?.id) {
        if (showGoToSheet && track != null) {
            val artistNames = displayArtist
                .split(",", "&", "feat.", "ft.")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val allArtists = JellyfinManager.getArtists()

            resolvedArtists = artistNames.map { name ->
                val match = allArtists.firstOrNull { it.name.equals(name, ignoreCase = true) }
                Triple(name, match?.id, match?.imageUrl)
            }

            val albumMatch = JellyfinManager.getAlbums().firstOrNull {
                it.title.equals(displayAlbum, ignoreCase = true)
            }
            resolvedAlbumId = albumMatch?.id
        }
    }

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isDismissing = false
        dragOffsetY = 0f
    }
    val animatedOffsetY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
        label = "dismiss_drag"
    )
    val dismissThresholdPx = with(LocalDensity.current) { 90.dp.toPx() }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            PlayerManager.syncProgress()
            delay(250.milliseconds)
        }
    }

    LaunchedEffect(mode) { controlsVisible = true }
    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (mode != NpMode.Artwork) {
                    if (available.y < -6f) controlsVisible = false
                    else if (available.y > 6f) controlsVisible = true
                }
                return Offset.Zero
            }
        }
    }

    val adaptiveNp = rememberNowPlayingAdaptiveGradient(displayImageUrl)
    val isAdaptiveDark = adaptiveNp.isActive && adaptiveNp.ink == Color.White
    val isDarkTheme = if (adaptiveNp.isActive) isAdaptiveDark else AppTheme.colors.isOledDark
    val effectiveColors = if (adaptiveNp.isActive) {
        AppTheme.colors.copy(
            isOledDark = isAdaptiveDark,
            background = adaptiveNp.bottomColor,
            surface = adaptiveNp.middleColor,
            surfaceCard = adaptiveNp.ink.copy(alpha = if (isAdaptiveDark) 0.14f else 0.07f),
            surfaceGrouped = adaptiveNp.bottomColor.copy(alpha = 0.96f),
            pillFill = adaptiveNp.pillFill,
            ink = adaptiveNp.ink,
            softInk = adaptiveNp.softInk,
            faintInk = adaptiveNp.faintInk,
            accent = adaptiveNp.ink,
            onAccent = adaptiveNp.bottomColor
        )
    } else {
        AppTheme.colors
    }
    LaunchedEffect(displayImageUrl, adaptiveNp.isActive, effectiveColors) {
        val url = displayImageUrl
        if (!url.isNullOrBlank() && adaptiveNp.isActive) {
            com.switchlanez08.lunarmusic.ActiveScreenTheme.colorsByUrl[url] = effectiveColors
        }
    }

    val view = LocalView.current
    DisposableEffect(view, isDarkTheme) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = !isDarkTheme
        onDispose {
            if (controller != null && previous != null) {
                controller.isAppearanceLightStatusBars = previous
            }
        }
    }

    DisposableEffect(Unit) {
        AnimatedCoverManager.isNowPlayingOpen = true
        onDispose {
            AnimatedCoverManager.isNowPlayingOpen = false
        }
    }

    val currentIndex = PlayerManager.currentIndex
    val continueEntries: List<QueueEntry> = remember(mode, queueList.toList(), currentIndex, track?.id) {
        if (mode == NpMode.Queue) {
            queueList.withIndex()
                .filter { it.index > currentIndex }
                .map {
                    QueueEntry(
                        NowPlayingListItem(
                            id = it.value.id.toString(),
                            title = it.value.title,
                            artist = it.value.artist,
                            imageUrl = it.value.imageUrl,
                            isExplicit = it.value.isExplicit
                        ),
                        it.index
                    )
                }
        } else emptyList()
    }

    CompositionLocalProvider(LocalAppColors provides effectiveColors) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, animatedOffsetY.roundToInt().coerceAtLeast(0)) }
                .pointerInput(isVideoFullscreen) {
                    if (isVideoFullscreen) return@pointerInput
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dragAmount ->
                            if (isDismissing) return@detectVerticalDragGestures
                            change.consume()
                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                        },
                        onDragEnd = {
                            if (dragOffsetY >= dismissThresholdPx) {
                                isDismissing = true
                                onDismiss()
                            } else {
                                dragOffsetY = 0f
                            }
                        },
                        onDragCancel = {
                            if (!isDismissing) dragOffsetY = 0f
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (adaptiveNp.isActive) {
                            Modifier
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            adaptiveNp.topColor,
                                            adaptiveNp.middleColor,
                                            adaptiveNp.bottomColor
                                        )
                                    )
                                )
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            adaptiveNp.topColor.copy(alpha = 0.55f),
                                            Color.Transparent
                                        ),
                                        radius = 950f
                                    )
                                )
                        } else {
                            Modifier.background(screenBg)
                        }
                    )
            )

            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

            if (isLandscape) {
                LandscapeNowPlayingBody(
                    isDismissDragging = dragOffsetY > 0f,
                    title = displayTitle,
                    artist = displayArtist,
                    album = displayAlbum,
                    imageUrl = displayImageUrl,
                    coverColor = coverColor,
                    isExplicit = displayExplicit,
                    isFavourite = isFavourite,
                    isPlaying = isPlaying,
                    isVideo = displayIsVideo,
                    isVideoFullscreen = isVideoFullscreen,
                    qualityLabel = displayQualityLabel,
                    qualityBadgeKey = qualityBadgeKey,
                    mode = mode,
                    lyrics = activeLyrics,
                    totalDurMs = totalDurMs,
                    continueEntries = continueEntries,
                    autoplayItems = effectiveAutoplayItems,
                    shuffleOn = shuffleOn,
                    repeatMode = repeatMode,
                    autoplayOn = autoplayOn,
                    onEnterFullscreen = { isVideoFullscreen = true },
                    onTitleArtistClick = { if (track != null) showGoToSheet = true },
                    onFavouriteClick = toggleFavorite,
                    onMoreClick = { track?.let { SongMenuManager.open(it) } },
                    onQualityClick = { showQualityDialog = true },
                    onLyricsClick = {
                        if (!displayIsVideo) {
                            mode = if (mode == NpMode.Lyrics) NpMode.Artwork else NpMode.Lyrics
                        }
                    },
                    onCastClick = {
                        if (onCastClick != null) onCastClick() else showCastDialog = true
                    },
                    onQueueClick = {
                        mode = if (mode == NpMode.Queue) NpMode.Artwork else NpMode.Queue
                    },
                    onShuffle = {
                        PlayerManager.toggleShuffle()
                        onShuffleChanged(PlayerManager.isShuffleEnabled)
                    },
                    onRepeat = {
                        PlayerManager.cycleRepeatMode()
                        onRepeatChanged(PlayerManager.repeatMode != RepeatMode.OFF)
                    },
                    onAutoplay = {
                        PlayerManager.toggleAutoplay()
                        onAutoplayChanged(PlayerManager.isAutoplayEnabled)
                    },
                    onContinueClick = { originalIndex ->
                        PlayerManager.playTracks(queueList, originalIndex)
                    },
                    onAutoplayItemClick = { item ->
                        val idx = fetchedAutoplayTracks.indexOfFirst { it.id.toString() == item.id }
                        if (idx >= 0) {
                            PlayerManager.playFromAutoplay(idx)
                        } else {
                            onAutoplayItemClick(item)
                        }
                    },
                    onHistoryItemClick = { item ->
                        val idx = queueList.indexOfFirst { it.id.toString() == item.id }
                        if (idx >= 0) {
                            PlayerManager.playTracks(queueList, idx)
                        } else {
                            runCatching { UUID.fromString(item.id) }.getOrNull()?.let { uuid ->
                                val historyTrack = PlayingTrack(
                                    id = uuid,
                                    title = item.title,
                                    artist = item.artist,
                                    albumTitle = "History",
                                    imageUrl = item.imageUrl,
                                    isExplicit = item.isExplicit
                                )
                                PlayerManager.playTracks(listOf(historyTrack), 0)
                            }
                            onHistoryItemClick(item)
                        }
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                    Reveal(
                        visible = mode == NpMode.Artwork,
                        enter = fadeIn(tween(300)),
                        exit = fadeOut(tween(200))
                    ) {
                        ArtworkContent(
                            trackId = track?.id,
                            isDismissDragging = dragOffsetY > 0f,
                            title = displayTitle,
                            artist = displayArtist,
                            imageUrl = displayImageUrl,
                            coverColor = coverColor,
                            isExplicit = displayExplicit,
                            isFavourite = isFavourite,
                            isPlaying = isPlaying,
                            isVideo = displayIsVideo,
                            isVideoFullscreen = isVideoFullscreen,
                            onEnterFullscreen = { isVideoFullscreen = true },
                            onTitleArtistClick = { if (track != null) showGoToSheet = true },
                            onFavouriteClick = toggleFavorite,
                            onMoreClick = { track?.let { SongMenuManager.open(it) } }
                        )
                    }

                    Reveal(
                        visible = mode != NpMode.Artwork,
                        enter = fadeIn(tween(300)),
                        exit = fadeOut(tween(200))
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            MiniPlayerHeader(
                                songTitle = displayTitle,
                                artistName = displayArtist,
                                imageUrl = displayImageUrl,
                                coverColor = coverColor,
                                isExplicit = displayExplicit,
                                isFavourite = isFavourite,
                                onTitleArtistClick = { if (track != null) showGoToSheet = true },
                                onFavouriteClick = toggleFavorite,
                                onMoreClick = { track?.let { SongMenuManager.open(it) } }
                            )
                            Crossfade(
                                targetState = mode,
                                animationSpec = tween(250),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                label = "np_body"
                            ) { m ->
                                when (m) {
                                    NpMode.Lyrics -> LyricsContent(
                                        lyrics = activeLyrics,
                                        durationMs = totalDurMs,
                                        scrollConnection = scrollConnection,
                                        onAtTop = { controlsVisible = true }
                                    )

                                    NpMode.Queue -> QueueContent(
                                        album = displayAlbum,
                                        continueItems = continueEntries,
                                        autoplayItems = effectiveAutoplayItems,
                                        shuffleOn = shuffleOn,
                                        repeatMode = repeatMode,
                                        autoplayOn = autoplayOn,
                                        onShuffle = {
                                            PlayerManager.toggleShuffle()
                                            onShuffleChanged(PlayerManager.isShuffleEnabled)
                                        },
                                        onRepeat = {
                                            PlayerManager.cycleRepeatMode()
                                            onRepeatChanged(PlayerManager.repeatMode != RepeatMode.OFF)
                                        },
                                        onAutoplay = {
                                            PlayerManager.toggleAutoplay()
                                            onAutoplayChanged(PlayerManager.isAutoplayEnabled)
                                        },
                                        onContinueClick = { originalIndex ->
                                            PlayerManager.playTracks(queueList, originalIndex)
                                        },
                                        onAutoplayItemClick = { item ->
                                            val idx =
                                                fetchedAutoplayTracks.indexOfFirst { it.id.toString() == item.id }
                                            if (idx >= 0) {
                                                PlayerManager.playFromAutoplay(idx)
                                            } else {
                                                onAutoplayItemClick(item)
                                            }
                                        },
                                        onHistoryItemClick = { item ->
                                            val idx =
                                                queueList.indexOfFirst { it.id.toString() == item.id }
                                            if (idx >= 0) {
                                                PlayerManager.playTracks(queueList, idx)
                                            } else {
                                                runCatching { UUID.fromString(item.id) }.getOrNull()
                                                    ?.let { uuid ->
                                                        val historyTrack = PlayingTrack(
                                                            id = uuid,
                                                            title = item.title,
                                                            artist = item.artist,
                                                            albumTitle = "History",
                                                            imageUrl = item.imageUrl,
                                                            isExplicit = item.isExplicit
                                                        )
                                                        PlayerManager.playTracks(
                                                            listOf(historyTrack),
                                                            0
                                                        )
                                                    }
                                                onHistoryItemClick(item)
                                            }
                                        },
                                        scrollConnection = scrollConnection,
                                        onAtTop = { controlsVisible = true }
                                    )

                                    NpMode.Artwork -> Box(modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = controlsVisible || mode == NpMode.Artwork,
                    enter = fadeIn(tween(220)) + expandVertically(tween(260)),
                    exit = fadeOut(tween(180)) + shrinkVertically(tween(260))
                ) {
                    PlayerControls(
                        isPlaying = isPlaying,
                        isVideo = displayIsVideo,
                        qualityLabel = displayQualityLabel,
                        qualityBadgeKey = qualityBadgeKey,
                        mode = mode,
                        onQualityClick = { showQualityDialog = true },
                        onLyricsClick = {
                            if (!displayIsVideo) {
                                mode = if (mode == NpMode.Lyrics) NpMode.Artwork else NpMode.Lyrics
                            }
                        },
                        onCastClick = {
                            if (onCastClick != null) onCastClick() else showCastDialog = true
                        },
                        onQueueClick = {
                            mode = if (mode == NpMode.Queue) NpMode.Artwork else NpMode.Queue
                        }
                    )
                }
                }
            }

            if (showCastDialog) {
                CastChooserDialog(onDismiss = { showCastDialog = false })
            }

            if (showQualityDialog) {
                AudioQualityDialog(
                    title = displayQualityLabel ?: "Lossless",
                    subtitle = displayQualityDetails,
                    badgeKey = qualityBadgeKey,
                    onDismiss = { showQualityDialog = false },
                    onSettingsClick = {
                        showQualityDialog = false
                        onDismiss()
                        onOpenAudioQualitySettings()
                    }
                )
            }

            if (isVideoFullscreen && displayIsVideo) {
                VideoFullscreen(
                    player = PlayerManager.exoPlayer,
                    title = displayTitle,
                    artist = displayArtist,
                    isPlaying = isPlaying,
                    onClose = { isVideoFullscreen = false },
                    onLyricsClick = {
                        isVideoFullscreen = false
                        mode = NpMode.Lyrics
                    }
                )
            }

            if (showGoToSheet && track != null) {
                val fallbackNames = displayArtist.split(",", "&", "feat.", "ft.").map { it.trim() }
                    .filter { it.isNotEmpty() }
                val artistsToShow = resolvedArtists.ifEmpty {
                    fallbackNames.map { Triple(it, null, null) }
                }
                val primaryArtist = artistsToShow.firstOrNull()?.first ?: displayArtist

                ModalBottomSheet(
                    onDismissRequest = { showGoToSheet = false },
                    sheetState = @Suppress("DEPRECATION") rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = AppTheme.colors.background,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    dragHandle = null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        artistsToShow.forEach { (artistNameItem, artistIdItem, artistImageUrlItem) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showGoToSheet = false
                                        onDismiss()
                                        onGoToArtist(artistNameItem, artistIdItem)
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(AppTheme.colors.surfaceCard)
                                ) {
                                    if (artistImageUrlItem != null) {
                                        StaticOriginalImage(
                                            imageUrl = artistImageUrlItem,
                                            contentDescription = artistNameItem,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = artistNameItem.take(1).uppercase(),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Ink
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(start = 16.dp)) {
                                    Text(
                                        text = "Go to Artist",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Ink
                                    )
                                    Text(
                                        text = artistNameItem,
                                        fontSize = 14.sp,
                                        color = SoftInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (!displayIsVideo) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showGoToSheet = false
                                        onDismiss()
                                        onGoToAlbum(
                                            displayAlbum,
                                            primaryArtist,
                                            resolvedAlbumId,
                                            displayImageUrl
                                        )
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AppTheme.colors.surfaceCard)
                                ) {
                                    if (displayImageUrl != null) {
                                        StaticOriginalImage(
                                            imageUrl = displayImageUrl,
                                            contentDescription = displayAlbum,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(start = 16.dp)) {
                                    Text(
                                        text = "Go to Album",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Ink
                                    )
                                    Text(
                                        text = displayAlbum,
                                        fontSize = 14.sp,
                                        color = SoftInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ─────────────────────────────── Landscape layout ─────────────────────────────── */

@Composable
private fun LandscapeNowPlayingBody(
    isDismissDragging: Boolean,
    title: String,
    artist: String,
    album: String,
    imageUrl: String?,
    coverColor: Color,
    isExplicit: Boolean,
    isFavourite: Boolean,
    isPlaying: Boolean,
    isVideo: Boolean,
    isVideoFullscreen: Boolean,
    qualityLabel: String?,
    qualityBadgeKey: String?,
    mode: NpMode,
    lyrics: List<LyricLine>,
    totalDurMs: Long,
    continueEntries: List<QueueEntry>,
    autoplayItems: List<NowPlayingListItem>,
    shuffleOn: Boolean,
    repeatMode: RepeatMode,
    autoplayOn: Boolean,
    onEnterFullscreen: () -> Unit,
    onTitleArtistClick: () -> Unit,
    onFavouriteClick: () -> Unit,
    onMoreClick: () -> Unit,
    onQualityClick: () -> Unit,
    onLyricsClick: () -> Unit,
    onCastClick: () -> Unit,
    onQueueClick: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onAutoplay: () -> Unit,
    onContinueClick: (Int) -> Unit,
    onAutoplayItemClick: (NowPlayingListItem) -> Unit,
    onHistoryItemClick: (NowPlayingListItem) -> Unit
) {
    val exoPlayer = PlayerManager.exoPlayer
    val videoAspect by animateFloatAsState(
        targetValue = rememberVideoAspectRatio(exoPlayer),
        animationSpec = tween(250),
        label = "landscape_video_aspect"
    )
    val isUserPaused = !isPlaying && (exoPlayer?.playWhenReady == false)
    val artScale by animateFloatAsState(
        targetValue = if (isVideo || !isUserPaused) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "landscape_art_scale"
    )
    val shape = RoundedCornerShape(14.dp)
    val haptics = LocalHapticFeedback.current
    val queue = PlayerManager.queue
    val activeIdx = PlayerManager.currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
    val pageCount = queue.size.coerceAtLeast(1)

    val pagerState = rememberPagerState(
        initialPage = activeIdx,
        pageCount = { pageCount }
    )
    var pendingSwipePage by remember { mutableIntStateOf(-1) }

    LaunchedEffect(activeIdx, pageCount) {
        if (pendingSwipePage == activeIdx) {
            pendingSwipePage = -1
            return@LaunchedEffect
        }
        if (pendingSwipePage != -1) return@LaunchedEffect
        if (activeIdx in 0 until pageCount && pagerState.currentPage != activeIdx && !pagerState.isScrollInProgress) {
            if (kotlin.math.abs(pagerState.currentPage - activeIdx) == 1) {
                pagerState.animateScrollToPage(
                    page = activeIdx,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
                )
            } else {
                pagerState.scrollToPage(activeIdx)
            }
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val settled = pagerState.settledPage
        if (queue.isNotEmpty() && settled in queue.indices && settled != activeIdx) {
            pendingSwipePage = settled
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (settled == activeIdx + 1) {
                PlayerManager.skipNext()
            } else {
                PlayerManager.playTracks(queue, settled)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            // LEFT PANE: Large square / video artwork
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp)
            ) {
                HorizontalPager(
                    state = pagerState,
                    key = { page -> "land_${queue.getOrNull(page)?.id?.toString() ?: "page"}_$page" },
                    userScrollEnabled = !isVideoFullscreen && pageCount > 1 && !isDismissDragging,
                    pageSpacing = 16.dp,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val pageTrack = queue.getOrNull(page)
                    val isCurrentPage = page == activeIdx
                    val pageIsVideo = pageTrack?.isVideo ?: isVideo
                    val pageImageUrl = pageTrack?.imageUrl ?: if (page == activeIdx) imageUrl else null
                    val pageTitle = pageTrack?.title ?: title

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .aspectRatio(if (pageIsVideo) videoAspect else 1f)
                                .graphicsLayer {
                                    scaleX = if (isCurrentPage) artScale else 0.94f
                                    scaleY = if (isCurrentPage) artScale else 0.94f
                                }
                                .shadow(
                                    elevation = 16.dp,
                                    shape = shape,
                                    clip = false,
                                    ambientColor = Color.Black.copy(alpha = 0.34f),
                                    spotColor = Color.Black.copy(alpha = 0.34f)
                                )
                                .clip(shape)
                                .background(if (pageIsVideo) Color.Black else coverColor)
                        ) {
                            if (pageIsVideo && isCurrentPage) {
                                VideoSurface(
                                    player = if (isVideoFullscreen) null else exoPlayer,
                                    modifier = Modifier.fillMaxSize()
                                )
                                FullscreenGlyphButton(
                                    onClick = onEnterFullscreen,
                                    modifier = Modifier.align(Alignment.TopStart)
                                )
                            } else if (pageImageUrl != null) {
                                if (isCurrentPage) {
                                    SingleAnimatedCover(
                                        ownerId = "now_playing_landscape",
                                        imageUrl = pageImageUrl,
                                        contentDescription = pageTitle,
                                        startupDelayMs = 240L,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    StaticOriginalImage(
                                        imageUrl = pageImageUrl,
                                        contentDescription = pageTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // RIGHT PANE: Title/Artist header + Mode Body (Controls / Lyrics / Queue) + Bottom Mode Bar
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .padding(end = 6.dp)
            ) {
                // Header row (shown on Controls & Lyrics views; hidden on Queue view)
                if (mode != NpMode.Queue) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 6.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onTitleArtistClick
                                )
                                .padding(end = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = title,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(760),
                                    letterSpacing = (-0.35).sp,
                                    color = Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isExplicit) {
                                    ExplicitBadge(size = 12.dp, modifier = Modifier.padding(start = 6.dp))
                                }
                            }
                            Text(
                                text = artist,
                                fontSize = 17.sp,
                                fontWeight = FontWeight(450),
                                letterSpacing = (-0.2).sp,
                                color = SoftInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CircleIconButton(
                            iconKey = if (isFavourite) "rating_star_filled" else "rating_star",
                            fallbackVector = if (isFavourite) Icons.Filled.Star else Icons.Filled.StarBorder,
                            description = "Favourite",
                            tint = Ink,
                            onClick = onFavouriteClick
                        )
                        CircleIconButton(
                            iconKey = "action_more",
                            fallbackVector = Icons.Filled.MoreHoriz,
                            description = "More",
                            tint = Ink,
                            onClick = onMoreClick
                        )
                    }
                }

                // Middle Body: Transport Controls (default) / Lyrics / Queue
                Crossfade(
                    targetState = mode,
                    animationSpec = tween(220),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "landscape_right_body"
                ) { activeMode ->
                    when (activeMode) {
                        NpMode.Artwork -> {
                            LandscapeTransportBody(
                                isPlaying = isPlaying,
                                qualityLabel = qualityLabel,
                                qualityBadgeKey = qualityBadgeKey,
                                onQualityClick = onQualityClick
                            )
                        }
                        NpMode.Lyrics -> {
                            val noopScroll = remember { object : NestedScrollConnection {} }
                            LyricsContent(
                                lyrics = lyrics,
                                durationMs = totalDurMs,
                                scrollConnection = noopScroll,
                                onAtTop = {}
                            )
                        }
                        NpMode.Queue -> {
                            val noopScroll = remember { object : NestedScrollConnection {} }
                            QueueContent(
                                album = album,
                                continueItems = continueEntries,
                                autoplayItems = autoplayItems,
                                shuffleOn = shuffleOn,
                                repeatMode = repeatMode,
                                autoplayOn = autoplayOn,
                                onShuffle = onShuffle,
                                onRepeat = onRepeat,
                                onAutoplay = onAutoplay,
                                onContinueClick = onContinueClick,
                                onAutoplayItemClick = onAutoplayItemClick,
                                onHistoryItemClick = onHistoryItemClick,
                                scrollConnection = noopScroll,
                                onAtTop = {}
                            )
                        }
                    }
                }

                // Bottom Mode Bar: Lyrics | Cast | Queue
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    ModeButton(
                        active = !isVideo && mode == NpMode.Lyrics,
                        enabled = !isVideo,
                        onClick = onLyricsClick,
                        useFilledState = true,
                        inactiveTint = if (isVideo) FaintInk.copy(alpha = 0.35f) else Ink
                    ) { tint ->
                        PackableIcon(
                            iconKey = if (!isVideo && mode == NpMode.Lyrics) "playback_lyrics_filled" else "playback_lyrics",
                            contentDescription = "Lyrics",
                            tint = tint,
                            fallbackVector = if (!isVideo && mode == NpMode.Lyrics) Icons.Filled.FormatQuote else Icons.Outlined.FormatQuote,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    ModeButton(
                        active = false,
                        onClick = onCastClick
                    ) { tint ->
                        PackableIcon(
                            iconKey = "output_cast",
                            contentDescription = "Cast",
                            tint = tint,
                            fallbackVector = Icons.Filled.Cast,
                            modifier = Modifier.size(25.dp)
                        )
                    }

                    ModeButton(
                        active = mode == NpMode.Queue,
                        onClick = onQueueClick,
                        useFilledState = true
                    ) { tint ->
                        PackableIcon(
                            iconKey = if (mode == NpMode.Queue) "playback_queue_active" else "playback_queue",
                            contentDescription = "Up Next Queue",
                            tint = tint,
                            fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeTransportBody(
    isPlaying: Boolean,
    qualityLabel: String?,
    qualityBadgeKey: String?,
    onQualityClick: () -> Unit
) {
    val totalDurMs = PlayerManager.durationMs
    val currentPosMs = PlayerManager.currentPositionMs
    val progressFraction = if (totalDurMs > 0L) {
        (currentPosMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    if (!isDragging) scrubFraction = progressFraction
    var barWidthPx by remember { mutableIntStateOf(1) }
    val barHeight by animateDpAsState(if (isDragging) 9.dp else 5.dp, label = "land_bar_height")
    val shownPos = if (isDragging) (scrubFraction * totalDurMs).toLong() else currentPosMs

    Column(
        verticalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp)
    ) {
        // Scrubber + Timestamps + Quality Badge
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val newFrac = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            scrubFraction = newFrac
                            PlayerManager.seekToFraction(newFrac)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { isDragging = true },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                scrubFraction = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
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
                        .background(PillBg)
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            ) {
                Text(
                    text = formatMillis(shownPos),
                    fontSize = 11.sp,
                    color = FaintInk,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                if (qualityLabel != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onQualityClick
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        if (qualityBadgeKey != null) {
                            PackableIcon(
                                iconKey = qualityBadgeKey,
                                contentDescription = qualityLabel,
                                tint = SoftInk,
                                fallbackVector = if (qualityBadgeKey == "spatial_audio") Icons.Filled.SurroundSound else Icons.Filled.GraphicEq,
                                modifier = Modifier
                                    .padding(end = 5.dp)
                                    .size(14.dp)
                            )
                        }
                        Text(
                            text = qualityLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SoftInk
                        )
                    }
                }
                Text(
                    text = "-${formatMillis((totalDurMs - shownPos).coerceAtLeast(0L))}",
                    fontSize = 11.sp,
                    color = FaintInk,
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }

        // Centered Transport Controls (Previous | Play/Pause | Next — no volume slider)
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            PressableBox(
                onClick = { PlayerManager.skipPrevious() },
                modifier = Modifier.size(60.dp)
            ) {
                PackableIcon(
                    iconKey = "playback_prev",
                    contentDescription = "Previous",
                    tint = Ink,
                    fallbackVector = Icons.Filled.SkipPrevious,
                    modifier = Modifier.size(44.dp)
                )
            }

            PressableBox(
                onClick = { PlayerManager.togglePlayPause() },
                modifier = Modifier.size(68.dp)
            ) {
                Crossfade(targetState = isPlaying, animationSpec = tween(150), label = "land_play_pause") { playing ->
                    PackableIcon(
                        iconKey = if (playing) "playback_pause" else "playback_play",
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = Ink,
                        fallbackVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        modifier = Modifier.size(54.dp)
                    )
                }
            }

            PressableBox(
                onClick = { PlayerManager.skipNext() },
                modifier = Modifier.size(60.dp)
            ) {
                PackableIcon(
                    iconKey = "playback_next",
                    contentDescription = "Next",
                    tint = Ink,
                    fallbackVector = Icons.Filled.SkipNext,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
    }
}

/* ───────────────────────────────── Artwork view ───────────────────────────────── */

@Composable
private fun ArtworkContent(
    trackId: UUID?,
    isDismissDragging: Boolean = false,
    title: String,
    artist: String,
    imageUrl: String?,
    coverColor: Color,
    isExplicit: Boolean,
    isFavourite: Boolean,
    isPlaying: Boolean,
    isVideo: Boolean = false,
    isVideoFullscreen: Boolean = false,
    onEnterFullscreen: () -> Unit = {},
    onTitleArtistClick: () -> Unit = {},
    onFavouriteClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val primaryInk = Ink
    val secondaryInk = SoftInk
    val exoPlayer = PlayerManager.exoPlayer

    val videoAspect by animateFloatAsState(
        targetValue = rememberVideoAspectRatio(exoPlayer),
        animationSpec = tween(250),
        label = "video_aspect"
    )

    val isUserPaused = !isPlaying && (exoPlayer?.playWhenReady == false)
    val scale by animateFloatAsState(
        targetValue = if (isVideo || !isUserPaused) 1f else 0.89f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "art_scale"
    )
    val shape = RoundedCornerShape(if (isVideo) 14.dp else 12.dp)
    val haptics = LocalHapticFeedback.current
    val queue = PlayerManager.queue
    val activeIdx = PlayerManager.currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
    val pageCount = queue.size.coerceAtLeast(1)

    val pagerState = rememberPagerState(
        initialPage = activeIdx,
        pageCount = { pageCount }
    )
    var pendingSwipePage by remember { mutableIntStateOf(-1) }

    // Keep pager synced when track changes externally (Next/Prev buttons or auto-advance)
    LaunchedEffect(activeIdx, pageCount) {
        if (pendingSwipePage == activeIdx) {
            pendingSwipePage = -1
            return@LaunchedEffect
        }
        if (pendingSwipePage != -1) return@LaunchedEffect
        if (activeIdx in 0 until pageCount && pagerState.currentPage != activeIdx && !pagerState.isScrollInProgress) {
            if (kotlin.math.abs(pagerState.currentPage - activeIdx) == 1) {
                pagerState.animateScrollToPage(
                    page = activeIdx,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
                )
            } else {
                pagerState.scrollToPage(activeIdx)
            }
        }
    }

    // Trigger track skip when the user swipes to a new page
    LaunchedEffect(pagerState.settledPage) {
        val settled = pagerState.settledPage
        if (queue.isNotEmpty() && settled in queue.indices && settled != activeIdx) {
            pendingSwipePage = settled
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (settled == activeIdx + 1) {
                PlayerManager.skipNext()
            } else {
                PlayerManager.playTracks(queue, settled)
            }
        }
    }

    var verticalGestureLock by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                            val firstDown = down.changes.firstOrNull { it.pressed } ?: continue
                            val startPos = firstDown.position
                            var decided = false
                            while (true) {
                                val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                val current = event.changes.firstOrNull { it.id == firstDown.id }
                                if (current == null || !current.pressed) {
                                    verticalGestureLock = false
                                    break
                                }
                                if (!decided) {
                                    val dx = kotlin.math.abs(current.position.x - startPos.x)
                                    val dy = kotlin.math.abs(current.position.y - startPos.y)
                                    if (dx > 10f || dy > 10f) {
                                        decided = true
                                        verticalGestureLock = dy > dx * 0.85f
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            HorizontalPager(
                state = pagerState,
                key = { page -> "${queue.getOrNull(page)?.id?.toString() ?: "page"}_$page" },
                userScrollEnabled = !isVideoFullscreen && pageCount > 1 && !isDismissDragging && !verticalGestureLock,
                contentPadding = PaddingValues(horizontal = if (isVideo) 22.dp else 18.dp),
                pageSpacing = 16.dp,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageTrack = queue.getOrNull(page)
                val isCurrentPage = page == activeIdx
                val pageIsVideo = pageTrack?.isVideo ?: isVideo
                val pageImageUrl = pageTrack?.imageUrl ?: if (page == activeIdx) imageUrl else null
                val pageTitle = pageTrack?.title ?: title

                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                    .coerceIn(-1f, 1f)
                val absOffset = kotlin.math.abs(pageOffset)
                val pageScale = (1f - absOffset * 0.06f) * (if (isCurrentPage) scale else 1f)
                val pageAlpha = 1f - absOffset * 0.22f

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .then(if (pageIsVideo) Modifier else Modifier.fillMaxWidth())
                            .aspectRatio(if (pageIsVideo) videoAspect else 1f)
                            .graphicsLayer {
                                scaleX = pageScale
                                scaleY = pageScale
                                alpha = pageAlpha
                            }
                            .shadow(
                                elevation = 14.dp,
                                shape = shape,
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.30f),
                                spotColor = Color.Black.copy(alpha = 0.30f)
                            )
                            .clip(shape)
                            .background(if (pageIsVideo) Color.Black else coverColor)
                    ) {
                        if (pageIsVideo && isCurrentPage) {
                            VideoSurface(
                                player = if (isVideoFullscreen) null else exoPlayer,
                                modifier = Modifier.fillMaxSize()
                            )
                            FullscreenGlyphButton(
                                onClick = onEnterFullscreen,
                                modifier = Modifier.align(Alignment.TopStart)
                            )
                        } else if (pageImageUrl != null) {
                            if (isCurrentPage) {
                                SingleAnimatedCover(
                                    ownerId = "now_playing_screen",
                                    imageUrl = pageImageUrl,
                                    contentDescription = pageTitle,
                                    startupDelayMs = 240L,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                StaticOriginalImage(
                                    imageUrl = pageImageUrl,
                                    contentDescription = pageTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = HPad, end = HPad - 7.dp, bottom = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTitleArtistClick
                    )
                    .padding(end = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 21.sp,
                        fontWeight = FontWeight(760),
                        letterSpacing = (-0.4).sp,
                        color = primaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isExplicit) ExplicitBadge(size = 12.dp, modifier = Modifier.padding(start = 5.dp))
                }
                Text(
                    text = artist,
                    fontSize = 18.sp,
                    fontWeight = FontWeight(450),
                    letterSpacing = (-0.2).sp,
                    color = secondaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CircleIconButton(
                iconKey = if (isFavourite) "rating_star_filled" else "rating_star",
                fallbackVector = if (isFavourite) Icons.Filled.Star else Icons.Filled.StarBorder,
                description = "Favourite",
                tint = primaryInk,
                onClick = onFavouriteClick
            )
            CircleIconButton(
                iconKey = "action_more",
                fallbackVector = Icons.Filled.MoreHoriz,
                description = "More",
                tint = primaryInk,
                onClick = onMoreClick
            )
        }
    }
}

/* ────────────────────────────────── Queue view ────────────────────────────────── */

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun QueueContent(
    album: String,
    continueItems: List<QueueEntry>,
    autoplayItems: List<NowPlayingListItem>,
    shuffleOn: Boolean,
    repeatMode: RepeatMode,
    autoplayOn: Boolean,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onAutoplay: () -> Unit,
    onContinueClick: (Int) -> Unit,
    onAutoplayItemClick: (NowPlayingListItem) -> Unit,
    onHistoryItemClick: (NowPlayingListItem) -> Unit,
    scrollConnection: NestedScrollConnection,
    onAtTop: () -> Unit
) {
    val history = NowPlayingHistory.items
    var clearing by remember { mutableStateOf(false) }
    LaunchedEffect(clearing) {
        if (clearing) {
            delay(380.milliseconds)
            NowPlayingHistory.clear()
            clearing = false
        }
    }
    val showHistory = history.isNotEmpty() && !clearing
    val showAutoplay = autoplayOn && autoplayItems.isNotEmpty()
    val placeholder = PillBg

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (showHistory) history.size + 1 else 0
    )

    val atTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
    }
    LaunchedEffect(atTop) { if (atTop) onAtTop() }

    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val queueScope = rememberCoroutineScope()
    val rowHeightPx = with(LocalDensity.current) { 56.dp.toPx() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var settlingId by remember { mutableStateOf<String?>(null) }
    var dragTotalY by remember { mutableFloatStateOf(0f) }
    val settleAnim = remember { Animatable(0f) }
    var lastHapticSlot by remember { mutableIntStateOf(0) }
    var optimisticEntries by remember(continueItems) { mutableStateOf(continueItems) }
    var showSaveQueueDialog by remember { mutableStateOf(false) }
    var savingQueue by remember { mutableStateOf(false) }

    if (showSaveQueueDialog) {
        var playlistName by remember { mutableStateOf("Queue · $album") }
        AlertDialog(
            onDismissRequest = { if (!savingQueue) showSaveQueueDialog = false },
            containerColor = AppTheme.colors.surfaceGrouped,
            title = {
                Text("Save Queue as Playlist", fontWeight = FontWeight.Bold, color = Ink)
            },
            text = {
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    singleLine = true,
                    label = { Text("Playlist Name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Ink,
                        unfocusedTextColor = Ink,
                        cursorColor = Ink,
                        focusedBorderColor = Ink,
                        unfocusedBorderColor = SoftInk.copy(alpha = 0.5f),
                        focusedLabelColor = Ink,
                        unfocusedLabelColor = SoftInk
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = playlistName.trim().isNotEmpty() && !savingQueue,
                    onClick = {
                        val tracksToSave = PlayerManager.queue
                            .drop(PlayerManager.currentIndex.coerceAtLeast(0))
                            .map { it.id }
                        if (tracksToSave.isEmpty()) {
                            showSaveQueueDialog = false
                            return@TextButton
                        }
                        savingQueue = true
                        queueScope.launch {
                            val ok = JellyfinManager.createPlaylistWithItems(
                                name = playlistName.trim(),
                                itemIds = tracksToSave
                            )
                            savingQueue = false
                            showSaveQueueDialog = false
                            android.widget.Toast.makeText(
                                context,
                                if (ok) "Saved playlist \"${playlistName.trim()}\"" else "Could not save playlist",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text(if (savingQueue) "Saving..." else "Save", fontWeight = FontWeight.Bold, color = Ink)
                }
            },
            dismissButton = {
                TextButton(enabled = !savingQueue, onClick = { showSaveQueueDialog = false }) {
                    Text("Cancel", color = SoftInk)
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = HPad, end = HPad, top = 15.dp)
        ) {
            TogglePill(
                active = shuffleOn,
                onClick = onShuffle,
                iconKey = "playback_shuffle",
                fallbackVector = Icons.Filled.Shuffle,
                description = "Shuffle",
                modifier = Modifier.weight(1f)
            )
            TogglePill(
                active = repeatMode != RepeatMode.OFF,
                onClick = onRepeat,
                iconKey = if (repeatMode == RepeatMode.ONE) "playback_repeat_one" else "playback_repeat",
                fallbackVector = if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                description = when (repeatMode) {
                    RepeatMode.OFF -> "Repeat Off"
                    RepeatMode.ALL -> "Repeat All"
                    RepeatMode.ONE -> "Repeat One"
                },
                modifier = Modifier.weight(1f)
            )
            TogglePill(
                active = autoplayOn,
                onClick = onAutoplay,
                icon = Icons.Filled.AllInclusive,
                description = "Autoplay",
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(scrollConnection)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                if (showHistory) {
                    stickyHeader(key = "hist_header", contentType = "header") {
                        SectionHeader(QueueSection.History, album, onClear = { clearing = true })
                    }
                    itemsIndexed(
                        items = history,
                        key = { index, item -> "hist_${item.id}_$index" },
                        contentType = { _, _ -> "song_row" }
                    ) { _, item ->
                        QueueSongRow(
                            title = item.title,
                            artist = item.artist,
                            imageUrl = item.imageUrl,
                            coverColor = placeholder,
                            onClick = { onHistoryItemClick(item) },
                            isExplicit = item.isExplicit,
                            rowHeight = 54.dp
                        )
                    }
                }

                stickyHeader(key = "cont_header", contentType = "header") {
                    SectionHeader(
                        section = QueueSection.Continue,
                        album = album,
                        hasUpcoming = optimisticEntries.isNotEmpty(),
                        onSavePlaylist = { showSaveQueueDialog = true },
                        onClear = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            optimisticEntries = emptyList()
                            PlayerManager.clearUpcomingQueue()
                        }
                    )
                }
                itemsIndexed(
                    items = optimisticEntries,
                    key = { _, entry -> "cont_${entry.item.id}_${entry.originalIndex}" },
                    contentType = { _, _ -> "song_row" }
                ) { idx, entry ->
                    val isBeingDragged = draggingId == entry.item.id
                    val isSettling = settlingId == entry.item.id
                    val suppressPlacementAnim = isBeingDragged || isSettling

                    QueueSongRow(
                        title = entry.item.title,
                        artist = entry.item.artist,
                        imageUrl = entry.item.imageUrl,
                        coverColor = placeholder,
                        modifier = if (suppressPlacementAnim) Modifier else Modifier.animateItem(),
                        isDraggingOverride = isBeingDragged || isSettling,
                        translationYOverride = when {
                            isBeingDragged -> dragTotalY
                            isSettling -> settleAnim.value
                            else -> 0f
                        },
                        canSwipeRemove = draggingId == null,
                        onSwipeRemove = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            optimisticEntries = optimisticEntries.filterNot { it.item.id == entry.item.id }
                            val liveIdx = PlayerManager.queue.indexOfFirst { it.id.toString() == entry.item.id }
                            if (liveIdx >= 0) {
                                PlayerManager.removeQueueItem(liveIdx)
                            }
                        },
                        onClick = {
                            val liveIdx = PlayerManager.queue.indexOfFirst { it.id.toString() == entry.item.id }
                            onContinueClick(if (liveIdx >= 0) liveIdx else entry.originalIndex)
                        },
                        isExplicit = entry.item.isExplicit,
                        canReorder = !shuffleOn,
                        onExternalDragStart = {
                            settlingId = null
                            draggingId = entry.item.id
                            dragTotalY = 0f
                            lastHapticSlot = idx
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onExternalDrag = { dy ->
                            dragTotalY += dy
                            val curIdx = optimisticEntries.indexOfFirst { it.item.id == entry.item.id }
                            if (curIdx >= 0) {
                                while (dragTotalY > rowHeightPx * 0.5f && curIdx < optimisticEntries.lastIndex) {
                                    val swapIdx = optimisticEntries.indexOfFirst { it.item.id == entry.item.id }
                                    if (swapIdx !in 0 until optimisticEntries.lastIndex) break
                                    optimisticEntries = optimisticEntries.toMutableList().apply {
                                        val moved = removeAt(swapIdx)
                                        add(swapIdx + 1, moved)
                                    }
                                    dragTotalY -= rowHeightPx
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                while (dragTotalY < -rowHeightPx * 0.5f && curIdx > 0) {
                                    val swapIdx = optimisticEntries.indexOfFirst { it.item.id == entry.item.id }
                                    if (swapIdx <= 0) break
                                    optimisticEntries = optimisticEntries.toMutableList().apply {
                                        val moved = removeAt(swapIdx)
                                        add(swapIdx - 1, moved)
                                    }
                                    dragTotalY += rowHeightPx
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onExternalDragEnd = {
                            val finalIdx = optimisticEntries.indexOfFirst { it.item.id == entry.item.id }
                            if (finalIdx >= 0 && finalIdx != lastHapticSlot) {
                                val fromQueueIdx = PlayerManager.queue.indexOfFirst { it.id.toString() == entry.item.id }
                                val targetQueueIdx = (PlayerManager.currentIndex + 1 + finalIdx)
                                    .coerceIn(0, PlayerManager.queue.lastIndex)
                                if (fromQueueIdx >= 0 && fromQueueIdx != targetQueueIdx) {
                                    PlayerManager.moveQueueItem(fromQueueIdx, targetQueueIdx)
                                }
                            }
                            val residualOffset = dragTotalY
                            settlingId = entry.item.id
                            draggingId = null
                            dragTotalY = 0f
                            queueScope.launch {
                                settleAnim.snapTo(residualOffset)
                                settleAnim.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)
                                )
                                if (settlingId == entry.item.id) {
                                    settlingId = null
                                }
                            }
                        }
                    )
                }
                if (showAutoplay) {
                    stickyHeader(key = "auto_header", contentType = "header") {
                        SectionHeader(QueueSection.Autoplay, album, onClear = {})
                    }
                    itemsIndexed(
                        items = autoplayItems,
                        key = { index, item -> "auto_${item.id}_$index" },
                        contentType = { _, _ -> "song_row" }
                    ) { _, item ->
                        QueueSongRow(
                            title = item.title,
                            artist = item.artist,
                            imageUrl = item.imageUrl,
                            coverColor = placeholder,
                            onClick = { onAutoplayItemClick(item) },
                            isExplicit = item.isExplicit
                        )
                    }
                }
                item(key = "end_spacer", contentType = "spacer") { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    section: QueueSection,
    album: String,
    hasUpcoming: Boolean = false,
    onSavePlaylist: () -> Unit = {},
    onClear: () -> Unit
) {
    when (section) {
        QueueSection.History -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(HistoryHeaderHeight)
                .padding(horizontal = HPad)
        ) {
            Text("History", fontSize = 18.sp, fontWeight = FontWeight(750), color = Ink)
            Text(
                text = "Clear",
                fontSize = 14.sp,
                color = SoftInk,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClear() }
            )
        }

        QueueSection.Continue -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(SectionHeaderHeight)
                .padding(start = HPad, end = HPad, top = 3.dp)
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Continue Playing", fontSize = 18.sp, fontWeight = FontWeight(750), color = Ink)
                Text("From $album", fontSize = 14.sp, color = FaintInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (PlayerManager.queue.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Save",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SoftInk,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSavePlaylist() }
                    )
                    if (hasUpcoming) {
                        Text(
                            text = "Clear",
                            fontSize = 14.sp,
                            color = SoftInk,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onClear() }
                        )
                    }
                }
            }
        }

        QueueSection.Autoplay -> Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(SectionHeaderHeight)
                .padding(start = HPad, end = HPad, top = 3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PackableIcon(
                    iconKey = "playback_autoplay",
                    contentDescription = null,
                    tint = Ink,
                    fallbackVector = Icons.Filled.AllInclusive,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Autoplay",
                    fontSize = 18.sp,
                    fontWeight = FontWeight(750),
                    color = Ink,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            Text("Similar music will keep playing", fontSize = 14.sp, color = FaintInk)
        }
    }
}

@Composable
private fun TogglePill(
    active: Boolean,
    onClick: () -> Unit,
    iconKey: String,
    fallbackVector: ImageVector,
    description: String,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        if (active) AppTheme.colors.accent else PillBg,
        tween(220), label = "pill_bg"
    )
    val tint by animateColorAsState(
        if (active) AppTheme.colors.onAccent else Ink,
        tween(220), label = "pill_tint"
    )

    PressableBox(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier
            .height(PillHeight)
            .clip(CircleShape)
            .background(bg)
    ) {
        PackableIcon(
            iconKey = iconKey,
            contentDescription = description,
            tint = tint,
            fallbackVector = fallbackVector,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun TogglePill(
    active: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    iconKey: String = "action_more",
    description: String,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        if (active) AppTheme.colors.accent else PillBg,
        tween(220), label = "pill_bg"
    )
    val tint by animateColorAsState(
        if (active) AppTheme.colors.onAccent else Ink,
        tween(220), label = "pill_tint"
    )
    PressableBox(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier
            .height(PillHeight)
            .clip(CircleShape)
            .background(bg)
    ) {
        PackableIcon(
            iconKey = iconKey,
            contentDescription = description,
            tint = tint,
            fallbackVector = icon,
            modifier = Modifier.size(22.dp)
        )
    }
}

/* ─────────────────────────── Bottom playback controls ─────────────────────────── */

@Composable
private fun PlayerControls(
    isPlaying: Boolean,
    isVideo: Boolean = false,
    qualityLabel: String?,
    qualityBadgeKey: String?,
    mode: NpMode,
    onQualityClick: () -> Unit = {},
    onLyricsClick: () -> Unit,
    onCastClick: () -> Unit,
    onQueueClick: () -> Unit
) {
    val totalDurMs = PlayerManager.durationMs
    val currentPosMs = PlayerManager.currentPositionMs
    val progressFraction = if (totalDurMs > 0L) {
        (currentPosMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    if (!isDragging) scrubFraction = progressFraction
    var barWidthPx by remember { mutableIntStateOf(1) }
    val barHeight by animateDpAsState(if (isDragging) 10.dp else 6.dp, label = "bar_height")
    val shownPos = if (isDragging) (scrubFraction * totalDurMs).toLong() else currentPosMs

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HPad)
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val newFrac = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        scrubFraction = newFrac
                        PlayerManager.seekToFraction(newFrac)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubFraction = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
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
                    .background(PillBg)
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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            Text(
                text = formatMillis(shownPos),
                fontSize = 11.sp,
                color = FaintInk,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            if (qualityLabel != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onQualityClick
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    if (qualityBadgeKey != null) {
                        PackableIcon(
                            iconKey = qualityBadgeKey,
                            contentDescription = qualityLabel,
                            tint = SoftInk,
                            fallbackVector = if (qualityBadgeKey == "spatial_audio") Icons.Filled.SurroundSound else Icons.Filled.GraphicEq,
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .size(15.dp)
                        )
                    }

                    Text(
                        text = qualityLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SoftInk
                    )
                }
            }
            Text(
                text = "-${formatMillis((totalDurMs - shownPos).coerceAtLeast(0L))}",
                fontSize = 11.sp,
                color = FaintInk,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        Spacer(modifier = Modifier.height(52.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
        ) {
            PressableBox(
                onClick = { PlayerManager.skipPrevious() },
                modifier = Modifier
                    .size(64.dp)
                    .offset(x = (-100).dp)
            ) {
                PackableIcon(
                    iconKey = "playback_prev",
                    contentDescription = "Previous",
                    tint = Ink,
                    fallbackVector = Icons.Filled.SkipPrevious,
                    modifier = Modifier.size(48.dp)
                )
            }

            PressableBox(
                onClick = { PlayerManager.togglePlayPause() },
                modifier = Modifier.size(72.dp)
            ) {
                Crossfade(targetState = isPlaying, animationSpec = tween(150), label = "play_pause") { playing ->
                    PackableIcon(
                        iconKey = if (playing) "playback_pause" else "playback_play",
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = Ink,
                        fallbackVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        modifier = Modifier.size(58.dp)
                    )
                }
            }

            PressableBox(
                onClick = { PlayerManager.skipNext() },
                modifier = Modifier
                    .size(64.dp)
                    .offset(x = 100.dp)
            ) {
                PackableIcon(
                    iconKey = "playback_next",
                    contentDescription = "Next",
                    tint = Ink,
                    fallbackVector = Icons.Filled.SkipNext,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(55.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            ModeButton(
                active = !isVideo && mode == NpMode.Lyrics,
                enabled = !isVideo,
                onClick = onLyricsClick,
                useFilledState = true,
                inactiveTint = if (isVideo) FaintInk.copy(alpha = 0.35f) else Ink,
                modifier = Modifier.offset(x = (-115).dp)
            ) { tint ->
                PackableIcon(
                    iconKey = if (!isVideo && mode == NpMode.Lyrics) "playback_lyrics_filled" else "playback_lyrics",
                    contentDescription = "Lyrics",
                    tint = tint,
                    fallbackVector = if (!isVideo && mode == NpMode.Lyrics) Icons.Filled.FormatQuote else Icons.Outlined.FormatQuote,
                    modifier = Modifier.size(28.dp)
                )
            }
            ModeButton(
                active = false,
                onClick = onCastClick,
                modifier = Modifier
            ) { tint ->
                PackableIcon(
                    iconKey = "output_cast",
                    contentDescription = "Cast",
                    tint = tint,
                    fallbackVector = Icons.Filled.Cast,
                    modifier = Modifier.size(26.dp)
                )
            }

            ModeButton(
                active = mode == NpMode.Queue,
                onClick = onQueueClick,
                useFilledState = true,
                modifier = Modifier.offset(x = 115.dp)
            ) { tint ->
                PackableIcon(
                    iconKey = if (mode == NpMode.Queue) "playback_queue_active" else "playback_queue",
                    contentDescription = "Up Next Queue",
                    tint = tint,
                    fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun ModeButton(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useFilledState: Boolean = false,
    inactiveTint: Color = Ink,
    icon: @Composable (Color) -> Unit
) {
    val bg = when {
        useFilledState -> Color.Transparent
        active -> AppTheme.colors.accent
        else -> Color.Transparent
    }
    val tint = when {
        useFilledState -> inactiveTint
        active -> AppTheme.colors.onAccent
        else -> inactiveTint
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(44.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(bg)
        ) { icon(tint) }
    }
}

/* ───────────────────────────────── Compact header ───────────────────────────────── */

@Composable
fun MiniPlayerHeader(
    songTitle: String,
    artistName: String,
    imageUrl: String? = null,
    coverColor: Color,
    isExplicit: Boolean,
    isFavourite: Boolean,
    onTitleArtistClick: () -> Unit = {},
    onFavouriteClick: () -> Unit,
    onMoreClick: () -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = HPad, end = HPad - 7.dp, top = 24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(MiniArtSize)
                .clip(RoundedCornerShape(4.dp))
                .background(coverColor)
        ) {
            if (imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = imageUrl,
                    contentDescription = songTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTitleArtistClick
                )
                .padding(horizontal = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = songTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight(750),
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isExplicit) ExplicitBadge(size = 11.dp, modifier = Modifier.padding(start = 5.dp))
            }
            Text(
                text = artistName,
                fontSize = 14.sp,
                color = SoftInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CircleIconButton(
            iconKey = if (isFavourite) "rating_star_filled" else "rating_star",
            fallbackVector = if (isFavourite) Icons.Filled.Star else Icons.Filled.StarBorder,
            description = "Favourite",
            onClick = onFavouriteClick
        )
        CircleIconButton(
            iconKey = "action_more",
            fallbackVector = Icons.Filled.MoreHoriz,
            description = "More",
            onClick = onMoreClick
        )
    }
}

@Composable
fun QueueSongRow(
    title: String,
    artist: String,
    imageUrl: String? = null,
    coverColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    isExplicit: Boolean = false,
    rowHeight: Dp = 56.dp,
    artWidth: Dp = 44.dp,
    canReorder: Boolean = false,
    canSwipeRemove: Boolean = false,
    onSwipeRemove: () -> Unit = {},
    isDraggingOverride: Boolean = false,
    translationYOverride: Float = 0f,
    onExternalDragStart: () -> Unit = {},
    onExternalDrag: (Float) -> Unit = {},
    onExternalDragEnd: () -> Unit = {}
) {
    val currentOnDragStart by rememberUpdatedState(onExternalDragStart)
    val currentOnDrag by rememberUpdatedState(onExternalDrag)
    val currentOnDragEnd by rememberUpdatedState(onExternalDragEnd)
    val currentOnSwipeRemove by rememberUpdatedState(onSwipeRemove)

    val swipeScope = rememberCoroutineScope()
    val swipeOffsetX = remember { Animatable(0f) }
    val removeThresholdPx = with(LocalDensity.current) { 96.dp.toPx() }

    var rowTopPx by remember { mutableFloatStateOf(999f) }
    val fadeZonePx = with(LocalDensity.current) { 52.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight)
            .zIndex(if (isDraggingOverride) 10f else 0f)
            .onGloballyPositioned { coordinates ->
                rowTopPx = coordinates.positionInParent().y
            }
            .graphicsLayer {
                translationY = translationYOverride
                if (isDraggingOverride) {
                    scaleX = 1.03f
                    scaleY = 1.03f
                } else {
                    alpha = ((rowTopPx - fadeZonePx * 0.65f) / (fadeZonePx * 0.55f)).coerceIn(0f, 1f)
                }
            }
    ) {
        if (canSwipeRemove && swipeOffsetX.value < -4f) {
            val revealAlpha = (-swipeOffsetX.value / removeThresholdPx).coerceIn(0f, 1f)
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = HPad)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE53935).copy(alpha = 0.18f + 0.72f * revealAlpha))
                ) {
                    PackableIcon(
                        iconKey = "action_delete",
                        contentDescription = "Remove from queue",
                        tint = Color.White.copy(alpha = revealAlpha),
                        fallbackVector = Icons.Filled.DeleteOutline,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = swipeOffsetX.value
                }
                .padding(horizontal = HPad)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (canSwipeRemove) {
                            Modifier.pointerInput(canSwipeRemove) {
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { change, dragAmount ->
                                        val next = (swipeOffsetX.value + dragAmount).coerceIn(-removeThresholdPx * 1.6f, 0f)
                                        if (next < 0f || swipeOffsetX.value < 0f) {
                                            change.consume()
                                            swipeScope.launch { swipeOffsetX.snapTo(next) }
                                        }
                                    },
                                    onDragEnd = {
                                        if (swipeOffsetX.value <= -removeThresholdPx) {
                                            swipeScope.launch {
                                                swipeOffsetX.animateTo(-removeThresholdPx * 3f, tween(160))
                                                currentOnSwipeRemove()
                                            }
                                        } else {
                                            swipeScope.launch {
                                                swipeOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        swipeScope.launch {
                                            swipeOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                        }
                                    }
                                )
                            }
                        } else Modifier
                    )
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            ) {
                Box(
                    modifier = Modifier
                        .size(width = artWidth, height = 44.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(coverColor)
                ) {
                    if (imageUrl != null) {
                        StaticOriginalImage(
                            imageUrl = imageUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 15.dp, end = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            fontSize = 14.sp,
                            color = Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isExplicit) ExplicitBadge(size = 11.dp, modifier = Modifier.padding(start = 5.dp))
                    }
                    Text(
                        text = artist,
                        fontSize = 11.sp,
                        color = FaintInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (canReorder) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragStart = { currentOnDragStart() },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    currentOnDrag(dragAmount)
                                },
                                onDragEnd = { currentOnDragEnd() },
                                onDragCancel = { currentOnDragEnd() }
                            )
                        }
                ) {
                    ReorderHandle()
                }
            }
        }
    }
}

/* ───────────────────────────── Small building blocks ───────────────────────────── */

@Composable
private fun Reveal(
    visible: Boolean,
    enter: androidx.compose.animation.EnterTransition,
    exit: androidx.compose.animation.ExitTransition,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(visible = visible, enter = enter, exit = exit) { content() }
}

@Composable
internal fun CircleIconButton(
    iconKey: String,
    fallbackVector: ImageVector,
    description: String,
    tint: Color = Ink,
    onClick: () -> Unit
) {
    PressableBox(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(32.dp)
        ) {
            PackableIcon(
                iconKey = iconKey,
                contentDescription = description,
                tint = tint,
                fallbackVector = fallbackVector,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun ExplicitBadge(modifier: Modifier = Modifier, size: Dp = 12.dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(2.dp))
            .background(Ink)
    ) {
        Text(
            text = "E",
            fontSize = (size.value * 0.68f).sp,
            fontWeight = FontWeight.Bold,
            color = ScreenBackground
        )
    }
}

@Composable
private fun ReorderHandle() {
    PackableIcon(
        iconKey = "action_drag",
        contentDescription = "Reorder",
        tint = FaintInk,
        fallbackVector = Icons.Filled.DragHandle,
        modifier = Modifier.size(20.dp)
    )
}

@Composable
private fun PressableBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressedScale: Float = 0.88f,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "press_scale"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        content = content
    )
}

@Suppress("UnusedPrivateMember", "UNUSED")
@Composable
private fun TransportGlyph(glyph: Glyph, modifier: Modifier = Modifier, color: Color = Color.Black) {
    val box = when (glyph) {
        Glyph.Play -> DpSize(38.dp, 36.dp)
        Glyph.Pause -> DpSize(30.dp, 36.dp)
        Glyph.Rewind, Glyph.Forward -> DpSize(41.dp, 25.dp)
    }
    Canvas(modifier = modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        when (glyph) {
            Glyph.Play -> {
                val s = 7.dp.toPx()
                val p = Path().apply {
                    moveTo(s / 2, s / 2)
                    lineTo(w - s / 2, h / 2)
                    lineTo(s / 2, h - s / 2)
                    close()
                }
                drawPath(p, color)
                drawPath(p, color, style = Stroke(width = s, join = StrokeJoin.Round))
            }

            Glyph.Pause -> {
                val barW = 13.dp.toPx()
                val r = 4.5.dp.toPx()
                drawRoundRect(color, Offset.Zero, Size(barW, h), CornerRadius(r, r))
                drawRoundRect(color, Offset(w - barW, 0f), Size(barW, h), CornerRadius(r, r))
            }

            Glyph.Rewind, Glyph.Forward -> {
                val s = 5.dp.toPx()
                val half = w / 2f
                val pointsLeft = glyph == Glyph.Rewind
                listOf(0f to half, half to w).forEach { (x0, x1) ->
                    val p = Path().apply {
                        if (pointsLeft) {
                            moveTo(x0 + s / 2, h / 2)
                            lineTo(x1 - s / 2, s / 2)
                            lineTo(x1 - s / 2, h - s / 2)
                        } else {
                            moveTo(x1 - s / 2, h / 2)
                            lineTo(x0 + s / 2, s / 2)
                            lineTo(x0 + s / 2, h - s / 2)
                        }
                        close()
                    }
                    drawPath(p, color)
                    drawPath(p, color, style = Stroke(width = s, join = StrokeJoin.Round))
                }
            }
        }
    }
}

@Suppress("UnusedPrivateMember", "UNUSED")
@Composable
private fun LyricsBubbleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(width = 20.dp, height = 19.dp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        val w = size.width
        val h = size.height
        val bodyH = h * 0.82f
        val r = 4.dp.toPx()
        drawRoundRect(color, Offset.Zero, Size(w, bodyH), CornerRadius(r, r))
        val tail = Path().apply {
            moveTo(w * 0.22f, bodyH - 1f)
            lineTo(w * 0.22f, h)
            lineTo(w * 0.44f, bodyH - 1f)
            close()
        }
        drawPath(tail, color)
        val qr = w * 0.085f
        val qy = bodyH * 0.40f
        listOf(w * 0.36f, w * 0.63f).forEach { cx ->
            drawCircle(Color.Black, radius = qr, center = Offset(cx, qy), blendMode = BlendMode.Clear)
            val qTail = Path().apply {
                moveTo(cx - qr, qy)
                lineTo(cx + qr, qy)
                lineTo(cx - qr * 0.4f, qy + qr * 2.7f)
                close()
            }
            drawPath(qTail, Color.Black, blendMode = BlendMode.Clear)
        }
    }
}

@Suppress("UnusedPrivateMember", "UNUSED")
@Composable
private fun LosslessGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.1.dp.toPx()
        listOf(0.46f, 0.32f, 0.18f).forEach { amp ->
            val path = Path()
            val steps = 28
            for (i in 0..steps) {
                val p = i / steps.toFloat()
                val x = w * p
                val y = h / 2f + sin((p * 2.0 * PI).toFloat()) * h * amp
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/* ───────────────────────────── Cast & quality dialogs ───────────────────────────── */

@Composable
private fun CastChooserDialog(onDismiss: () -> Unit) {
    val connected = PcCastManager.connectedDevice
    val devices = PcCastManager.discoveredDevices
    val scanning = PcCastManager.isScanning

    DisposableEffect(Unit) {
        PcCastManager.scanForPcReceivers()
        onDispose {
            PcCastManager.stopScanning()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogView = LocalView.current
        DisposableEffect(dialogView) {
            val dialogWindow = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            val originalCallback = dialogWindow?.callback
            if (dialogWindow != null && originalCallback != null) {
                dialogWindow.callback = object : android.view.Window.Callback by originalCallback {
                    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
                        if (PcCastManager.isConnected) {
                            when (event.keyCode) {
                                android.view.KeyEvent.KEYCODE_VOLUME_UP -> {
                                    if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                                        PcCastManager.stepVolume(+0.10f)
                                    }
                                    return true
                                }
                                android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> {
                                    if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                                        PcCastManager.stepVolume(-0.10f)
                                    }
                                    return true
                                }
                            }
                        }
                        return originalCallback.dispatchKeyEvent(event)
                    }
                }
            }
            onDispose {
                if (dialogWindow != null && originalCallback != null) {
                    dialogWindow.callback = originalCallback
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .clip(RoundedCornerShape(18.dp))
                    .shadow(12.dp)
                    .background(AppTheme.colors.surfaceGrouped)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cast to:", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text(
                        text = if (scanning) "Scanning..." else "Refresh",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SoftInk,
                        modifier = Modifier.clickable(enabled = !scanning) {
                            PcCastManager.scanForPcReceivers()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (scanning && devices.isEmpty()) {
                    Text("Looking for devices...", fontSize = 13.sp, color = SoftInk)
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        color = Ink,
                        trackColor = PillBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                } else if (devices.isEmpty() && connected == null) {
                    Text(
                        text = "Cant find your device? Tap Refresh.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = SoftInk
                    )
                } else {
                    for (device in devices) {
                        val isThisConnected = connected?.id == device.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isThisConnected) PillBg else Color.Transparent)
                                .clickable {
                                    if (!isThisConnected) {
                                        PcCastManager.connect(device)
                                    }
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            PackableIcon(
                                iconKey = "output_cast",
                                contentDescription = null,
                                tint = Ink,
                                fallbackVector = Icons.Filled.Cast,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(
                                    text = device.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Ink
                                )
                                Text(
                                    text = if (isThisConnected) {
                                        "Connected · ${device.protocol.label}"
                                    } else {
                                        "${device.protocol.label} · ${device.host}"
                                    },
                                    fontSize = 12.sp,
                                    color = SoftInk
                                )
                            }
                        }
                    }
                }

                if (connected != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Disconnect",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Ink,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    PcCastManager.disconnect(resumeLocal = true)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioQualityDialog(
    title: String,
    subtitle: String,
    badgeKey: String?,
    onDismiss: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .shadow(16.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppTheme.colors.surfaceGrouped)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .padding(top = 30.dp, bottom = 18.dp, start = 24.dp, end = 24.dp)
            ) {
                if (badgeKey != null) {
                    PackableIcon(
                        iconKey = badgeKey,
                        contentDescription = title,
                        tint = Ink,
                        fallbackVector = if (badgeKey == "spatial_audio") Icons.Filled.SurroundSound else Icons.Filled.GraphicEq,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    color = SoftInk
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Settings",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSettingsClick() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OK",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

/* ───────────────────────────────── Helpers ───────────────────────────────── */

internal fun Modifier.fadingEdges(
    top: Dp = 0.dp,
    bottom: Dp = 0.dp,
    cutTop: () -> Float = { 0f }
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val cut = cutTop()
        if (cut > 0f) {
            drawRect(color = Color.Black, size = Size(size.width, cut), blendMode = BlendMode.Clear)
        }
        val t = top.toPx()
        if (t > 0f) {
            drawRect(
                brush = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = t),
                size = Size(size.width, t),
                blendMode = BlendMode.DstIn
            )
        }
        val b = bottom.toPx()
        if (b > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black, 1f to Color.Transparent,
                    startY = size.height - b, endY = size.height
                ),
                topLeft = Offset(0f, size.height - b),
                size = Size(size.width, b),
                blendMode = BlendMode.DstIn
            )
        }
    }

internal fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

fun formatMillis(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
fun NowPlayingScreenPreview() {
    NowPlayingScreen(
        lyrics = listOf(
            LyricLine(0, "First line of a sample lyric"),
            LyricLine(4_000, "Second line sits right below it"),
            LyricLine(8_000, "Third line shows the fade")
        )
    )
}