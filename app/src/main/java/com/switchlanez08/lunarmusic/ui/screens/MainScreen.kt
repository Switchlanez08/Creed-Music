package com.switchlanez08.lunarmusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import android.content.res.Configuration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.AlbumDetailScreen
import com.switchlanez08.lunarmusic.ArtistDetailScreen
import com.switchlanez08.lunarmusic.GenreDetailScreen
import com.switchlanez08.lunarmusic.PlaylistDetailScreen
import com.switchlanez08.lunarmusic.ui.screens.nowplaying.NowPlayingScreen
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import org.jellyfin.sdk.model.UUID
import kotlin.time.Duration.Companion.milliseconds

sealed class DetailDestination {
    data class Album(val album: SelectedAlbum, val downloadedOnly: Boolean = false) : DetailDestination()
    data class Artist(val artist: SelectedArtist, val downloadedOnly: Boolean = false) : DetailDestination()
    data class Playlist(
        val playlist: com.switchlanez08.lunarmusic.JellyfinPlaylist,
        val downloadedOnly: Boolean = false,
        val replayTab: com.switchlanez08.lunarmusic.wrapped.model.WrappedTab? = null,
        val replayYear: Int = java.time.LocalDate.now().year,
        val replayMonth: Int = java.time.LocalDate.now().monthValue
    ) : DetailDestination()
    data class Genre(val genreName: String) : DetailDestination()
    data class Settings(val startOnAudioQuality: Boolean = false) : DetailDestination()
    data object Account : DetailDestination()
    data object WrappedHub : DetailDestination()
    data class WrappedStories(
        val tab: com.switchlanez08.lunarmusic.wrapped.model.WrappedTab = com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR,
        val year: Int = java.time.LocalDate.now().year
    ) : DetailDestination()
    data class WrappedMini(
        val year: Int = java.time.LocalDate.now().year,
        val month: Int = java.time.LocalDate.now().monthValue
    ) : DetailDestination()
    data class WrappedArtistStats(
        val artistName: String,
        val artistId: org.jellyfin.sdk.model.UUID?,
        val year: Int,
        val month: Int?
    ) : DetailDestination()
    data class WrappedAlbumStats(
        val albumName: String,
        val albumArtist: String,
        val albumId: org.jellyfin.sdk.model.UUID?,
        val year: Int,
        val month: Int?
    ) : DetailDestination()
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val colors = AppTheme.colors

    LaunchedEffect(Unit) {
        com.switchlanez08.lunarmusic.AppSettingsManager.init(context)
        com.switchlanez08.lunarmusic.CustomIconPackManager.init(context)
        com.switchlanez08.lunarmusic.PlayerManager.init(context)
        com.switchlanez08.lunarmusic.DownloadManager.init(context)
        com.switchlanez08.lunarmusic.LibrarySyncManager.init(context)

        val prefs = context.getSharedPreferences("lunar_sync_prefs", android.content.Context.MODE_PRIVATE)
        val hasCompletedInitialSync = prefs.getBoolean("initial_full_sync_done", false)
        val isLocalDbEmpty = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.switchlanez08.lunarmusic.LibrarySyncManager.isReady() && com.switchlanez08.lunarmusic.LibrarySyncManager.dao().getAllAlbumsOnce().isEmpty()
        }

