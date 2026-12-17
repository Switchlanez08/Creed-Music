package com.creed.music

import android.widget.Toast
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creed.music.ui.theme.AppTheme

@Composable
fun SongScreen(
    onBackClick: () -> Unit,
    downloadedOnly: Boolean = false
) {
    val colors = AppTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var songs by remember { mutableStateOf<List<PlayingTrack>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(downloadedOnly, LibrarySyncManager.syncVersion) {
        if (downloadedOnly) {
            songs = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val downloadedIds = DownloadManager.getDownloadedTrackIds().toSet()
                if (downloadedIds.isEmpty()) return@withContext emptyList()
                val dao = if (LibrarySyncManager.isReady()) LibrarySyncManager.dao() else null
                val localTracks = dao?.getAllTracksOnce()
                    ?.filter { runCatching { java.util.UUID.fromString(it.id) in downloadedIds }.getOrDefault(false) }
                    ?.mapNotNull { entity ->
                        val uuid = runCatching { java.util.UUID.fromString(entity.id) }.getOrNull() ?: return@mapNotNull null
                        PlayingTrack(
                            id = uuid,
                            title = entity.title,
                            artist = entity.artist,
                            albumTitle = entity.albumTitle,
                            imageUrl = entity.imageUrl,
                            isLossless = entity.isLossless,
                            losslessLabel = entity.losslessLabel,
                            isExplicit = entity.isExplicit
                        )
                    }
                    ?.sortedBy { it.title.lowercase() }
                    .orEmpty()

                localTracks.ifEmpty {
                    JellyfinManager.getAllSongs().filter { it.id in downloadedIds }
                }
            }
        } else {
            songs = JellyfinManager.getAllSongs()
        }
        isLoading = false
    }

    val filteredSongs = remember(songs, searchQuery) {
        if (searchQuery.isBlank()) songs
        else songs.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                    it.artist.contains(searchQuery, ignoreCase = true) ||
                    it.albumTitle.contains(searchQuery, ignoreCase = true)
        }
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
                onClick = onBackClick,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.ink
                )
            }
        }

        Text(
            text = "Songs",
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
            placeholder = { Text("Search in Songs", color = colors.softInk) },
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
                item {
                    PlayShuffleRow(
                        onPlayClick = {
                            if (filteredSongs.isNotEmpty()) {
                                PlayerManager.playTracks(filteredSongs, 0)
                            }
                        },
                        onShuffleClick = {
                            if (filteredSongs.isNotEmpty()) {
                                PlayerManager.playTracks(filteredSongs.shuffled(), 0)
                            }
                        }
                    )
                }

                itemsIndexed(filteredSongs, key = { index, track -> "${track.id}_$index" }) { index, track ->
                    val focusManager = LocalFocusManager.current
                    val keyboardController = LocalSoftwareKeyboardController.current
                    LibrarySongRow(
                        track = track,
                        isCurrentTrack = PlayerManager.currentTrack?.id == track.id,
                        onClick = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            PlayerManager.playTracks(filteredSongs, index)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SwipeableSongRow(
    track: PlayingTrack,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = AppTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    PlayerManager.playNext(listOf(track))
                    Toast.makeText(context, "Playing Next", Toast.LENGTH_SHORT).show()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    PlayerManager.addToQueue(listOf(track))
                    Toast.makeText(context, "Added to Queue", Toast.LENGTH_SHORT).show()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.25f }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier.fillMaxWidth(),
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val isPlayNext = direction == SwipeToDismissBoxValue.StartToEnd
            val isAddToQueue = direction == SwipeToDismissBoxValue.EndToStart
            val bgColor = when {
                isPlayNext || isAddToQueue -> colors.surfaceCard
                else -> Color.Transparent
            }
            val alignment = if (isPlayNext) Alignment.CenterStart else Alignment.CenterEnd

            Box(
                contentAlignment = alignment,
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 22.dp)
            ) {
                if (isPlayNext) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = "Play Next",
                            tint = colors.ink,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Play Next",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ink,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                } else if (isAddToQueue) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Add to Queue",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ink,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = "Add to Queue",
                            tint = colors.ink,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.background)
        ) {
            content()
        }
    }
}

@Composable
fun LibrarySongRow(
    track: PlayingTrack,
    isCurrentTrack: Boolean,
    onClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current

    SwipeableSongRow(track = track) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        SongMenuManager.open(track)
                    }
                )
        ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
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
                if (isCurrentTrack) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Equalizer,
                            contentDescription = "Playing",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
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
                        fontSize = 16.sp,
                        fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Normal,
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
                                .size(15.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.ink)
                        ) {
                            Text(
                                text = "E",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.background
                            )
                        }
                    }
                }
                Text(
                    text = track.artist,
                    fontSize = 14.sp,
                    color = colors.softInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            TrackDownloadBadge(
                trackId = track.id,
                modifier = Modifier.padding(start = 10.dp)
            )
        }
            HorizontalDivider(
                color = colors.divider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(start = 76.dp)
            )
        }
    }
}
