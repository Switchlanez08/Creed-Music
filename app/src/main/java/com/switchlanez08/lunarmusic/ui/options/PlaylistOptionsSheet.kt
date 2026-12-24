package com.switchlanez08.lunarmusic

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AddToQueue
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.launch

object PlaylistMenuManager {
    var selectedPlaylist by mutableStateOf<JellyfinPlaylist?>(null)

    fun open(playlist: JellyfinPlaylist) {
        selectedPlaylist = playlist
    }

    fun dismiss() {
        selectedPlaylist = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalPlaylistOptionsSheet() {
    var editingPlaylistData by remember {
        mutableStateOf<Triple<JellyfinPlaylist, String, Pair<List<String>, SmartPlaylistConfig?>>?>(null)
    }

    editingPlaylistData?.let { (targetPl, initialDesc, tagsAndConfig) ->
        SmartPlaylistCreatorSheet(
            existingPlaylistId = targetPl.id,
            initialTitle = targetPl.title,
            initialDescription = initialDesc,
            initialImageUrl = targetPl.imageUrl,
            initialTags = tagsAndConfig.first,
            initialSmartConfig = tagsAndConfig.second,
            onDismiss = { editingPlaylistData = null },
            onSaved = { editingPlaylistData = null }
        )
    }

    val playlist = PlaylistMenuManager.selectedPlaylist ?: return
    val colors = AppTheme.colors
    val context = LocalContext.current
    val appScope = JellyfinManager.appScope
    var isFavorite by remember(playlist.id) { mutableStateOf(JellyfinManager.isTrackFavorite(playlist.id)) }
    var showDeleteConfirm by remember(playlist.id) { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(playlist.id) {
        isFavorite = JellyfinManager.syncTrackFavoriteStatus(playlist.id)
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surfaceGrouped,
            title = {
                Text(
                    text = "Delete Playlist?",
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
            },
            text = {
                Text(
                    text = "\"${playlist.title}\" will be permanently deleted from your Jellyfin server and this device.",
                    color = colors.softInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = playlist
                        showDeleteConfirm = false
                        PlaylistMenuManager.dismiss()
                        appScope.launch {
                            val ok = JellyfinManager.deletePlaylist(target.id)
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                Toast.makeText(
                                    context,
                                    if (ok) "Deleted \"${target.title}\"" else "Could not delete playlist on server",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(
                        text = "Delete",
                        color = Color(0xFFFF453A),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = colors.ink)
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = { PlaylistMenuManager.dismiss() },
        containerColor = colors.surfaceCard,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            // Header: Static Thumbnail with Play Overlay + Title + Song Count
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.pillFill)
                        .clickable {
                            val targetId = playlist.id
                            PlaylistMenuManager.dismiss()
                            appScope.launch {
                                val detail = JellyfinManager.getPlaylistDetails(targetId)
                                if (detail != null && detail.tracks.isNotEmpty()) {
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        PlayerManager.playTracks(detail.tracks, 0)
                                    }
                                }
                            }
                        }
                ) {
                    if (playlist.imageUrl != null) {
                        StaticOriginalImage(
                            imageUrl = playlist.imageUrl,
                            contentDescription = playlist.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        PackableIcon(
                            iconKey = "lib_playlists",
                            contentDescription = null,
                            tint = colors.softInk,
                            fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.78f))
                    ) {
                        PackableIcon(
                            iconKey = "playback_play",
                            contentDescription = "Play Playlist",
                            tint = Color(0xFF1C1C1E),
                            fallbackVector = Icons.Filled.PlayArrow,
                            modifier = Modifier.size(18.dp)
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
                        fontWeight = FontWeight.Bold,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${playlist.songCount} ${if (playlist.songCount == 1) "song" else "songs"}",
                        fontSize = 14.sp,
                        color = colors.softInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = colors.divider, thickness = 0.8.dp)

            PlaylistOptionMenuItem(
                iconKey = "action_download",
                icon = Icons.Outlined.ArrowDownward,
                label = "Download",
                onClick = {
                    val targetPlaylist = playlist
                    PlaylistMenuManager.dismiss()
                    appScope.launch {
                        val detail = JellyfinManager.getPlaylistDetails(targetPlaylist.id)
                        if (detail != null && detail.tracks.isNotEmpty()) {
                            DownloadManager.enqueueTracks(detail.tracks)
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                Toast.makeText(context, "Downloading ${detail.tracks.size} songs", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            )

            PlaylistOptionMenuItem(
                iconKey = "action_add",
                icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                label = "Add to a Playlist...",
                onClick = {
                    val target = playlist
                    PlaylistMenuManager.dismiss()
                    AddToPlaylistManager.openForPlaylist(target)
                }
            )
            PlaylistOptionMenuItem(
                iconKey = "playback_next",
                icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                label = "Play Next",
                onClick = {
                    val targetId = playlist.id
                    PlaylistMenuManager.dismiss()
                    appScope.launch {
                        val detail = JellyfinManager.getPlaylistDetails(targetId)
                        if (detail != null && detail.tracks.isNotEmpty()) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                PlayerManager.playNext(detail.tracks)
                                Toast.makeText(context, "Playing Next", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            )
            PlaylistOptionMenuItem(
                iconKey = "action_add",
                icon = Icons.Outlined.AddToQueue,
                label = "Add to Queue",
                onClick = {
                    val targetId = playlist.id
                    PlaylistMenuManager.dismiss()
                    appScope.launch {
                        val detail = JellyfinManager.getPlaylistDetails(targetId)
                        if (detail != null && detail.tracks.isNotEmpty()) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                PlayerManager.addToQueue(detail.tracks)
                                Toast.makeText(context, "Added to Queue", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            )
            PlaylistOptionMenuItem(
                iconKey = "action_share",
                icon = Icons.Outlined.Share,
                label = "Share Playlist",
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, playlist.title)
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share Playlist"))
                    PlaylistMenuManager.dismiss()
                }
            )
            PlaylistOptionMenuItem(
                iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                label = if (isFavorite) "Favourited" else "Favourite",
                iconTint = colors.ink,
                onClick = {
                    val targetId = playlist.id
                    val newState = !isFavorite
                    isFavorite = newState
                    PlaylistMenuManager.dismiss()
                    appScope.launch {
                        val success = JellyfinManager.setFavorite(targetId, newState)
                        if (!success) {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                Toast.makeText(context, "Could not update favourite on server", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            )

            HorizontalDivider(
                color = colors.divider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            PlaylistOptionMenuItem(
                iconKey = "action_edit",
                icon = Icons.Outlined.Edit,
                label = "Edit Playlist",
                onClick = {
                    val target = playlist
                    PlaylistMenuManager.dismiss()
                    appScope.launch {
                        val meta = JellyfinManager.getPlaylistEditMetadata(target.id)
                        val detail = JellyfinManager.getPlaylistDetails(target.id, forceNetwork = false)
                        val desc = meta?.first ?: detail?.overview.orEmpty()
                        val tags = meta?.second.orEmpty()
                        val config = meta?.third
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            editingPlaylistData = Triple(target, desc, tags to config)
                        }
                    }
                }
            )

            PlaylistOptionMenuItem(
                iconKey = "action_delete",
                icon = Icons.Outlined.DeleteOutline,
                label = "Delete Playlist",
                iconTint = Color(0xFFFF453A),
                onClick = {
                    showDeleteConfirm = true
                }
            )
        }
    }
}
@Composable
private fun PlaylistOptionMenuItem(
    iconKey: String,
    icon: ImageVector,
    label: String,
    iconTint: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val actualIconTint = if (iconTint == Color.Unspecified) colors.ink else iconTint
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 22.dp, vertical = 13.dp)
    ) {
        PackableIcon(
            iconKey = iconKey,
            contentDescription = label,
            tint = actualIconTint,
            fallbackVector = icon,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            color = AppTheme.colors.ink
        )
    }
}
