package com.creed.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.creed.music.ui.theme.AppTheme

@Composable
fun LibraryHubScreen(
    onPlaylistsClick: () -> Unit = {},
    onArtistsClick: () -> Unit = {},
    onAlbumsClick: () -> Unit = {},
    onSongsClick: () -> Unit = {},
    onMusicVideosClick: () -> Unit = {},
    onDownloadedClick: () -> Unit = {},
    onAlbumClick: (JellyfinAlbum) -> Unit = {}
) {
    val colors = AppTheme.colors
    var recentAlbums by remember { mutableStateOf<List<JellyfinAlbum>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(LibrarySyncManager.syncVersion) {
        recentAlbums = JellyfinManager.getAlbums(recentlyAdded = true, limit = 6)
        isLoading = false
    }

    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LazyColumn(
        contentPadding = PaddingValues(top = statusBarHeight, bottom = 170.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        item {
            Text(
                text = "Library",
                fontSize = 34.sp,
                fontWeight = FontWeight(900),
                color = colors.ink,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            )
        }

        item {
            LibraryCategoryRow(
                iconKey = "lib_playlists",
                fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                label = "Playlists",
                onClick = onPlaylistsClick
            )
            LibraryCategoryRow(
                iconKey = "lib_artists",
                fallbackVector = Icons.Filled.Person,
                label = "Artists",
                onClick = onArtistsClick
            )
            LibraryCategoryRow(
                iconKey = "lib_albums",
                fallbackVector = Icons.Filled.Album,
                label = "Albums",
                onClick = onAlbumsClick
            )
            LibraryCategoryRow(
                iconKey = "lib_songs",
                fallbackVector = Icons.Filled.MusicNote,
                label = "Songs",
                onClick = onSongsClick
            )
            LibraryCategoryRow(
                iconKey = "lib_music_videos",
                fallbackVector = Icons.Filled.OndemandVideo,
                label = "Music Videos",
                onClick = onMusicVideosClick
            )
            LibraryCategoryRow(
                iconKey = "lib_downloaded",
                fallbackVector = Icons.Outlined.ArrowDownward,
                label = "Downloaded",
                onClick = onDownloadedClick
            )
        }

        item {
            Text(
                text = "Recently Added",
                fontSize = 22.sp,
                fontWeight = FontWeight(900),
                color = colors.ink,
                modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 12.dp)
            )
        }

        if (isLoading) {
            item {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp)
                ) {
                    CircularProgressIndicator(color = colors.ink)
                }
            }
        } else {
            items(recentAlbums.chunked(2), key = { it.first().id }) { pair ->
                val firstAlbum = pair[0]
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
                        isExplicit = firstAlbum.isExplicit,
                        modifier = Modifier.weight(1f),
                        onClick = { onAlbumClick(firstAlbum) },
                        onLongClick = { AlbumMenuManager.open(firstAlbum) }
                    )
                    if (secondAlbum != null) {
                        LibraryAlbumCard(
                            title = secondAlbum.title,
                            artist = secondAlbum.artist,
                            imageUrl = secondAlbum.imageUrl,
                            isExplicit = secondAlbum.isExplicit,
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

@Composable
fun LibraryCategoryRow(
    iconKey: String,
    fallbackVector: ImageVector,
    label: String,
    onClick: () -> Unit = {}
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

@Composable
fun LibraryAlbumCard(
    title: String,
    artist: String,
    modifier: Modifier = Modifier,
    coverColor: Color = AppTheme.colors.surfaceCard,
    imageUrl: String? = null,
    isExplicit: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    val colors = AppTheme.colors
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Column(
        modifier = modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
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
                fontSize = 15.sp,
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
                    Text(
                        text = "E",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.background
                    )
                }
            }
        }
        Text(
            text = artist,
            fontSize = 14.sp,
            color = colors.softInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
