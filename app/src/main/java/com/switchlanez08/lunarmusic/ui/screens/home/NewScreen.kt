package com.switchlanez08.lunarmusic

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.res.Configuration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme

@Composable
fun NewScreen(
    onAlbumClick: (JellyfinAlbum) -> Unit = {},
    onPlaylistClick: (JellyfinPlaylist) -> Unit = {}
) {
    val colors = AppTheme.colors
    var content by remember {
        mutableStateOf(JellyfinNewTabContent(emptyList(), emptyList(), emptyList()))
    }
    var isLoading by remember { mutableStateOf(true) }
    var activeSection by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = activeSection != null) {
        activeSection = null
    }

    LaunchedEffect(LibrarySyncManager.syncVersion) {
        content = JellyfinManager.getNewTabContent()
        isLoading = false
    }

    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (isLoading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(color = colors.ink)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(top = statusBarHeight, bottom = 170.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Scrollable "New" Large Title
                item(key = "new_large_title") {
                    Text(
                        text = "New",
                        fontSize = 34.sp,
                        fontWeight = FontWeight(900),
                        color = colors.ink,
                        modifier = Modifier.padding(start = 16.dp, end = 64.dp, top = 16.dp, bottom = 10.dp)
                    )
                }

                // 1. Featured Banner Carousel
                if (content.banners.isNotEmpty()) {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            items(content.banners, key = { "banner_${it.id}" }) { banner ->
                                NewFeaturedBannerCard(
                                    banner = banner,
                                    onClick = {
                                        if (banner.isPlaylist) {
                                            onPlaylistClick(
                                                JellyfinPlaylist(
                                                    id = banner.id,
                                                    title = banner.title,
                                                    songCount = banner.songCount,
                                                    imageUrl = banner.squareCoverUrl ?: banner.bannerUrl
                                                )
                                            )
                                        } else {
                                            onAlbumClick(
                                                JellyfinAlbum(
                                                    id = banner.id,
                                                    title = banner.title,
                                                    artist = banner.subtitle.ifEmpty { "Unknown Artist" },
                                                    imageUrl = banner.squareCoverUrl ?: banner.bannerUrl
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // 2. Best New Songs > (4-track stacked columns)
                if (content.bestNewSongs.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(top = 24.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { activeSection = "Best New Songs" }
                                    .padding(start = 16.dp, end = 8.dp, bottom = 10.dp)
                            ) {
                                Text(
                                    text = "Best New Songs",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink
                                )
                                com.switchlanez08.lunarmusic.PackableIcon(
                                    iconKey = "nav_chevron_right",
                                    contentDescription = "See all Best New Songs",
                                    tint = colors.softInk,
                                    fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                                )
                            }

                            val songColumns = content.bestNewSongs.chunked(4)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(songColumns.size) { colIndex ->
                                    val columnSongs = songColumns[colIndex]
                                    Column(modifier = Modifier.width(310.dp)) {
                                        columnSongs.forEachIndexed { rowIndex, song ->
                                            val globalIndex = colIndex * 4 + rowIndex
                                            NewTabSongRow(
                                                track = song,
                                                showDivider = rowIndex < columnSongs.lastIndex,
                                                onClick = {
                                                    PlayerManager.playTracks(content.bestNewSongs, globalIndex)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. New This Week > (Horizontal square album row)
                if (content.newThisWeek.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(top = 24.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { activeSection = "New This Week" }
                                    .padding(start = 16.dp, end = 8.dp, bottom = 12.dp)
                            ) {
                                Text(
                                    text = "Recently Added",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink
                                )
                                com.switchlanez08.lunarmusic.PackableIcon(
                                    iconKey = "nav_chevron_right",
                                    contentDescription = "See all New This Week",
                                    tint = colors.softInk,
                                    fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(content.newThisWeek, key = { "new_week_${it.id}" }) { album ->
                                    NewThisWeekAlbumCard(
                                        album = album,
                                        onClick = { onAlbumClick(album) }
                                    )
                                }
                            }
                        }
                    }
                }
// 4. Updated Playlists > (Single-row horizontal scroll of square cards)
                if (content.updatedPlaylists.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(top = 24.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { activeSection = "Updated Playlists" }
                                    .padding(start = 16.dp, end = 8.dp, bottom = 12.dp)
                            ) {
                                Text(
                                    text = "Updated Playlists",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink
                                )
                                com.switchlanez08.lunarmusic.PackableIcon(
                                    iconKey = "nav_chevron_right",
                                    contentDescription = "See all Updated Playlists",
                                    tint = colors.softInk,
                                    fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(content.updatedPlaylists, key = { "updated_pl_${it.id}" }) { plItem ->
                                    val playlistObj = JellyfinPlaylist(
                                        id = plItem.id,
                                        title = plItem.title,
                                        songCount = plItem.songCount,
                                        imageUrl = plItem.squareCoverUrl ?: plItem.bannerUrl
                                    )
                                    Box(modifier = Modifier.width(160.dp)) {
                                        UpdatedPlaylistGridCard(
                                            item = plItem,
                                            onClick = { onPlaylistClick(playlistObj) },
                                            onLongClick = { PlaylistMenuManager.open(playlistObj) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
// 5. New Music Videos > (Wide 16:9 cards with Title [E] + Artist)
                if (content.newMusicVideos.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(top = 24.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { activeSection = "New Music Videos" }
                                    .padding(start = 16.dp, end = 8.dp, bottom = 12.dp)
                            ) {
                                Text(
                                    text = "New Music Videos",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink
                                )
                                com.switchlanez08.lunarmusic.PackableIcon(
                                    iconKey = "nav_chevron_right",
                                    contentDescription = "See all New Music Videos",
                                    tint = colors.softInk,
                                    fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(content.newMusicVideos.size, key = { "new_video_${content.newMusicVideos[it].id}" }) { index ->
                                    val video = content.newMusicVideos[index]
                                    NewMusicVideoCard(
                                        video = video,
                                        onClick = {
                                            val videoTracks = content.newMusicVideos.map { v ->
                                                PlayingTrack(
                                                    id = v.id,
                                                    title = v.title,
                                                    artist = formatArtistString(v.artist),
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
            }
        }
// Full-Screen Sub-Page Overlay (Best New Songs, New This Week, Updated Playlists, New Music Videos)
        if (activeSection != null) {
            val section = activeSection!!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .statusBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    IconButton(
                        onClick = { activeSection = null },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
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
                        "Best New Songs" -> {
                            items(
                                content.bestNewSongs.size,
                                key = { "all_new_song_${content.bestNewSongs[it].id}_$it" }
                            ) { index ->
                                val song = content.bestNewSongs[index]
                                Box(modifier = Modifier.padding(horizontal = gridHPad)) {
                                    NewTabSongRow(
                                        track = song,
                                        showDivider = index < content.bestNewSongs.lastIndex,
                                        onClick = {
                                            PlayerManager.playTracks(content.bestNewSongs, index)
                                        }
                                    )
                                }
                            }
                        }
                        "New This Week" -> {
                            items(content.newThisWeek.chunked(squareColumns)) { rowAlbums ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = gridHPad, vertical = 8.dp)
                                ) {
                                    rowAlbums.forEach { album ->
                                        val haptic = LocalHapticFeedback.current
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .combinedClickable(
                                                    onClick = { onAlbumClick(album) },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        AlbumMenuManager.open(album)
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
                                                        Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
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
                        "Updated Playlists" -> {
                            items(content.updatedPlaylists.chunked(squareColumns)) { rowPlaylists ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = gridHPad, vertical = 8.dp)
                                ) {
                                    rowPlaylists.forEach { plItem ->
                                        val playlistObj = JellyfinPlaylist(
                                            id = plItem.id,
                                            title = plItem.title,
                                            songCount = plItem.songCount,
                                            imageUrl = plItem.squareCoverUrl ?: plItem.bannerUrl
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            UpdatedPlaylistGridCard(
                                                item = plItem,
                                                onClick = { onPlaylistClick(playlistObj) },
                                                onLongClick = { PlaylistMenuManager.open(playlistObj) }
                                            )
                                        }
                                    }
                                    repeat(squareColumns - rowPlaylists.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        "New Music Videos" -> {
                            items(content.newMusicVideos.chunked(videoColumns)) { rowVideos ->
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
                                                        val videoTracks = content.newMusicVideos.map { v ->
                                                            PlayingTrack(
                                                                id = v.id,
                                                                title = v.title,
                                                                artist = formatArtistString(v.artist),
                                                                albumTitle = "Music Video",
                                                                imageUrl = v.imageUrl,
                                                                isExplicit = v.isExplicit,
                                                                isVideo = true
                                                            )
                                                        }
                                                        val startIndex = content.newMusicVideos.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
                                                        PlayerManager.playTracks(videoTracks, startIndex)
                                                    },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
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
                                                        Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
                                                    }
                                                }
                                            }
                                            if (video.artist.isNotEmpty()) {
                                                Text(
                                                    text = video.artist,
                                                    fontSize = 13.sp,
                                                    color = colors.softInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    repeat(videoColumns - rowVideos.size) {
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
private fun NewFeaturedBannerCard(
    banner: JellyfinNewBannerItem,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(315.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (banner.isPlaylist) {
                        PlaylistMenuManager.open(
                            JellyfinPlaylist(
                                id = banner.id,
                                title = banner.title,
                                songCount = banner.songCount,
                                imageUrl = banner.squareCoverUrl ?: banner.bannerUrl
                            )
                        )
                    } else {
                        AlbumMenuManager.open(
                            JellyfinAlbum(
                                id = banner.id,
                                title = banner.title,
                                artist = banner.subtitle.ifEmpty { "Unknown Artist" },
                                imageUrl = banner.squareCoverUrl ?: banner.bannerUrl
                            )
                        )
                    }
                }
            )
    ) {
        Text(
            text = banner.eyebrow,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            color = colors.softInk
        )
        Text(
            text = banner.title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp)
        )
        if (banner.subtitle.isNotEmpty()) {
            Text(
                text = banner.subtitle,
                fontSize = 16.sp,
                color = colors.softInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(205.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceCard)
        ) {
            if (banner.bannerUrl != null) {
                StaticOriginalImage(
                    imageUrl = banner.bannerUrl,
                    contentDescription = banner.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (banner.caption.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.5f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.72f)
                            )
                        )
                )
                Text(
                    text = banner.caption,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                )
            }
        }
    }
}
@Composable
private fun NewTabSongRow(
    track: PlayingTrack,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    val isUnavailableOffline = !PlayerManager.isTrackAvailableForPlayback(track.id)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(alpha = if (isUnavailableOffline) 0.38f else 1f)
            .combinedClickable(
                enabled = !isUnavailableOffline,
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    SongMenuManager.open(track)
                }
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surfaceCard)
            ) {
                if (track.imageUrl != null) {
                    StaticOriginalImage(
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
                    .padding(start = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = track.title,
                        fontSize = 15.5.sp,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.isExplicit) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .size(14.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.ink)
                        ) {
                            Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
                        }
                    }
                }
                Text(
                    text = track.artist,
                    fontSize = 13.5.sp,
                    color = colors.softInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = colors.divider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(start = 60.dp)
            )
        }
    }
}
@Composable
private fun NewThisWeekAlbumCard(
    album: JellyfinAlbum,
    onClick: () -> Unit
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
                    AlbumMenuManager.open(album)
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
                    Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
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
@Composable
private fun UpdatedPlaylistGridCard(
    item: JellyfinNewBannerItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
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
            val cover = item.squareCoverUrl ?: item.bannerUrl
            if (cover != null) {
                StaticOriginalImage(
                    imageUrl = cover,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = item.title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
        Text(
            text = item.subtitle.ifEmpty { "Playlist" },
            fontSize = 13.sp,
            color = colors.softInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
@Composable
private fun NewMusicVideoCard(
    video: JellyfinMusicVideo,
    onClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(245.dp)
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
                    Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
                }
            }
        }
        if (video.artist.isNotEmpty()) {
            Text(
                text = video.artist,
                fontSize = 13.sp,
                color = colors.softInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
