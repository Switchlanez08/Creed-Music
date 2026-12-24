package com.switchlanez08.lunarmusic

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
import android.content.res.Configuration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme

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
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val gridColumns = if (isLandscape) 4 else 2
    val downloadedAudioTracks = remember(DownloadManager.downloadedTracks.size, DownloadManager.downloadOrderMs.size) {
        DownloadManager.downloadedTracks.values
            .filter { !it.isVideo }
            .sortedByDescending { DownloadManager.downloadOrderMs[it.id] ?: 0L }
    }

    val downloadedAlbums = remember(downloadedAudioTracks) {
        downloadedAudioTracks
            .groupBy { it.albumId?.toString() ?: it.albumTitle.ifBlank { "Single" }.lowercase() }
            .mapNotNull { (_, tracks) ->
                val first = tracks.firstOrNull() ?: return@mapNotNull null
                JellyfinAlbum(
                    id = first.albumId ?: first.id,
                    title = first.albumTitle.ifBlank { "Single" },
                    artist = formatArtistString(first.artist),
                    imageUrl = first.imageUrl,
                    isExplicit = tracks.any { it.isExplicit }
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
                    com.switchlanez08.lunarmusic.PackableIcon(
                        iconKey = "nav_back",
                        contentDescription = "Back",
                        tint = colors.ink,
                        fallbackVector = Icons.AutoMirrored.Filled.ArrowBack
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

            if (downloadedAlbums.isEmpty()) {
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
                    items = downloadedAlbums.chunked(gridColumns),
                    key = { rowAlbums -> "dl_album_${rowAlbums.first().id}" }
                ) { rowAlbums ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isLandscape) 24.dp else 16.dp, vertical = 8.dp)
                    ) {
                        for (album in rowAlbums) {
                            LibraryAlbumCard(
                                title = album.title,
                                artist = album.artist,
                                imageUrl = album.imageUrl,
                                modifier = Modifier.weight(1f),
                                onClick = { onAlbumClick(album) },
                                onLongClick = { AlbumMenuManager.open(album) }
                            )
                        }
                        repeat(gridColumns - rowAlbums.size) {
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
            modifier = Modifier.padding(start = 56.dp)
        )
    }
}
