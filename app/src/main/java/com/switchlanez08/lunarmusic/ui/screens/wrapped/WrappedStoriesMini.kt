@file:OptIn(ExperimentalLayoutApi::class)

package com.switchlanez08.lunarmusic.ui.screens.wrapped

import com.switchlanez08.lunarmusic.wrapped.model.*
import com.switchlanez08.lunarmusic.wrapped.media.*
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.TextUnit
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.switchlanez08.lunarmusic.AnimatedCoverManager
import com.switchlanez08.lunarmusic.SingleAnimatedCover
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.switchlanez08.lunarmusic.JellyfinManager
import com.switchlanez08.lunarmusic.PlayerManager
import com.switchlanez08.lunarmusic.PlayingTrack
import com.switchlanez08.lunarmusic.StaticOriginalImage
import com.switchlanez08.lunarmusic.formatArtistString
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.UUID
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Monthly Wrapped (mini): a short story with real artwork and matching music.
// ---------------------------------------------------------------------------
private val StWhite = Color(0xFFFFFFFF)
private val StSoft = Color(0xB3FFFFFF)
private val StControl = Color(0x33FFFFFF)
private val StGlass = Color(0x1AFFFFFF)
private val StGlassBorder = Color(0x1FFFFFFF)
private val StSplitShades = listOf(
    Color(0xFFFFFFFF), Color(0xFFAEAEB2), Color(0xFF636366), Color(0xFF3A3A3C)
)


private data class MiniTile(
    val url: String?,
    val seed: Int,
    val title: String,
    val sub: String?,
    val rank: Int,
    val round: Boolean = false,
    val onClick: (() -> Unit)? = null
)

private data class MiniCardInfo(
    val label: String,
    val name: String,
    val line1: String,
    val line2: String,
    val url: String?,
    val seed: Int,
    val round: Boolean,
    val logoUrl: String? = null
)


private enum class MiniPage { INTRO, ARTIST, SONG, ALBUM, HIGHLIGHTS, SHARE }
private enum class MiniShareCardKind { ARTIST, SONG, ALBUM, RECAP }

/**
 * Short monthly Wrapped: 6 swipeable pages with real artwork, matching music from
 * your library, and it moves on by itself every few seconds.
 */
