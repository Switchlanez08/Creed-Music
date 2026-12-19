package com.creed.music

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.res.Configuration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creed.music.ui.theme.AppTheme
import com.creed.music.ui.theme.LocalAppColors
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun ArtistDetailScreen(
    artistId: UUID? = null,
    artistName: String = "Kendrick Lamar",
    bannerColor: Color = Color.Unspecified,
    downloadedOnly: Boolean = false,
    onBackClick: () -> Unit = {},
    onAlbumClick: (JellyfinAlbum) -> Unit = {},
    onPlaylistClick: (JellyfinPlaylist) -> Unit = {},
    onArtistClick: (JellyfinArtist) -> Unit = {},
    onMoreClick: () -> Unit = {}
) {
    var detail by remember { mutableStateOf<JellyfinArtistDetail?>(null) }
    val colors = rememberDetailAdaptiveColors(detail?.heroImageUrl)
    val bannerColor = if (bannerColor == Color.Unspecified) colors.surfaceCard else bannerColor
    SideEffect {
        ActiveScreenTheme.activeTopUrl = detail?.heroImageUrl
    }
    DisposableEffect(Unit) {
        onDispose {
            if (ActiveScreenTheme.activeTopUrl == detail?.heroImageUrl) {
                ActiveScreenTheme.activeTopUrl = null
            }
        }
    }
    var isLoading by remember { mutableStateOf(true) }
    var showBio by remember { mutableStateOf(false) }
    var showAllTopSongs by remember { mutableStateOf(false) }
    var activeGridSection by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = showBio || showAllTopSongs || activeGridSection != null) {
        when {
            activeGridSection != null -> activeGridSection = null
            showAllTopSongs -> showAllTopSongs = false
            showBio -> showBio = false
        }
    }

    var isFavorite by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val toggleFavorite: () -> Unit = {
        val targetId = detail?.id ?: artistId
        if (targetId != null) {
            val newState = !isFavorite
            isFavorite = newState
            detail = detail?.copy(isFavorite = newState)
            coroutineScope.launch {
                val success = JellyfinManager.setFavorite(targetId, newState)
                if (success) {
                    detail?.let { updated ->
                        LocalSnapshotCache.write("artist_detail_v4_${updated.id}", updated)
                        LocalSnapshotCache.write("artist_detail_v4_${updated.name.lowercase().trim()}", updated)
                    }
                } else {
                    isFavorite = !newState
                    detail = detail?.copy(isFavorite = !newState)
                    Toast.makeText(
                        context,
                        "Could not update favourite on server",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val pageBg = colors.background

    LaunchedEffect(artistId, artistName, LibrarySyncManager.syncVersion) {
        // 0. Check local Room DB first (albums & top songs appear in 0ms; hold hero URL until coreDetail resolves Backdrop vs Primary so animated covers don't restart)
        val localInstant = JellyfinManager.getInstantLocalArtistDetail(artistId, artistName)
        if (localInstant != null) {
            detail = localInstant.copy(heroImageUrl = null)
            isFavorite = localInstant.isFavorite
            isLoading = false
        } else {
            isLoading = true
        }

        // 1. Fast Core: Hero, Bio, Favorite state, Top Songs & Albums
        val coreDetail = JellyfinManager.getArtistCoreDetails(artistId, artistName)
        if (coreDetail != null) {
            detail = coreDetail.copy(
                appearsOnAlbums = detail?.appearsOnAlbums ?: emptyList(),
                musicVideos = detail?.musicVideos ?: emptyList(),
                artistPlaylists = detail?.artistPlaylists ?: emptyList(),
                similarArtists = detail?.similarArtists ?: emptyList()
            )
            isFavorite = coreDetail.isFavorite
            isLoading = false
        } else if (localInstant != null && detail?.heroImageUrl == null) {
            // Offline fallback: use cached local image if network is unreachable
            detail = detail?.copy(heroImageUrl = localInstant.heroImageUrl)
        }

        // 2. Background Extras: Appears On, Music Videos, Playlists & Similar Artists
        val activeDetail = detail
        if (activeDetail != null) {
            // Read cached extras immediately if available
            val cachedExtras = JellyfinManager.getArtistExtras(
                resolvedId = activeDetail.id,
                resolvedName = activeDetail.name,
                primaryAlbumIds = activeDetail.albums.map { it.id }.toSet(),
                genres = activeDetail.genres,
                forceNetwork = false
            )
            detail = detail?.copy(
                appearsOnAlbums = cachedExtras.appearsOnAlbums,
                musicVideos = cachedExtras.musicVideos,
                artistPlaylists = cachedExtras.artistPlaylists,
                similarArtists = cachedExtras.similarArtists.shuffled()
            )
            // Refresh extras from network in background
            val freshExtras = JellyfinManager.getArtistExtras(
                resolvedId = activeDetail.id,
                resolvedName = activeDetail.name,
                primaryAlbumIds = activeDetail.albums.map { it.id }.toSet(),
                genres = activeDetail.genres,
                forceNetwork = true
            )
            detail = detail?.copy(
                appearsOnAlbums = freshExtras.appearsOnAlbums,
                musicVideos = freshExtras.musicVideos,
                artistPlaylists = freshExtras.artistPlaylists,
                similarArtists = freshExtras.similarArtists
            )
        }
        isLoading = false

    }
    val displayName = detail?.name ?: artistName
    val heroImageUrl = detail?.heroImageUrl
    val logoImageUrl = detail?.logoImageUrl
    val rawTopSongs = detail?.topSongs ?: emptyList()
    val topSongs = remember(rawTopSongs, downloadedOnly, DownloadManager.trackStates.size) {
        if (downloadedOnly) rawTopSongs.filter { DownloadManager.isDownloaded(it.id) } else rawTopSongs
    }
    val essentialTick = JellyfinManager.essentialVersion
    val rawArtistAlbums = detail?.albums ?: emptyList()
    val artistAlbums = remember(rawArtistAlbums, topSongs, downloadedOnly, essentialTick) {
        val filtered = if (downloadedOnly) {
            val downloadedAlbumNames = topSongs.map { it.albumTitle.trim().lowercase() }.toSet()
            rawArtistAlbums.filter { it.title.trim().lowercase() in downloadedAlbumNames }
        } else {
            rawArtistAlbums
        }
        filtered.map { alb ->
            alb.copy(isEssential = JellyfinManager.isAlbumEssentialOverride(alb.id, alb.isEssential))
        }
    }
    val favouriteAlbums = artistAlbums.filter { it.isEssential }
    val studioAlbums = artistAlbums.filter { it.releaseCategory == ReleaseCategory.ALBUM }
    val mixtapes = artistAlbums.filter { it.releaseCategory == ReleaseCategory.MIXTAPE }
    val singlesAndEps = artistAlbums.filter { it.releaseCategory == ReleaseCategory.SINGLE_EP }
    val compilationsAndSoundtracks =
        artistAlbums.filter { it.releaseCategory == ReleaseCategory.COMPILATION_SOUNDTRACK }

    val latestRelease = remember(artistAlbums) {
        artistAlbums.firstOrNull()
    }

    val rawMusicVideos = detail?.musicVideos ?: emptyList()
    val musicVideos = remember(rawMusicVideos, downloadedOnly, DownloadManager.trackStates.size) {
        if (downloadedOnly) rawMusicVideos.filter { DownloadManager.isDownloaded(it.id) } else rawMusicVideos
    }

    val artistPlaylists = detail?.artistPlaylists ?: emptyList()
    val appearsOnAlbums = detail?.appearsOnAlbums ?: emptyList()
    val similarArtists = detail?.similarArtists ?: emptyList()

    val playableTopSongs = topSongs.map { song ->
        PlayingTrack(
            id = song.id,
            title = song.title,
            artist = song.artist,
            albumTitle = song.albumTitle,
            imageUrl = song.imageUrl,
            isLossless = song.isLossless,
            losslessLabel = song.losslessLabel,
            isExplicit = song.isExplicit
        )
    }

    val isMainLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    CompositionLocalProvider(
        LocalAppColors provides colors
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBg)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 170.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. Hero Banner + Gradient Fade + Artist Name (Side-by-side faded Cover & Logo/Controls in Landscape)
                item {
                    if (isMainLandscape && !showBio) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(350.dp)
                                .background(pageBg)
                        ) {
                            // Left Side: Unclipped Artist Hero with soft right & bottom fade into pageBg
                            Box(
                                modifier = Modifier
                                    .weight(0.48f)
                                    .fillMaxHeight()
                                    .background(bannerColor)
                            ) {
                                if (heroImageUrl != null) {
                                    SingleAnimatedCover(
                                        ownerId = "artist_detail_${artistId ?: artistName}",
                                        imageUrl = heroImageUrl,
                                        contentDescription = displayName,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                // Soft horizontal fade on the right edge into pageBg
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                0.00f to Color.Transparent,
                                                0.62f to Color.Transparent,
                                                0.84f to pageBg.copy(alpha = 0.55f),
                                                0.95f to pageBg.copy(alpha = 0.90f),
                                                1.00f to pageBg
                                            )
                                        )
                                )
                                // Soft vertical fade on the bottom edge into pageBg
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.00f to Color.Transparent,
                                                0.65f to Color.Transparent,
                                                0.85f to pageBg.copy(alpha = 0.55f),
                                                0.96f to pageBg.copy(alpha = 0.92f),
                                                1.00f to pageBg
                                            )
                                        )
                                )
                            }

                            // Right Side: Logo/Name + Info / Play / Favourite Buttons
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(0.52f)
                                    .statusBarsPadding()
                                    .padding(end = 28.dp)
                            ) {
                                if (AppSettingsManager.artistLogosEnabled && logoImageUrl != null) {
                                    StaticOriginalImage(
                                        imageUrl = logoImageUrl,
                                        contentDescription = displayName,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth(0.75f)
                                            .height(76.dp)
                                            .padding(bottom = 12.dp)
                                    )
                                } else {
                                    Text(
                                        text = displayName,
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight(900),
                                        color = colors.ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(bottom = 12.dp)
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { showBio = true },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        PackableIcon(
                                            iconKey = "action_info",
                                            contentDescription = "Artist Info",
                                            tint = colors.ink,
                                            fallbackVector = Icons.Outlined.Info,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (playableTopSongs.isNotEmpty()) {
                                                PlayerManager.playTracks(playableTopSongs, 0)
                                            }
                                        },
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Play Artist",
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = toggleFavorite,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        PackableIcon(
                                            iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                                            contentDescription = if (isFavorite) "Unfavourite Artist" else "Favourite Artist",
                                            tint = colors.ink,
                                            fallbackVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (isMainLandscape && showBio) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(350.dp)
                                .background(pageBg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(0.5f)
                                    .fillMaxHeight()
                                    .background(bannerColor)
                            ) {
                                if (heroImageUrl != null) {
                                    SingleAnimatedCover(
                                        ownerId = "artist_detail_${artistId ?: artistName}",
                                        imageUrl = heroImageUrl,
                                        contentDescription = displayName,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                0.00f to Color.Transparent,
                                                0.60f to Color.Transparent,
                                                0.82f to pageBg.copy(alpha = 0.55f),
                                                0.94f to pageBg.copy(alpha = 0.90f),
                                                1.00f to pageBg
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.00f to Color.Transparent,
                                                0.62f to Color.Transparent,
                                                0.84f to pageBg.copy(alpha = 0.55f),
                                                0.95f to pageBg.copy(alpha = 0.92f),
                                                1.00f to pageBg
                                            )
                                        )
                                )
                            }
                            Column(
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(0.5f)
                                    .fillMaxHeight()
                                    .statusBarsPadding()
                                    .padding(start = 16.dp, end = 28.dp)
                            ) {
                                Text(
                                    text = displayName,
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(bottom = 14.dp)
                                )
                                val origin = detail?.originLocation
                                val born = detail?.birthDateText
                                if (!origin.isNullOrEmpty() || !born.isNullOrEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp)
                                    ) {
                                        if (!origin.isNullOrEmpty()) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text("From", fontSize = 13.sp, color = colors.softInk)
                                                Text(
                                                    origin,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.ink
                                                )
                                            }
                                        }
                                        if (!born.isNullOrEmpty()) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Born", fontSize = 13.sp, color = colors.softInk)
                                                Text(
                                                    born,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.ink
                                                )
                                            }
                                        }
                                    }
                                }
                                val genres = detail?.genres ?: emptyList()
                                if (genres.isNotEmpty()) {
                                    Text(
                                        "Genre",
                                        fontSize = 13.sp,
                                        color = colors.softInk,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        genres.take(3).forEach { genre ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.surfaceCard)
                                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    genre,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.ink
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(415.dp)
                                .background(bannerColor)
                        ) {
                            if (heroImageUrl != null) {
                                SingleAnimatedCover(
                                    ownerId = "artist_detail_${artistId ?: artistName}",
                                    imageUrl = heroImageUrl,
                                    contentDescription = displayName,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.00f to Color.Transparent,
                                            0.42f to Color.Transparent,
                                            0.56f to pageBg.copy(alpha = 0.14f),
                                            0.68f to pageBg.copy(alpha = 0.38f),
                                            0.79f to pageBg.copy(alpha = 0.68f),
                                            0.89f to pageBg.copy(alpha = 0.90f),
                                            0.96f to pageBg.copy(alpha = 0.98f),
                                            1.00f to pageBg
                                        )
                                    )
                            )
                            if (AppSettingsManager.artistLogosEnabled && logoImageUrl != null && !showBio) {
                                StaticOriginalImage(
                                    imageUrl = logoImageUrl,
                                    contentDescription = displayName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth(0.75f)
                                        .height(84.dp)
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            } else {
                                Text(
                                    text = displayName,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink,
                                    modifier = Modifier
                                        .align(if (showBio) Alignment.BottomStart else Alignment.BottomCenter)
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
                if (isLoading) {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp)
                        ) {
                            CircularProgressIndicator(color = colors.ink)
                        }
                    }
                } else if (showBio) {
// 2A. ARTIST BIO VIEW
                    item {
                        Column(
                            modifier = Modifier.padding(
                                horizontal = if (isMainLandscape) 24.dp else 16.dp,
                                vertical = 8.dp
                            )
                        ) {
                            if (!isMainLandscape) {
                                val origin = detail?.originLocation
                                val born = detail?.birthDateText
                                if (!origin.isNullOrEmpty() || !born.isNullOrEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 14.dp)
                                    ) {
                                        if (!origin.isNullOrEmpty()) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("From", fontSize = 13.sp, color = colors.softInk)
                                                Text(
                                                    origin,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.ink
                                                )
                                            }
                                        }
                                        if (!born.isNullOrEmpty()) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Born", fontSize = 13.sp, color = colors.softInk)
                                                Text(
                                                    born,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.ink
                                                )
                                            }
                                        }
                                    }
                                }
                                val genres = detail?.genres ?: emptyList()
                                if (genres.isNotEmpty()) {
                                    Text(
                                        "Genre",
                                        fontSize = 13.sp,
                                        color = colors.softInk,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        genres.take(3).forEach { genre ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(colors.surfaceCard)
                                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    genre,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.ink
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            val bioText = detail?.bio ?: ""
                            if (bioText.isNotEmpty()) {
                                Text(
                                    "About",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ink,
                                    modifier = Modifier.padding(
                                        top = if (isMainLandscape) 8.dp else 24.dp,
                                        bottom = 8.dp
                                    )
                                )
                                Text(
                                    text = bioText,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp,
                                    color = colors.softInk
                                )
                            }
                        }
                    }
                } else {
// 2B. MAIN ARTIST VIEW
                    if (!isMainLandscape) {
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(
                                    28.dp,
                                    Alignment.CenterHorizontally
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp)
                            ) {
                                IconButton(
                                    onClick = { showBio = true },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    PackableIcon(
                                        iconKey = "action_info",
                                        contentDescription = "Artist Info",
                                        tint = colors.ink,
                                        fallbackVector = Icons.Outlined.Info,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (playableTopSongs.isNotEmpty()) {
                                            PlayerManager.playTracks(playableTopSongs, 0)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Play Artist",
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                                IconButton(
                                    onClick = toggleFavorite,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    PackableIcon(
                                        iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                                        contentDescription = if (isFavorite) "Unfavourite Artist" else "Favourite Artist",
                                        tint = colors.ink,
                                        fallbackVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
// Latest Release card
                    if (latestRelease != null) {
                        item {
                            ArtistLatestReleaseCard(
                                album = latestRelease,
                                onClick = {
                                    onAlbumClick(
                                        JellyfinAlbum(
                                            id = latestRelease.id,
                                            title = latestRelease.title,
                                            artist = displayName,
                                            imageUrl = latestRelease.imageUrl
                                        )
                                    )
                                },
                                onAddClick = {
                                    AlbumMenuManager.open(latestRelease.copy(artist = displayName))
                                }
                            )
                        }
                    }
// Top Songs (Limited to 5 tracks)
                    if (topSongs.isNotEmpty()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showAllTopSongs = true }
                                    .padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 8.dp)
                            ) {
                                Text(
                                    "Top Songs",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink
                                )
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "See all Top Songs",
                                    tint = colors.softInk
                                )
                            }
                            topSongs.take(5).forEachIndexed { index, song ->
                                SwipeableSongRow(track = playableTopSongs[index]) {
                                    ArtistTopSongRow(
                                        trackId = song.id,
                                        title = song.title,
                                        albumAndYear = song.albumAndYear,
                                        imageUrl = song.imageUrl,
                                        coverColor = colors.surfaceCard,
                                        isExplicit = song.isExplicit,
                                        onClick = {
                                            PlayerManager.playTracks(playableTopSongs, index)
                                        },
                                        onLongClick = {
                                            SongMenuManager.open(playableTopSongs[index])
                                        }
                                    )
                                }
                            }
                        }
                    }
// Essential Albums
                    if (favouriteAlbums.isNotEmpty()) {
                        item {
                            Text(
                                text = "Essential Albums",
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(
                                    start = 16.dp,
                                    top = 24.dp,
                                    bottom = 10.dp
                                )
                            )
                            favouriteAlbums.forEachIndexed { index, album ->
                                FavouriteAlbumRow(
                                    album = album,
                                    showDivider = index < favouriteAlbums.lastIndex,
                                    onClick = {
                                        onAlbumClick(
                                            JellyfinAlbum(
                                                id = album.id,
                                                title = album.title,
                                                artist = displayName,
                                                imageUrl = album.imageUrl
                                            )
                                        )
                                    },
                                    onLongClick = {
                                        AlbumMenuManager.open(album.copy(artist = displayName))
                                    }
                                )
                            }
                        }
                    }
// Release Categories
                    if (studioAlbums.isNotEmpty()) {
                        item {
                            ArtistReleaseSection(
                                sectionTitle = "Albums",
                                releases = studioAlbums,
                                artistName = displayName,
                                onHeaderClick = { activeGridSection = "Albums" },
                                onAlbumClick = onAlbumClick
                            )
                        }
                    }
                    if (mixtapes.isNotEmpty()) {
                        item {
                            ArtistReleaseSection(
                                sectionTitle = "Mixtapes",
                                releases = mixtapes,
                                artistName = displayName,
                                onHeaderClick = { activeGridSection = "Mixtapes" },
                                onAlbumClick = onAlbumClick
                            )
                        }
                    }
                    if (singlesAndEps.isNotEmpty()) {
                        item {
                            ArtistReleaseSection(
                                sectionTitle = "Singles & EPs",
                                releases = singlesAndEps,
                                artistName = displayName,
                                onHeaderClick = { activeGridSection = "Singles & EPs" },
                                onAlbumClick = onAlbumClick
                            )
                        }
                    }
                    if (compilationsAndSoundtracks.isNotEmpty()) {
                        item {
                            ArtistReleaseSection(
                                sectionTitle = "Compilations & Soundtracks",
                                releases = compilationsAndSoundtracks,
                                artistName = displayName,
                                onHeaderClick = {
                                    activeGridSection = "Compilations & Soundtracks"
                                },
                                onAlbumClick = onAlbumClick
                            )
                        }
                    }
// 1. Music Videos
                    if (musicVideos.isNotEmpty()) {
                        item {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { activeGridSection = "Music Videos" }
                                        .padding(
                                            start = 16.dp,
                                            end = 8.dp,
                                            top = 24.dp,
                                            bottom = 12.dp
                                        )
                                ) {
                                    Text(
                                        text = "Music Videos",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight(900),
                                        color = colors.ink
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "See all Music Videos",
                                        tint = colors.softInk
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(
                                        musicVideos.size,
                                        key = { "video_${musicVideos[it].id}" }) { index ->
                                        val video = musicVideos[index]
                                        ArtistMusicVideoCard(
                                            video = video,
                                            onClick = {
                                                val videoTracks = musicVideos.map { v ->
                                                    PlayingTrack(
                                                        id = v.id,
                                                        title = v.title,
                                                        artist = formatArtistString(v.artist.ifEmpty { displayName }),
                                                        albumTitle = "Music Video",
                                                        imageUrl = v.imageUrl,
                                                        isExplicit = v.isExplicit,
                                                        isVideo = true
                                                    )
                                                }
                                                PlayerManager.playTracks(videoTracks, index)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
// 2. Artist Playlists
                    if (artistPlaylists.isNotEmpty()) {
                        item {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { activeGridSection = "Artist Playlists" }
                                        .padding(
                                            start = 16.dp,
                                            end = 8.dp,
                                            top = 24.dp,
                                            bottom = 12.dp
                                        )
                                ) {
                                    Text(
                                        text = "Artist Playlists",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight(900),
                                        color = colors.ink
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "See all Artist Playlists",
                                        tint = colors.softInk
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(artistPlaylists, key = { "playlist_${it.id}" }) { pl ->
                                        ArtistPlaylistCard(
                                            playlist = pl,
                                            onClick = { onPlaylistClick(pl) }
                                        )
                                    }
                                }
                            }
                        }
                    }
// 3. Appears On
                    if (appearsOnAlbums.isNotEmpty()) {
                        item {
                            ArtistReleaseSection(
                                sectionTitle = "Appears On",
                                releases = appearsOnAlbums,
                                artistName = displayName,
                                useReleaseArtist = true,
                                onHeaderClick = { activeGridSection = "Appears On" },
                                onAlbumClick = onAlbumClick
                            )
                        }
                    }
// 4. Similar Artists
                    if (similarArtists.isNotEmpty()) {
                        item {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { activeGridSection = "Similar Artists" }
                                        .padding(
                                            start = 16.dp,
                                            end = 8.dp,
                                            top = 24.dp,
                                            bottom = 12.dp
                                        )
                                ) {
                                    Text(
                                        text = "Similar Artists",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight(900),
                                        color = colors.ink
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "See all Similar Artists",
                                        tint = colors.softInk
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(
                                        similarArtists,
                                        key = { "similar_${it.id}" }) { simArtist ->
                                        SimilarArtistCard(
                                            artist = simArtist,
                                            onClick = { onArtistClick(simArtist) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
// Pinned top bar: circular back button
            if (!AppSettingsManager.hideBackAndEditButtons) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (showBio) showBio = false else onBackClick()
                        },
                        modifier = Modifier
                            .size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.ink,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(10.dp))
                }
            }
        }
// Full-Screen Top Songs Sub-Page
        if (showAllTopSongs) {
            val hideSubBack = AppSettingsManager.hideBackAndEditButtons
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .statusBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = if (hideSubBack) 14.dp else 10.dp)
                ) {
                    if (!hideSubBack) {
                        IconButton(
                            onClick = { showAllTopSongs = false },
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.ink,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "Top Songs",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 170.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(topSongs.size, key = { "all_top_${topSongs[it].id}" }) { index ->
                        val song = topSongs[index]
                        SwipeableSongRow(track = playableTopSongs[index]) {
                            ArtistTopSongRow(
                                trackId = song.id,
                                title = song.title,
                                albumAndYear = song.albumAndYear,
                                imageUrl = song.imageUrl,
                                coverColor = colors.surfaceCard,
                                isExplicit = song.isExplicit,
                                onClick = {
                                    PlayerManager.playTracks(playableTopSongs, index)
                                },
                                onLongClick = {
                                    SongMenuManager.open(playableTopSongs[index])
                                }
                            )
                        }
                    }
                }
            }
        }
// Full-Screen 2-Column Grid Sub-Page
        if (activeGridSection != null) {
            val section = activeGridSection!!
            val hideGridBack = AppSettingsManager.hideBackAndEditButtons
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .statusBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = if (hideGridBack) 14.dp else 10.dp)
                ) {
                    if (!hideGridBack) {
                        IconButton(
                            onClick = { activeGridSection = null },
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.ink,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = section,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                val squareColumns = if (isLandscape) 4 else 2
                val videoColumns = if (isLandscape) 3 else 2
                val gridHPad = if (isLandscape) 24.dp else 16.dp

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 170.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (section) {
                        "Similar Artists" -> {
                            items(similarArtists.chunked(squareColumns)) { rowArtists ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = if (isLandscape) 28.dp else 20.dp, vertical = 10.dp)
                                ) {
                                    rowArtists.forEach { simArtist ->
                                        val haptic = LocalHapticFeedback.current
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .weight(1f)
                                                .combinedClickable(
                                                    onClick = { onArtistClick(simArtist) },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(
                                                            HapticFeedbackType.LongPress
                                                        )
                                                        ArtistMenuManager.open(simArtist)
                                                    }
                                                )
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .clip(CircleShape)
                                                    .background(colors.surfaceCard)
                                            ) {
                                                if (simArtist.imageUrl != null) {
                                                    StaticOriginalImage(
                                                        imageUrl = simArtist.imageUrl,
                                                        contentDescription = simArtist.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                            Text(
                                                text = simArtist.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                        }
                                    }
                                    repeat(squareColumns - rowArtists.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        "Music Videos" -> {
                            items(musicVideos.chunked(videoColumns)) { rowVideos ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = gridHPad, vertical = 8.dp)
                                ) {
                                    rowVideos.forEach { video ->
                                        val haptic = LocalHapticFeedback.current
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .combinedClickable(
                                                    onClick = {
                                                        val videoTracks = musicVideos.map { v ->
                                                            PlayingTrack(
                                                                id = v.id,
                                                                title = v.title,
                                                                artist = formatArtistString(v.artist.ifEmpty { displayName }),
                                                                albumTitle = "Music Video",
                                                                imageUrl = v.imageUrl,
                                                                isExplicit = v.isExplicit,
                                                                isVideo = true
                                                            )
                                                        }
                                                        val startIndex =
                                                            musicVideos.indexOfFirst { it.id == video.id }
                                                                .coerceAtLeast(0)
                                                        PlayerManager.playTracks(
                                                            videoTracks,
                                                            startIndex
                                                        )
                                                    },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(
                                                            HapticFeedbackType.LongPress
                                                        )
                                                        MusicVideoMenuManager.open(video)
                                                    }
                                                )
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(16f / 9f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.surfaceCard)
                                            ) {
                                                if (video.imageUrl != null) {
                                                    StaticOriginalImage(
                                                        imageUrl = video.imageUrl,
                                                        contentDescription = video.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(top = 6.dp)
                                            ) {
                                                Text(
                                                    text = video.title,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = colors.ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (video.isExplicit) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .padding(start = 5.dp)
                                                            .size(14.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(colors.ink)
                                                    ) {
                                                        Text(
                                                            "E",
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = colors.background
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = video.artist.ifEmpty { video.year },
                                                fontSize = 13.sp,
                                                color = colors.softInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    repeat(videoColumns - rowVideos.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        "Artist Playlists" -> {
                            items(artistPlaylists.chunked(squareColumns)) { rowPlaylists ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = gridHPad, vertical = 8.dp)
                                ) {
                                    rowPlaylists.forEach { pl ->
                                        val haptic = LocalHapticFeedback.current
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .combinedClickable(
                                                    onClick = { onPlaylistClick(pl) },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(
                                                            HapticFeedbackType.LongPress
                                                        )
                                                        PlaylistMenuManager.open(pl)
                                                    }
                                                )
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.surfaceCard)
                                            ) {
                                                if (pl.imageUrl != null) {
                                                    StaticOriginalImage(
                                                        imageUrl = pl.imageUrl,
                                                        contentDescription = pl.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                            Text(
                                                text = pl.title,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 6.dp)
                                            )
                                            Text(
                                                text = "${pl.songCount} ${if (pl.songCount == 1) "song" else "songs"}",
                                                fontSize = 13.sp,
                                                color = colors.softInk
                                            )
                                        }
                                    }
                                    repeat(squareColumns - rowPlaylists.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        else -> {
                            val releaseList = when (section) {
                                "Albums" -> studioAlbums
                                "Mixtapes" -> mixtapes
                                "Singles & EPs" -> singlesAndEps
                                "Compilations & Soundtracks" -> compilationsAndSoundtracks
                                "Appears On" -> appearsOnAlbums
                                else -> emptyList()
                            }
                            val useReleaseArtist = section == "Appears On"
                            items(releaseList.chunked(squareColumns)) { rowAlbums ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = gridHPad, vertical = 8.dp)
                                ) {
                                    rowAlbums.forEach { album ->
                                        val resolvedArtist =
                                            if (useReleaseArtist) album.artist else displayName
                                        val haptic = LocalHapticFeedback.current
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .combinedClickable(
                                                    onClick = {
                                                        onAlbumClick(
                                                            JellyfinAlbum(
                                                                id = album.id,
                                                                title = album.title,
                                                                artist = resolvedArtist,
                                                                imageUrl = album.imageUrl
                                                            )
                                                        )
                                                    },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(
                                                            HapticFeedbackType.LongPress
                                                        )
                                                        AlbumMenuManager.open(album.copy(artist = resolvedArtist))
                                                    }
                                                )
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.surfaceCard)
                                            ) {
                                                if (album.imageUrl != null) {
                                                    StaticOriginalImage(
                                                        imageUrl = album.imageUrl,
                                                        contentDescription = album.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(top = 6.dp)
                                            ) {
                                                Text(
                                                    text = album.title,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = colors.ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (album.isExplicit) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .padding(start = 5.dp)
                                                            .size(14.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(colors.ink)
                                                    ) {
                                                        Text(
                                                            "E",
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = colors.background
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = album.artist,
                                                fontSize = 13.sp,
                                                color = colors.softInk,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    repeat(squareColumns - rowAlbums.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun FavouriteAlbumRow(
    album: JellyfinAlbum,
    showDivider: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(106.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceCard)
            ) {
                if (album.imageUrl != null) {
                    StaticOriginalImage(
                        imageUrl = album.imageUrl,
                        contentDescription = album.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = album.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 20.sp,
                        color = colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (album.isExplicit) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .size(15.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.ink)
                        ) {
                            Text(
                                text = "E",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.background
                            )
                        }
                    }
                }
                val subtitle = album.overview.ifEmpty { album.artist }
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        color = colors.softInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.softInk,
                modifier = Modifier.size(22.dp)
            )
        }
        if (showDivider) {
            HorizontalDivider(
                color = colors.divider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(start = 136.dp, end = 16.dp)
            )
        }
    }
}
@Composable
fun ArtistTopSongRow(
    trackId: UUID? = null,
    title: String,
    albumAndYear: String,
    imageUrl: String? = null,
    coverColor: Color = Color.Unspecified,
    isExplicit: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val coverColor = if (coverColor == Color.Unspecified) colors.surfaceCard else coverColor
    val haptic = LocalHapticFeedback.current
    val isUnavailableOffline = trackId != null && !PlayerManager.isTrackAvailableForPlayback(trackId)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(alpha = if (isUnavailableOffline) 0.38f else 1f)
            .combinedClickable(
                enabled = !isUnavailableOffline,
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(6.dp))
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
                    .padding(start = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isExplicit) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .size(15.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.ink)
                        ) {
                            Text("E", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.background)
                        }
                    }
                }
                Text(
                    text = albumAndYear,
                    fontSize = 13.sp,
                    color = colors.softInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onLongClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "More",
                    tint = colors.softInk,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        HorizontalDivider(
            color = colors.divider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(start = 76.dp)
        )
    }
}
@Composable
fun ArtistReleaseCard(
    title: String,
    year: String,
    imageUrl: String? = null,
    coverColor: Color = Color.Unspecified,
    isExplicit: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    val colors = AppTheme.colors
    val coverColor = if (coverColor == Color.Unspecified) colors.surfaceCard else coverColor
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(160.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
    ) {
        Box(
            modifier = Modifier
                .size(160.dp)
                .clip(RoundedCornerShape(10.dp))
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isExplicit) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 5.dp)
                        .size(14.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.ink)
                ) {
                    Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
                }
            }
        }
        Text(
            text = year,
            fontSize = 13.sp,
            color = colors.softInk
        )
    }
}
@Composable
fun ArtistReleaseSection(
    sectionTitle: String,
    releases: List<JellyfinAlbum>,
    artistName: String,
    useReleaseArtist: Boolean = false,
    onHeaderClick: () -> Unit = {},
    onAlbumClick: (JellyfinAlbum) -> Unit
) {
    val colors = AppTheme.colors
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onHeaderClick() }
                .padding(start = 16.dp, end = 8.dp, top = 24.dp, bottom = 12.dp)
        ) {
            Text(
                text = sectionTitle,
                fontSize = 20.sp,
                fontWeight = FontWeight(900),
                color = colors.ink
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "See all $sectionTitle",
                tint = colors.softInk
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(releases, key = { "${sectionTitle}_${it.id}" }) { album ->
                val resolvedArtist = if (useReleaseArtist) album.artist else artistName
                ArtistReleaseCard(
                    title = album.title,
                    year = album.artist,
                    imageUrl = album.imageUrl,
                    coverColor = colors.surfaceCard,
                    isExplicit = album.isExplicit,
                    onClick = {
                        onAlbumClick(
                            JellyfinAlbum(
                                id = album.id,
                                title = album.title,
                                artist = resolvedArtist,
                                imageUrl = album.imageUrl
                            )
                        )
                    },
                    onLongClick = {
                        AlbumMenuManager.open(album.copy(artist = resolvedArtist))
                    }
                )
            }
        }
    }
}
@Composable
fun ArtistMusicVideoCard(
    video: JellyfinMusicVideo,
    onClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(275.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    MusicVideoMenuManager.open(video)
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceCard)
        ) {
            if (video.imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = video.imageUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Text(
                text = video.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (video.isExplicit) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 5.dp)
                        .size(14.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.ink)
                ) {
                    Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
                }
            }
        }
        if (video.year.isNotEmpty()) {
            Text(
                text = video.year,
                fontSize = 13.sp,
                color = colors.softInk
            )
        }
    }
}
@Composable
fun ArtistPlaylistCard(
    playlist: JellyfinPlaylist,
    onClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(160.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    PlaylistMenuManager.open(playlist)
                }
            )
    ) {
        Box(
            modifier = Modifier
                .size(160.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceCard)
        ) {
            if (playlist.imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = playlist.imageUrl,
                    contentDescription = playlist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = playlist.title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
        Text(
            text = "${playlist.songCount} ${if (playlist.songCount == 1) "song" else "songs"}",
            fontSize = 13.sp,
            color = colors.softInk
        )
    }
}
@Composable
fun SimilarArtistCard(
    artist: JellyfinArtist,
    onClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(120.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    ArtistMenuManager.open(artist)
                }
            )
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(colors.surfaceCard)
        ) {
            if (artist.imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = artist.imageUrl,
                    contentDescription = artist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = artist.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}
@Composable
fun ArtistLatestReleaseCard(
    album: JellyfinAlbum,
    onClick: () -> Unit = {},
    onAddClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val kind = when (album.releaseCategory) {
        ReleaseCategory.SINGLE_EP -> "Single / EP"
        ReleaseCategory.MIXTAPE -> "Mixtape"
        ReleaseCategory.COMPILATION_SOUNDTRACK -> "Compilation"
        else -> "Album"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceCard)
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.pillFill)
        ) {
            if (album.imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = album.imageUrl,
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = "LATEST RELEASE",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.softInk
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = album.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (album.isExplicit) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(start = 5.dp)
                            .size(14.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.ink)
                    ) {
                        Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
                    }
                }
            }
            Text(
                text = kind,
                fontSize = 13.sp,
                color = colors.softInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onAddClick,
            modifier = Modifier
                .size(34.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Add",
                tint = colors.ink,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
