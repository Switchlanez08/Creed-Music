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
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.AddToQueue
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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

object SongMenuManager {
    var selectedSong by mutableStateOf<PlayingTrack?>(null)

    fun open(track: PlayingTrack) {
        selectedSong = track
    }

    fun dismiss() {
        selectedSong = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSongOptionsSheet(
    hideQueueActions: Boolean = false
) {
    val song = SongMenuManager.selectedSong ?: return
    val colors = AppTheme.colors
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isFavorite by remember(song.id) { mutableStateOf(JellyfinManager.isTrackFavorite(song.id)) }
    var showDeleteConfirm by remember(song.id) { mutableStateOf(false) }

    if (showDeleteConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surfaceCard,
            title = {
                Text(
                    text = "Delete Song?",
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
            },
            text = {
                Text(
                    text = "\"${song.title}\" will be permanently removed from Lunar Music and your Jellyfin server.",
                    color = colors.softInk
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val targetSong = song
                        showDeleteConfirm = false
                        SongMenuManager.dismiss()
                        JellyfinManager.appScope.launch {
                            val ok = JellyfinManager.deleteSongFromLibrary(targetSong.id, targetSong.albumId)
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                Toast.makeText(
                                    context,
                                    if (ok) "Deleted \"${targetSong.title}\"" else "Could not delete from server (check Jellyfin delete permission)",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                ) {
                    Text("Delete", color = Color(0xFFFF453A), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = colors.ink)
                }
            }
        )
    }

    LaunchedEffect(song.id) {
        isFavorite = JellyfinManager.syncTrackFavoriteStatus(song.id)
    }

    val downloadState = DownloadManager.trackStates[song.id]
        ?: if (DownloadManager.isDownloaded(song.id)) TrackDownloadState.Downloaded else TrackDownloadState.NotDownloaded

    ModalBottomSheet(
        onDismissRequest = { SongMenuManager.dismiss() },
        containerColor = colors.surfaceCard,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            // Header: Static Cover With Play Overlay + Title [E] + Artist + Album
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
                            PlayerManager.playTracks(listOf(song), 0)
                            SongMenuManager.dismiss()
                        }
                ) {
                    if (song.imageUrl != null) {
                        StaticOriginalImage(
                            imageUrl = song.imageUrl,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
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
                            contentDescription = "Play",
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = song.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (song.isExplicit) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .padding(start = 6.dp)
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
                        text = song.artist,
                        fontSize = 14.sp,
                        color = colors.softInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        text = song.albumTitle,
                        fontSize = 13.sp,
                        color = colors.faintInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
            }

            HorizontalDivider(color = colors.divider, thickness = 0.8.dp)

            // 1. Download / Remove Download
            when (downloadState) {
                is TrackDownloadState.Downloaded -> {
                    SongOptionMenuItem(
                        iconKey = "action_delete",
                        icon = Icons.Outlined.DeleteOutline,
                        label = "Remove Download",
                        onClick = {
                            DownloadManager.deleteDownload(song.id)
                            Toast.makeText(context, "Removed Download", Toast.LENGTH_SHORT).show()
                            SongMenuManager.dismiss()
                        }
                    )
                }
                is TrackDownloadState.Queued,
                is TrackDownloadState.Downloading -> {
                    SongOptionMenuItem(
                        iconKey = "action_download",
                        icon = Icons.Outlined.Download,
                        label = "Downloading...",
                        onClick = { SongMenuManager.dismiss() }
                    )
                }
                is TrackDownloadState.NotDownloaded -> {
                    SongOptionMenuItem(
                        iconKey = "action_download",
                        icon = Icons.Outlined.Download,
                        label = "Download",
                        onClick = {
                            DownloadManager.init(context)
                            DownloadManager.enqueueTrack(song)
                            Toast.makeText(context, "Downloading ${song.title}", Toast.LENGTH_SHORT).show()
                            SongMenuManager.dismiss()
                        }
                    )
                }
            }

            // 2. Add to a Playlist...
            SongOptionMenuItem(
                iconKey = "action_add",
                icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                label = "Add to a Playlist...",
                onClick = {
                    val target = song
                    SongMenuManager.dismiss()
                    AddToPlaylistManager.openForTrack(target)
                }
            )

            if (!hideQueueActions) {
                // 3. Play Next
                SongOptionMenuItem(
                    iconKey = "playback_next",
                    icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                    label = "Play Next",
                    onClick = {
                        PlayerManager.playNext(listOf(song))
                        Toast.makeText(context, "Playing Next", Toast.LENGTH_SHORT).show()
                        SongMenuManager.dismiss()
                    }
                )
                // 3b. Add to Queue
                SongOptionMenuItem(
                    iconKey = "action_add",
                    icon = Icons.Outlined.AddToQueue,
                    label = "Add to Queue",
                    onClick = {
                        PlayerManager.addToQueue(listOf(song))
                        Toast.makeText(context, "Added to Queue", Toast.LENGTH_SHORT).show()
                        SongMenuManager.dismiss()
                    }
                )
            }
            // 4. Share Song
            SongOptionMenuItem(
                iconKey = "action_share",
                icon = Icons.Outlined.Share,
                label = "Share Song",
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, "${song.title} by ${song.artist}")
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share Song"))
                    SongMenuManager.dismiss()
                }
            )
            // 5. Create Station
            SongOptionMenuItem(
                iconKey = "playback_radio",
                icon = Icons.Filled.Sensors,
                label = "Create Station",
                onClick = {
                    val seedSong = song
                    SongMenuManager.dismiss()
                    Toast.makeText(context, "Starting ${seedSong.title} Station...", Toast.LENGTH_SHORT).show()
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                        val mixTracks = JellyfinManager.getInstantMixTracks(seedSong.id, limit = 25)
                        val stationQueue = listOf(seedSong) + mixTracks
                        PlayerManager.playTracks(stationQueue, 0)
                    }
                }
            )
            // 6. Favourite
            SongOptionMenuItem(
                iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                label = if (isFavorite) "Favourited" else "Favourite",
                iconTint = colors.ink,
                onClick = {
                    val newState = !isFavorite
                    isFavorite = newState
                    coroutineScope.launch {
                        val success = JellyfinManager.setFavorite(song.id, newState)
                        if (!success) {
                            isFavorite = !newState
                            Toast.makeText(context, "Could not update favourite on server", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(
                                context,
                                if (newState) "Added to Favourites" else "Removed from Favourites",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    SongMenuManager.dismiss()
                }
            )
            HorizontalDivider(
                color = colors.divider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(vertical = 4.dp)
            )
            SongOptionMenuItem(
                iconKey = "action_delete",
                icon = Icons.Outlined.DeleteOutline,
                label = "Delete from Library",
                iconTint = Color(0xFFFF453A),
                labelColor = Color(0xFFFF453A),
                onClick = { showDeleteConfirm = true }
            )
        }
    }
}
@Composable
private fun SongOptionMenuItem(
    iconKey: String,
    icon: ImageVector,
    label: String,
    iconTint: Color = Color.Unspecified,
    labelColor: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val actualIconTint = if (iconTint == Color.Unspecified) colors.ink else iconTint
    val actualLabelColor = if (labelColor == Color.Unspecified) colors.ink else labelColor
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
            color = actualLabelColor
        )
    }
}