        val serverReachable = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.switchlanez08.lunarmusic.JellyfinManager.isCurrentServerReachable()
        }
        if (serverReachable) {
            com.switchlanez08.lunarmusic.JellyfinManager.flushOfflineScrobbles()
            if (!hasCompletedInitialSync || isLocalDbEmpty) {
                com.switchlanez08.lunarmusic.LibrarySyncManager.syncAllCaches()
                prefs.edit().putBoolean("initial_full_sync_done", true).apply()
            } else {
                kotlinx.coroutines.delay(1500.milliseconds)
                com.switchlanez08.lunarmusic.LibrarySyncManager.syncSmartStartup()
            }
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var libraryPage by remember { mutableStateOf("hub") }
    val detailStack = remember { mutableStateListOf<DetailDestination>() }
    val visibleNavTabs = com.switchlanez08.lunarmusic.AppSettingsManager.visibleNavTabs

    LaunchedEffect(com.switchlanez08.lunarmusic.LibrarySyncManager.syncVersion) {
        val stations = runCatching { com.switchlanez08.lunarmusic.JellyfinManager.getRadioStations() }.getOrDefault(emptyList())
        com.switchlanez08.lunarmusic.AppSettingsManager.updateHasRadioStations(context, stations.isNotEmpty())
    }

    LaunchedEffect(visibleNavTabs) {
        if (visibleNavTabs.none { it.index == selectedTab }) {
            selectedTab = visibleNavTabs.firstOrNull()?.index ?: 0
        }
    }
    var showNowPlaying by remember { mutableStateOf(false) }
    com.switchlanez08.lunarmusic.AnimatedCoverManager.isNowPlayingOpen = showNowPlaying

    val topDestination = detailStack.lastOrNull()
    val isAdaptiveScreenOnTop = com.switchlanez08.lunarmusic.AppSettingsManager.adaptiveBackgroundEnabled &&
            (showNowPlaying ||
                    topDestination is DetailDestination.Album ||
                    topDestination is DetailDestination.Artist ||
                    topDestination is DetailDestination.Playlist)

    val topImageUrl = when {
        showNowPlaying -> com.switchlanez08.lunarmusic.PlayerManager.currentTrack?.imageUrl
        topDestination is DetailDestination.Album -> topDestination.album.imageUrl
        topDestination is DetailDestination.Playlist ->
            com.switchlanez08.lunarmusic.ActiveScreenTheme.activeTopUrl ?: topDestination.playlist.imageUrl
        topDestination is DetailDestination.Artist -> com.switchlanez08.lunarmusic.ActiveScreenTheme.activeTopUrl
        else -> null
    }

    val chromeColors = if (isAdaptiveScreenOnTop && topImageUrl != null) {
        com.switchlanez08.lunarmusic.ActiveScreenTheme.colorsByUrl[topImageUrl] ?: colors
    } else {
        colors
    }

    val scaffoldBg = when (topDestination) {
        is DetailDestination.Album, is DetailDestination.Playlist -> colors.surfaceGrouped
        else -> colors.background
    }

    val canGoBack = showNowPlaying ||
            detailStack.isNotEmpty() ||
            (selectedTab == 3 && libraryPage != "hub") ||
            selectedTab != 0

    BackHandler(enabled = canGoBack) {
        when {
            showNowPlaying -> showNowPlaying = false
            detailStack.isNotEmpty() -> detailStack.removeAt(detailStack.lastIndex)
            selectedTab == 3 && libraryPage.startsWith("downloaded_") -> libraryPage = "downloaded"
            selectedTab == 3 && libraryPage != "hub" -> libraryPage = "hub"
            selectedTab != 0 -> selectedTab = 0
        }
    }

    val isStoryFullScreen = topDestination is DetailDestination.WrappedStories ||
            topDestination is DetailDestination.WrappedMini

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = scaffoldBg,
            contentWindowInsets = WindowInsets(0.dp),
            bottomBar = {
                if (isStoryFullScreen) return@Scaffold
                val resolvedBarColors = if (isAdaptiveScreenOnTop && topImageUrl != null) {
                    val baseBg = chromeColors.background.copy(alpha = 1f)
                    val liftedPill = Color(
                        red = (baseBg.red * 0.88f + chromeColors.ink.red * 0.12f).coerceIn(0f, 1f),
                        green = (baseBg.green * 0.88f + chromeColors.ink.green * 0.12f).coerceIn(0f, 1f),
                        blue = (baseBg.blue * 0.88f + chromeColors.ink.blue * 0.12f).coerceIn(0f, 1f),
                        alpha = 0.96f
                    )
                    chromeColors.copy(
                        floatingBar = liftedPill,
                        border = chromeColors.ink.copy(alpha = 0.14f)
                    )
                } else {
                    chromeColors
                }
                androidx.compose.runtime.CompositionLocalProvider(
                    com.switchlanez08.lunarmusic.ui.theme.LocalAppColors provides resolvedBarColors
                ) {
                    val barColors = AppTheme.colors
                    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

                    if (isLandscape) {
                        val primaryTabs = visibleNavTabs.filter { it != com.switchlanez08.lunarmusic.MainNavTab.SEARCH }
                        val hasSearchTab = visibleNavTabs.any { it == com.switchlanez08.lunarmusic.MainNavTab.SEARCH }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 10.dp)
                        ) {
                            // Left: Compact icon-only Nav Pill
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .shadow(elevation = 10.dp, shape = CircleShape)
                                    .clip(CircleShape)
                                    .background(barColors.floatingBar)
                                    .border(1.dp, barColors.border, CircleShape)
                                    .padding(horizontal = 6.dp)
                            ) {
                                primaryTabs.forEach { tab ->
                                    val fallbackVector = when (tab) {
                                        com.switchlanez08.lunarmusic.MainNavTab.HOME -> Icons.Filled.Home
                                        com.switchlanez08.lunarmusic.MainNavTab.NEW -> Icons.Filled.Explore
                                        com.switchlanez08.lunarmusic.MainNavTab.RADIO -> Icons.Filled.Radio
                                        com.switchlanez08.lunarmusic.MainNavTab.LIBRARY -> Icons.Filled.Album
                                        com.switchlanez08.lunarmusic.MainNavTab.SEARCH -> Icons.Filled.Search
                                    }
                                    val isSelected = selectedTab == tab.index
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                selectedTab = tab.index
                                                if (tab == com.switchlanez08.lunarmusic.MainNavTab.LIBRARY) {
                                                    libraryPage = "hub"
                                                }
                                                detailStack.clear()
                                            }
                                    ) {
                                        com.switchlanez08.lunarmusic.PackableIcon(
                                            iconKey = tab.iconKey,
                                            contentDescription = tab.label,
                                            tint = if (isSelected) barColors.ink else barColors.faintInk,
                                            fallbackVector = fallbackVector,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }

                            // Center: Single-line Mini Player Pill
                            CompactNowPlayingBar(
                                onBarClick = { showNowPlaying = true },
                                modifier = Modifier.weight(1f),
                                horizontalMargin = 0.dp,
                                barHeight = 52.dp
                            )

                            // Right: Dedicated Circular Search Button
                            if (hasSearchTab) {
                                val isSearchSelected = selectedTab == com.switchlanez08.lunarmusic.MainNavTab.SEARCH.index
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .shadow(elevation = 10.dp, shape = CircleShape)
                                        .clip(CircleShape)
                                        .background(barColors.floatingBar)
                                        .border(1.dp, barColors.border, CircleShape)
                                        .clickable {
                                            selectedTab = com.switchlanez08.lunarmusic.MainNavTab.SEARCH.index
                                            detailStack.clear()
                                        }
                                ) {
                                    com.switchlanez08.lunarmusic.PackableIcon(
                                        iconKey = com.switchlanez08.lunarmusic.MainNavTab.SEARCH.iconKey,
                                        contentDescription = "Search",
                                        tint = if (isSearchSelected) barColors.ink else barColors.faintInk,
                                        fallbackVector = Icons.Filled.Search,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
                            CompactNowPlayingBar(
                                onBarClick = { showNowPlaying = true }
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .shadow(elevation = 12.dp, shape = CircleShape)
                                        .clip(CircleShape)
                                        .background(barColors.floatingBar)
                                        .border(
                                            width = 1.dp,
                                            color = barColors.border,
                                            shape = CircleShape
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {},
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    visibleNavTabs.forEach { tab ->
                                        val fallbackVector = when (tab) {
                                            com.switchlanez08.lunarmusic.MainNavTab.HOME -> Icons.Filled.Home
                                            com.switchlanez08.lunarmusic.MainNavTab.NEW -> Icons.Filled.Explore
                                            com.switchlanez08.lunarmusic.MainNavTab.RADIO -> Icons.Filled.Radio
                                            com.switchlanez08.lunarmusic.MainNavTab.LIBRARY -> Icons.Filled.Album
                                            com.switchlanez08.lunarmusic.MainNavTab.SEARCH -> Icons.Filled.Search
                                        }
                                        FloatingNavTab(
                                            iconKey = tab.iconKey,
                                            fallbackVector = fallbackVector,
                                            label = tab.label,
                                            selected = selectedTab == tab.index,
                                            onClick = {
                                                selectedTab = tab.index
                                                if (tab == com.switchlanez08.lunarmusic.MainNavTab.LIBRARY) {
                                                    libraryPage = "hub"
                                                }
                                                detailStack.clear()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                // 1. Base Tab Layer
                if (detailStack.isEmpty() && !showNowPlaying) Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (selectedTab !in listOf(0, 1, 3)) Modifier.statusBarsPadding() else Modifier)
                ) {
                    when (selectedTab) {
                        0 -> com.switchlanez08.lunarmusic.HomeScreen(
                            onPlaylistClick = { playlist ->
                                detailStack.add(DetailDestination.Playlist(playlist))
                            },
                            onAlbumClick = { album ->
                                detailStack.add(
                                    DetailDestination.Album(
                                        SelectedAlbum(
                                            id = album.id,
                                            title = album.title,
                                            artist = album.artist,
                                            imageUrl = album.imageUrl
                                        )
                                    )
                                )
                            },
                            onGenreClick = { genreName ->
                                detailStack.add(DetailDestination.Genre(genreName))
                            },
                            onSettingsClick = {
                                detailStack.add(DetailDestination.Settings())
                            },
                            onAccountClick = {
                                detailStack.add(DetailDestination.Account)
                            },
                            onWrappedStoriesClick = {
                                detailStack.add(DetailDestination.WrappedHub)
                            },
                            onYearlyHighlightClick = { yr ->
                                detailStack.add(
                                    DetailDestination.WrappedStories(
                                        tab = com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR,
                                        year = yr
                                    )
                                )
                            },
                            onMonthlyHighlightClick = { yr, mo ->
                                detailStack.add(DetailDestination.WrappedMini(year = yr, month = mo))
                            },
                            onReplayPlaylistClick = { tab, title, yr, mo ->
                                detailStack.add(
                                    DetailDestination.Playlist(
                                        playlist = com.switchlanez08.lunarmusic.JellyfinPlaylist(
                                            id = java.util.UUID.nameUUIDFromBytes("lunar_replay_${tab.name}_${yr}_$mo".toByteArray()),
                                            title = title,
                                            songCount = 0,
                                            imageUrl = null
                                        ),
                                        replayTab = tab,
                                        replayYear = yr,
                                        replayMonth = mo
                                    )
                                )
                            }
                        )
                        1 -> com.switchlanez08.lunarmusic.NewScreen(
                            onAlbumClick = { album ->
                                detailStack.add(
                                    DetailDestination.Album(
                                        SelectedAlbum(
                                            id = album.id,
                                            title = album.title,
                                            artist = album.artist,
                                            imageUrl = album.imageUrl
                                        )
                                    )
                                )
                            },
                            onPlaylistClick = { playlist ->
                                detailStack.add(DetailDestination.Playlist(playlist))
                            }
                        )
                        2 -> com.switchlanez08.lunarmusic.RadioScreen()
                        3 -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (libraryPage == "hub" && detailStack.isEmpty()) {
                                    com.switchlanez08.lunarmusic.LibraryHubScreen(
                                        onPlaylistsClick = { libraryPage = "playlists" },
                                        onArtistsClick = { libraryPage = "artists" },
                                        onAlbumsClick = { libraryPage = "albums" },
                                        onSongsClick = { libraryPage = "songs" },
                                        onMusicVideosClick = { libraryPage = "music_videos" },
                                        onDownloadedClick = { libraryPage = "downloaded" },
                                        onAlbumClick = { album ->
                                            detailStack.add(
                                                DetailDestination.Album(
                                                    SelectedAlbum(
                                                        id = album.id,
                                                        title = album.title,
                                                        artist = album.artist,
                                                        imageUrl = album.imageUrl
                                                    )
                                                )
                                            )
                                        }
                                    )
                                }
                                if (libraryPage != "hub") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(colors.background)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {}
                                    ) {
                                        when (libraryPage) {
                                            "playlists" -> com.switchlanez08.lunarmusic.PlaylistScreen(
                                                onBackClick = { libraryPage = "hub" },
                                                onPlaylistClick = { playlist ->
                                                    detailStack.add(
                                                        DetailDestination.Playlist(
                                                            playlist
                                                        )
                                                    )
                                                }
                                            )
                                            "artists" -> com.switchlanez08.lunarmusic.ArtistScreen(
                                                onBackClick = { libraryPage = "hub" },
                                                onArtistClick = { artist ->
                                                    detailStack.add(
                                                        DetailDestination.Artist(
                                                            SelectedArtist(
                                                                id = artist.id,
                                                                name = artist.name
                                                            )
                                                        )
                                                    )
                                                }
                                            )
                                            "albums" -> com.switchlanez08.lunarmusic.AlbumScreen(
                                                onBackClick = { libraryPage = "hub" },
                                                onAlbumClick = { album ->
                                                    detailStack.add(
                                                        DetailDestination.Album(
                                                            SelectedAlbum(
                                                                id = album.id,
                                                                title = album.title,
                                                                artist = album.artist,
                                                                imageUrl = album.imageUrl
                                                            )
                                                        )
                                                    )
                                                }
                                            )
                                            "songs" -> com.switchlanez08.lunarmusic.SongScreen(
                                                onBackClick = { libraryPage = "hub" })
                                            "music_videos" -> com.switchlanez08.lunarmusic.MusicVideoScreen(
                                                onBackClick = {
                                                    libraryPage = "hub"
                                                })
                                            "downloaded" -> com.switchlanez08.lunarmusic.DownloadedScreen(
                                                onBackClick = { libraryPage = "hub" },
                                                onPlaylistsClick = {
                                                    libraryPage = "downloaded_playlists"
                                                },
                                                onAlbumsClick = {
                                                    libraryPage = "downloaded_albums"
                                                },
                                                onSongsClick = { libraryPage = "downloaded_songs" },
                                                onMusicVideosClick = {
                                                    libraryPage = "downloaded_music_videos"
                                                },
                                                onAlbumClick = { album ->
                                                    detailStack.add(
                                                        DetailDestination.Album(
                                                            SelectedAlbum(
                                                                id = album.id,
                                                                title = album.title,
                                                                artist = album.artist,
                                                                imageUrl = album.imageUrl
                                                            )
                                                        )
                                                    )
                                                }
                                            )
                                            "downloaded_playlists" -> com.switchlanez08.lunarmusic.PlaylistScreen(
                                                onBackClick = { libraryPage = "downloaded" },
                                                onPlaylistClick = { playlist ->
                                                    detailStack.add(
                                                        DetailDestination.Playlist(
                                                            playlist = playlist,
                                                            downloadedOnly = true
                                                        )
                                                    )
                                                },
                                                downloadedOnly = true
                                            )
                                            "downloaded_artists" -> com.switchlanez08.lunarmusic.ArtistScreen(
                                                onBackClick = { libraryPage = "downloaded" },
                                                onArtistClick = { artist ->
                                                    detailStack.add(
                                                        DetailDestination.Artist(
                                                            artist = SelectedArtist(
                                                                id = artist.id,
                                                                name = artist.name
                                                            ),
                                                            downloadedOnly = true
                                                        )
                                                    )
                                                },
                                                downloadedOnly = true
                                            )
                                            "downloaded_albums" -> com.switchlanez08.lunarmusic.AlbumScreen(
                                                onBackClick = { libraryPage = "downloaded" },
                                                onAlbumClick = { album ->
                                                    detailStack.add(
                                                        DetailDestination.Album(
                                                            album = SelectedAlbum(
                                                                id = album.id,
                                                                title = album.title,
                                                                artist = album.artist,
                                                                imageUrl = album.imageUrl
                                                            ),
                                                            downloadedOnly = true
                                                        )
                                                    )
                                                },
                                                downloadedOnly = true
                                            )
                                            "downloaded_songs" -> com.switchlanez08.lunarmusic.SongScreen(
                                                onBackClick = { libraryPage = "downloaded" },
                                                downloadedOnly = true
                                            )
                                            "downloaded_music_videos" -> com.switchlanez08.lunarmusic.MusicVideoScreen(
                                                onBackClick = { libraryPage = "downloaded" },
                                                downloadedOnly = true
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        4 -> com.switchlanez08.lunarmusic.SearchScreen(
                            onAlbumClick = { album ->
                                detailStack.add(
                                    DetailDestination.Album(
                                        SelectedAlbum(
                                            id = album.id,
                                            title = album.title,
                                            artist = album.artist,
                                            imageUrl = album.imageUrl
                                        )
                                    )
                                )
                            },
                            onPlaylistClick = { playlist ->
                                detailStack.add(DetailDestination.Playlist(playlist))
                            },
                            onArtistClick = { artist ->
                                detailStack.add(
                                    DetailDestination.Artist(
                                        SelectedArtist(id = artist.id, name = artist.name)
                                    )
                                )
                            },
                            onGenreClick = { genreName ->
                                detailStack.add(DetailDestination.Genre(genreName))
                            }
                        )
                        else -> com.switchlanez08.lunarmusic.HomeScreen(
                            onPlaylistClick = { playlist ->
                                detailStack.add(DetailDestination.Playlist(playlist))
                            },
                            onAlbumClick = { album ->
                                detailStack.add(
                                    DetailDestination.Album(
                                        SelectedAlbum(
                                            id = album.id,
                                            title = album.title,
                                            artist = album.artist,
                                            imageUrl = album.imageUrl
                                        )
                                    )
                                )
                            },
                            onGenreClick = { genreName ->
                                detailStack.add(DetailDestination.Genre(genreName))
                            },
                            onSettingsClick = {
                                detailStack.add(DetailDestination.Settings())
                            },
                            onAccountClick = {
                                detailStack.add(DetailDestination.Account)
                            },
                            onWrappedStoriesClick = {
                                detailStack.add(DetailDestination.WrappedHub)
                            },
                            onYearlyHighlightClick = { yr ->
                                detailStack.add(
                                    DetailDestination.WrappedStories(
                                        tab = com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR,
                                        year = yr
                                    )
                                )
                            },
                            onMonthlyHighlightClick = { yr, mo ->
                                detailStack.add(DetailDestination.WrappedMini(year = yr, month = mo))
                            },
                            onReplayPlaylistClick = { tab, title, yr, mo ->
                                detailStack.add(
                                    DetailDestination.Playlist(
                                        playlist = com.switchlanez08.lunarmusic.JellyfinPlaylist(
                                            id = java.util.UUID.nameUUIDFromBytes("lunar_replay_${tab.name}_${yr}_$mo".toByteArray()),
                                            title = title,
                                            songCount = 0,
                                            imageUrl = null
                                        ),
                                        replayTab = tab,
                                        replayYear = yr,
                                        replayMonth = mo
                                    )
                                )
                            }
                        )
                    }
                }
                // 2. Layered Detail Navigation Stack
                detailStack.forEachIndexed { index, destination ->
                    androidx.compose.runtime.key(destination) {
                        val popTop = {
                            if (detailStack.isNotEmpty() && index == detailStack.lastIndex) {
                                detailStack.removeAt(detailStack.lastIndex)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {}
                        ) {
                            when (destination) {
                        is DetailDestination.Genre -> {
                            GenreDetailScreen(
                                genreName = destination.genreName,
                                onBackClick = popTop,
                                onAlbumClick = { album ->
                                    detailStack.add(
                                        DetailDestination.Album(
                                            SelectedAlbum(
                                                id = album.id,
                                                title = album.title,
                                                artist = album.artist,
                                                imageUrl = album.imageUrl
                                            )
                                        )
                                    )
                                },
                                onPlaylistClick = { playlist ->
                                    detailStack.add(DetailDestination.Playlist(playlist))
                                },
                                onArtistClick = { artist ->
                                    detailStack.add(
                                        DetailDestination.Artist(
                                            SelectedArtist(id = artist.id, name = artist.name)
                                        )
                                    )
                                }
                            )
                        }
                        is DetailDestination.Playlist -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.surfaceGrouped)
                            ) {
                                PlaylistDetailScreen(
                                    playlist = destination.playlist,
                                    downloadedOnly = destination.downloadedOnly,
                                    replayTab = destination.replayTab,
                                    replayYear = destination.replayYear,
                                    replayMonth = destination.replayMonth,
                                    onBackClick = popTop,
                                    onArtistClick = { artistName, artistId ->
                                        detailStack.add(
                                            DetailDestination.Artist(
                                                SelectedArtist(id = artistId, name = artistName)
                                            )
                                        )
                                    }
                                )
                            }
                        }
                        is DetailDestination.Artist -> {
                            ArtistDetailScreen(
                                artistId = destination.artist.id,
                                artistName = destination.artist.name,
                                bannerColor = destination.artist.bannerColor,
                                downloadedOnly = destination.downloadedOnly,
                                onBackClick = popTop,
                                onAlbumClick = { album ->
                                    detailStack.add(
                                        DetailDestination.Album(
                                            SelectedAlbum(
                                                id = album.id,
                                                title = album.title,
                                                artist = album.artist,
                                                imageUrl = album.imageUrl
                                            )
                                        )
                                    )
                                },
                                onPlaylistClick = { playlist ->
                                    detailStack.add(DetailDestination.Playlist(playlist))
                                },
                                onArtistClick = { similarArtist ->
                                    detailStack.add(
                                        DetailDestination.Artist(
                                            SelectedArtist(
                                                id = similarArtist.id,
                                                name = similarArtist.name
                                            )
                                        )
                                    )
                                }
                            )
                        }
                        is DetailDestination.Album -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(colors.surfaceGrouped)
                            ) {
                                AlbumDetailScreen(
                                    albumId = destination.album.id,
                                    albumTitle = destination.album.title,
                                    artistName = destination.album.artist,
                                    imageUrl = destination.album.imageUrl,
                                    coverColor = destination.album.coverColor,
                                    downloadedOnly = destination.downloadedOnly,
                                    onBackClick = popTop,
                                    onArtistClick = { artistName, artistId ->
                                        detailStack.add(
                                            DetailDestination.Artist(
                                                SelectedArtist(id = artistId, name = artistName)
                                            )
                                        )
                                    },
                                    onAlbumClick = { nextAlbum ->
                                        detailStack.add(
                                            DetailDestination.Album(
                                                SelectedAlbum(
                                                    id = nextAlbum.id,
                                                    title = nextAlbum.title,
                                                    artist = nextAlbum.artist,
                                                    imageUrl = nextAlbum.imageUrl
                                                )
                                            )
                                        )
                                    }
                                )
                            }
                        }
                        is DetailDestination.Settings -> {
                            com.switchlanez08.lunarmusic.SettingsScreen(
                                startOnAudioQuality = destination.startOnAudioQuality,
                                onBackClick = popTop,
                                onOpenDownloadedMusic = {
                                    detailStack.clear()
                                    selectedTab = 3
                                    libraryPage = "downloaded"
                                },
                                onLoggedOut = {
                                    detailStack.clear()
                                    (context as? android.app.Activity)?.recreate()
                                }
                            )
                        }
                            is DetailDestination.Account -> {
                                com.switchlanez08.lunarmusic.AccountScreen(
                                    onBackClick = popTop,
                                    onLoggedOut = {
                                        detailStack.clear()
                                        (context as? android.app.Activity)?.recreate()
                                    }
                                )
                            }
                            is DetailDestination.WrappedHub -> {
                                com.switchlanez08.lunarmusic.ui.screens.wrapped.WrappedHubScreen(
                                    onBackClick = popTop,
                                    onHighlightReelClick = { tab, yr ->
                                        detailStack.add(DetailDestination.WrappedStories(tab = tab, year = yr))
                                    },
                                    onMonthlyHighlightClick = { yr, mo ->
                                        detailStack.add(DetailDestination.WrappedMini(year = yr, month = mo))
                                    },
                                    onReplayPlaylistClick = { tab, title, yr, mo ->
                                        detailStack.add(
                                            DetailDestination.Playlist(
                                                playlist = com.switchlanez08.lunarmusic.JellyfinPlaylist(
                                                    id = java.util.UUID.nameUUIDFromBytes("lunar_replay_${tab.name}_${yr}_$mo".toByteArray()),
                                                    title = title,
                                                    songCount = 0,
                                                    imageUrl = null
                                                ),
                                                replayTab = tab,
                                                replayYear = yr,
                                                replayMonth = mo
                                            )
                                        )
                                    },
                                    onArtistClick = { artistName, artistId ->
                                        detailStack.add(
                                            DetailDestination.Artist(
                                                SelectedArtist(id = artistId, name = artistName)
                                            )
                                        )
                                    },
                                    onAlbumClick = { album: com.switchlanez08.lunarmusic.JellyfinAlbum ->
                                        detailStack.add(
                                            DetailDestination.Album(
                                                SelectedAlbum(
                                                    id = album.id,
                                                    title = album.title,
                                                    artist = album.artist,
                                                    imageUrl = album.imageUrl
                                                )
                                            )
                                        )
                                    },
                                    onArtistStatsClick = { artistName, artistId, yr, mo ->
                                        detailStack.add(
                                            DetailDestination.WrappedArtistStats(
                                                artistName = artistName,
                                                artistId = artistId,
                                                year = yr,
                                                month = mo
                                            )
                                        )
                                    },
                                    onAlbumStatsClick = { albumName, albumArtist, albumId, yr, mo ->
                                        detailStack.add(
                                            DetailDestination.WrappedAlbumStats(
                                                albumName = albumName,
                                                albumArtist = albumArtist,
                                                albumId = albumId,
                                                year = yr,
                                                month = mo
                                            )
                                        )
                                    }
                                )
                            }
                            is DetailDestination.WrappedStories -> {
                                com.switchlanez08.lunarmusic.ui.screens.wrapped.WrappedStoriesScreen(
                                    onBackClick = popTop,
                                    tab = destination.tab,
                                    year = destination.year
                                )
                            }
                            is DetailDestination.WrappedMini -> {
                                com.switchlanez08.lunarmusic.ui.screens.wrapped.WrappedStoriesMiniScreen(
                                    onBackClick = popTop,
                                    year = destination.year,
                                    month = destination.month
                                )
                            }
                            is DetailDestination.WrappedArtistStats -> {
                                com.switchlanez08.lunarmusic.ui.screens.wrapped.WrappedArtistStatsScreen(
                                    artistName = destination.artistName,
                                    artistId = destination.artistId,
                                    year = destination.year,
                                    month = destination.month,
                                    onBackClick = popTop,
                                    onOpenArtist = { artistName, artistId ->
                                        detailStack.add(
                                            DetailDestination.Artist(
                                                SelectedArtist(id = artistId, name = artistName)
                                            )
                                        )
                                    },
                                    onAlbumClick = { albumName, albumArtist, albumId ->
                                        detailStack.add(
                                            DetailDestination.WrappedAlbumStats(
                                                albumName = albumName,
                                                albumArtist = albumArtist,
                                                albumId = albumId,
                                                year = destination.year,
                                                month = destination.month
                                            )
                                        )
                                    }
                                )
                            }
                            is DetailDestination.WrappedAlbumStats -> {
                                com.switchlanez08.lunarmusic.ui.screens.wrapped.WrappedAlbumStatsScreen(
                                    albumName = destination.albumName,
                                    albumArtist = destination.albumArtist,
                                    albumId = destination.albumId,
                                    year = destination.year,
                                    month = destination.month,
                                    onBackClick = popTop,
                                    onOpenArtist = { artistName, artistId ->
                                        detailStack.add(
                                            DetailDestination.Artist(
                                                SelectedArtist(id = artistId, name = artistName)
                                            )
                                        )
                                    }
                                )
                            }
                            }
                        }
                    }
                }
            }
        }
        // 3. Full-Screen Now Playing Overlay
        AnimatedVisibility(
            visible = showNowPlaying,
            enter = slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(
                    durationMillis = 520,
                    easing = FastOutSlowInEasing
                )
            ),
            exit = slideOutVertically(
                targetOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(
                    durationMillis = 480,
                    easing = FastOutSlowInEasing
                )
            ),
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            NowPlayingScreen(
                onDismiss = { showNowPlaying = false },
                onGoToArtist = { artistName, artistId ->
                    detailStack.add(
                        DetailDestination.Artist(
                            SelectedArtist(id = artistId, name = artistName)
                        )
                    )
                },
                onGoToAlbum = { albumTitle, artistName, albumId, imageUrl ->
                    detailStack.add(
                        DetailDestination.Album(
                            SelectedAlbum(
                                id = albumId,
                                title = albumTitle,
                                artist = artistName,
                                imageUrl = imageUrl
                            )
                        )
                    )
                },
                onOpenAudioQualitySettings = {
                    detailStack.add(DetailDestination.Settings(startOnAudioQuality = true))
                }
            )
        }
        // 4. Global Context Option Sheets (match the exact background color of the active screen)
        val exactBg = chromeColors.background.copy(alpha = 1f)
        val opaqueSheetColors = chromeColors.copy(
            background = exactBg,
            surfaceCard = exactBg,
            floatingBar = exactBg
        )
        androidx.compose.runtime.CompositionLocalProvider(
            com.switchlanez08.lunarmusic.ui.theme.LocalAppColors provides opaqueSheetColors
        ) {
            com.switchlanez08.lunarmusic.GlobalSongOptionsSheet(
                hideQueueActions = showNowPlaying
            )
            com.switchlanez08.lunarmusic.GlobalAlbumOptionsSheet()
            com.switchlanez08.lunarmusic.GlobalArtistOptionsSheet()
            com.switchlanez08.lunarmusic.GlobalMusicVideoOptionsSheet()
            com.switchlanez08.lunarmusic.GlobalPlaylistOptionsSheet()
            com.switchlanez08.lunarmusic.GlobalAddToPlaylistSheet()
        }
    }
}
@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    MainScreen()
}
@Composable
fun FloatingNavTab(
    iconKey: String,
    fallbackVector: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val activeColor = if (selected) colors.ink else colors.faintInk
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        com.switchlanez08.lunarmusic.PackableIcon(
            iconKey = iconKey,
            contentDescription = label,
            tint = activeColor,
            fallbackVector = fallbackVector,
            modifier = Modifier.size(28.dp)
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight(800),
            color = activeColor
        )
    }
}
@Composable
fun CompactNowPlayingBar(
    onBarClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    horizontalMargin: androidx.compose.ui.unit.Dp = 20.dp,
    barHeight: androidx.compose.ui.unit.Dp = 56.dp
) {
    val colors = AppTheme.colors
    val track = com.switchlanez08.lunarmusic.PlayerManager.currentTrack
    val isPlaying = com.switchlanez08.lunarmusic.PlayerManager.isPlaying
    val swipeEnabled = com.switchlanez08.lunarmusic.AppSettingsManager.miniPlayerSwipeEnabled
    val hideNext = com.switchlanez08.lunarmusic.AppSettingsManager.miniPlayerHideNextButton
    val hidePrev = com.switchlanez08.lunarmusic.AppSettingsManager.miniPlayerHidePreviousButton

    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMargin)
            .offset { IntOffset(dragOffsetX.value.roundToInt(), 0) }
            .height(barHeight)
            .shadow(elevation = 10.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(colors.floatingBar)
            .border(
                width = 1.dp,
                color = colors.border,
                shape = CircleShape
            )
            .then(
                if (swipeEnabled) {
                    Modifier.pointerInput(Unit) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                totalDrag += dragAmount
                                scope.launch {
                                    dragOffsetX.snapTo((totalDrag * 0.45f).coerceIn(-120f, 120f))
                                }
                            },
                            onDragEnd = {
                                if (totalDrag <= -swipeThresholdPx) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    com.switchlanez08.lunarmusic.PlayerManager.skipNext()
                                } else if (totalDrag >= swipeThresholdPx) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    com.switchlanez08.lunarmusic.PlayerManager.skipPrevious()
                                }
                                scope.launch {
                                    dragOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragOffsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clickable { onBarClick() }
            .padding(start = 10.dp, end = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.surfaceCard)
        ) {
            if (track?.imageUrl != null) {
                com.switchlanez08.lunarmusic.StaticOriginalImage(
                    imageUrl = track.imageUrl,
                    contentDescription = track.title,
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
                text = track?.title ?: "Not Playing",
                fontSize = 14.sp,
                fontWeight = FontWeight(900),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track?.artist?.let { com.switchlanez08.lunarmusic.formatArtistString(it) } ?: "Tap any song to play",
                fontSize = 12.sp,
                color = colors.softInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!hidePrev) {
            IconButton(
                onClick = { com.switchlanez08.lunarmusic.PlayerManager.skipPrevious() },
                modifier = Modifier.size(45.dp)
            ) {
                com.switchlanez08.lunarmusic.PackableIcon(
                    iconKey = "playback_prev",
                    contentDescription = "Previous Track",
                    tint = colors.ink,
                    fallbackVector = Icons.Filled.SkipPrevious,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        IconButton(
            onClick = { com.switchlanez08.lunarmusic.PlayerManager.togglePlayPause() },
            modifier = Modifier.size(45.dp)
        ) {
            com.switchlanez08.lunarmusic.PackableIcon(
                iconKey = if (isPlaying) "playback_pause" else "playback_play",
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = colors.ink,
                fallbackVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                modifier = Modifier.size(28.dp)
            )
        }
        if (!hideNext) {
            IconButton(
                onClick = { com.switchlanez08.lunarmusic.PlayerManager.skipNext() },
                modifier = Modifier.size(45.dp)
            ) {
                com.switchlanez08.lunarmusic.PackableIcon(
                    iconKey = "playback_next",
                    contentDescription = "Next Track",
                    tint = colors.ink,
                    fallbackVector = Icons.Filled.SkipNext,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
data class SelectedAlbum(
    val id: UUID? = null,
    val title: String,
    val artist: String,
    val imageUrl: String? = null,
    val coverColor: Color = Color(0xFF424242)
)
data class SelectedArtist(
    val id: UUID? = null,
    val name: String,
    val bannerColor: Color = Color(0xFF616161)
)