@Composable
fun WrappedStoriesMiniScreen(
    onBackClick: () -> Unit,
    year: Int = LocalDate.now().year,
    month: Int = LocalDate.now().monthValue
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val monthName = Month.of(month).getDisplayName(TextStyle.FULL, Locale.getDefault())
    val prevMonth = remember(year, month) { YearMonth.of(year, month).minusMonths(1) }
    val prevName = prevMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())

    var stats by remember { mutableStateOf<WrappedStats?>(null) }
    var prevStats by remember { mutableStateOf<WrappedStats?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(year, month) {
        failed = false
        val cached = JellyfinManager.getWrappedStats(
            period = "month", year = year, month = month, forceNetwork = false
        )
        if (cached != null) stats = cached
        val fresh = JellyfinManager.getWrappedStats(
            period = "month", year = year, month = month, forceNetwork = true
        )
        if (fresh != null) stats = fresh else if (cached == null) failed = true
    }
    LaunchedEffect(prevMonth) {
        prevStats = JellyfinManager.getWrappedStats(
            period = "month", year = prevMonth.year, month = prevMonth.monthValue, forceNetwork = false
        ) ?: JellyfinManager.getWrappedStats(
            period = "month", year = prevMonth.year, month = prevMonth.monthValue, forceNetwork = true
        )
    }

    val s = stats
    if (s == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()
        ) {
            if (failed) {
                Text(
                    text = "Could not load your $monthName Wrapped. Make sure Creed Music Server Plugin is installed on your Jellyfin server.",
                    fontSize = 15.sp, color = StSoft, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp)
                )
            } else {
                CircularProgressIndicator(color = StWhite)
            }
            RoundButton(
                icon = Icons.Filled.Close, description = "Close", onClick = onBackClick,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)
            )
        }
        return
    }

    val topArtist = s.topArtists.firstOrNull()
    val topSong = s.topSongs.firstOrNull()
    val topAlbum = s.topAlbums.firstOrNull()
    val minutes = s.totalMinutes.roundToInt()

    fun parseUuid(raw: String?): UUID? {
        val clean = raw?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        val dashed = if (clean.length == 32 && !clean.contains("-")) {
            "${clean.substring(0, 8)}-${clean.substring(8, 12)}-${clean.substring(12, 16)}-${clean.substring(16, 20)}-${clean.substring(20)}"
        } else clean
        return runCatching { UUID.fromString(dashed) }.getOrNull()
    }

    fun normalizeId(raw: String?): String? =
        parseUuid(raw)?.toString() ?: raw?.trim()?.takeIf { it.isNotBlank() && it != "null" }

    fun artistUrl(a: WrappedArtistItem, w: Int): String? =
        if (a.hasPrimaryImage) {
            normalizeId(a.itemId)?.let { JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = w) }
        } else null

    // Jellyfin keeps an artist's logo as a separate image; when there is none the name is shown instead
    fun artistLogoUrl(a: WrappedArtistItem): String? =
        normalizeId(a.itemId)
            ?.let { JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = 700) }
            ?.replace("/Images/Primary", "/Images/Logo")

    fun songUrl(x: WrappedSongItem, w: Int): String? =
        (normalizeId(x.albumId) ?: normalizeId(x.itemId))
            ?.let { JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = w) }

    fun albumUrl(x: WrappedAlbumItem, w: Int): String? =
        normalizeId(x.itemId)?.let { JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = w) }

    fun songToTrack(x: WrappedSongItem): PlayingTrack? {
        val tid = parseUuid(x.itemId) ?: return null
        val aid = parseUuid(x.albumId)
        val coverId = x.albumId ?: x.itemId
        return PlayingTrack(
            id = tid,
            title = x.name,
            artist = x.artistName,
            albumTitle = x.albumName ?: "",
            albumId = aid,
            imageUrl = coverId?.let { JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = 400) }
        )
    }

    val pages = buildList {
        add(MiniPage.INTRO)
        if (topArtist != null) add(MiniPage.ARTIST)
        if (topSong != null) add(MiniPage.SONG)
        if (topAlbum != null) add(MiniPage.ALBUM)
        add(MiniPage.HIGHLIGHTS)
        add(MiniPage.SHARE)
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })

    // ----- Auto-advance: 15 seconds per slide; the share page waits for you -----
    val dwellMs = 15_000
    val pageProgress = remember { Animatable(0f) }
    var progressPage by remember { mutableIntStateOf(-1) }
    val dragged by pagerState.interactionSource.collectIsDraggedAsState()
    var isHolding by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState.settledPage, dragged, isHolding) {
        val page = pagerState.settledPage
        if (progressPage != page) {
            pageProgress.snapTo(0f)
            progressPage = page
        }
        // Holding or swiping pauses the timer; letting go carries on where it was
        if (dragged || isHolding || page >= pages.lastIndex) return@LaunchedEffect
        val remaining = ((1f - pageProgress.value) * dwellMs).toInt().coerceAtLeast(1)
        pageProgress.animateTo(1f, tween(remaining, easing = LinearEasing))
        pagerState.animateScrollToPage(
            page = page + 1,
            animationSpec = tween(durationMillis = 650, easing = androidx.compose.animation.core.FastOutSlowInEasing)
        )
    }

    // ----- Music from your library that matches each page -----
    var muted by remember { mutableStateOf(false) }
    var nowPlaying by remember { mutableStateOf<PlayingTrack?>(null) }
    val playedSessionIds = remember { mutableSetOf<UUID>() }
    val trackCache = remember { mutableMapOf<String, PlayingTrack?>() }
    val resolveSong: suspend (WrappedSongItem) -> PlayingTrack? = { x ->
        val key = x.name.lowercase() + "|" + x.artistName.lowercase()
        if (trackCache.containsKey(key)) {
            trackCache[key]
        } else {
            val resolved = songToTrack(x) ?: run {
                val results = runCatching<List<PlayingTrack>> {
                    JellyfinManager.searchLibrary(x.name).songs
                }.getOrDefault(emptyList())
                val artistKey = x.artistName.substringBefore(",").substringBefore("&").trim()
                results.firstOrNull {
                    it.title.equals(x.name, ignoreCase = true) && it.artist.contains(artistKey, ignoreCase = true)
                } ?: results.firstOrNull { it.title.equals(x.name, ignoreCase = true) }
            }
            trackCache[key] = resolved
            resolved
        }
    }
    var pageTrackMap by remember { mutableStateOf<Map<MiniPage, PlayingTrack>>(emptyMap()) }
    var topArtistFavoriteTrack by remember { mutableStateOf<PlayingTrack?>(null) }
    var topSongResolvedTrack by remember { mutableStateOf<PlayingTrack?>(null) }
    var topAlbumFavoriteTrack by remember { mutableStateOf<PlayingTrack?>(null) }

    LaunchedEffect(s) {
        val topResolved = s.topSongs.take(5).mapNotNull { resolveSong(it) }.distinctBy { it.id }
        topSongResolvedTrack = topSong?.let { resolveSong(it) } ?: topResolved.firstOrNull()

        val artistCandidates = buildList {
            topArtist?.let { a ->
                addAll(s.topSongs.filter { it.artistName.contains(a.name, ignoreCase = true) }.mapNotNull { resolveSong(it) })
                if (isEmpty()) {
                    runCatching {
                        JellyfinManager.searchLibrary(a.name).songs.filter { it.artist.contains(a.name, ignoreCase = true) }
                    }.getOrNull()?.let { addAll(it) }
                }
            }
            addAll(topResolved)
        }.distinctBy { it.id }
        topArtistFavoriteTrack = artistCandidates.firstOrNull()

        val albumCandidates = buildList {
            topAlbum?.let { al ->
                addAll(s.topSongs.filter { it.albumName.equals(al.name, ignoreCase = true) }.mapNotNull { resolveSong(it) })
                if (isEmpty()) {
                    runCatching {
                        JellyfinManager.searchLibrary(al.name).songs.filter { it.albumTitle.equals(al.name, ignoreCase = true) }
                    }.getOrNull()?.let { addAll(it) }
                }
            }
            addAll(topResolved)
        }.distinctBy { it.id }
        topAlbumFavoriteTrack = albumCandidates.firstOrNull()

        val usedIds = mutableSetOf<UUID>()
        fun pickOnce(candidates: List<PlayingTrack>): PlayingTrack? {
            if (usedIds.size >= 3) return null
            val fresh = candidates.firstOrNull { it.id !in usedIds } ?: return null
            usedIds.add(fresh.id)
            return fresh
        }

        // Assign up to 3 unique tracks so each track plays at most once
        val songTrack = pickOnce(topResolved)
        val artistTrack = pickOnce(artistCandidates)
        val albumTrack = pickOnce(albumCandidates)

        val assigned = mutableMapOf<MiniPage, PlayingTrack>()
        // INTRO starts with Song 1, then carries seamlessly into ARTIST (Song 2),
        // SONG (Song 1 if INTRO didn't exist, otherwise Song 2 carries), and ALBUM (Song 3).
        val introOrSong = songTrack
        if (introOrSong != null) {
            assigned[MiniPage.INTRO] = introOrSong
        }
        artistTrack?.let { assigned[MiniPage.ARTIST] = it }
        albumTrack?.let { assigned[MiniPage.ALBUM] = it }
        pageTrackMap = assigned
    }

    var isScreenVisible by remember { mutableStateOf(true) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> isScreenVisible = true
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    isScreenVisible = false
                    PlayerManager.stopStoryPreview()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            PlayerManager.stopStoryPreview()
        }
    }

    fun startTrack(track: PlayingTrack) {
        nowPlaying = track
        PlayerManager.playStoryPreview(track, muted)
    }

    val cardKinds = buildList {
        if (topArtist != null) add(MiniShareCardKind.ARTIST)
        if (topSong != null) add(MiniShareCardKind.SONG)
        if (topAlbum != null) add(MiniShareCardKind.ALBUM)
        add(MiniShareCardKind.RECAP)
    }
    val sharePager = rememberPagerState(pageCount = { cardKinds.size })
    val layers = remember { mutableStateMapOf<Int, GraphicsLayer>() }
    val coverNormRects = remember { mutableStateMapOf<Int, android.graphics.RectF>() }
    var shareAsVideo by remember { mutableStateOf(false) }
    var isExportingVideo by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf(0f) }

    var videoAudioKey by remember { mutableStateOf("artist") }
    var videoTrackMap by remember { mutableStateOf<Map<String, PlayingTrack?>>(emptyMap()) }

    LaunchedEffect(pagerState.settledPage, sharePager.settledPage, shareAsVideo, videoAudioKey, videoTrackMap, pageTrackMap, topArtistFavoriteTrack, topSongResolvedTrack, topAlbumFavoriteTrack) {
        val page = pages[pagerState.settledPage]
        if (page == MiniPage.SHARE) {
            if (shareAsVideo) {
                val vidTrack = videoTrackMap[videoAudioKey] ?: videoTrackMap.values.firstOrNull { it != null }
                if (vidTrack != null && vidTrack.id != nowPlaying?.id) {
                    startTrack(vidTrack)
                }
                return@LaunchedEffect
            }
            val activeCardKind = cardKinds.getOrNull(sharePager.settledPage)
            val shareTrack = when (activeCardKind) {
                MiniShareCardKind.ARTIST -> topArtistFavoriteTrack
                MiniShareCardKind.SONG -> topSongResolvedTrack ?: topArtistFavoriteTrack
                MiniShareCardKind.ALBUM -> topAlbumFavoriteTrack ?: topArtistFavoriteTrack
                MiniShareCardKind.RECAP, null -> topArtistFavoriteTrack
            }
            if (shareTrack != null && shareTrack.id != nowPlaying?.id) {
                startTrack(shareTrack)
            }
            return@LaunchedEffect
        }
        val track = pageTrackMap[page]
        if (track != null && track.id != nowPlaying?.id && track.id !in playedSessionIds) {
            playedSessionIds.add(track.id)
            startTrack(track)
        }
    }
    LaunchedEffect(muted) {
        PlayerManager.setStoryPreviewMuted(muted)
    }

    // ----- Page data -----
    val artistInfo = topArtist?.let {
        MiniCardInfo(
            "TOP ARTIST", it.name,
            "${numberFmt.format(it.playCount)} plays \u00B7 ${formatStoryTime(it.minutes)}",
            "#1 out of ${numberFmt.format(s.uniqueArtists)} artists this month",
            artistUrl(it, 900), 0, true,
            logoUrl = artistLogoUrl(it)
        )
    }
    val songInfo = topSong?.let {
        val resolvedAlbumCoverUrl = topSongResolvedTrack?.albumId
            ?.let { aid -> JellyfinManager.buildItemPrimaryImageUrl(aid.toString(), maxWidth = 900) }
        MiniCardInfo(
            "TOP SONG", it.name, formatArtistString(it.artistName),
            "${numberFmt.format(it.playCount)} plays \u00B7 your most played of ${numberFmt.format(s.uniqueSongs)} songs",
            resolvedAlbumCoverUrl ?: songUrl(it, 900), 4, false
        )
    }
    var resolvedTopAlbumUrl by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(topAlbum?.name, topAlbum?.itemId) {
        val al = topAlbum ?: return@LaunchedEffect
        val libraryMatch = runCatching { JellyfinManager.getAlbums() }.getOrDefault(emptyList())
            .firstOrNull {
                it.title.equals(al.name, ignoreCase = true) &&
                        (al.artistName.isBlank() || it.artist.contains(al.artistName.substringBefore(",").trim(), ignoreCase = true))
            } ?: runCatching { JellyfinManager.getAlbums() }.getOrDefault(emptyList())
            .firstOrNull { it.title.equals(al.name, ignoreCase = true) }
        // Build the url from the album id, the same way the top song's cover is built: the motion cover
        // lookup needs the /Items/<id>/Images/ form, which a library-supplied imageUrl may not have.
        resolvedTopAlbumUrl = libraryMatch?.id?.let { JellyfinManager.buildItemPrimaryImageUrl(it.toString(), maxWidth = 900) }
            ?: libraryMatch?.imageUrl
                    ?: albumUrl(al, 900)
    }
    val albumInfo = topAlbum?.let { al ->
        MiniCardInfo(
            "TOP ALBUM", al.name, formatArtistString(al.artistName),
            "${formatStoryTime(al.minutes)} \u00B7 ${numberFmt.format(al.playCount)} plays",
            resolvedTopAlbumUrl ?: albumUrl(al, 900), 2, false
        )
    }
    LaunchedEffect(artistInfo?.url, albumInfo?.url, songInfo?.url) {
        AnimatedCoverManager.prewarm(context, artistInfo?.url)
        AnimatedCoverManager.prewarm(context, albumInfo?.url)
        AnimatedCoverManager.prewarm(context, songInfo?.url)
    }
    var videoRenderer by remember { mutableStateOf<WrappedVideoRenderer?>(null) }
    DisposableEffect(videoRenderer) {
        val current = videoRenderer
        onDispose { current?.release() }
    }

    LaunchedEffect(
        shareAsVideo, s, artistInfo?.url, albumInfo?.url, songInfo?.url,
        topArtistFavoriteTrack, topSongResolvedTrack, topAlbumFavoriteTrack
    ) {
        if (!shareAsVideo) {
            videoRenderer = null
            videoTrackMap = emptyMap()
            return@LaunchedEffect
        }
        val artistBmp = WrappedVideoAssets.loadBitmap(context, artistInfo?.url, 900)
        val songBmp = WrappedVideoAssets.loadBitmap(context, songInfo?.url, 900)
        val albumBmp = WrappedVideoAssets.loadBitmap(context, albumInfo?.url, 900)
        val artistLogoBmp = WrappedVideoAssets.loadBitmap(context, artistInfo?.logoUrl, 700)
        val topSongPlays = s.topSongs.firstOrNull()?.playCount?.coerceAtLeast(1)?.toFloat() ?: 1f
        val songItems = s.topSongs.take(5).mapIndexed { i, x ->
            val u = if (i == 0) songInfo?.url else songUrl(x, 400)
            val bmp = if (i == 0) songBmp else WrappedVideoAssets.loadBitmap(context, u, 400)
            VideoRankItem(
                title = x.name,
                sub = "${formatArtistString(x.artistName)} \u00B7 ${numberFmt.format(x.playCount)} plays",
                fraction = (x.playCount.toFloat() / topSongPlays).coerceIn(0.05f, 1f),
                art = bmp,
                motionUrl = null
            )
        }
        val daysInMonth = YearMonth.of(year, month).lengthOfMonth()
        val videoData = WrappedVideoData(
            headline = "$monthName Wrapped",
            periodLabel = "$monthName $year",
            totalMinutes = minutes,
            minutesPerDay = (s.totalMinutes / daysInMonth).roundToInt(),
            artist = artistInfo?.let { VideoRankItem(it.name, it.line1, 1f, artistBmp, motionUrl = it.url, logo = artistLogoBmp) },
            artistNote = artistInfo?.line2 ?: "",
            songs = songItems,
            album = albumInfo?.let { VideoRankItem(it.name, it.line1, 1f, albumBmp, motionUrl = it.url) },
            albumNote = albumInfo?.line2 ?: "",
            genres = s.topGenres.take(4).map { VideoGenre(it.name, it.percentage.toFloat()) },
            streakDays = s.longestStreakDays,
            recap = listOfNotNull(
                artistInfo?.let { VideoRankItem(it.name, "Top Artist", 1f, artistBmp, motionUrl = null) },
                albumInfo?.let { VideoRankItem(it.name, "Top Album", 1f, albumBmp, motionUrl = null) },
                songInfo?.let { VideoRankItem(it.name, "Top Song", 1f, songBmp, motionUrl = null) }
            ),
            tracks = run {
                val topPool = s.topSongs.take(8).mapNotNull { resolveSong(it) }.distinctBy { it.id }
                val used = mutableSetOf<UUID>()
                fun pickUnique(vararg preferred: PlayingTrack?): PlayingTrack? {
                    val chosen = preferred.firstOrNull { cand -> cand != null && cand.id !in used }
                        ?: topPool.firstOrNull { cand -> cand.id !in used }
                        ?: preferred.firstOrNull { cand -> cand != null }
                    if (chosen != null) used.add(chosen.id)
                    return chosen
                }
                val tArtist = pickUnique(topArtistFavoriteTrack, topSongResolvedTrack)
                val tSongs = pickUnique(topSongResolvedTrack, topArtistFavoriteTrack)
                val tAlbum = pickUnique(topAlbumFavoriteTrack, topSongResolvedTrack)
                val tRecap = pickUnique(topPool.firstOrNull { it.id !in used }, topSongResolvedTrack, topArtistFavoriteTrack)
                val map = mapOf(
                    "artist" to tArtist,
                    "songs" to tSongs,
                    "album" to tAlbum,
                    "recap" to tRecap
                )
                videoTrackMap = map
                map
            }
        )
        videoRenderer = WrappedVideoRenderer(videoData).also { r ->
            launch(kotlinx.coroutines.Dispatchers.IO) { r.prepareMotion(context.applicationContext) }
        }
    }

    val shareVideo: () -> Unit = {
        val activeRenderer = videoRenderer
        if (!isExportingVideo && activeRenderer != null) {
            scope.launch {
                isExportingVideo = true
                exportProgress = 0f
                val videoFile = WrappedAnimatedExporter.export(context, activeRenderer) { p ->
                    exportProgress = p
                }
                isExportingVideo = false
                if (videoFile != null) {
                    PlayerManager.stopStoryPreview()
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", videoFile)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "video/mp4"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = android.content.ClipData.newRawUri("Wrapped Video", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, "Share your Wrapped Video"))
                } else {
                    Toast.makeText(context, "Could not export video", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val backdropFor: (MiniPage) -> String? = { page ->
        when (page) {
            MiniPage.SONG -> songInfo?.url
            MiniPage.ALBUM -> albumInfo?.url
            else -> artistInfo?.url ?: albumInfo?.url ?: songInfo?.url
        }
    }
    val change: String? = prevStats?.takeIf { it.totalMinutes > 0 }?.let { p ->
        val pct = (((s.totalMinutes - p.totalMinutes) / p.totalMinutes) * 100).roundToInt()
        when {
            pct > 0 -> "\u25B2 Up $pct% from $prevName"
            pct < 0 -> "\u25BC Down ${-pct}% from $prevName"
            else -> "Same as $prevName"
        }
    }

    // ----- Sharing -----
    val shareText: () -> Unit = {
        val text = buildString {
            append("My $monthName Wrapped on Lunar Music\n")
            append("${numberFmt.format(minutes)} minutes listened\n")
            topArtist?.let { append("Top artist: ${it.name}\n") }
            topSong?.let { append("Top song: ${it.name} - ${formatArtistString(it.artistName)}\n") }
            topAlbum?.let { append("Top album: ${it.name}\n") }
        }.trim()
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, "Share your Wrapped"))
    }
    val shareImage: () -> Unit = {
        val layer = layers[sharePager.currentPage]
        if (layer == null) {
            shareText()
        } else {
            scope.launch {
                runCatching {
                    val bmp: Bitmap = layer.toImageBitmap().asAndroidBitmap()
                    val file = File(context.cacheDir, "wrapped_share.png")
                    FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = android.content.ClipData.newRawUri("Wrapped", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(send, "Share your Wrapped"))
                }.onFailure {
                    Toast.makeText(context, "Could not share image, sharing text instead", Toast.LENGTH_SHORT).show()
                    shareText()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        isHolding = event.changes.any { it.pressed }
                    }
                }
            }
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { index ->
            val page = pages[index]
            Box(modifier = Modifier.fillMaxSize()) {
                if (page != MiniPage.SHARE) {
                    BlurBackdrop(imageUrl = backdropFor(page), modifier = Modifier.fillMaxSize())
                } else {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0A0A0A)))
                }
                when (page) {
                    MiniPage.INTRO -> PageBox {
                        val pageMaxWidth = maxWidth
                        val pageMaxHeight = maxHeight
                        val isLand = pageMaxWidth > pageMaxHeight
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.95f)) {
                                    PageLabel("YOUR MONTH")
                                    Text(
                                        text = monthName,
                                        fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-1.5).sp, color = StWhite, modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text(
                                        text = numberFmt.format(minutes),
                                        fontSize = 62.sp, lineHeight = 66.sp, fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-3).sp, color = StWhite, modifier = Modifier.padding(top = 8.dp)
                                    )
                                    Text("minutes of music", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                    if (change != null) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 10.dp)
                                                .clip(CircleShape)
                                                .background(StGlass)
                                                .border(1.dp, StGlassBorder, CircleShape)
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) { Text(change, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = StWhite) }
                                    }
                                }
                                val gap = 12.dp
                                val cell = ((pageMaxWidth * 0.50f - gap * 2) / 3).coerceAtMost(pageMaxHeight * 0.58f)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                                    modifier = Modifier.weight(1.05f)
                                ) {
                                    listOfNotNull(artistInfo, albumInfo, songInfo).forEach { info ->
                                        CoverCard(
                                            url = info.url, seed = info.seed,
                                            shape = if (info.round) CircleShape else RoundedCornerShape(14.dp),
                                            maxSizePx = 500, modifier = Modifier.size(cell)
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("YOUR MONTH")
                                Text(
                                    text = monthName,
                                    fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-2).sp, color = StWhite, modifier = Modifier.padding(top = 6.dp)
                                )
                                Text(
                                    text = numberFmt.format(minutes),
                                    fontSize = 92.sp, lineHeight = 96.sp, fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-4).sp, color = StWhite, modifier = Modifier.padding(top = 18.dp)
                                )
                                Text("minutes of music", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                if (change != null) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 14.dp)
                                            .clip(CircleShape)
                                            .background(StGlass)
                                            .border(1.dp, StGlassBorder, CircleShape)
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) { Text(change, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = StWhite) }
                                }
                                val gap = 12.dp
                                val cell = (pageMaxWidth - gap * 2) / 3
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(gap),
                                    modifier = Modifier.padding(top = 32.dp)
                                ) {
                                    listOfNotNull(artistInfo, albumInfo, songInfo).forEach { info ->
                                        CoverCard(
                                            url = info.url, seed = info.seed,
                                            shape = if (info.round) CircleShape else RoundedCornerShape(12.dp),
                                            maxSizePx = 500, modifier = Modifier.size(cell)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    MiniPage.ARTIST -> PageBox {
                        val tiles = s.topArtists.drop(1).take(3).mapIndexed { i, a ->
                            MiniTile(artistUrl(a, 300), i + 1, a.name, "${numberFmt.format(a.playCount)} plays", i + 2, round = true)
                        }
                        FeaturePage(info = artistInfo!!, tilesTitle = "Also on repeat", tiles = tiles, maxWidth = maxWidth, maxHeight = maxHeight, animateCover = pagerState.settledPage == index)
                    }
                    MiniPage.SONG -> PageBox {
                        val tiles = s.topSongs.drop(1).take(3).mapIndexed { i, x ->
                            MiniTile(
                                songUrl(x, 300), i + 5, x.name, formatArtistString(x.artistName), i + 2,
                                onClick = { scope.launch { resolveSong(x)?.let { startTrack(it) } } }
                            )
                        }
                        FeaturePage(info = songInfo!!, tilesTitle = "Next up \u00B7 tap to play", tiles = tiles, maxWidth = maxWidth, maxHeight = maxHeight, animateCover = pagerState.settledPage == index)
                    }
                    MiniPage.ALBUM -> PageBox {
                        val tiles = s.topAlbums.drop(1).take(3).mapIndexed { i, a ->
                            MiniTile(albumUrl(a, 300), i + 2, a.name, formatArtistString(a.artistName), i + 2)
                        }
                        FeaturePage(info = albumInfo!!, tilesTitle = "More albums you loved", tiles = tiles, maxWidth = maxWidth, maxHeight = maxHeight, animateCover = pagerState.settledPage == index)
                    }
                    MiniPage.HIGHLIGHTS -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val genre = s.topGenres.firstOrNull()
                        val items = listOf(
                            Triple("Longest streak", "${s.longestStreakDays}", if (s.longestStreakDays == 1) "day" else "days"),
                            Triple("Peak hour", formatHour(s.peakHour), "your favorite time"),
                            Triple("Favorite day", s.peakDayOfWeek.ifBlank { "\u2014" }, "most listening"),
                            Triple("Top genre", genre?.name ?: "\u2014", genre?.let { "${it.percentage.roundToInt()}% of plays" } ?: "")
                        )
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.75f)) {
                                    PageLabel("$monthName HIGHLIGHTS".uppercase())
                                    Text(
                                        "Your month\nin numbers", fontSize = 28.sp, lineHeight = 32.sp,
                                        fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp, color = StWhite,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        StatTile(numberFmt.format(s.totalPlays), "plays", Modifier.weight(1f))
                                        StatTile(numberFmt.format(s.uniqueArtists), "artists", Modifier.weight(1f))
                                        StatTile(numberFmt.format(s.uniqueSongs), "songs", Modifier.weight(1f))
                                    }
                                }
                                Column(modifier = Modifier.weight(1.25f)) {
                                    items.chunked(2).forEachIndexed { r, pair ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(top = if (r == 0) 0.dp else 10.dp).fillMaxWidth()
                                        ) {
                                            pair.forEach { (label, value, sub) ->
                                                GlassCard(modifier = Modifier.weight(1f)) {
                                                    Column {
                                                        Text(label, fontSize = 11.5.sp, color = StSoft)
                                                        Text(
                                                            value, fontSize = 22.sp, lineHeight = 25.sp,
                                                            fontWeight = FontWeight.ExtraBold, color = StWhite,
                                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(top = 3.dp)
                                                        )
                                                        Text(sub, fontSize = 11.5.sp, color = StSoft, maxLines = 1, modifier = Modifier.padding(top = 1.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("$monthName HIGHLIGHTS".uppercase())
                                Text(
                                    "Your month in numbers", fontSize = 32.sp, lineHeight = 36.sp,
                                    fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp, color = StWhite,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 18.dp)
                                )
                                items.chunked(2).forEachIndexed { r, pair ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(top = if (r == 0) 0.dp else 12.dp).fillMaxWidth()
                                    ) {
                                        pair.forEach { (label, value, sub) ->
                                            GlassCard(modifier = Modifier.weight(1f)) {
                                                Column {
                                                    Text(label, fontSize = 13.sp, color = StSoft)
                                                    Text(
                                                        value, fontSize = 28.sp, lineHeight = 32.sp,
                                                        fontWeight = FontWeight.ExtraBold, color = StWhite,
                                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(top = 6.dp)
                                                    )
                                                    Text(sub, fontSize = 13.sp, color = StSoft, modifier = Modifier.padding(top = 2.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth()
                                ) {
                                    StatTile(numberFmt.format(s.totalPlays), "plays", Modifier.weight(1f))
                                    StatTile(numberFmt.format(s.uniqueArtists), "artists", Modifier.weight(1f))
                                    StatTile(numberFmt.format(s.uniqueSongs), "songs", Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    MiniPage.SHARE -> {
                        val isLand = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                                android.content.res.Configuration.ORIENTATION_LANDSCAPE
                        val formatToggle: @Composable (Modifier) -> Unit = { mod ->
                            Row(
                                modifier = mod
                                    .clip(CircleShape)
                                    .background(StGlass)
                                    .border(1.dp, StGlassBorder, CircleShape)
                                    .padding(3.dp)
                            ) {
                                listOf("Image" to false, "Video" to true).forEach { (label, isVid) ->
                                    val selected = shareAsVideo == isVid
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (selected) StWhite else Color.Transparent)
                                            .clickable(enabled = !isExportingVideo) { shareAsVideo = isVid }
                                            .padding(horizontal = 18.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) Color.Black else StSoft
                                        )
                                    }
                                }
                            }
                        }
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .padding(top = 64.dp, bottom = 20.dp, start = 64.dp, end = 32.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.Start,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "Share your $monthName.",
                                        fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold,
                                        color = StWhite
                                    )
                                    if (!shareAsVideo) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(top = 12.dp, bottom = 14.dp)
                                        ) {
                                            repeat(cardKinds.size) { i ->
                                                Box(
                                                    Modifier.size(6.dp).clip(CircleShape)
                                                        .background(if (i == sharePager.currentPage) StWhite else StControl)
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.height(14.dp))
                                    }
                                    formatToggle(Modifier.padding(bottom = 12.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .width(220.dp)
                                            .height(48.dp)
                                            .clip(CircleShape)
                                            .background(StWhite)
                                            .clickable(enabled = !isExportingVideo && (!shareAsVideo || videoRenderer != null)) {
                                                if (shareAsVideo) shareVideo() else shareImage()
                                            }
                                    ) {
                                        Icon(Icons.Filled.Share, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = when {
                                                isExportingVideo -> "Exporting ${(exportProgress * 100).toInt()}%..."
                                                shareAsVideo -> "Share Video"
                                                else -> "Share Image"
                                            },
                                            fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                            color = Color.Black, modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                }
                                if (shareAsVideo) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    ) {
                                        val r = videoRenderer
                                        if (r != null) {
                                            WrappedVideoPreview(
                                                renderer = r,
                                                playing = isScreenVisible && !isExportingVideo && pagerState.settledPage == index,
                                                onActiveAudioKey = { videoAudioKey = it },
                                                modifier = Modifier.fillMaxHeight()
                                            )
                                        } else {
                                            CircularProgressIndicator(color = StWhite)
                                        }
                                    }
                                } else {
                                    HorizontalPager(
                                        state = sharePager,
                                        beyondViewportPageCount = cardKinds.size,
                                        contentPadding = PaddingValues(horizontal = 36.dp),
                                        pageSpacing = 12.dp,
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    ) { ci ->
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            MiniShareCard(
                                                kind = cardKinds[ci],
                                                title = "$monthName Wrapped",
                                                minutes = numberFmt.format(minutes),
                                                artist = artistInfo,
                                                song = songInfo,
                                                album = albumInfo,
                                                onLayer = { layers[ci] = it },
                                                onCoverNormRect = { coverNormRects[ci] = it },
                                                animateCover = !isExportingVideo && pagerState.settledPage == index && sharePager.currentPage == ci,
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .aspectRatio(0.62f, matchHeightConstraintsFirst = true)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = 72.dp)
                            ) {
                                Text(
                                    text = "Share your $monthName.",
                                    fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold,
                                    color = StWhite, textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 40.dp)
                                )
                                if (shareAsVideo) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 20.dp)
                                    ) {
                                        val r = videoRenderer
                                        if (r != null) {
                                            WrappedVideoPreview(
                                                renderer = r,
                                                playing = isScreenVisible && !isExportingVideo && pagerState.settledPage == index,
                                                onActiveAudioKey = { videoAudioKey = it },
                                                modifier = Modifier.fillMaxHeight()
                                            )
                                        } else {
                                            CircularProgressIndicator(color = StWhite)
                                        }
                                    }
                                } else {
                                    HorizontalPager(
                                        state = sharePager,
                                        beyondViewportPageCount = cardKinds.size,
                                        contentPadding = PaddingValues(horizontal = 44.dp),
                                        pageSpacing = 14.dp,
                                        modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 20.dp)
                                    ) { ci ->
                                        MiniShareCard(
                                            kind = cardKinds[ci],
                                            title = "$monthName Wrapped",
                                            minutes = numberFmt.format(minutes),
                                            artist = artistInfo,
                                            song = songInfo,
                                            album = albumInfo,
                                            onLayer = { layers[ci] = it },
                                            onCoverNormRect = { coverNormRects[ci] = it },
                                            animateCover = !isExportingVideo && pagerState.settledPage == index && sharePager.currentPage == ci,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    ) {
                                        repeat(cardKinds.size) { i ->
                                            Box(
                                                Modifier.size(6.dp).clip(CircleShape)
                                                    .background(if (i == sharePager.currentPage) StWhite else StControl)
                                            )
                                        }
                                    }
                                }
                                formatToggle(Modifier.padding(bottom = 12.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .navigationBarsPadding()
                                        .padding(horizontal = 24.dp)
                                        .padding(bottom = 24.dp)
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clip(CircleShape)
                                        .background(StWhite)
                                        .clickable(enabled = !isExportingVideo) {
                                            if (shareAsVideo) shareVideo() else shareImage()
                                        }
                                ) {
                                    Icon(Icons.Filled.Share, null, tint = Color.Black, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = when {
                                            isExportingVideo -> "Exporting ${(exportProgress * 100).toInt()}%..."
                                            shareAsVideo -> "Share Video"
                                            else -> "Share Image"
                                        },
                                        fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                                        color = Color.Black, modifier = Modifier.padding(start = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---- Overlays: progress, title, close ----
        Column(modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp)
            ) {
                pages.indices.forEach { i ->
                    Box(
                        Modifier.weight(1f).height(3.dp).clip(CircleShape).background(StControl)
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = when {
                                        i < pagerState.settledPage -> 1f
                                        i == pagerState.settledPage -> pageProgress.value
                                        else -> 0f
                                    }
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .background(StWhite)
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp)
            ) {
                Text("$monthName Wrapped", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StWhite)
            }
        }

    }
}

@Composable
private fun MiniShareCard(
    kind: MiniShareCardKind,
    title: String,
    minutes: String,
    artist: MiniCardInfo?,
    song: MiniCardInfo?,
    album: MiniCardInfo?,
    onLayer: (GraphicsLayer) -> Unit,
    onCoverNormRect: (android.graphics.RectF) -> Unit = {},
    animateCover: Boolean = false,
    modifier: Modifier = Modifier
) {
    val layer = rememberGraphicsLayer()
    LaunchedEffect(layer) { onLayer(layer) }
    val info = when (kind) {
        MiniShareCardKind.ARTIST -> artist
        MiniShareCardKind.SONG -> song
        MiniShareCardKind.ALBUM -> album
        MiniShareCardKind.RECAP -> artist ?: album ?: song
    }
    val cardShape = RoundedCornerShape(28.dp)
    var cardBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var coverBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

    LaunchedEffect(cardBounds, coverBounds) {
        val cb = cardBounds ?: return@LaunchedEffect
        val cv = coverBounds ?: return@LaunchedEffect
        if (cb.width > 0f && cb.height > 0f) {
            onCoverNormRect(
                android.graphics.RectF(
                    (cv.left - cb.left) / cb.width,
                    (cv.top - cb.top) / cb.height,
                    (cv.right - cb.left) / cb.width,
                    (cv.bottom - cb.top) / cb.height
                )
            )
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords -> cardBounds = coords.boundsInRoot() }
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }
            .clip(cardShape)
            .border(1.dp, StGlassBorder, cardShape)
    ) {
        BlurBackdrop(imageUrl = info?.url, modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StWhite)
                Text("Lunar Music", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StSoft)
            }
            if (kind == MiniShareCardKind.RECAP) {
                Text(
                    minutes, fontSize = 52.sp, lineHeight = 56.sp, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-2).sp, color = StWhite, modifier = Modifier.padding(top = 18.dp)
                )
                Text("minutes of music", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = StWhite)
                listOfNotNull(artist, album, song).forEach { i ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 14.dp)
                    ) {
                        CoverCard(
                            url = i.url, seed = i.seed,
                            shape = if (i.round) CircleShape else RoundedCornerShape(10.dp),
                            maxSizePx = 300, modifier = Modifier.size(64.dp)
                        )
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Text(i.label.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 12.sp, color = StSoft)
                            Text(
                                i.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StWhite,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else if (info != null) {
                Spacer(modifier = Modifier.weight(0.4f))
                CoverCard(
                    url = info.url, seed = info.seed,
                    shape = RoundedCornerShape(12.dp),
                    animatedOwnerId = if (animateCover) "wrapped_mini_share_${kind.name}" else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .onGloballyPositioned { coords -> coverBounds = coords.boundsInRoot() }
                )
                Text(info.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp, color = StSoft, modifier = Modifier.padding(top = 16.dp))
                NameOrLogo(
                    name = info.name, logoUrl = info.logoUrl,
                    fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp,
                    maxLines = 2, logoHeight = 64.dp
                )
                Text(info.line1, fontSize = 15.sp, color = StWhite.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.weight(0.6f))
            }
        }
    }
}

private fun formatStoryTime(minutes: Double): String {
    return if (minutes >= 60.0) {
        val h = (minutes / 60.0).roundToInt()
        "$h ${if (h == 1) "hour" else "hours"}"
    } else {
        val m = minutes.roundToInt().coerceAtLeast(1)
        "$m ${if (m == 1) "minute" else "minutes"}"
    }
}

@Composable
private fun PageBox(content: @Composable BoxWithConstraintsScope.() -> Unit) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(top = 76.dp, bottom = 36.dp, start = 24.dp, end = 24.dp)
    ) { content() }
}

@Composable
private fun PageLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp,
        color = StSoft
    )
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(StGlass)
            .border(1.dp, StGlassBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = StWhite, maxLines = 1)
        Text(label, fontSize = 13.sp, color = StSoft)
    }
}

@Composable
private fun RoundButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Icon(icon, contentDescription = description, tint = StWhite, modifier = Modifier.size(size * 0.52f))
    }
}

/** Large, sharp cover with a soft shadow. Falls back to a pattern when there is no image. */
@Composable
private fun CoverCard(
    url: String?,
    seed: Int,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    maxSizePx: Int = 900,
    animatedOwnerId: String? = null
) {
    Box(
        modifier = modifier
            .shadow(20.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .border(1.dp, StGlassBorder, shape)
    ) {
        if (animatedOwnerId != null && url != null) {
            // Plays the album's motion cover when the server has one, otherwise just the picture
            SingleAnimatedCover(
                ownerId = animatedOwnerId,
                imageUrl = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                startupDelayMs = 300L
            )
        } else {
            StoryArt(imageUrl = url, seed = seed, maxSizePx = maxSizePx, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Soft glow made from the artwork itself (needs Android 12+, otherwise plain dark). */
@Composable
private fun BlurBackdrop(imageUrl: String?, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(Color.Black)) {
        if (imageUrl != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            StaticOriginalImage(
                imageUrl = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                maxSizePx = 300,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }
                    .blur(70.dp, BlurredEdgeTreatment.Unbounded)
            )
        } else {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF2C2C2E), Color.Black)))
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.62f), Color.Black.copy(alpha = 0.92f))
                )
            )
        )
    }
}

