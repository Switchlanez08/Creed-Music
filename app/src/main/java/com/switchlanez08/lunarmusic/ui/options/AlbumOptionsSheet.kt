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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.AddToQueue
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Verified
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
import java.util.UUID

data class AlbumMenuTarget(
    val id: UUID?,
    val title: String,
    val artist: String,
    val imageUrl: String?,
    val coverColor: Color = Color(0xFF424242),
    val genre: String = "Music",
    val isExplicit: Boolean = false,
    val isFavorite: Boolean = false,
    val isEssential: Boolean = false,
    val onFavoriteChanged: ((Boolean) -> Unit)? = null,
    val onEssentialChanged: ((Boolean) -> Unit)? = null,
    val onAlbumDeleted: (() -> Unit)? = null
)

object AlbumMenuManager {
    var selectedAlbum by mutableStateOf<AlbumMenuTarget?>(null)

    fun open(target: AlbumMenuTarget) {
        selectedAlbum = target
    }

    fun open(album: JellyfinAlbum, coverColor: Color = Color(0xFF424242)) {
        selectedAlbum = AlbumMenuTarget(
            id = album.id,
            title = album.title,
            artist = album.artist,
            imageUrl = album.imageUrl,
            coverColor = coverColor,
            isExplicit = album.isExplicit,
            isFavorite = album.isFavorite,
            isEssential = album.isEssential
        )
    }

