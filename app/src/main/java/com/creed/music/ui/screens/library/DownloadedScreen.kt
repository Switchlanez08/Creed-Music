package com.creed.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creed.music.ui.theme.AppTheme

@Composable
fun DownloadedScreen(
    onBackClick: () -> Unit,
    onPlaylistsClick: () -> Unit = {},
    onAlbumsClick: () -> Unit = {},
    onSongsClick: () -> Unit = {},
    onMusicVideosClick: () -> Unit = {},
    onAlbumClick: (JellyfinAlbum) -> Unit = {}
) {
    val colors = AppTheme.colors
    var allSongs by remember { mutableStateOf<List<PlayingTrack>>(emptyList()) }
    var allAlbums by remember { mutableStateOf<List<JellyfinAlbum>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        allSongs = JellyfinManager.getAllSongs()
        allAlbums = JellyfinManager.getAlbums(recentlyAdded = false)
        isLoading = false
    }

    val downloadedIds = remember(DownloadManager.trackStates.size) {
        DownloadManager.trackStates
            .filterValues { it is TrackDownloadState.Downloaded }
            .keys
    }

    val downloadedAudioTracks = remember(allSongs, downloadedIds) {
        allSongs.filter { it.id in downloadedIds && !it.isVideo }
    }

    val downloadedAlbums = remember(downloadedAudioTracks, allAlbums) {
        downloadedAudioTracks
            .reversed()
            .groupBy { it.albumTitle.ifBlank { "Single" } }
            .mapNotNull { (albumTitle, tracks) ->
                val first = tracks.firstOrNull() ?: return@mapNotNull null
                allAlbums.firstOrNull { it.title.equals(albumTitle, ignoreCase = true) }
                    ?: JellyfinAlbum(
                        id = first.id,
                        title = albumTitle,
                        artist = formatArtistString(first.artist),
                        imageUrl = first.imageUrl
                    )
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (hideBackButton) 14.dp else 6.dp)
        ) {
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.align(Alignment.CenterStart)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.ink
                    )
                }
            }
            Text(
                text = "Downloaded",
                fontSize = 20.sp,
                fontWeight = FontWeight(900),
                color = colors.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 170.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "downloaded_categories") {
                DownloadedCategoryRow(
                    iconKey = "lib_playlists",
                    fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                    label = "Playlists",
                    onClick = onPlaylistsClick
                )
                DownloadedCategoryRow(
                    iconKey = "lib_albums",
                    fallbackVector = Icons.Filled.Album,
                    label = "Albums",
                    onClick = onAlbumsClick
                )
                DownloadedCategoryRow(
                    iconKey = "lib_songs",
                    fallbackVector = Icons.Filled.MusicNote,
                    label = "Songs",
                    onClick = onSongsClick
                )
                DownloadedCategoryRow(
                    iconKey = "lib_music_videos",
                    fallbackVector = Icons.Filled.OndemandVideo,
                    label = "Music Videos",
                    onClick = onMusicVideosClick
                )
            }

            item(key = "recently_downloaded_header") {
                Text(
                    text = "Recently Downloaded",
                    fontSize = 20.sp,
                    fontWeight = FontWeight(900),
                    color = colors.ink,
                    modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 12.dp)
                )
            }

            if (isLoading) {
                item(key = "loading_downloads") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp)
                    ) {
                        CircularProgressIndicator(color = colors.ink)
                    }
                }
            } else if (downloadedAlbums.isEmpty()) {
                item(key = "empty_downloads") {
                    Text(
                        text = "Downloaded albums and songs will appear here for offline playback.",
                        fontSize = 15.sp,
                        color = colors.softInk,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            } else {
                items(
                    items = downloadedAlbums.chunked(2),
                    key = { pair -> "dl_album_${pair.first().id}" }
                ) { pair ->
                    val firstAlbum = pair.first()
                    val secondAlbum = pair.getOrNull(1)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        LibraryAlbumCard(
                            title = firstAlbum.title,
                            artist = firstAlbum.artist,
                            imageUrl = firstAlbum.imageUrl,
                            modifier = Modifier.weight(1f),
                            onClick = { onAlbumClick(firstAlbum) },
                            onLongClick = { AlbumMenuManager.open(firstAlbum) }
                        )
                        if (secondAlbum != null) {
                            LibraryAlbumCard(
                                title = secondAlbum.title,
                                artist = secondAlbum.artist,
                                imageUrl = secondAlbum.imageUrl,
                                modifier = Modifier.weight(1f),
                                onClick = { onAlbumClick(secondAlbum) },
                                onLongClick = { AlbumMenuManager.open(secondAlbum) }
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadedCategoryRow(
    iconKey: String,
    fallbackVector: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            PackableIcon(
                iconKey = iconKey,
                contentDescription = label,
                tint = colors.ink,
                fallbackVector = fallbackVector,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = label,
                fontSize = 20.sp,
                color = colors.ink,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.softInk
            )
        }
        HorizontalDivider(
            color = colors.divider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(start = 56.dp)
        )
    }
}