/** Page layout: huge cover, name, numbers, then a row of runner-up covers. */
@Composable
private fun FeaturePage(
    info: MiniCardInfo,
    tilesTitle: String,
    tiles: List<MiniTile>,
    maxWidth: Dp,
    maxHeight: Dp,
    animateCover: Boolean = false
) {
    val isLandscape = maxWidth > maxHeight
    if (isLandscape) {
        val cover = (maxHeight * 0.78f).coerceAtMost(maxWidth * 0.34f)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            CoverCard(
                url = info.url,
                seed = info.seed,
                shape = RoundedCornerShape(14.dp),
                animatedOwnerId = if (animateCover) "wrapped_story_cover" else null,
                modifier = Modifier.size(cover)
            )
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f)
            ) {
                PageLabel(info.label)
                NameOrLogo(
                    name = info.name, logoUrl = info.logoUrl,
                    fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.8).sp,
                    maxLines = 1, logoHeight = 48.dp,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = "${info.line1} \u00B7 ${info.line2}",
                    fontSize = 13.5.sp,
                    color = StSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
                if (tiles.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        PageLabel(tilesTitle.uppercase())
                        val gap = 10.dp
                        val rightWidth = (maxWidth - cover - 24.dp).coerceAtLeast(160.dp)
                        val tile = ((rightWidth - gap * 2) / 3).coerceAtMost(maxHeight * 0.30f)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(gap),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            tiles.forEach { t ->
                                Column(
                                    modifier = Modifier
                                        .width(tile)
                                        .then(if (t.onClick != null) Modifier.clickable { t.onClick.invoke() } else Modifier)
                                ) {
                                    Box(modifier = Modifier.size(tile)) {
                                        CoverCard(
                                            url = t.url,
                                            seed = t.seed,
                                            shape = if (t.round) CircleShape else RoundedCornerShape(10.dp),
                                            maxSizePx = 300,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .padding(3.dp)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.65f))
                                        ) {
                                            Text("${t.rank}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                        }
                                    }
                                    Text(
                                        t.title, fontSize = 11.sp, color = StWhite, maxLines = 1,
                                        softWrap = false, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val cover = minOf(maxWidth, maxHeight * 0.40f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        CoverCard(
            url = info.url,
            seed = info.seed,
            shape = RoundedCornerShape(12.dp),
            animatedOwnerId = if (animateCover) "wrapped_story_cover" else null,
            modifier = Modifier.size(cover)
        )
        Column(modifier = Modifier.fillMaxWidth().padding(top = 22.dp)) {
            PageLabel(info.label)
            NameOrLogo(
                name = info.name, logoUrl = info.logoUrl,
                fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-1).sp,
                maxLines = 2, logoHeight = 80.dp,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = info.line1,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = StWhite.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = info.line2,
                fontSize = 15.sp,
                color = StSoft,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        if (tiles.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 22.dp)) {
                PageLabel(tilesTitle.uppercase())
                val gap = 10.dp
                val tile = (maxWidth - gap * 3) / 4
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    tiles.forEach { t ->
                        Column(
                            modifier = Modifier
                                .width(tile)
                                .then(if (t.onClick != null) Modifier.clickable { t.onClick.invoke() } else Modifier)
                        ) {
                            Box(modifier = Modifier.size(tile)) {
                                CoverCard(
                                    url = t.url,
                                    seed = t.seed,
                                    shape = if (t.round) CircleShape else RoundedCornerShape(10.dp),
                                    maxSizePx = 300,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                ) {
                                    Text("${t.rank}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                }
                            }
                            Text(
                                t.title, fontSize = 12.sp, color = StWhite, maxLines = 1,
                                softWrap = false, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            )
                            if (!t.sub.isNullOrBlank()) {
                                Text(
                                    t.sub, fontSize = 11.sp, color = StSoft, maxLines = 1,
                                    softWrap = false, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Real picture when there is one, otherwise a black, white and gray pattern. */
@Composable
private fun StoryArt(
    imageUrl: String?,
    seed: Int,
    maxSizePx: Int,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color(0xFF2C2C2E))) {
        if (imageUrl != null) {
            StaticOriginalImage(
                imageUrl = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                maxSizePx = maxSizePx,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val m = size.minDimension
                when (((seed % 5) + 5) % 5) {
                    0 -> {
                        drawRect(Color(0xFF1C1C1E))
                        listOf(0.44f to 0.9f, 0.34f to 0.7f, 0.24f to 0.5f, 0.14f to 0.9f).forEach { (r, a) ->
                            drawCircle(Color.White.copy(alpha = a), radius = m * r, center = center, style = Stroke(width = m * 0.03f))
                        }
                        drawCircle(Color.White, radius = m * 0.05f, center = center)
                    }
                    1 -> {
                        drawRect(Color(0xFF2C2C2E))
                        for (i in 0 until 10) {
                            drawLine(
                                Color(0xFFAEAEB2),
                                Offset(m * (-0.2f + i * 0.16f), m * 1.2f),
                                Offset(m * (0.4f + i * 0.16f), -m * 0.2f),
                                strokeWidth = m * 0.05f
                            )
                        }
                    }
                    2 -> {
                        drawRect(Color(0xFFE5E5EA))
                        drawCircle(Color.Black, radius = m * 0.46f, center = Offset(size.width * 0.5f, size.height))
                        drawCircle(Color.Black, radius = m * 0.12f, center = Offset(size.width * 0.5f, size.height * 0.3f))
                    }
                    3 -> {
                        drawRect(Color.Black)
                        for (x in 0 until 5) for (y in 0 until 5) {
                            drawCircle(
                                if ((x * y) % 7 == 3) Color.White else Color(0xFF636366),
                                radius = m * (if ((x + y) % 3 == 0) 0.06f else 0.03f),
                                center = Offset(size.width * (0.14f + x * 0.18f), size.height * (0.14f + y * 0.18f))
                            )
                        }
                    }
                    else -> {
                        drawRect(Color(0xFF1C1C1E))
                        listOf(0.30f, 0.52f, 0.74f, 0.46f, 0.84f, 0.60f, 0.38f, 0.68f).forEachIndexed { i, h ->
                            drawRoundRect(
                                Color.White.copy(alpha = 0.5f + h / 2f),
                                topLeft = Offset(size.width * (0.08f + i * 0.11f), size.height * (1f - h - 0.08f)),
                                size = Size(size.width * 0.07f, size.height * h),
                                cornerRadius = CornerRadius(m * 0.035f, m * 0.035f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(StGlass)
            .border(1.dp, StGlassBorder, RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) { content() }
}

private fun formatHour(hour: Int): String {
    val h = ((hour % 24) + 24) % 24
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "$h12 ${if (h < 12) "AM" else "PM"}"
}


/** Shows the artist's logo when Jellyfin has one, otherwise the name as text. */
@Composable
private fun NameOrLogo(
    name: String,
    logoUrl: String?,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    letterSpacing: TextUnit,
    maxLines: Int,
    logoHeight: Dp,
    modifier: Modifier = Modifier
) {
    val nameText: @Composable () -> Unit = {
        Text(
            text = name,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = letterSpacing,
            color = StWhite,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
    Box(modifier = modifier) {
        if (logoUrl == null) {
            nameText()
        } else {
            SubcomposeAsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
                modifier = Modifier.fillMaxWidth(0.85f).height(logoHeight)
            ) {
                if (painter.state is AsyncImagePainter.State.Success) {
                    SubcomposeAsyncImageContent()
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) { nameText() }
                }
            }
        }
    }
}
