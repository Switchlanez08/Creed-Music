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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Wrapped stories: full-screen pages you swipe through vertically.
// Every page shows real artwork large and sharp, over a soft blurred glow made
// from that same artwork, and plays a matching song from your library.
// ---------------------------------------------------------------------------
private val StWhite = Color(0xFFFFFFFF)
private val StSoft = Color(0xB3FFFFFF)
private val StControl = Color(0x33FFFFFF)
private val StGlass = Color(0x1AFFFFFF)
private val StGlassBorder = Color(0x1FFFFFFF)
private val StSplitShades = listOf(
    Color(0xFFFFFFFF), Color(0xFFAEAEB2), Color(0xFF636366), Color(0xFF3A3A3C)
)

private enum class StoryPageKind {
    INTRO, SUMMARY, ARTIST, TOP_ARTISTS, SONG, TOP_SONGS, ALBUM, TOP_ALBUMS,
    SOUND, ACTIVITY, HABITS, STREAK, LOYALTY, RECAP, SHARE,
    // Pages used only by the All time story
    AT_JOURNEY, AT_TOP_ARTISTS, AT_TOP_SONGS, AT_TOP_ALBUMS, AT_YEARS, AT_FACTS
}
private enum class ShareCardKind { ARTIST, SONG, ALBUM, RECAP }

private data class StoryTile(
    val url: String?,
    val seed: Int,
    val title: String,
    val sub: String?,
    val rank: Int,
    val round: Boolean = false,
    val onClick: (() -> Unit)? = null
)

private data class CardInfo(
    val label: String,
    val name: String,
    val line1: String,
    val line2: String,
    val url: String?,
    val seed: Int,
    val round: Boolean,
    val logoUrl: String? = null
)

