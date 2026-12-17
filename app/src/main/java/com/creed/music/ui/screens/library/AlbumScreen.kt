package com.creed.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creed.music.ui.theme.AppTheme

@Composable
fun AlbumScreen(
    onBackClick: () -> Unit,
    onAlbumClick: (JellyfinAlbum) -> Unit = {},
    downloadedOnly: Boolean = false
) {
    val colors = AppTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var albums by remember { mutableStateOf<List<JellyfinAlbum>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(downloadedOnly, LibrarySyncManager.syncVersion) {
        if (downloadedOnly) {
            albums = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val downloadedIds = DownloadManager.getDownloadedTrackIds().toSet()
                if (downloadedIds.isEmpty()) return@withContext emptyList()
                val dao = if (LibrarySyncManager.isReady()) LibrarySyncManager.dao() else null
                if (dao != null) {
                    val downloadedTracks = dao.getAllTracksOnce()
                        .filter { runCatching { java.util.UUID.fromString(it.id) in downloadedIds }.getOrDefault(false) }
                    val downloadedAlbumTitles = downloadedTracks
                        .map { it.albumTitle.trim().lowercase() }
                        .toSet()

                    val matchedAlbums = dao.getAllAlbumsOnce()
                        .filter { it.title.trim().lowercase() in downloadedAlbumTitles }
                        .mapNotNull { entity ->
                            val uuid = runCatching { java.util.UUID.fromString(entity.id) }.getOrNull() ?: return@mapNotNull null
                            JellyfinAlbum(
                                id = uuid,
                                title = entity.title,
                                artist = entity.artistName,
                                imageUrl = entity.imageUrl,
                                isExplicit = entity.isExplicit
                            )
                        }
                        .sortedBy { it.title.lowercase() }

                    if (matchedAlbums.isNotEmpty()) return@withContext matchedAlbums
                }

                val allAlbums = JellyfinManager.getAlbums(recentlyAdded = false)
                val downloadedAlbumTitles = JellyfinManager.getAllSongs()
                    .filter { it.id in downloadedIds }
                    .map { it.albumTitle.trim().lowercase() }
                    .toSet()
                allAlbums.filter { it.title.trim().lowercase() in downloadedAlbumTitles }
            }
        } else {
            albums = JellyfinManager.getAlbums(recentlyAdded = false)
        }
        isLoading = false
    }

    val filteredAlbums = remember(albums, searchQuery) {
        if (searchQuery.isBlank()) albums
        else albums.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                    it.artist.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // 1. STATIC HEADER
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
            text = "Albums",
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
            placeholder = { Text("Search in Albums", color = colors.softInk) },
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

        // 2. SCROLLING CONTENT (Play/Shuffle + Real Jellyfin Albums)
        if (isLoading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(color = colors.ink)
            }
        } else {
            val scope = rememberCoroutineScope()
            fun playFilteredAlbums(shuffled: Boolean) {
                if (filteredAlbums.isEmpty()) return
                scope.launch {
                    val albumIds = filteredAlbums.map { it.id.toString() }.toSet()
                    val downloadedIds = if (downloadedOnly) DownloadManager.getDownloadedTrackIds().toSet() else emptySet()
                    val tracks = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val allSongs = JellyfinManager.getAllSongs()
                        val matching = allSongs.filter { track ->
                            val inAlbum = track.albumId?.toString() in albumIds ||
                                    filteredAlbums.any {
                                        it.title.equals(track.albumTitle, ignoreCase = true) &&
                                                track.artist.contains(it.artist, ignoreCase = true)
                                    }
                            inAlbum && (!downloadedOnly || track.id in downloadedIds)
                        }
                        if (shuffled) matching.shuffled() else matching
                    }
                    if (tracks.isNotEmpty()) {
                        if (shuffled && !PlayerManager.isShuffleEnabled) {
                            PlayerManager.toggleShuffle()
                        }
                        PlayerManager.playTracks(tracks, 0)
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(bottom = 170.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    PlayShuffleRow(
                        onPlayClick = { playFilteredAlbums(shuffled = false) },
                        onShuffleClick = { playFilteredAlbums(shuffled = true) }
                    )
                }

                items(filteredAlbums.chunked(2)) { pair ->
                    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
                    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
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
                            onClick = {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                onAlbumClick(firstAlbum)
                            },
                            onLongClick = { AlbumMenuManager.open(firstAlbum) }
                        )
                        if (secondAlbum != null) {
                            LibraryAlbumCard(
                                title = secondAlbum.title,
                                artist = secondAlbum.artist,
                                imageUrl = secondAlbum.imageUrl,
                                isExplicit = secondAlbum.isExplicit,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onAlbumClick(secondAlbum)
                                },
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
fun PlayShuffleRow(
    onPlayClick: () -> Unit = {},
    onShuffleClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Button(
            onClick = onPlayClick,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.surfaceCard,
                contentColor = colors.ink
            ),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Play",
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Play",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp)
            )
        }

        Button(
            onClick = onShuffleClick,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.surfaceCard,
                contentColor = colors.ink
            ),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = "Shuffle",
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Shuffle",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}
