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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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

object MusicVideoMenuManager {
    var selectedVideo by mutableStateOf<JellyfinMusicVideo?>(null)

    fun open(video: JellyfinMusicVideo) {
        selectedVideo = video
    }

    fun dismiss() {
        selectedVideo = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalMusicVideoOptionsSheet() {
    val video = MusicVideoMenuManager.selectedVideo ?: return
    val colors = AppTheme.colors
    val context = LocalContext.current
    val appScope = JellyfinManager.appScope
    var isFavorite by remember(video.id) { mutableStateOf(JellyfinManager.isTrackFavorite(video.id)) }

    androidx.compose.runtime.LaunchedEffect(video.id) {
        isFavorite = JellyfinManager.syncTrackFavoriteStatus(video.id)
    }

    ModalBottomSheet(
        onDismissRequest = { MusicVideoMenuManager.dismiss() },
        containerColor = colors.surfaceCard,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            // Header: 16:9 Video Thumbnail with Play Overlay + Title [E] + Artist
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        PlayerManager.playTracks(
                            listOf(
                                PlayingTrack(
                                    id = video.id,
                                    title = video.title,
                                    artist = formatArtistString(video.artist),
                                    albumTitle = "Music Video",
                                    imageUrl = video.imageUrl,
                                    isLossless = false,
                                    isExplicit = video.isExplicit,
                                    isVideo = true
                                )
                            ),
                            0
                        )
                        MusicVideoMenuManager.dismiss()
                    }
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(96.dp)
                        .height(54.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.pillFill)
                ) {
                    if (video.imageUrl != null) {
                        StaticOriginalImage(
                            imageUrl = video.imageUrl,
                            contentDescription = video.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.8f))
                    ) {
                        PackableIcon(
                            iconKey = "playback_play",
                            contentDescription = "Play Video",
                            tint = Color(0xFF1C1C1E),
                            fallbackVector = Icons.Filled.PlayArrow,
                            modifier = Modifier.size(16.dp)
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
                            text = video.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (video.isExplicit) {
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
                    if (video.artist.isNotEmpty()) {
                        Text(
                            text = video.artist,
                            fontSize = 14.sp,
                            color = colors.softInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.divider, thickness = 0.8.dp)

            MusicVideoOptionMenuItem(
                iconKey = "action_add",
                icon = Icons.Outlined.Add,
                label = "Add to Library",
                onClick = {
                    Toast.makeText(context, "Added to Library", Toast.LENGTH_SHORT).show()
                    MusicVideoMenuManager.dismiss()
                }
            )
            MusicVideoOptionMenuItem(
                iconKey = "action_add",
                icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                label = "Add to a Playlist...",
                onClick = {
                    val target = video
                    MusicVideoMenuManager.dismiss()
                    AddToPlaylistManager.openForMusicVideo(target)
                }
            )
            MusicVideoOptionMenuItem(
                iconKey = "playback_next",
                icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                label = "Play Next",
                onClick = {
                    val asTrack = PlayingTrack(
                        id = video.id,
                        title = video.title,
                        artist = formatArtistString(video.artist),
                        albumTitle = "Music Video",
                        imageUrl = video.imageUrl,
                        isLossless = false,
                        isExplicit = video.isExplicit,
                        isVideo = true
                    )
                    PlayerManager.playNext(listOf(asTrack))
                    Toast.makeText(context, "Playing Next", Toast.LENGTH_SHORT).show()
                    MusicVideoMenuManager.dismiss()
                }
            )
            MusicVideoOptionMenuItem(
                iconKey = "action_share",
                icon = Icons.Outlined.Share,
                label = "Share Video",
                onClick = {
                    val shareText = if (video.artist.isNotEmpty()) "${video.title} by ${video.artist}" else video.title
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share Video"))
                    MusicVideoMenuManager.dismiss()
                }
            )
            MusicVideoOptionMenuItem(
                iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                label = if (isFavorite) "Favourited" else "Favourite",
                iconTint = colors.ink,
                onClick = {
                    val targetId = video.id
                    val newState = !isFavorite
                    isFavorite = newState
                    MusicVideoMenuManager.dismiss()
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
            MusicVideoOptionMenuItem(
                iconKey = "action_thumb_down",
                icon = Icons.Outlined.ThumbDown,
                label = "Suggest Less",
                onClick = { MusicVideoMenuManager.dismiss() }
            )
        }
    }
}
@Composable
private fun MusicVideoOptionMenuItem(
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
            .padding(horizontal = 22.dp, vertical = 14.dp)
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
