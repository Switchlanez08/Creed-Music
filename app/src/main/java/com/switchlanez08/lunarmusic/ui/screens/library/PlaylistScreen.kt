package com.switchlanez08.lunarmusic

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme

@Composable
fun PlaylistScreen(
    onBackClick: () -> Unit,
    onPlaylistClick: (JellyfinPlaylist) -> Unit = {},
    downloadedOnly: Boolean = false
) {
    val colors = AppTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var playlists by remember { mutableStateOf<List<JellyfinPlaylist>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var reloadTrigger by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    if (showCreateDialog) {
        SmartPlaylistCreatorSheet(
            onDismiss = { showCreateDialog = false },
            onSaved = { created ->
                showCreateDialog = false
                reloadTrigger++
                onPlaylistClick(created)
            }
        )
    }

    val favoritesOnly = AppSettingsManager.libraryFavoritesOnly

    LaunchedEffect(downloadedOnly, favoritesOnly, JellyfinManager.favoriteVersion, LibrarySyncManager.syncVersion, reloadTrigger, DownloadManager.downloadedTracks.size) {
        suspend fun assemble(base: List<JellyfinPlaylist>, favSongs: List<PlayingTrack>): List<JellyfinPlaylist> {
            val filteredBase = if (downloadedOnly) {
                base.filter { pl ->
                    val cachedDetail = LocalSnapshotCache.getOrFetch<JellyfinPlaylistDetail>(
                        key = "playlist_detail_v3_${pl.id}",
                        forceNetwork = false
                    ) { null }
                    val tracks = cachedDetail?.tracks.orEmpty()
                    tracks.isNotEmpty() && tracks.all { DownloadManager.isDownloaded(it.id) }
                }
            } else base

            val favVirtual = if (!downloadedOnly && favSongs.isNotEmpty()) {
                listOf(
                    JellyfinPlaylist(
                        id = JellyfinManager.FAVOURITE_SONGS_PLAYLIST_ID,
                        title = "Favourite Songs",
                        songCount = favSongs.size,
                        imageUrl = favSongs.firstOrNull()?.imageUrl
                    )
                )
            } else emptyList()

            return favVirtual + filteredBase.filterNot {
                it.id == JellyfinManager.FAVOURITE_SONGS_PLAYLIST_ID ||
                        it.title.equals("Favourite Songs", ignoreCase = true)
            }
        }

        // 1. Instant local cache paint (0ms)
        val cachedBase = JellyfinManager.getPlaylists(forceNetwork = false)
        val cachedFavs = if (!downloadedOnly) JellyfinManager.getFavoriteSongsSorted(forceNetwork = false) else emptyList()
        if (cachedBase.isNotEmpty() || cachedFavs.isNotEmpty()) {
            playlists = assemble(cachedBase, cachedFavs)
            isLoading = false
        }

        // 2. Background refresh for fresh counts & favourite playlists
        val freshBase = if (favoritesOnly && !downloadedOnly) {
            JellyfinManager.getFavoritePlaylists()
        } else {
            JellyfinManager.getPlaylists(forceNetwork = cachedBase.isEmpty())
        }
        val freshFavs = if (!downloadedOnly) JellyfinManager.getFavoriteSongsSorted(forceNetwork = true) else emptyList()
        playlists = assemble(freshBase, freshFavs)
        isLoading = false
    }

    val filteredPlaylists = playlists.filter {
        it.title.contains(searchQuery, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (!AppSettingsManager.hideBackAndEditButtons) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(38.dp)
                ) {
                    com.switchlanez08.lunarmusic.PackableIcon(
                        iconKey = "nav_back",
                        contentDescription = "Back",
                        tint = colors.ink,
                        fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(1.dp))
            }

            IconButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier
                    .size(38.dp)
            ) {
                com.switchlanez08.lunarmusic.PackableIcon(
                    iconKey = "action_add",
                    contentDescription = "Create New Playlist",
                    tint = colors.ink,
                    fallbackVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Text(
            text = "Playlists",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = colors.ink,
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 12.dp)
        )

        TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search in Playlists", color = colors.softInk) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.colors(
                focusedTextColor = colors.ink,
                unfocusedTextColor = colors.ink,
                cursorColor = colors.ink,
                focusedContainerColor = colors.surfaceCard,
                unfocusedContainerColor = colors.surfaceCard,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
        )

        if (isLoading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(color = colors.ink)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 170.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredPlaylists, key = { it.id }) { playlist ->
                    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
                    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                    PlaylistRow(
                        title = playlist.title,
                        songCount = playlist.songCount,
                        imageUrl = playlist.imageUrl,
                        isFavouritePlaylist = playlist.id == JellyfinManager.FAVOURITE_SONGS_PLAYLIST_ID,
                        onClick = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onPlaylistClick(playlist)
                        },
                        onLongClick = { PlaylistMenuManager.open(playlist) }
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistRow(
    title: String,
    songCount: Int,
    imageUrl: String?,
    isFavouritePlaylist: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            if (isFavouritePlaylist) {
                com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
                    colors = listOf(
                        Color(0xFFFF2D55),
                        Color(0xFFFF6B35),
                        Color(0xFF9C1F3B)
                    ),
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        com.switchlanez08.lunarmusic.PackableIcon(
                            iconKey = "rating_star_filled",
                            contentDescription = title,
                            tint = Color.White,
                            fallbackVector = Icons.Filled.Star,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceCard)
                ) {
                    if (imageUrl != null) {
                        StaticOriginalImage(
                            imageUrl = imageUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        com.switchlanez08.lunarmusic.PackableIcon(
                            iconKey = "lib_playlists",
                            contentDescription = null,
                            tint = colors.softInk,
                            fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (songCount > 0) {
                    Text(
                        text = "$songCount ${if (songCount == 1) "song" else "songs"}",
                        fontSize = 14.sp,
                        color = colors.softInk,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            com.switchlanez08.lunarmusic.PackableIcon(
                iconKey = "nav_chevron_right",
                contentDescription = null,
                tint = colors.softInk,
                fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
            )
        }

        HorizontalDivider(
            color = colors.divider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(start = 94.dp)
        )
    }
}