@Composable
fun WrappedStoriesScreen(
    onBackClick: () -> Unit,
    tab: WrappedTab = WrappedTab.YEAR,
    year: Int = LocalDate.now().year
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val now = remember { LocalDate.now() }
    val currentYear = year
    val currentMonth = now.monthValue

    var stats by remember { mutableStateOf<WrappedStats?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(tab) {
        failed = false
        val cached = JellyfinManager.getWrappedStats(
            period = tab.apiParam, year = currentYear, month = currentMonth, forceNetwork = false
        )
        if (cached != null) stats = cached
        val fresh = JellyfinManager.getWrappedStats(
            period = tab.apiParam, year = currentYear, month = currentMonth, forceNetwork = true
        )
        if (fresh != null) stats = fresh else if (cached == null) failed = true
    }

    val periodName = when (tab) {
        WrappedTab.MONTH -> Month.of(currentMonth).getDisplayName(TextStyle.FULL, Locale.getDefault())
        WrappedTab.YEAR -> "$currentYear"
        WrappedTab.ALL_TIME -> "All time"
    }
    val titleText = if (tab == WrappedTab.ALL_TIME) "All Time"
    else "Wrapped \u2019" + String.format(Locale.US, "%02d", currentYear % 100)

    val s = stats
    if (s == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()
        ) {
            if (failed) {
                Text(
                    text = "Could not load Wrapped stats. Make sure Creed Music Server Plugin is installed on your Jellyfin server.",
                    fontSize = 15.sp,
                    color = StSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp)
                )
            } else {
                CircularProgressIndicator(color = StWhite)
            }
            RoundButton(
                icon = Icons.Filled.Close,
                description = "Close",
                onClick = onBackClick,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)
            )
        }
        return
    }

    val topArtist = s.topArtists.firstOrNull()
    val topSong = s.topSongs.firstOrNull()
    val topAlbum = s.topAlbums.firstOrNull()
    val minutes = s.totalMinutes.roundToInt()

    // All time only: the first year with listening, used for "since 2024" lines
    val firstYear: String? = s.yearlyMinutes.keys.minOrNull()
    val introSub = if (tab == WrappedTab.ALL_TIME) {
        firstYear?.let { "Everything you\u2019ve played since $it" } ?: "Everything you\u2019ve ever played"
    } else periodName
    val recapLabel = if (tab == WrappedTab.ALL_TIME) "YOUR ALL-TIME TOP 3" else "YOUR $periodName".uppercase() + " IN 3"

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

    // The All time story has its own, longer running order: your journey, top-10 lists, year by year, fun facts
    val allTimePages = buildList {
        add(StoryPageKind.INTRO)
        add(StoryPageKind.AT_JOURNEY)
        if (topArtist != null) {
            add(StoryPageKind.ARTIST)
            add(StoryPageKind.AT_TOP_ARTISTS)
        }
        if (topSong != null) {
            add(StoryPageKind.SONG)
            add(StoryPageKind.AT_TOP_SONGS)
        }
        if (topAlbum != null) {
            add(StoryPageKind.ALBUM)
            add(StoryPageKind.AT_TOP_ALBUMS)
        }
        if (s.topGenres.isNotEmpty()) add(StoryPageKind.SOUND)
        if (s.yearlyMinutes.size >= 2) add(StoryPageKind.AT_YEARS)
        add(StoryPageKind.HABITS)
        add(StoryPageKind.STREAK)
        add(StoryPageKind.AT_FACTS)
        if (topArtist != null && topSong != null) add(StoryPageKind.LOYALTY)
        add(StoryPageKind.RECAP)
        add(StoryPageKind.SHARE)
    }
    val pages: List<StoryPageKind> = if (tab == WrappedTab.ALL_TIME) allTimePages else buildList {
        add(StoryPageKind.INTRO)
        add(StoryPageKind.SUMMARY)
        if (topArtist != null) {
            add(StoryPageKind.ARTIST)
            add(StoryPageKind.TOP_ARTISTS)
        }
        if (topSong != null) {
            add(StoryPageKind.SONG)
            add(StoryPageKind.TOP_SONGS)
        }
        if (topAlbum != null) {
            add(StoryPageKind.ALBUM)
            add(StoryPageKind.TOP_ALBUMS)
        }
        if (s.topGenres.isNotEmpty()) add(StoryPageKind.SOUND)
        add(StoryPageKind.ACTIVITY)
        add(StoryPageKind.HABITS)
        add(StoryPageKind.STREAK)
        if (topArtist != null && topSong != null) add(StoryPageKind.LOYALTY)
        add(StoryPageKind.RECAP)
        add(StoryPageKind.SHARE)
    }
    val cardKinds = buildList {
        if (topArtist != null) add(ShareCardKind.ARTIST)
        if (topSong != null) add(ShareCardKind.SONG)
        if (topAlbum != null) add(ShareCardKind.ALBUM)
        add(ShareCardKind.RECAP)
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
    val sharePager = rememberPagerState(pageCount = { cardKinds.size })
    val layers = remember { mutableStateMapOf<Int, GraphicsLayer>() }
    val coverNormRects = remember { mutableStateMapOf<Int, android.graphics.RectF>() }
    var shareAsVideo by remember { mutableStateOf(false) }
    var isExportingVideo by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableStateOf(0f) }

    // ----- Music from your library that matches each page -----
    var muted by remember { mutableStateOf(false) }
    var nowPlaying by remember { mutableStateOf<PlayingTrack?>(null) }
    val playedSessionIds = remember { mutableSetOf<UUID>() }

    // Turns a most-played song into something we can play. The stats do not always
    // carry a song ID, so when it is missing we find the song in the library by name.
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

    var pageTrackMap by remember { mutableStateOf<Map<StoryPageKind, PlayingTrack>>(emptyMap()) }
    var topArtistFavoriteTrack by remember { mutableStateOf<PlayingTrack?>(null) }
    var topSongResolvedTrack by remember { mutableStateOf<PlayingTrack?>(null) }
    var topAlbumFavoriteTrack by remember { mutableStateOf<PlayingTrack?>(null) }

    LaunchedEffect(s) {
        val topResolved = s.topSongs.take(10).mapNotNull { resolveSong(it) }.distinctBy { it.id }
        topSongResolvedTrack = topSong?.let { resolveSong(it) } ?: topResolved.firstOrNull()

        val topArtistCandidates = buildList {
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
        topArtistFavoriteTrack = topArtistCandidates.firstOrNull()

        val topArtistsListCandidates = buildList {
            s.topArtists.take(5).forEach { a ->
                addAll(s.topSongs.filter { it.artistName.contains(a.name, ignoreCase = true) }.mapNotNull { resolveSong(it) })
            }
            addAll(topArtistCandidates)
        }.distinctBy { it.id }

        val topAlbumCandidates = buildList {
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
        topAlbumFavoriteTrack = topAlbumCandidates.firstOrNull()

        val topAlbumsListCandidates = buildList {
            s.topAlbums.take(4).forEach { al ->
                addAll(s.topSongs.filter { it.albumName.equals(al.name, ignoreCase = true) }.mapNotNull { resolveSong(it) })
            }
            addAll(topAlbumCandidates)
        }.distinctBy { it.id }

        val usedIds = mutableSetOf<UUID>()
        fun pickOnce(candidates: List<PlayingTrack>): PlayingTrack? {
            if (usedIds.size >= 7) return null
            val fresh = candidates.firstOrNull { it.id !in usedIds } ?: return null
            usedIds.add(fresh.id)
            return fresh
        }

        // Reserve the 7 unique tracks in priority order so no track is ever assigned twice
        val tSong = pickOnce(topResolved)                      // Song 1: #1 Top Song
        val tArtist = pickOnce(topArtistCandidates)            // Song 2: #1 Top Artist
        val tTopArtists = pickOnce(topArtistsListCandidates)   // Song 3: Top Artists list
        val tTopSongs = pickOnce(topResolved)                  // Song 4: Top Songs list
        val tAlbum = pickOnce(topAlbumCandidates)              // Song 5: #1 Top Album
        val tTopAlbums = pickOnce(topAlbumsListCandidates)     // Song 6: Top Albums list
        val tRecap = pickOnce(topResolved)                     // Song 7: Recap / Highlights

        val assigned = mutableMapOf<StoryPageKind, PlayingTrack>()
        // Each of the 7 unique songs triggers once at its matching slide and continues
        // smoothly through adjacent stat slides without ever repeating an earlier song:
        // 1. INTRO & SUMMARY -> Song 1 (#1 Top Song)
        tSong?.let { assigned[StoryPageKind.INTRO] = it }
        // 2. ARTIST -> Song 2 (#1 Top Artist)
        tArtist?.let { assigned[StoryPageKind.ARTIST] = it }
        // 3. TOP_ARTISTS -> Song 3 (Top Artists pool)
        tTopArtists?.let { assigned[StoryPageKind.TOP_ARTISTS] = it }
        // 4. SONG & TOP_SONGS -> Song 4 (Next Top Song, so #1 Song doesn't repeat)
        tTopSongs?.let { assigned[StoryPageKind.SONG] = it }
        // 5. ALBUM -> Song 5 (#1 Top Album)
        tAlbum?.let { assigned[StoryPageKind.ALBUM] = it }
        // 6. TOP_ALBUMS, SOUND, ACTIVITY, HABITS -> Song 6 (Top Albums pool)
        tTopAlbums?.let { assigned[StoryPageKind.TOP_ALBUMS] = it }
        // All time story: the same songs, on that story's own pages
        tTopArtists?.let { assigned[StoryPageKind.AT_TOP_ARTISTS] = it }
        tTopAlbums?.let { assigned[StoryPageKind.AT_TOP_ALBUMS] = it }
        // 7. STREAK, LOYALTY, RECAP -> Song 7 (Recap track)
        tRecap?.let { assigned[StoryPageKind.STREAK] = it }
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

    var videoAudioKey by remember { mutableStateOf("artist") }
    var videoTrackMap by remember { mutableStateOf<Map<String, PlayingTrack?>>(emptyMap()) }

    LaunchedEffect(pagerState.settledPage, sharePager.settledPage, shareAsVideo, videoAudioKey, videoTrackMap, pageTrackMap, topArtistFavoriteTrack, topSongResolvedTrack, topAlbumFavoriteTrack) {
        val page = pagerState.settledPage
        val kind = pages[page]
        if (kind == StoryPageKind.SHARE) {
            if (shareAsVideo) {
                val vidTrack = videoTrackMap[videoAudioKey] ?: videoTrackMap.values.firstOrNull { it != null }
                if (vidTrack != null && vidTrack.id != nowPlaying?.id) {
                    startTrack(vidTrack)
                }
                return@LaunchedEffect
            }
            val activeCardKind = cardKinds.getOrNull(sharePager.settledPage)
            val shareTrack = when (activeCardKind) {
                ShareCardKind.ARTIST -> topArtistFavoriteTrack
                ShareCardKind.SONG -> topSongResolvedTrack ?: topArtistFavoriteTrack
                ShareCardKind.ALBUM -> topAlbumFavoriteTrack ?: topArtistFavoriteTrack
                ShareCardKind.RECAP, null -> topArtistFavoriteTrack
            }
            if (shareTrack != null && shareTrack.id != nowPlaying?.id) {
                startTrack(shareTrack)
            }
            return@LaunchedEffect
        }
        val track = pageTrackMap[kind]
        if (track != null && track.id != nowPlaying?.id && track.id !in playedSessionIds) {
            playedSessionIds.add(track.id)
            startTrack(track)
        }
    }
    LaunchedEffect(muted) {
        PlayerManager.setStoryPreviewMuted(muted)
    }

    // ----- Sharing -----
    val shareText: () -> Unit = {
        val text = buildString {
            append("My $periodName Wrapped on Lunar Music\n")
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
    val mosaic: List<String?> = remember(s) {
        buildList {
            s.topAlbums.take(5).forEach { add(albumUrl(it, 500)) }
            s.topArtists.take(4).forEach { add(artistUrl(it, 500)) }
            s.topSongs.take(5).forEach { add(songUrl(it, 500)) }
        }.filterNotNull().distinct().take(9)
    }
    val artistInfo = topArtist?.let {
        CardInfo(
            "TOP ARTIST", it.name,
            "${numberFmt.format(it.playCount)} plays \u00B7 ${formatStoryTime(it.minutes)}",
            "#1 out of ${numberFmt.format(s.uniqueArtists)} artists",
            artistUrl(it, 900), 0, true,
            logoUrl = artistLogoUrl(it)
        )
    }
    val songInfo = topSong?.let {
        val resolvedAlbumCoverUrl = topSongResolvedTrack?.albumId
            ?.let { aid -> JellyfinManager.buildItemPrimaryImageUrl(aid.toString(), maxWidth = 900) }
        CardInfo(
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
        val onLoop = s.topSongs.firstOrNull { it.albumName.equals(al.name, ignoreCase = true) }
        CardInfo(
            "TOP ALBUM", al.name, formatArtistString(al.artistName),
            "${formatStoryTime(al.minutes)} \u00B7 #1 of ${numberFmt.format(s.uniqueAlbums)} albums" +
                    (onLoop?.let { " \u00B7 \u201C${it.name}\u201D on loop" } ?: ""),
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
        val daysInPeriod = when (tab) {
            WrappedTab.MONTH -> now.dayOfMonth
            WrappedTab.YEAR -> now.dayOfYear
            WrappedTab.ALL_TIME -> 0
        }
        val perDay = if (daysInPeriod > 0) (s.totalMinutes / daysInPeriod).roundToInt() else null
        val videoData = WrappedVideoData(
            headline = titleText,
            periodLabel = periodName,
            totalMinutes = minutes,
            minutesPerDay = perDay,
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
        }.also { r ->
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
    val backdropPool: List<String> = remember(s) {
        buildList {
            s.topArtists.take(3).forEach { artistUrl(it, 300)?.let { u -> add(u) } }
            s.topAlbums.take(3).forEach { albumUrl(it, 300)?.let { u -> add(u) } }
            s.topSongs.take(3).forEach { songUrl(it, 300)?.let { u -> add(u) } }
        }.distinct()
    }
    val backdropFor: (StoryPageKind, Int) -> String? = { kind, index ->
        when (kind) {
            StoryPageKind.ARTIST -> artistInfo?.url
            StoryPageKind.SONG -> songInfo?.url
            StoryPageKind.ALBUM -> albumInfo?.url
            else -> if (backdropPool.isEmpty()) null else backdropPool[index % backdropPool.size]
        }
    }
    val periodDays = when (tab) {
        WrappedTab.MONTH -> now.dayOfMonth
        WrappedTab.YEAR -> now.dayOfYear
        WrappedTab.ALL_TIME -> 0
    }
    val activity = remember(s, tab) { buildActivity(tab, s) }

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
            val kind = pages[index]
            Box(modifier = Modifier.fillMaxSize()) {
                if (kind != StoryPageKind.SHARE) {
                    BlurBackdrop(imageUrl = backdropFor(kind, index), modifier = Modifier.fillMaxSize())
                } else {
                    Box(Modifier.fillMaxSize().background(Color(0xFF0A0A0A)))
                }
                when (kind) {
                    StoryPageKind.INTRO -> PageBox {
                        val pageMaxWidth = maxWidth
                        val pageMaxHeight = maxHeight
                        val isLand = pageMaxWidth > pageMaxHeight
                        if (isLand) {
                            val gap = 6.dp
                            val gridSide = (pageMaxHeight * 0.85f).coerceAtMost(pageMaxWidth * 0.42f)
                            val cell = (gridSide - gap * 2) / 3
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column {
                                    repeat(3) { r ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(gap),
                                            modifier = Modifier.padding(top = if (r == 0) 0.dp else gap)
                                        ) {
                                            repeat(3) { c ->
                                                val i = r * 3 + c
                                                CoverCard(
                                                    url = mosaic.getOrNull(i),
                                                    seed = i,
                                                    shape = RoundedCornerShape(14.dp),
                                                    maxSizePx = 400,
                                                    modifier = Modifier.size(cell)
                                                )
                                            }
                                        }
                                    }
                                }
                                Column {
                                    Text("Your", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = StSoft)
                                    Text(
                                        text = titleText,
                                        fontSize = 48.sp,
                                        lineHeight = 52.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-1.5).sp,
                                        color = StWhite
                                    )
                                    Text(
                                        text = introSub,
                                        fontSize = 16.sp,
                                        color = StSoft,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                val gap = 8.dp
                                val cell = (pageMaxWidth - gap * 2) / 3
                                repeat(3) { r ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(gap),
                                        modifier = Modifier.padding(top = if (r == 0) 0.dp else gap)
                                    ) {
                                        repeat(3) { c ->
                                            val i = r * 3 + c
                                            CoverCard(
                                                url = mosaic.getOrNull(i),
                                                seed = i,
                                                shape = RoundedCornerShape(12.dp),
                                                maxSizePx = 500,
                                                modifier = Modifier.size(cell)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(32.dp))
                                Text("Your", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = StSoft)
                                Text(
                                    text = titleText,
                                    fontSize = 52.sp,
                                    lineHeight = 56.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-1.5).sp,
                                    color = StWhite
                                )
                                Text(
                                    text = introSub,
                                    fontSize = 17.sp,
                                    color = StSoft,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                    StoryPageKind.SUMMARY -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val days = when (tab) {
                            WrappedTab.MONTH -> now.dayOfMonth
                            WrappedTab.YEAR -> now.dayOfYear
                            WrappedTab.ALL_TIME -> 0
                        }
                        val hrs = minutes / 60.0
                        val line = if (days > 0) {
                            val perDay = (s.totalMinutes / days).roundToInt()
                            if (perDay < 1) "Under a minute a day, all ${if (tab == WrappedTab.MONTH) "month" else "year"} long"
                            else "That\u2019s $perDay ${if (perDay == 1) "minute" else "minutes"} a day, all ${if (tab == WrappedTab.MONTH) "month" else "year"} long"
                        } else {
                            if (hrs >= 48) "That\u2019s about ${(hrs / 24).roundToInt()} days of music"
                            else "That\u2019s about ${hrs.roundToInt().coerceAtLeast(1)} hours of music"
                        }
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    PageLabel("THE BIG PICTURE")
                                    Text(
                                        text = numberFmt.format(minutes),
                                        fontSize = 68.sp,
                                        lineHeight = 72.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-3).sp,
                                        color = StWhite,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text("minutes of music", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                    Text(line, fontSize = 15.sp, color = StSoft, modifier = Modifier.padding(top = 4.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        StatTile(numberFmt.format(s.uniqueArtists), "artists", Modifier.weight(1f))
                                        StatTile(numberFmt.format(s.uniqueSongs), "songs", Modifier.weight(1f))
                                        StatTile(numberFmt.format(s.uniqueAlbums), "albums", Modifier.weight(1f))
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(top = 12.dp)
                                    ) {
                                        s.topGenres.take(3).forEach { g ->
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .height(34.dp)
                                                    .clip(CircleShape)
                                                    .background(StGlass)
                                                    .border(1.dp, StGlassBorder, CircleShape)
                                                    .padding(horizontal = 14.dp)
                                            ) { Text(g.name, fontSize = 13.sp, color = StWhite) }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                PageLabel("THE BIG PICTURE")
                                Text(
                                    text = numberFmt.format(minutes),
                                    fontSize = 92.sp,
                                    lineHeight = 96.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-4).sp,
                                    color = StWhite,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                Text("minutes of music", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                Text(line, fontSize = 17.sp, color = StSoft, modifier = Modifier.padding(top = 8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(top = 32.dp).fillMaxWidth()
                                ) {
                                    StatTile(numberFmt.format(s.uniqueArtists), "artists", Modifier.weight(1f))
                                    StatTile(numberFmt.format(s.uniqueSongs), "songs", Modifier.weight(1f))
                                    StatTile(numberFmt.format(s.uniqueAlbums), "albums", Modifier.weight(1f))
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 16.dp)
                                ) {
                                    s.topGenres.take(3).forEach { g ->
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .height(36.dp)
                                                .clip(CircleShape)
                                                .background(StGlass)
                                                .border(1.dp, StGlassBorder, CircleShape)
                                                .padding(horizontal = 14.dp)
                                        ) { Text(g.name, fontSize = 14.sp, color = StWhite) }
                                    }
                                }
                            }
                        }
                    }
                    StoryPageKind.ARTIST -> PageBox {
                        val info = artistInfo!!
                        val tiles = s.topArtists.drop(1).take(4).mapIndexed { i, a ->
                            StoryTile(artistUrl(a, 300), i + 1, a.name, "${numberFmt.format(a.playCount)} plays", i + 2, round = true)
                        }
                        FeaturePage(info = info, tilesTitle = "Also on repeat", tiles = tiles, maxWidth = maxWidth, maxHeight = maxHeight, animateCover = pagerState.settledPage == index)
                    }
                    StoryPageKind.SONG -> PageBox {
                        val info = songInfo!!
                        val tiles = s.topSongs.drop(1).take(4).mapIndexed { i, x ->
                            StoryTile(
                                songUrl(x, 300), i + 5, x.name, formatArtistString(x.artistName), i + 2,
                                onClick = { scope.launch { resolveSong(x)?.let { startTrack(it) } } }
                            )
                        }
                        FeaturePage(info = info, tilesTitle = "Next up \u00B7 tap to play", tiles = tiles, maxWidth = maxWidth, maxHeight = maxHeight, animateCover = pagerState.settledPage == index)
                    }
                    StoryPageKind.ALBUM -> PageBox {
                        val info = albumInfo!!
                        val tiles = s.topAlbums.drop(1).take(4).mapIndexed { i, a ->
                            StoryTile(albumUrl(a, 300), i + 2, a.name, formatArtistString(a.artistName), i + 2)
                        }
                        FeaturePage(info = info, tilesTitle = "More albums you loved", tiles = tiles, maxWidth = maxWidth, maxHeight = maxHeight, animateCover = pagerState.settledPage == index)
                    }
                    StoryPageKind.SOUND -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val genres = s.topGenres.take(4)
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.95f)) {
                                    PageLabel("YOUR SOUND")
                                    Text(
                                        text = "${genres.first().percentage.roundToInt()}%",
                                        fontSize = 76.sp,
                                        lineHeight = 80.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-4).sp,
                                        color = StWhite,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text(genres.first().name, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                    Text("was your most played genre", fontSize = 15.sp, color = StSoft, modifier = Modifier.padding(top = 2.dp))
                                }
                                Column(modifier = Modifier.weight(1.05f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                                    ) {
                                        genres.forEachIndexed { i, g ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(g.percentage.toFloat().coerceAtLeast(1f))
                                                    .height(14.dp)
                                                    .clip(CircleShape)
                                                    .background(StSplitShades[i])
                                            )
                                        }
                                    }
                                    genres.forEachIndexed { i, g ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().height(34.dp)
                                        ) {
                                            Box(Modifier.size(9.dp).clip(CircleShape).background(StSplitShades[i]))
                                            Text(g.name, fontSize = 15.sp, color = StWhite, modifier = Modifier.weight(1f).padding(start = 10.dp))
                                            Text("${g.percentage.roundToInt()}%", fontSize = 15.sp, color = StSoft)
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                PageLabel("YOUR SOUND")
                                Text(
                                    text = "${genres.first().percentage.roundToInt()}%",
                                    fontSize = 110.sp,
                                    lineHeight = 112.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-5).sp,
                                    color = StWhite,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                Text(genres.first().name, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                Text("was your most played genre", fontSize = 17.sp, color = StSoft, modifier = Modifier.padding(top = 4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 32.dp).fillMaxWidth()
                                ) {
                                    genres.forEachIndexed { i, g ->
                                        Box(
                                            modifier = Modifier
                                                .weight(g.percentage.toFloat().coerceAtLeast(1f))
                                                .height(16.dp)
                                                .clip(CircleShape)
                                                .background(StSplitShades[i])
                                        )
                                    }
                                }
                                genres.forEachIndexed { i, g ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth().height(40.dp)
                                    ) {
                                        Box(Modifier.size(10.dp).clip(CircleShape).background(StSplitShades[i]))
                                        Text(g.name, fontSize = 17.sp, color = StWhite, modifier = Modifier.weight(1f).padding(start = 12.dp))
                                        Text("${g.percentage.roundToInt()}%", fontSize = 17.sp, color = StSoft)
                                    }
                                }
                            }
                        }
                    }
                    StoryPageKind.TOP_ARTISTS -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val artists5 = s.topArtists.take(5)
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.55f)) {
                                    PageLabel("YOUR TOP 5")
                                    PageTitle("Artists")
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    artists5.forEachIndexed { i, a ->
                                        RankedRow(
                                            rank = i + 1, url = artistUrl(a, 300), seed = i, round = true,
                                            title = a.name, sub = formatStoryTime(a.minutes),
                                            trailing = "${numberFmt.format(a.playCount)} plays",
                                            compact = true
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("YOUR TOP 5")
                                PageTitle("Artists")
                                artists5.forEachIndexed { i, a ->
                                    RankedRow(
                                        rank = i + 1, url = artistUrl(a, 300), seed = i, round = true,
                                        title = a.name, sub = formatStoryTime(a.minutes),
                                        trailing = "${numberFmt.format(a.playCount)} plays"
                                    )
                                }
                            }
                        }
                    }
                    StoryPageKind.TOP_SONGS -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val songs5 = s.topSongs.take(5)
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.55f)) {
                                    PageLabel("YOUR TOP 5 · TAP TO PLAY")
                                    PageTitle("Songs")
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    songs5.forEachIndexed { i, x ->
                                        RankedRow(
                                            rank = i + 1, url = songUrl(x, 300), seed = i + 3, round = false,
                                            title = x.name, sub = formatArtistString(x.artistName),
                                            trailing = "${numberFmt.format(x.playCount)} plays",
                                            compact = true,
                                            onClick = { scope.launch { resolveSong(x)?.let { startTrack(it) } } }
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("YOUR TOP 5 · TAP TO PLAY")
                                PageTitle("Songs")
                                songs5.forEachIndexed { i, x ->
                                    RankedRow(
                                        rank = i + 1, url = songUrl(x, 300), seed = i + 3, round = false,
                                        title = x.name, sub = formatArtistString(x.artistName),
                                        trailing = "${numberFmt.format(x.playCount)} plays",
                                        onClick = { scope.launch { resolveSong(x)?.let { startTrack(it) } } }
                                    )
                                }
                            }
                        }
                    }
                    StoryPageKind.TOP_ALBUMS -> PageBox {
                        val pageMaxWidth = maxWidth
                        val pageMaxHeight = maxHeight
                        val isLand = pageMaxWidth > pageMaxHeight
                        val albums = s.topAlbums.take(4)
                        if (isLand) {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("YOUR TOP ALBUMS · ON ROTATION")
                                val gap = 14.dp
                                val tile = ((pageMaxWidth - gap * 3) / 4).coerceAtMost(pageMaxHeight * 0.56f)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(gap),
                                    modifier = Modifier.padding(top = 12.dp)
                                ) {
                                    albums.forEachIndexed { idx, al ->
                                        Column(modifier = Modifier.width(tile)) {
                                            CoverCard(
                                                url = albumUrl(al, 500), seed = idx + 2,
                                                shape = RoundedCornerShape(14.dp), maxSizePx = 500,
                                                modifier = Modifier.size(tile)
                                            )
                                            Text(
                                                al.name, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = StWhite,
                                                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                            )
                                            Text(
                                                "${numberFmt.format(al.playCount)} plays",
                                                fontSize = 12.sp, color = StSoft, maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("YOUR TOP ALBUMS")
                                PageTitle("On rotation")
                                val gap = 14.dp
                                val tile = (pageMaxWidth - gap) / 2
                                albums.chunked(2).forEachIndexed { r, pair ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(gap),
                                        modifier = Modifier.padding(top = if (r == 0) 16.dp else 14.dp)
                                    ) {
                                        pair.forEachIndexed { c, al ->
                                            Column(modifier = Modifier.width(tile)) {
                                                CoverCard(
                                                    url = albumUrl(al, 500), seed = r * 2 + c + 2,
                                                    shape = RoundedCornerShape(12.dp), maxSizePx = 500,
                                                    modifier = Modifier.size(tile)
                                                )
                                                Text(
                                                    al.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = StWhite,
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(top = 8.dp)
                                                )
                                                Text(
                                                    "${numberFmt.format(al.playCount)} plays",
                                                    fontSize = 13.sp, color = StSoft
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    StoryPageKind.ACTIVITY -> PageBox {
                        val isLand = maxWidth > maxHeight
                        if (isLand && activity.bars.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.85f)) {
                                    PageLabel("WHEN YOU LISTENED")
                                    Text(
                                        text = activity.peakName,
                                        fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-1.5).sp, color = StWhite,
                                        modifier = Modifier.padding(top = 6.dp)
                                    )
                                    Text("was your biggest ${activity.unit}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                    Text(
                                        "${numberFmt.format(activity.bars[activity.peakIndex].value.roundToInt())} minutes of music",
                                        fontSize = 15.sp, color = StSoft, modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                DotColumns(
                                    bars = activity.bars, peakIndex = activity.peakIndex,
                                    modifier = Modifier.weight(1.15f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("WHEN YOU LISTENED")
                                if (activity.bars.isEmpty()) {
                                    Text(
                                        "Not enough listening yet", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                                        color = StWhite, modifier = Modifier.padding(top = 8.dp)
                                    )
                                } else {
                                    Text(
                                        text = activity.peakName,
                                        fontSize = 60.sp, lineHeight = 64.sp, fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-2).sp, color = StWhite,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                    Text("was your biggest ${activity.unit}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                    Text(
                                        "${numberFmt.format(activity.bars[activity.peakIndex].value.roundToInt())} minutes of music",
                                        fontSize = 17.sp, color = StSoft, modifier = Modifier.padding(top = 4.dp)
                                    )
                                    DotColumns(
                                        bars = activity.bars, peakIndex = activity.peakIndex,
                                        modifier = Modifier.padding(top = 36.dp)
                                    )
                                }
                            }
                        }
                    }
                    StoryPageKind.HABITS -> PageBox {
                        val isLand = maxWidth > maxHeight
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.85f)) {
                                    PageLabel("YOUR RHYTHM")
                                    Text(
                                        text = formatHour(s.peakHour),
                                        fontSize = 68.sp, lineHeight = 72.sp, fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-2.5).sp, color = StWhite, modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text("was your peak listening hour", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                }
                                Column(modifier = Modifier.weight(1.15f)) {
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.fillMaxWidth().height(56.dp)
                                    ) {
                                        repeat(24) { h ->
                                            val peak = h == ((s.peakHour % 24) + 24) % 24
                                            Box(
                                                Modifier.weight(1f).height(if (peak) 56.dp else 20.dp)
                                                    .clip(CircleShape).background(if (peak) StWhite else StGlass)
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                    ) {
                                        listOf("12 AM", "6 AM", "12 PM", "6 PM").forEach {
                                            Text(it, fontSize = 11.sp, color = StSoft)
                                        }
                                    }
                                    if (s.peakDayOfWeek.isNotBlank()) {
                                        GlassCard(modifier = Modifier.padding(top = 14.dp).fillMaxWidth()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text("Favorite day", fontSize = 14.sp, color = StSoft)
                                                Text(s.peakDayOfWeek, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = StWhite)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("YOUR RHYTHM")
                                Text(
                                    text = formatHour(s.peakHour),
                                    fontSize = 88.sp, lineHeight = 92.sp, fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-3).sp, color = StWhite, modifier = Modifier.padding(top = 8.dp)
                                )
                                Text("was your peak listening hour", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(top = 32.dp).fillMaxWidth().height(72.dp)
                                ) {
                                    repeat(24) { h ->
                                        val peak = h == ((s.peakHour % 24) + 24) % 24
                                        Box(
                                            Modifier.weight(1f).height(if (peak) 72.dp else 26.dp)
                                                .clip(CircleShape).background(if (peak) StWhite else StGlass)
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                ) {
                                    listOf("12 AM", "6 AM", "12 PM", "6 PM").forEach {
                                        Text(it, fontSize = 11.sp, color = StSoft)
                                    }
                                }
                                if (s.peakDayOfWeek.isNotBlank()) {
                                    GlassCard(modifier = Modifier.padding(top = 28.dp).fillMaxWidth()) {
                                        Column {
                                            Text("Favorite day", fontSize = 13.sp, color = StSoft)
                                            Text(
                                                s.peakDayOfWeek, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = StWhite
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    StoryPageKind.STREAK -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val streak = s.longestStreakDays
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.85f)) {
                                    PageLabel("YOUR LONGEST STREAK")
                                    Text(
                                        text = "$streak",
                                        fontSize = 84.sp, lineHeight = 86.sp, fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-4).sp, color = StWhite, modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text(
                                        if (streak == 1) "day in a row" else "days in a row",
                                        fontSize = 22.sp, fontWeight = FontWeight.Bold, color = StWhite
                                    )
                                    Text(
                                        if (streak > 1) "Music every single day for $streak days." else "Listen on back-to-back days to build a streak.",
                                        fontSize = 15.sp, color = StSoft, modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1.15f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        repeat(14) { i ->
                                            Box(
                                                Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                                                    .background(if (i < streak) StWhite else StGlass)
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(top = 18.dp).fillMaxWidth()
                                    ) {
                                        StatTile(numberFmt.format(s.totalPlays), "plays", Modifier.weight(1f))
                                        val avg = if (s.totalPlays > 0) s.totalMinutes / s.totalPlays else 0.0
                                        StatTile(String.format(Locale.US, "%.1f", avg), "min per play", Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("YOUR LONGEST STREAK")
                                Text(
                                    text = "$streak",
                                    fontSize = 120.sp, lineHeight = 120.sp, fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-5).sp, color = StWhite, modifier = Modifier.padding(top = 4.dp)
                                )
                                Text(
                                    if (streak == 1) "day in a row" else "days in a row",
                                    fontSize = 26.sp, fontWeight = FontWeight.Bold, color = StWhite
                                )
                                Text(
                                    if (streak > 1) "Music every single day for $streak days." else "Listen on back-to-back days to build a streak.",
                                    fontSize = 17.sp, color = StSoft, modifier = Modifier.padding(top = 6.dp)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(top = 26.dp).fillMaxWidth()
                                ) {
                                    repeat(14) { i ->
                                        Box(
                                            Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                                                .background(if (i < streak) StWhite else StGlass)
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(top = 28.dp).fillMaxWidth()
                                ) {
                                    StatTile(numberFmt.format(s.totalPlays), "plays", Modifier.weight(1f))
                                    val avg = if (s.totalPlays > 0) s.totalMinutes / s.totalPlays else 0.0
                                    StatTile(String.format(Locale.US, "%.1f", avg), "min per play", Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    StoryPageKind.LOYALTY -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val share = if (s.totalMinutes > 0 && topArtist != null) {
                            ((topArtist.minutes / s.totalMinutes) * 100).roundToInt().coerceIn(0, 100)
                        } else 0
                        val cadence = if (periodDays > 0 && topSong != null && topSong.playCount > 0) {
                            val every = periodDays.toDouble() / topSong.playCount
                            if (every < 1.0) "more than once a day" else "once every ${every.roundToInt()} days"
                        } else "on repeat"
                        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                            PageLabel("ON REPEAT")
                            if (isLand) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.padding(top = 12.dp).fillMaxWidth()
                                ) {
                                    GlassCard(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CoverCard(
                                                url = artistInfo?.url, seed = 0, shape = CircleShape,
                                                maxSizePx = 400, modifier = Modifier.size(72.dp)
                                            )
                                            Column(modifier = Modifier.padding(start = 14.dp)) {
                                                Text("$share%", fontSize = 36.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, color = StWhite)
                                                Text(
                                                    "of your listening was ${topArtist?.name ?: ""}",
                                                    fontSize = 14.sp, color = StSoft, maxLines = 2, overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    GlassCard(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CoverCard(
                                                url = songInfo?.url, seed = 4, shape = RoundedCornerShape(14.dp),
                                                maxSizePx = 400, modifier = Modifier.size(72.dp)
                                            )
                                            Column(modifier = Modifier.padding(start = 14.dp)) {
                                                Text(
                                                    "${numberFmt.format(topSong?.playCount ?: 0)}\u00D7",
                                                    fontSize = 36.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, color = StWhite
                                                )
                                                Text(
                                                    "\u201C${topSong?.name ?: ""}\u201D, $cadence",
                                                    fontSize = 14.sp, color = StSoft, maxLines = 2, overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                GlassCard(modifier = Modifier.padding(top = 14.dp).fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CoverCard(
                                            url = artistInfo?.url, seed = 0, shape = CircleShape,
                                            maxSizePx = 400, modifier = Modifier.size(96.dp)
                                        )
                                        Column(modifier = Modifier.padding(start = 16.dp)) {
                                            Text("$share%", fontSize = 46.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold, color = StWhite)
                                            Text(
                                                "of your listening was ${topArtist?.name ?: ""}",
                                                fontSize = 16.sp, color = StSoft, maxLines = 3, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                GlassCard(modifier = Modifier.padding(top = 14.dp).fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CoverCard(
                                            url = songInfo?.url, seed = 4, shape = RoundedCornerShape(12.dp),
                                            maxSizePx = 400, modifier = Modifier.size(96.dp)
                                        )
                                        Column(modifier = Modifier.padding(start = 16.dp)) {
                                            Text(
                                                "${numberFmt.format(topSong?.playCount ?: 0)}\u00D7",
                                                fontSize = 46.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold, color = StWhite
                                            )
                                            Text(
                                                "\u201C${topSong?.name ?: ""}\u201D, $cadence",
                                                fontSize = 16.sp, color = StSoft, maxLines = 3, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    StoryPageKind.RECAP -> PageBox {
                        val pageMaxWidth = maxWidth
                        val pageMaxHeight = maxHeight
                        val isLand = pageMaxWidth > pageMaxHeight
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(1.25f)) {
                                    PageLabel(recapLabel)
                                    val gap = 12.dp
                                    val cell = ((pageMaxWidth * 0.54f - gap * 2) / 3).coerceAtMost(pageMaxHeight * 0.56f)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(gap),
                                        modifier = Modifier.padding(top = 12.dp)
                                    ) {
                                        listOfNotNull(artistInfo, albumInfo, songInfo).forEach { info ->
                                            Column(modifier = Modifier.width(cell)) {
                                                CoverCard(
                                                    url = info.url,
                                                    seed = info.seed,
                                                    shape = if (info.round) CircleShape else RoundedCornerShape(14.dp),
                                                    maxSizePx = 500,
                                                    modifier = Modifier.size(cell)
                                                )
                                                Text(
                                                    info.label.lowercase().replaceFirstChar { it.uppercase() },
                                                    fontSize = 11.sp, color = StSoft,
                                                    modifier = Modifier.padding(top = 6.dp)
                                                )
                                                Text(
                                                    info.name,
                                                    fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = StWhite,
                                                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(0.75f)) {
                                    Text(
                                        text = numberFmt.format(minutes),
                                        fontSize = 52.sp,
                                        lineHeight = 56.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-2).sp,
                                        color = StWhite
                                    )
                                    Text(
                                        "minutes\n${numberFmt.format(s.uniqueArtists)} artists\n${numberFmt.format(s.uniqueSongs)} songs",
                                        fontSize = 15.sp, lineHeight = 20.sp, color = StSoft,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        } else {
                            Column(
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                PageLabel(recapLabel)
                                val gap = 12.dp
                                val cell = (pageMaxWidth - gap * 2) / 3
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(gap),
                                    modifier = Modifier.padding(top = 18.dp)
                                ) {
                                    listOfNotNull(artistInfo, albumInfo, songInfo).forEach { info ->
                                        Column(modifier = Modifier.width(cell)) {
                                            CoverCard(
                                                url = info.url,
                                                seed = info.seed,
                                                shape = if (info.round) CircleShape else RoundedCornerShape(12.dp),
                                                maxSizePx = 500,
                                                modifier = Modifier.size(cell)
                                            )
                                            Text(
                                                info.label.lowercase().replaceFirstChar { it.uppercase() },
                                                fontSize = 12.sp, color = StSoft,
                                                modifier = Modifier.padding(top = 10.dp)
                                            )
                                            Text(
                                                info.name,
                                                fontSize = 15.sp, fontWeight = FontWeight.Bold, color = StWhite,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = numberFmt.format(minutes),
                                    fontSize = 64.sp,
                                    lineHeight = 68.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-2.5).sp,
                                    color = StWhite,
                                    modifier = Modifier.padding(top = 36.dp)
                                )
                                Text(
                                    "minutes \u00B7 ${numberFmt.format(s.uniqueArtists)} artists \u00B7 ${numberFmt.format(s.uniqueSongs)} songs",
                                    fontSize = 17.sp, color = StSoft
                                )
                            }
                        }
                    }
                    StoryPageKind.AT_JOURNEY -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val totalDays = s.totalMinutes / 1440.0
                        val big = if (totalDays >= 2) numberFmt.format(totalDays.roundToInt())
                        else numberFmt.format((s.totalMinutes / 60.0).roundToInt().coerceAtLeast(1))
                        val bigLabel = if (totalDays >= 2) "days of music" else "hours of music"
                        val journeyLine = "${numberFmt.format(s.totalPlays)} plays" + (firstYear?.let { " since $it" } ?: "")
                        val tiles: @Composable (Modifier) -> Unit = { mod ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = mod.fillMaxWidth()) {
                                StatTile(numberFmt.format(s.uniqueArtists), "artists", Modifier.weight(1f))
                                StatTile(numberFmt.format(s.uniqueSongs), "songs", Modifier.weight(1f))
                                StatTile(numberFmt.format(s.uniqueAlbums), "albums", Modifier.weight(1f))
                            }
                        }
                        val chips: @Composable (Modifier) -> Unit = { mod ->
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = mod
                            ) {
                                s.topGenres.take(3).forEach { g ->
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .height(34.dp)
                                            .clip(CircleShape)
                                            .background(StGlass)
                                            .border(1.dp, StGlassBorder, CircleShape)
                                            .padding(horizontal = 14.dp)
                                    ) { Text(g.name, fontSize = 13.sp, color = StWhite) }
                                }
                            }
                        }
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    PageLabel("YOUR JOURNEY")
                                    Text(
                                        text = big, fontSize = 72.sp, lineHeight = 76.sp, fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-3).sp, color = StWhite, modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text(bigLabel, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                    Text(journeyLine, fontSize = 15.sp, color = StSoft, modifier = Modifier.padding(top = 4.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    tiles(Modifier)
                                    chips(Modifier.padding(top = 12.dp))
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("YOUR JOURNEY")
                                Text(
                                    text = big, fontSize = 104.sp, lineHeight = 108.sp, fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-5).sp, color = StWhite, modifier = Modifier.padding(top = 8.dp)
                                )
                                Text(bigLabel, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                Text(journeyLine, fontSize = 17.sp, color = StSoft, modifier = Modifier.padding(top = 8.dp))
                                Text(
                                    "${numberFmt.format(minutes)} minutes in total",
                                    fontSize = 15.sp, color = StSoft, modifier = Modifier.padding(top = 2.dp)
                                )
                                tiles(Modifier.padding(top = 32.dp))
                                chips(Modifier.padding(top = 16.dp))
                            }
                        }
                    }
                    StoryPageKind.AT_TOP_ARTISTS -> PageBox {
                        val rows = s.topArtists.take(10)
                        HallPage(
                            label = "ALL TIME \u00B7 TOP ${rows.size}", title = "Artists", isLand = maxWidth > maxHeight,
                            items = rows.mapIndexed { i, a ->
                                HallItem(
                                    artistUrl(a, 300), i, true, a.name, formatStoryTime(a.minutes),
                                    "${numberFmt.format(a.playCount)} plays", a.playCount.toDouble(), null
                                )
                            }
                        )
                    }
                    StoryPageKind.AT_TOP_SONGS -> PageBox {
                        val rows = s.topSongs.take(10)
                        HallPage(
                            label = "ALL TIME \u00B7 TOP ${rows.size} \u00B7 TAP TO PLAY", title = "Songs", isLand = maxWidth > maxHeight,
                            items = rows.mapIndexed { i, x ->
                                HallItem(
                                    songUrl(x, 300), i + 3, false, x.name, formatArtistString(x.artistName),
                                    "${numberFmt.format(x.playCount)} plays", x.playCount.toDouble(),
                                    { scope.launch { resolveSong(x)?.let { startTrack(it) } } }
                                )
                            }
                        )
                    }
                    StoryPageKind.AT_TOP_ALBUMS -> PageBox {
                        val rows = s.topAlbums.take(10)
                        HallPage(
                            label = "ALL TIME \u00B7 TOP ${rows.size}", title = "Albums", isLand = maxWidth > maxHeight,
                            items = rows.mapIndexed { i, a ->
                                HallItem(
                                    albumUrl(a, 300), i + 2, false, a.name, formatArtistString(a.artistName),
                                    "${numberFmt.format(a.playCount)} plays", a.playCount.toDouble(), null
                                )
                            }
                        )
                    }
                    StoryPageKind.AT_YEARS -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val entries = s.yearlyMinutes.entries.sortedBy { it.key }
                        val peakEntry = entries.getOrNull(activity.peakIndex)
                        val before = entries.getOrNull(activity.peakIndex - 1)
                        val growthLine = if (peakEntry != null && before != null && before.value > 0.0) {
                            val pct = (((peakEntry.value - before.value) / before.value) * 100).roundToInt()
                            if (pct > 0) "Up $pct% on ${before.key}" else null
                        } else null
                        val avgPerYear = if (entries.isNotEmpty()) (entries.sumOf { it.value } / entries.size).roundToInt() else 0
                        val summaryTiles: @Composable (Modifier) -> Unit = { mod ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = mod.fillMaxWidth()) {
                                StatTile(numberFmt.format(entries.size), "years", Modifier.weight(1f))
                                StatTile(entries.firstOrNull()?.key ?: "-", "first year", Modifier.weight(1f))
                                StatTile(numberFmt.format(avgPerYear), "min a year", Modifier.weight(1f))
                            }
                        }
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(28.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.9f)) {
                                    PageLabel("YEAR BY YEAR")
                                    Text(
                                        text = peakEntry?.key ?: "", fontSize = 60.sp, lineHeight = 64.sp,
                                        fontWeight = FontWeight.ExtraBold, letterSpacing = (-2).sp, color = StWhite,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text("was your biggest year", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                    Text(
                                        "${numberFmt.format(peakEntry?.value?.roundToInt() ?: 0)} minutes of music",
                                        fontSize = 15.sp, color = StSoft, modifier = Modifier.padding(top = 4.dp)
                                    )
                                    growthLine?.let { Text(it, fontSize = 15.sp, color = StSoft) }
                                }
                                Column(modifier = Modifier.weight(1.1f)) {
                                    DotColumns(bars = activity.bars, peakIndex = activity.peakIndex)
                                    summaryTiles(Modifier.padding(top = 16.dp))
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("YEAR BY YEAR")
                                Text(
                                    text = peakEntry?.key ?: "", fontSize = 84.sp, lineHeight = 88.sp,
                                    fontWeight = FontWeight.ExtraBold, letterSpacing = (-3).sp, color = StWhite,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                                Text("was your biggest year", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                Text(
                                    "${numberFmt.format(peakEntry?.value?.roundToInt() ?: 0)} minutes of music",
                                    fontSize = 17.sp, color = StSoft, modifier = Modifier.padding(top = 4.dp)
                                )
                                growthLine?.let { Text(it, fontSize = 17.sp, color = StSoft) }
                                DotColumns(bars = activity.bars, peakIndex = activity.peakIndex, modifier = Modifier.padding(top = 32.dp))
                                summaryTiles(Modifier.padding(top = 24.dp))
                            }
                        }
                    }
                    StoryPageKind.AT_FACTS -> PageBox {
                        val isLand = maxWidth > maxHeight
                        val hours = s.totalMinutes / 60.0
                        // Everyday yardsticks for all that listening
                        val candidates = listOf(
                            Triple(hours / 2.0, "feature films", "watched back to back"),
                            Triple(hours / 22.0, "flights from London to Sydney", "without ever landing"),
                            Triple(hours / 168.0, "weeks", "of non-stop music, day and night")
                        )
                        val facts = candidates.filter { it.first >= 1.0 }.ifEmpty { listOf(candidates.first()) }
                        val factCard: @Composable (Triple<Double, String, String>, Modifier) -> Unit = { f, mod ->
                            GlassCard(modifier = mod.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (f.first >= 10) numberFmt.format(f.first.roundToInt())
                                        else String.format(Locale.US, "%.1f", f.first),
                                        fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold, color = StWhite,
                                        modifier = Modifier.widthIn(min = 96.dp)
                                    )
                                    Column(modifier = Modifier.padding(start = 12.dp)) {
                                        Text(f.second, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = StWhite)
                                        Text(f.third, fontSize = 13.sp, color = StSoft)
                                    }
                                }
                            }
                        }
                        if (isLand) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(modifier = Modifier.weight(0.7f)) {
                                    PageLabel("PUT IN PERSPECTIVE")
                                    PageTitle("That\u2019s a lot of music")
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1.1f)) {
                                    facts.forEach { factCard(it, Modifier) }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                                PageLabel("PUT IN PERSPECTIVE")
                                PageTitle("That\u2019s a lot of music")
                                Text(
                                    "${numberFmt.format(minutes)} minutes is the same as",
                                    fontSize = 16.sp, color = StSoft, modifier = Modifier.padding(bottom = 8.dp)
                                )
                                facts.forEach { factCard(it, Modifier.padding(top = 12.dp)) }
                            }
                        }
                    }
                    StoryPageKind.SHARE -> {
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
                                        text = if (tab == WrappedTab.ALL_TIME) "Share your all-time favourites." else "Share your year in music.",
                                        fontSize = 28.sp,
                                        lineHeight = 32.sp,
                                        fontWeight = FontWeight.ExtraBold,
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
                                            ShareCard(
                                                kind = cardKinds[ci],
                                                title = titleText,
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
                                    text = if (tab == WrappedTab.ALL_TIME) "Share your all-time favourites." else "Share your year in music.",
                                    fontSize = 28.sp,
                                    lineHeight = 34.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StWhite,
                                    textAlign = TextAlign.Center,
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
                                        ShareCard(
                                            kind = cardKinds[ci],
                                            title = titleText,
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
                Text(titleText, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = StWhite)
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
    info: CardInfo,
    tilesTitle: String,
    tiles: List<StoryTile>,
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
                        val tile = ((rightWidth - gap * 3) / 4).coerceAtMost(maxHeight * 0.30f)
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

@Composable
private fun ShareCard(
    kind: ShareCardKind,
    title: String,
    minutes: String,
    artist: CardInfo?,
    song: CardInfo?,
    album: CardInfo?,
    onLayer: (GraphicsLayer) -> Unit,
    onCoverNormRect: (android.graphics.RectF) -> Unit = {},
    animateCover: Boolean = false,
    modifier: Modifier = Modifier
) {
    val layer = rememberGraphicsLayer()
    LaunchedEffect(layer) { onLayer(layer) }
    val info = when (kind) {
        ShareCardKind.ARTIST -> artist
        ShareCardKind.SONG -> song
        ShareCardKind.ALBUM -> album
        ShareCardKind.RECAP -> artist ?: album ?: song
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
            if (kind == ShareCardKind.RECAP) {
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
                    animatedOwnerId = if (animateCover) "wrapped_share_${kind.name}" else null,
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

private data class ActivityBar(val label: String, val value: Double)
private data class ActivityData(
    val bars: List<ActivityBar>,
    val peakIndex: Int,
    val peakName: String,
    val unit: String
)

private fun buildActivity(tab: WrappedTab, s: WrappedStats): ActivityData {
    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    return when (tab) {
        WrappedTab.YEAR -> {
            val vals = s.monthlyMinutes.take(12)
            val bars = vals.mapIndexed { i, v -> ActivityBar(months[i].take(1), v) }
            val peak = vals.indices.maxByOrNull { vals[it] } ?: 0
            ActivityData(bars, peak, s.topMonth.ifBlank { months.getOrElse(peak) { "" } }, "month")
        }
        WrappedTab.MONTH -> {
            val weeks = s.dailyMinutes.chunked(7).map { it.sum() }
            val bars = weeks.mapIndexed { i, v -> ActivityBar("W${i + 1}", v) }
            val peak = weeks.indices.maxByOrNull { weeks[it] } ?: 0
            ActivityData(bars, peak, "Week ${peak + 1}", "week")
        }
        WrappedTab.ALL_TIME -> {
            val entries = s.yearlyMinutes.entries.sortedBy { it.key }
            val bars = entries.map { ActivityBar("\u2019" + it.key.takeLast(2), it.value) }
            val peak = entries.indices.maxByOrNull { entries[it].value } ?: 0
            ActivityData(bars, peak, entries.getOrNull(peak)?.key ?: "", "year")
        }
    }
}

private fun formatHour(hour: Int): String {
    val h = ((hour % 24) + 24) % 24
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "$h12 ${if (h < 12) "AM" else "PM"}"
}

@Composable
private fun PageTitle(text: String) {
    Text(
        text = text,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.5).sp,
        color = StWhite,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
    )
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

@Composable
private fun RankedRow(
    rank: Int,
    url: String?,
    seed: Int,
    round: Boolean,
    title: String,
    sub: String,
    trailing: String,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val avatarSize = if (compact) 32.dp else 64.dp
    val topPad = if (compact) 3.dp else 10.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topPad)
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Text(
            "$rank", fontSize = if (compact) 14.sp else 20.sp, fontWeight = FontWeight.ExtraBold, color = StSoft,
            modifier = Modifier.width(22.dp)
        )
        CoverCard(
            url = url, seed = seed,
            shape = if (round) CircleShape else RoundedCornerShape(if (compact) 8.dp else 14.dp),
            maxSizePx = 300, modifier = Modifier.size(avatarSize)
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                title, fontSize = if (compact) 13.5.sp else 17.sp,
                lineHeight = if (compact) 15.sp else 20.sp,
                fontWeight = FontWeight.Bold, color = StWhite, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                sub, fontSize = if (compact) 11.sp else 13.sp,
                lineHeight = if (compact) 13.sp else 16.sp,
                color = StSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Text(trailing, fontSize = if (compact) 11.5.sp else 13.sp, color = StSoft, maxLines = 1)
    }
}

/** Each bar is a stack of 8 dots, filled in proportion to its value. */
@Composable
private fun DotColumns(bars: List<ActivityBar>, peakIndex: Int, modifier: Modifier = Modifier) {
    val maxValue = (bars.maxOfOrNull { it.value } ?: 1.0).coerceAtLeast(1.0)
    val dot = if (bars.size <= 6) 18.dp else 12.dp
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier.fillMaxWidth()) {
        bars.forEachIndexed { idx, bar ->
            val filled = if (bar.value <= 0.0) 0 else ((bar.value / maxValue) * 8).roundToInt().coerceIn(1, 8)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                for (row in 0 until 8) {
                    val on = row >= 8 - filled
                    Box(
                        Modifier.size(dot).clip(CircleShape).background(
                            when {
                                !on -> StGlass
                                idx == peakIndex -> StWhite
                                else -> StWhite.copy(alpha = 0.5f)
                            }
                        )
                    )
                }
                Text(
                    bar.label, fontSize = 11.sp,
                    fontWeight = if (idx == peakIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == peakIndex) StWhite else StSoft, maxLines = 1,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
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

// ---------------------------------------------------------------------------
// All time story: top-10 "hall of fame" lists with a bar showing how each compares to #1
// ---------------------------------------------------------------------------
private data class HallItem(
    val url: String?,
    val seed: Int,
    val round: Boolean,
    val title: String,
    val sub: String,
    val trailing: String,
    val value: Double,
    val onClick: (() -> Unit)?
)

@Composable
private fun HallRow(rank: Int, item: HallItem, topValue: Double, modifier: Modifier = Modifier) {
    val fraction = if (topValue > 0.0) (item.value / topValue).toFloat().coerceIn(0.03f, 1f) else 0.03f
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(if (item.onClick != null) Modifier.clickable { item.onClick?.invoke() } else Modifier)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$rank", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                color = if (rank == 1) StWhite else StSoft, modifier = Modifier.width(26.dp)
            )
            CoverCard(
                url = item.url, seed = item.seed,
                shape = if (item.round) CircleShape else RoundedCornerShape(9.dp),
                maxSizePx = 300, modifier = Modifier.size(40.dp)
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(
                    item.title, fontSize = 14.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold,
                    color = StWhite, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.sub, fontSize = 11.5.sp, lineHeight = 14.sp,
                    color = StSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Text(item.trailing, fontSize = 12.sp, color = StSoft, maxLines = 1)
        }
        Box(
            modifier = Modifier
                .padding(start = 76.dp, top = 5.dp)
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(StGlass)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (rank == 1) StWhite else StWhite.copy(alpha = 0.55f))
            )
        }
    }
}

@Composable
private fun HallPage(label: String, title: String, items: List<HallItem>, isLand: Boolean) {
    val topValue = items.maxOfOrNull { it.value } ?: 0.0
    if (isLand) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    PageLabel(label)
                    PageTitle(title)
                }
            }
            val half = (items.size + 1) / 2
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    items.take(half).forEachIndexed { i, entry -> HallRow(i + 1, entry, topValue) }
                }
                Column(modifier = Modifier.weight(1f)) {
                    items.drop(half).forEachIndexed { i, entry -> HallRow(half + i + 1, entry, topValue) }
                }
            }
        }
    } else {
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        ) {
            PageLabel(label)
            PageTitle(title)
            items.forEachIndexed { i, entry -> HallRow(i + 1, entry, topValue) }
        }
    }
}
