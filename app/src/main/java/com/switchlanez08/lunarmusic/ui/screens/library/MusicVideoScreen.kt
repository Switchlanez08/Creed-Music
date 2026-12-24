package com.switchlanez08.lunarmusic

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicVideo
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.res.Configuration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme

@Composable
fun MusicVideoScreen(
    onBackClick: () -> Unit,
    downloadedOnly: Boolean = false
) {
    val colors = AppTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var videos by remember { mutableStateOf<List<JellyfinMusicVideo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(downloadedOnly, LibrarySyncManager.syncVersion, DownloadManager.downloadedTracks.size) {
        videos = if (downloadedOnly) {
            DownloadManager.downloadedTracks.values
                .filter { it.isVideo }
                .map { t ->
                    JellyfinMusicVideo(
                        id = t.id,
                        title = t.title,
                        artist = t.artist,
                        year = "",
                        imageUrl = t.imageUrl,
                        isExplicit = t.isExplicit
                    )
                }
                .sortedBy { it.title.lowercase() }
        } else {
            JellyfinManager.getMusicVideos()
        }
        isLoading = false
    }

    val filteredVideos = remember(videos, searchQuery) {
        if (searchQuery.isBlank()) videos
        else videos.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                    it.artist.contains(searchQuery, ignoreCase = true)
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val videoColumns = if (isLandscape) 3 else 2
    val chunkedVideos = remember(filteredVideos, videoColumns) { filteredVideos.chunked(videoColumns) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun playVideosAt(list: List<JellyfinMusicVideo>, startIndex: Int) {
        if (list.isEmpty()) return
        val tracks = list.map { v ->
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
        PlayerManager.playTracks(tracks, startIndex.coerceIn(0, tracks.lastIndex))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        if (!hideBackButton) {
            IconButton(
                onClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    onBackClick()
                },
                modifier = Modifier.padding(start = 8.dp, top = 8.dp)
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
            text = "Music Videos",
            fontSize = 34.sp,
            fontWeight = FontWeight(900),
            color = colors.ink,
            modifier = Modifier.padding(
                start = 16.dp,
                top = if (hideBackButton) 16.dp else 4.dp,
                bottom = 12.dp
            )
        )

        TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search in Music Videos", color = colors.softInk) },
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
                item(key = "play_shuffle_header") {
                    PlayShuffleRow(
                        onPlayClick = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            playVideosAt(filteredVideos, 0)
                        },
                        onShuffleClick = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            playVideosAt(filteredVideos.shuffled(), 0)
                        }
                    )
                }

                itemsIndexed(
                    items = chunkedVideos,
                    key = { _, rowVideos -> rowVideos.first().id }
                ) { rowIndex, rowVideos ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isLandscape) 24.dp else 16.dp, vertical = 8.dp)
                    ) {
                        rowVideos.forEachIndexed { colIndex, video ->
                            LibraryMusicVideoCard(
                                video = video,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    playVideosAt(filteredVideos, rowIndex * videoColumns + colIndex)
                                },
                                onLongClick = { MusicVideoMenuManager.open(video) }
                            )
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

@Composable
private fun LibraryMusicVideoCard(
    video: JellyfinMusicVideo,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    val formattedArtist = remember(video.artist) { formatArtistString(video.artist) }
    val isUnavailableOffline = !PlayerManager.isTrackAvailableForPlayback(video.id)

    Column(
        modifier = modifier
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
        Box(
            contentAlignment = Alignment.Center,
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
            } else {
                com.switchlanez08.lunarmusic.PackableIcon(
                    iconKey = "lib_music_videos",
                    contentDescription = null,
                    tint = colors.softInk,
                    fallbackVector = Icons.Filled.MusicVideo,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Text(
                text = video.title,
                fontSize = 15.sp,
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
                        text = "E",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.background
                    )
                }
            }
        }
        Text(
            text = formattedArtist,
            fontSize = 14.sp,
            color = colors.softInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