    fun dismiss() {
        selectedAlbum = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalAlbumOptionsSheet() {
    val album = AlbumMenuManager.selectedAlbum ?: return
    val colors = AppTheme.colors
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var loadedDetail by remember(album.id, album.title) { mutableStateOf<JellyfinAlbumDetail?>(null) }
    var isFavorite by remember(album.id, album.title) { mutableStateOf(album.isFavorite) }
    var isEssential by remember(album.id, album.title) { mutableStateOf(album.isEssential) }
    var showDeleteConfirm by remember(album.id, album.title) { mutableStateOf(false) }

    if (showDeleteConfirm) {
        val targetId = loadedDetail?.id ?: album.id
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surfaceCard,
            title = {
                Text(
                    text = "Delete Album?",
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
            },
            text = {
                Text(
                    text = "\"${loadedDetail?.title ?: album.title}\" and all of its tracks will be permanently removed from Lunar Music and your Jellyfin server.",
                    color = colors.softInk
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val titleCopy = loadedDetail?.title ?: album.title
                        val onDeletedCb = album.onAlbumDeleted
                        showDeleteConfirm = false
                        AlbumMenuManager.dismiss()
                        if (targetId != null) {
                            JellyfinManager.appScope.launch {
                                val ok = JellyfinManager.deleteAlbumFromLibrary(targetId)
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    if (ok) {
                                        Toast.makeText(context, "Deleted \"$titleCopy\"", Toast.LENGTH_SHORT).show()
                                        onDeletedCb?.invoke()
                                    } else {
                                        Toast.makeText(context, "Could not delete from server (check Jellyfin delete permission)", Toast.LENGTH_SHORT).show()
                                    }
                                }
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

    LaunchedEffect(album.id) {
        if (album.id != null) {
            val detail = JellyfinManager.getAlbumDetails(album.id)
            if (detail != null) {
                loadedDetail = detail
                isFavorite = detail.isFavorite
                isEssential = detail.isEssential
            }
        }
    }

    val displayTitle = loadedDetail?.title ?: album.title
    val displayArtist = loadedDetail?.artistName ?: album.artist
    val displayImageUrl = loadedDetail?.imageUrl ?: album.imageUrl
    val pureGenre = (loadedDetail?.genreAndYear ?: album.genre).substringBefore(" · ")
    val isExplicit = loadedDetail?.isExplicit ?: album.isExplicit

    ModalBottomSheet(
        onDismissRequest = { AlbumMenuManager.dismiss() },
        containerColor = colors.surfaceCard,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            // Header: Static Thumbnail + Title [E] + Artist + Genre
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(album.coverColor)
                ) {
                    if (displayImageUrl != null) {
                        StaticOriginalImage(
                            imageUrl = displayImageUrl,
                            contentDescription = displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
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
                            text = displayTitle,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isExplicit) {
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
                        text = displayArtist,
                        fontSize = 14.sp,
                        color = colors.softInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        text = pureGenre,
                        fontSize = 13.sp,
                        color = colors.faintInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
            }

            HorizontalDivider(color = colors.divider, thickness = 0.8.dp)

            val albumTracks = loadedDetail?.tracks?.map { track ->
                PlayingTrack(
                    id = track.id,
                    title = track.title,
                    artist = track.artist,
                    albumTitle = loadedDetail?.title ?: displayTitle,
                    imageUrl = displayImageUrl,
                    isLossless = track.isLossless,
                    isExplicit = track.isExplicit,
                    losslessLabel = track.losslessLabel
                )
            } ?: emptyList()
            val allDownloaded = albumTracks.isNotEmpty() && albumTracks.all { DownloadManager.isDownloaded(it.id) }

            GlobalAlbumMenuItem(
                iconKey = if (allDownloaded) "action_delete" else "action_download",
                icon = if (allDownloaded) Icons.Outlined.Delete else Icons.Outlined.ArrowDownward,
                label = if (allDownloaded) "Remove Download" else "Download",
                onClick = {
                    val targetId = loadedDetail?.id ?: album.id
                    AlbumMenuManager.dismiss()
                    if (targetId != null) {
                        coroutineScope.launch {
                            val detail = loadedDetail ?: JellyfinManager.getAlbumDetails(targetId)
                            val tracksToHandle = detail?.tracks?.map { track ->
                                PlayingTrack(
                                    id = track.id,
                                    title = track.title,
                                    artist = track.artist,
                                    albumTitle = detail.title,
                                    imageUrl = detail.imageUrl,
                                    isLossless = track.isLossless,
                                    isExplicit = track.isExplicit,
                                    losslessLabel = track.losslessLabel
                                )
                            } ?: emptyList()
                            if (allDownloaded) {
                                DownloadManager.deleteDownloads(tracksToHandle.map { it.id })
                                Toast.makeText(context, "Removed Download", Toast.LENGTH_SHORT).show()
                            } else if (tracksToHandle.isNotEmpty()) {
                                DownloadManager.enqueueTracks(tracksToHandle)
                                Toast.makeText(context, "Downloading ${tracksToHandle.size} songs", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            )
            GlobalAlbumMenuItem(
                iconKey = "action_add",
                icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                label = "Add to a Playlist...",
                onClick = {
                    val targetId = loadedDetail?.id ?: album.id
                    AlbumMenuManager.dismiss()
                    if (targetId != null) {
                        AddToPlaylistManager.openForAlbum(
                            JellyfinAlbum(
                                id = targetId,
                                title = displayTitle,
                                artist = displayArtist,
                                imageUrl = displayImageUrl,
                                isExplicit = isExplicit,
                                isFavorite = isFavorite
                            )
                        )
                    }
                }
            )
            GlobalAlbumMenuItem(
                iconKey = "playback_next",
                icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                label = "Play Next",
                onClick = {
                    val targetId = loadedDetail?.id ?: album.id
                    val cached = loadedDetail
                    AlbumMenuManager.dismiss()
                    if (targetId != null) {
                        JellyfinManager.appScope.launch {
                            val detail = cached ?: JellyfinManager.getAlbumDetails(targetId)
                            val tracks = detail?.tracks?.map { track ->
                                PlayingTrack(
                                    id = track.id,
                                    title = track.title,
                                    artist = track.artist,
                                    albumTitle = detail.title,
                                    imageUrl = detail.imageUrl,
                                    isLossless = track.isLossless,
                                    isExplicit = track.isExplicit,
                                    losslessLabel = track.losslessLabel
                                )
                            } ?: emptyList()
                            if (tracks.isNotEmpty()) {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    PlayerManager.playNext(tracks)
                                    Toast.makeText(context, "Playing Next", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            )
            GlobalAlbumMenuItem(
                iconKey = "action_add",
                icon = Icons.Outlined.AddToQueue,
                label = "Add to Queue",
                onClick = {
                    val targetId = loadedDetail?.id ?: album.id
                    val cached = loadedDetail
                    AlbumMenuManager.dismiss()
                    if (targetId != null) {
                        JellyfinManager.appScope.launch {
                            val detail = cached ?: JellyfinManager.getAlbumDetails(targetId)
                            val tracks = detail?.tracks?.map { track ->
                                PlayingTrack(
                                    id = track.id,
                                    title = track.title,
                                    artist = track.artist,
                                    albumTitle = detail.title,
                                    imageUrl = detail.imageUrl,
                                    isLossless = track.isLossless,
                                    isExplicit = track.isExplicit,
                                    losslessLabel = track.losslessLabel
                                )
                            } ?: emptyList()
                            if (tracks.isNotEmpty()) {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    PlayerManager.addToQueue(tracks)
                                    Toast.makeText(context, "Added to Queue", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            )
            GlobalAlbumMenuItem(
                iconKey = "action_share",
                icon = Icons.Outlined.Share,
                label = "Share Album",
                onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, "$displayTitle by $displayArtist")
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share Album"))
                    AlbumMenuManager.dismiss()
                }
            )
            GlobalAlbumMenuItem(
                iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                label = if (isFavorite) "Favourited" else "Favourite",
                iconTint = colors.ink,
                onClick = {
                    val targetId = loadedDetail?.id ?: album.id
                    if (targetId != null) {
                        val newState = !isFavorite
                        isFavorite = newState
                        album.onFavoriteChanged?.invoke(newState)
                        coroutineScope.launch {
                            val success = JellyfinManager.setFavorite(targetId, newState)
                            if (!success) {
                                isFavorite = !newState
                                album.onFavoriteChanged?.invoke(!newState)
                                Toast.makeText(context, "Could not update favourite on server", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    if (newState) "Added to Favourites" else "Removed from Favourites",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                    AlbumMenuManager.dismiss()
                }
            )
            GlobalAlbumMenuItem(
                iconKey = "playback_essential",
                icon = if (isEssential) Icons.Filled.Verified else Icons.Outlined.Verified,
                label = if (isEssential) "Essential Album" else "Mark as Essential",
                iconTint = if (isEssential) colors.accent else colors.ink,
                onClick = {
                    val targetId = loadedDetail?.id ?: album.id
                    if (targetId != null) {
                        val newState = !isEssential
                        isEssential = newState
                        album.onEssentialChanged?.invoke(newState)
                        JellyfinManager.appScope.launch {
                            val success = JellyfinManager.toggleAlbumEssential(targetId, newState)
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                if (success) {
                                    Toast.makeText(
                                        context,
                                        if (newState) "Marked as Essential Album" else "Removed from Essential Albums",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(context, "Could not update Essential tag", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                    AlbumMenuManager.dismiss()
                }
            )
            if ((loadedDetail?.id ?: album.id) != null) {
                HorizontalDivider(
                    color = colors.divider,
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                GlobalAlbumMenuItem(
                    iconKey = "action_delete",
                    icon = Icons.Outlined.Delete,
                    label = "Delete from Library",
                    iconTint = Color(0xFFFF453A),
                    labelColor = Color(0xFFFF453A),
                    onClick = { showDeleteConfirm = true }
                )
            }
        }
    }
}
@Composable
private fun GlobalAlbumMenuItem(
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
