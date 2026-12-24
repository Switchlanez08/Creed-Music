package com.switchlanez08.lunarmusic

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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import android.content.res.Configuration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme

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
    val favoritesOnly = AppSettingsManager.libraryFavoritesOnly
    var recentAlbums by remember { mutableStateOf<List<JellyfinAlbum>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(LibrarySyncManager.syncVersion, favoritesOnly, JellyfinManager.favoriteVersion) {
        recentAlbums = if (favoritesOnly) {
            JellyfinManager.getFavoriteAlbums().take(6)
        } else {
            JellyfinManager.getAlbums(recentlyAdded = true, limit = 6)
        }
        isLoading = false
    }

    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val gridColumns = if (isLandscape) 4 else 2

    LazyColumn(
        contentPadding = PaddingValues(top = statusBarHeight, bottom = 170.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        item {
            val context = androidx.compose.ui.platform.LocalContext.current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)
            ) {
                Text(
                    text = "Library",
                    fontSize = 34.sp,
                    fontWeight = FontWeight(900),
                    color = colors.ink
                )
                IconButton(
                    onClick = {
                        val next = !AppSettingsManager.libraryFavoritesOnly
                        AppSettingsManager.updateLibraryFavoritesOnly(context, next)
                        android.widget.Toast.makeText(
                            context,
                            if (next) "Showing Favourites Only" else "Showing All Library Items",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    PackableIcon(
                        iconKey = if (favoritesOnly) "rating_star_filled" else "rating_star",
                        contentDescription = if (favoritesOnly) "Showing Favourites Only" else "Filter by Favourites",
                        tint = if (favoritesOnly) colors.accent else colors.ink,
                        fallbackVector = if (favoritesOnly) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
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
            items(recentAlbums.chunked(gridColumns), key = { it.first().id }) { rowAlbums ->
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
                            isExplicit = album.isExplicit,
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
            PackableIcon(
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

@Composable
fun LibraryAlbumCard(
    title: String,
    artist: String,
    modifier: Modifier = Modifier,
    coverColor: Color = Color.Unspecified,
    imageUrl: String? = null,
    isExplicit: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    val colors = AppTheme.colors
    val actualCoverColor = if (coverColor == Color.Unspecified) colors.surfaceCard else coverColor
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
                .background(actualCoverColor)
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
