package com.creed.music

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creed.music.ui.theme.AppTheme
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.UUID

data class PendingPlaylistPayload(
    val label: String,
    val directItemIds: List<UUID> = emptyList(),
    val albumIdToExpand: UUID? = null,
    val playlistIdToExpand: UUID? = null
)

object AddToPlaylistManager {
    var pendingPayload by mutableStateOf<PendingPlaylistPayload?>(null)
        private set

    fun openForTrack(track: PlayingTrack) {
        pendingPayload = PendingPlaylistPayload(
            label = track.title,
            directItemIds = listOf(track.id)
        )
    }

    fun openForAlbum(album: JellyfinAlbum) {
        pendingPayload = PendingPlaylistPayload(
            label = album.title,
            albumIdToExpand = album.id
        )
    }

    fun openForPlaylist(playlist: JellyfinPlaylist) {
        pendingPayload = PendingPlaylistPayload(
            label = playlist.title,
            playlistIdToExpand = playlist.id
        )
    }

    fun openForMusicVideo(video: JellyfinMusicVideo) {
        pendingPayload = PendingPlaylistPayload(
            label = video.title,
            directItemIds = listOf(video.id)
        )
    }

    fun dismiss() {
        pendingPayload = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalAddToPlaylistSheet() {
    val payload = AddToPlaylistManager.pendingPayload ?: return
    val colors = AppTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var playlists by remember { mutableStateOf<List<JellyfinPlaylist>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showNewDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    LaunchedEffect(payload) {
        isLoading = true
        playlists = JellyfinManager.getPlaylists()
        isLoading = false
    }

    suspend fun resolveItemIds(): List<UUID> {
        return when {
            payload.directItemIds.isNotEmpty() -> payload.directItemIds
            payload.albumIdToExpand != null -> {
                JellyfinManager.getAlbumDetails(payload.albumIdToExpand)?.tracks?.map { it.id } ?: emptyList()
            }
            payload.playlistIdToExpand != null -> {
                JellyfinManager.getPlaylistDetails(payload.playlistIdToExpand)?.tracks?.map { it.id } ?: emptyList()
            }
            else -> emptyList()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) AddToPlaylistManager.dismiss() },
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 560.dp)
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Add to a Playlist",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
                TextButton(onClick = { AddToPlaylistManager.dismiss() }) {
                    Text(
                        text = "Cancel",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                }
            }

            HorizontalDivider(color = colors.divider, thickness = 0.8.dp)

            if (isLoading || isSubmitting) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    CircularProgressIndicator(color = colors.accent)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    // "+ New Playlist..." Row
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    newPlaylistName = ""
                                    showNewDialog = true
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceCard)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "New Playlist",
                                    tint = colors.accent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = "New Playlist...",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.accent,
                                modifier = Modifier.padding(start = 14.dp)
                            )
                        }
                        HorizontalDivider(
                            color = colors.divider,
                            thickness = 0.8.dp,
                            modifier = Modifier.padding(start = 88.dp)
                        )
                    }

                    // Existing Playlists
                    items(playlists, key = { "picker_pl_${it.id}" }) { playlist ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        isSubmitting = true
                                        val ids = resolveItemIds()
                                        val ok = JellyfinManager.addItemsToPlaylist(playlist.id, ids)
                                        isSubmitting = false
                                        AddToPlaylistManager.dismiss()
                                        Toast.makeText(
                                            context,
                                            if (ok) "Added to ${playlist.title}" else "Could not add to playlist",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceCard)
                            ) {
                                if (playlist.imageUrl != null) {
                                    StaticOriginalImage(
                                        imageUrl = playlist.imageUrl,
                                        contentDescription = playlist.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                        contentDescription = null,
                                        tint = colors.faintInk,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 14.dp)
                            ) {
                                Text(
                                    text = playlist.title,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (playlist.songCount > 0) {
                                    Text(
                                        text = "${playlist.songCount} ${if (playlist.songCount == 1) "song" else "songs"}",
                                        fontSize = 13.5.sp,
                                        color = colors.faintInk,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            color = colors.divider,
                            thickness = 0.8.dp,
                            modifier = Modifier.padding(start = 88.dp)
                        )
                    }
                }
            }
        }
    }
    if (showNewDialog) {
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            containerColor = colors.surfaceCard,
            title = {
                Text("New Playlist", fontWeight = FontWeight.Bold, color = colors.ink)
            },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newPlaylistName.isNotBlank(),
                    onClick = {
                        val title = newPlaylistName.trim()
                        showNewDialog = false
                        scope.launch {
                            isSubmitting = true
                            val ids = resolveItemIds()
                            val ok = JellyfinManager.createPlaylistWithItems(title, ids)
                            isSubmitting = false
                            AddToPlaylistManager.dismiss()
                            Toast.makeText(
                                context,
                                if (ok) "Created $title" else "Could not create playlist",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text("Create", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) {
                    Text("Cancel", color = colors.faintInk)
                }
            }
        )
    }
}
