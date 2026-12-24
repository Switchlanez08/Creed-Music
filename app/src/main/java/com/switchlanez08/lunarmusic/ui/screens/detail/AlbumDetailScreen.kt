package com.switchlanez08.lunarmusic

import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import com.switchlanez08.lunarmusic.ui.theme.LocalAppColors
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    albumId: UUID? = null,
    albumTitle: String = "GNX",
    artistName: String = "Kendrick Lamar",
    imageUrl: String? = null,
    coverColor: Color = Color.Unspecified,
    downloadedOnly: Boolean = false,
    onBackClick: () -> Unit = {},
    onArtistClick: (artistName: String, artistId: UUID?) -> Unit = { _, _ -> },
    onAlbumClick: (JellyfinAlbum) -> Unit = {}
) {
    var detail by remember { mutableStateOf<JellyfinAlbumDetail?>(null) }
    val colors = rememberDetailAdaptiveColors(detail?.imageUrl ?: imageUrl)
    val coverColor = if (coverColor == Color.Unspecified) colors.surfaceCard else coverColor
    var isLoading by remember { mutableStateOf(albumId != null) }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var showFullNotesSheet by remember { mutableStateOf(false) }
    var showAlbumMenu by remember { mutableStateOf(false) }
    var showDeleteAlbumConfirm by remember { mutableStateOf(false) }
    var showMoreByArtistGrid by remember { mutableStateOf(false) }
    var isFavorite by remember { mutableStateOf(false) }

    if (showDeleteAlbumConfirm) {
        val targetId = detail?.id ?: albumId
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteAlbumConfirm = false },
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
                    text = "\"${detail?.title ?: albumTitle}\" and all of its tracks will be permanently removed from Lunar Music and your Jellyfin server.",
                    color = colors.softInk
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        val titleCopy = detail?.title ?: albumTitle
                        showDeleteAlbumConfirm = false
                        if (targetId != null) {
                            JellyfinManager.appScope.launch {
                                val ok = JellyfinManager.deleteAlbumFromLibrary(targetId)
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    if (ok) {
                                        Toast.makeText(context, "Deleted \"$titleCopy\"", Toast.LENGTH_SHORT).show()
                                        onBackClick()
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
                androidx.compose.material3.TextButton(onClick = { showDeleteAlbumConfirm = false }) {
                    Text("Cancel", color = colors.ink)
                }
            }
        )
    }

    BackHandler(enabled = showMoreByArtistGrid) {
        showMoreByArtistGrid = false
    }

    val toggleFavorite: () -> Unit = {
        val targetId = detail?.id ?: albumId
        if (targetId != null) {
            val newState = !isFavorite
            isFavorite = newState
            detail = detail?.copy(isFavorite = newState)
            coroutineScope.launch {
                val success = JellyfinManager.setFavorite(targetId, newState)
                if (success) {
                    if (LibrarySyncManager.isReady()) {
                        LibrarySyncManager.dao().updateAlbumFavorite(targetId.toString(), newState)
                    }
                    // Refresh the cached album detail snapshot so reopening shows the updated star
                    val refreshed = JellyfinManager.getAlbumDetails(targetId, forceNetwork = true)
                    if (refreshed != null) {
                        detail = refreshed
                        isFavorite = refreshed.isFavorite
                    }
                } else {
                    isFavorite = !newState
                    detail = detail?.copy(isFavorite = !newState)
                    Toast.makeText(
                        context,
                        "Could not update favourite on server",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    LaunchedEffect(albumId, LibrarySyncManager.syncVersion, DownloadManager.downloadedTracks.size) {
        if (albumId != null) {
            val offlineAlbumTracks = DownloadManager.downloadedTracks.values
                .filter { !it.isVideo && (it.albumId == albumId || it.id == albumId || (albumTitle.isNotBlank() && it.albumTitle.equals(albumTitle, ignoreCase = true))) }
                .sortedWith(compareBy({ it.discNumber }, { it.trackNumber }, { it.title }))

            val offlineFallbackDetail = if (offlineAlbumTracks.isNotEmpty()) {
                val first = offlineAlbumTracks.first()
                JellyfinAlbumDetail(
                    id = albumId,
                    title = first.albumTitle.ifBlank { albumTitle },
                    artistName = formatArtistString(first.artist).ifBlank { artistName },
                    artistId = null,
                    genreAndYear = "Music",
                    isLossless = offlineAlbumTracks.any { it.isLossless },
                    losslessLabel = offlineAlbumTracks.firstOrNull { it.losslessLabel != null }?.losslessLabel,
                    isExplicit = offlineAlbumTracks.any { it.isExplicit },
                    description = "",
                    imageUrl = first.imageUrl ?: imageUrl,
                    summaryText = "${offlineAlbumTracks.size} ${if (offlineAlbumTracks.size == 1) "song" else "songs"}",
                    tracks = offlineAlbumTracks.mapIndexed { idx, t ->
                        JellyfinTrack(
                            id = t.id,
                            discNumber = t.discNumber,
                            trackNumber = if (t.trackNumber > 0) t.trackNumber else (idx + 1),
                            title = t.title,
                            artist = t.artist,
                            isLossless = t.isLossless,
                            losslessLabel = t.losslessLabel,
                            isExplicit = t.isExplicit
                        )
                    }
                )
            } else null

            // 0. Instant offline saved album metadata, full disk snapshot, Room DB, or downloaded tracks (0ms)
            val fullSnapshot = DownloadManager.getOfflineAlbumDetail(albumId)
                ?: LocalSnapshotCache.getOrFetch<JellyfinAlbumDetail>(
                    key = "album_detail_$albumId",
                    forceNetwork = false
                ) { null }
            val cached = fullSnapshot
                ?: JellyfinManager.getInstantLocalAlbumDetail(albumId)
                ?: offlineFallbackDetail

            if (cached != null) {
                detail = cached
                isFavorite = cached.isFavorite
                isLoading = false
            } else {
                isLoading = true
                // 1. Fast Core: Render tracklist without waiting for MediaSources/Videos
                val core = JellyfinManager.getAlbumCoreDetails(albumId)
                if (core != null) {
                    detail = core
                    isFavorite = core.isFavorite
                    isLoading = false
                }
            }

            // 2. Only hit the network if we didn't already have a full cached snapshot and we are online
            if (fullSnapshot == null && !PlayerManager.isOffline) {
                val fresh = JellyfinManager.getAlbumDetails(albumId, forceNetwork = true)
                if (fresh != null) {
                    detail = fresh
                    isFavorite = fresh.isFavorite
                }
            }
            isLoading = false
        }
    }

    val displayTitle = detail?.title ?: albumTitle
    val displayArtist = detail?.artistName ?: artistName
    val displayArtistId = detail?.artistId
    val displayImageUrl = detail?.imageUrl ?: imageUrl
    val displayGenreAndYear = detail?.genreAndYear ?: "Music"
    val displayLossless = detail?.isLossless ?: false
    val displayDescription = detail?.description ?: ""
    val allAlbumTracks = detail?.tracks ?: emptyList()
    val displayTracks = remember(allAlbumTracks, downloadedOnly, DownloadManager.trackStates.size) {
        if (downloadedOnly) allAlbumTracks.filter { DownloadManager.isDownloaded(it.id) }
        else allAlbumTracks
    }

    val playableTracks = displayTracks.map { track ->
        val offlineTrack = DownloadManager.getOfflineTrack(track.id)
        PlayingTrack(
            id = track.id,
            title = track.title,
            artist = track.artist,
            albumTitle = displayTitle,
            albumId = detail?.id ?: albumId ?: offlineTrack?.albumId,
            discNumber = track.discNumber,
            trackNumber = track.trackNumber,
            imageUrl = offlineTrack?.imageUrl ?: displayImageUrl,
            isLossless = track.isLossless,
            isExplicit = track.isExplicit,
            losslessLabel = track.losslessLabel,
            audioDetails = offlineTrack?.audioDetails
        )
    }

    if (showFullNotesSheet && displayDescription.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { showFullNotesSheet = false },
            containerColor = colors.background,
            dragHandle = {
                BottomSheetDefaults.DragHandle(
                    color = colors.ink.copy(alpha = 0.28f)
                )
            },
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
        Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = displayTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = displayDescription,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = colors.softInk
                    )
                }
            }
        }
    }

    if (showAlbumMenu) {
        val pureGenre = displayGenreAndYear.substringBefore(" · ")
        ModalBottomSheet(
            onDismissRequest = { showAlbumMenu = false },
            containerColor = colors.surfaceGrouped,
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
                            .background(coverColor)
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
                            if (detail?.isExplicit == true) {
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
// Menu Options List
            AlbumOptionMenuItem(
                icon = Icons.Outlined.ArrowDownward,
                label = "Download",
                iconTint = colors.ink,
                textColor = colors.ink,
                onClick = {
                    showAlbumMenu = false
                    if (playableTracks.isNotEmpty()) DownloadManager.enqueueTracks(playableTracks)
                }
            )
            AlbumOptionMenuItem(
                    icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
                    label = "Add to a Playlist...",
                    onClick = { showAlbumMenu = false }
                )
                AlbumOptionMenuItem(
                    icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                    label = "Play Next",
                    onClick = {
                        if (playableTracks.isNotEmpty()) {
                            PlayerManager.playNext(playableTracks)
                        }
                        showAlbumMenu = false
                    }
                )
                AlbumOptionMenuItem(
                    icon = Icons.Filled.Sensors,
                    label = "Create Station",
                    onClick = { showAlbumMenu = false }
                )
                AlbumOptionMenuItem(
                    icon = Icons.Outlined.Share,
                    label = "Share Album",
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_TEXT, "$displayTitle by $displayArtist")
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Album"))
                        showAlbumMenu = false
                    }
                )
            AlbumOptionMenuItem(
                icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                label = if (isFavorite) "Favourited" else "Favourite",
                iconTint = colors.ink,
                onClick = {
                    toggleFavorite()
                    showAlbumMenu = false
                }
            )
            if ((detail?.id ?: albumId) != null) {
                HorizontalDivider(
                    color = colors.divider,
                    thickness = 0.8.dp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                AlbumOptionMenuItem(
                    icon = androidx.compose.material.icons.Icons.Outlined.Delete,
                    label = "Delete from Library",
                    iconTint = Color(0xFFFF453A),
                    textColor = Color(0xFFFF453A),
                    onClick = {
                        showAlbumMenu = false
                        showDeleteAlbumConfirm = true
                    }
                )
            }
        }
        }
    }
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    CompositionLocalProvider(
        LocalAppColors provides colors
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
        ) {
            val hideBackButton = AppSettingsManager.hideBackAndEditButtons
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            LazyColumn(
                contentPadding = PaddingValues(top = statusBarHeight, bottom = 170.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Spacer(modifier = Modifier.height(if (hideBackButton) 16.dp else if (isLandscape) 48.dp else 62.dp))
                }
                if (isLandscape) {
                    item(key = "album_landscape_hero") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 64.dp, end = 32.dp, bottom = 20.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(185.dp)
                                        .shadow(elevation = 16.dp, shape = RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(coverColor)
                                        .combinedClickable(
                                            onClick = {},
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                AlbumMenuManager.open(
                                                    AlbumMenuTarget(
                                                        id = detail?.id ?: albumId,
                                                        title = displayTitle,
                                                        artist = displayArtist,
                                                        imageUrl = displayImageUrl,
                                                        coverColor = coverColor,
                                                        genre = displayGenreAndYear.substringBefore(" · "),
                                                        isExplicit = detail?.isExplicit == true,
                                                        isFavorite = isFavorite,
                                                        onFavoriteChanged = { isFavorite = it },
                                                        onAlbumDeleted = onBackClick
                                                    )
                                                )
                                            }
                                        )
                                ) {
                                    if (displayImageUrl != null) {
                                        SingleAnimatedCover(
                                            ownerId = "album_detail_${albumId ?: albumTitle}",
                                            imageUrl = displayImageUrl,
                                            contentDescription = displayTitle,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(top = 4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = displayTitle,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight(800),
                                            color = colors.ink,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (detail?.isExplicit == true) {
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
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.background
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = displayArtist,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight(600),
                                        color = colors.ink,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onArtistClick(displayArtist, displayArtistId) }
                                            .padding(vertical = 2.dp)
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = displayGenreAndYear,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight(700),
                                            color = colors.softInk
                                        )
                                        val rawQualityText = detail?.losslessLabel
                                        if (rawQualityText != null) {
                                            val badgeKey = when {
                                                rawQualityText == "Dolby Atmos" -> "spatial_audio"
                                                rawQualityText.startsWith("Hi-Res") -> "hires_lossless"
                                                displayLossless -> "lossless"
                                                else -> null
                                            }
                                            val shownQualityText = if (badgeKey != null) {
                                                CustomIconPackManager.getLabel(
                                                    badgeKey,
                                                    if (badgeKey == "spatial_audio") "Spatial Audio" else rawQualityText
                                                )
                                            } else rawQualityText

                                            Text(
                                                text = " · ",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight(700),
                                                color = colors.softInk
                                            )
                                            if (badgeKey != null) {
                                                PackableIcon(
                                                    iconKey = badgeKey,
                                                    contentDescription = shownQualityText,
                                                    tint = colors.softInk,
                                                    fallbackVector = if (badgeKey == "spatial_audio") Icons.Filled.SurroundSound else Icons.Filled.GraphicEq,
                                                    modifier = Modifier
                                                        .padding(end = 4.dp)
                                                        .size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = shownQualityText,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight(700),
                                                color = colors.softInk
                                            )
                                        }
                                    }

                                    if (displayDescription.isNotEmpty()) {
                                        var isDescTruncated by remember(displayDescription) { mutableStateOf(false) }
                                        Row(
                                            verticalAlignment = Alignment.Bottom,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(
                                                    if (isDescTruncated) Modifier.clickable { showFullNotesSheet = true }
                                                    else Modifier
                                                )
                                                .padding(top = 8.dp)
                                        ) {
                                            Text(
                                                text = displayDescription,
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp,
                                                color = colors.softInk,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                onTextLayout = { result ->
                                                    isDescTruncated = result.hasVisualOverflow
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isDescTruncated) {
                                                Text(
                                                    text = "MORE",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.ink,
                                                    modifier = Modifier.padding(start = 6.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(top = 14.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (playableTracks.isNotEmpty()) PlayerManager.playTracks(
                                                    playableTracks.shuffled(),
                                                    0
                                                )
                                            },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            PackableIcon(
                                                iconKey = "action_shuffle",
                                                contentDescription = "Shuffle",
                                                tint = colors.ink,
                                                fallbackVector = Icons.Filled.Shuffle,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                if (playableTracks.isNotEmpty()) PlayerManager.playTracks(
                                                    playableTracks,
                                                    0
                                                )
                                            },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.accent,
                                                contentColor = colors.onAccent
                                            ),
                                            modifier = Modifier
                                                .width(156.dp)
                                                .height(44.dp)
                                        ) {
                                            PackableIcon(
                                                iconKey = "playback_play",
                                                contentDescription = "Play",
                                                fallbackVector = Icons.Filled.PlayArrow,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "Play",
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight(700),
                                                modifier = Modifier.padding(start = 6.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = toggleFavorite,
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            PackableIcon(
                                                iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                                                contentDescription = if (isFavorite) "Unfavorite Album" else "Favorite Album",
                                                tint = colors.ink,
                                                fallbackVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = colors.divider, thickness = 0.8.dp)
                        }
                    }
                } else {
// 2. Centered Cover, Title, Clickable Artist & Lossless Metadata
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(300.dp)
                                    .shadow(elevation = 16.dp, shape = RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(coverColor)
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            AlbumMenuManager.open(
                                                AlbumMenuTarget(
                                                    id = detail?.id ?: albumId,
                                                    title = displayTitle,
                                                    artist = displayArtist,
                                                    imageUrl = displayImageUrl,
                                                    coverColor = coverColor,
                                                    genre = displayGenreAndYear.substringBefore(" · "),
                                                    isExplicit = detail?.isExplicit == true,
                                                    isFavorite = isFavorite,
                                                    onFavoriteChanged = { isFavorite = it }
                                                )
                                            )
                                        }
                                    )
                            ) {
                                if (displayImageUrl != null) {
                                    SingleAnimatedCover(
                                        ownerId = "album_detail_${albumId ?: albumTitle}",
                                        imageUrl = displayImageUrl,
                                        contentDescription = displayTitle,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 18.dp)
                            ) {
                                Text(
                                    text = displayTitle,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight(800),
                                    color = colors.ink,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (detail?.isExplicit == true) {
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
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.background
                                        )
                                    }
                                }
                            }
// Clickable Artist Name -> Navigates to ArtistDetailScreen
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onArtistClick(displayArtist, displayArtistId) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = displayArtist,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight(700),
                                    color = colors.ink
                                )
                            }
// Single Genre · Year · Lossless / High Quality Row
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = displayGenreAndYear,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight(700),
                                    color = colors.softInk
                                )
                                val rawQualityText = detail?.losslessLabel
                                if (rawQualityText != null) {
                                    val badgeKey = when {
                                        rawQualityText == "Dolby Atmos" -> "spatial_audio"
                                        rawQualityText.startsWith("Hi-Res") -> "hires_lossless"
                                        displayLossless -> "lossless"
                                        else -> null
                                    }
                                    val shownQualityText = if (badgeKey != null) {
                                        CustomIconPackManager.getLabel(
                                            badgeKey,
                                            if (badgeKey == "spatial_audio") "Spatial Audio" else rawQualityText
                                        )
                                    } else rawQualityText

                                    Text(
                                        text = " · ",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight(700),
                                        color = colors.softInk
                                    )
                                    if (badgeKey != null) {
                                        PackableIcon(
                                            iconKey = badgeKey,
                                            contentDescription = shownQualityText,
                                            tint = colors.softInk,
                                            fallbackVector = if (badgeKey == "spatial_audio") Icons.Filled.SurroundSound else Icons.Filled.GraphicEq,
                                            modifier = Modifier
                                                .padding(end = 4.dp)
                                                .size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = shownQualityText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight(700),
                                        color = colors.softInk
                                    )
                                }
                            }
                        }
                    }
// 3. [Shuffle] [Play] [Star] Action Row
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 70.dp, vertical = 18.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (playableTracks.isNotEmpty()) PlayerManager.playTracks(
                                        playableTracks.shuffled(),
                                        0
                                    )
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                PackableIcon(
                                    iconKey = "action_shuffle",
                                    contentDescription = "Shuffle",
                                    tint = colors.ink,
                                    fallbackVector = Icons.Filled.Shuffle,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Button(
                                onClick = {
                                    if (playableTracks.isNotEmpty()) PlayerManager.playTracks(
                                        playableTracks,
                                        0
                                    )
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .width(5.dp)
                                    .height(48.dp)
                            ) {
                                PackableIcon(
                                    iconKey = "playback_play",
                                    contentDescription = "Play",
                                    fallbackVector = Icons.Filled.PlayArrow,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Play",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight(700),
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }
                            IconButton(
                                onClick = toggleFavorite,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                            ) {
                                PackableIcon(
                                    iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                                    contentDescription = if (isFavorite) "Unfavorite Album" else "Favorite Album",
                                    tint = colors.ink,
                                    fallbackVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
// 4. 2-Line Description With Conditional Trailing "MORE" + Divider
                    item {
                        if (displayDescription.isNotEmpty()) {
                            var isDescTruncated by remember(displayDescription) { mutableStateOf(false) }
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isDescTruncated) Modifier.clickable { showFullNotesSheet = true }
                                        else Modifier
                                    )
                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                            ) {
                                Text(
                                    text = displayDescription,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = colors.softInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { result ->
                                        isDescTruncated = result.hasVisualOverflow
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                if (isDescTruncated) {
                                    Text(
                                        text = "MORE",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.ink,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = colors.divider, thickness = 0.8.dp)
                    }
                }
// 5. Real Jellyfin Tracklist (with Multi-Disc Headers + Album Footer)
                if (isLoading) {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 45.dp)
                        ) {
                            CircularProgressIndicator(color = colors.ink)
                        }
                    }
                } else {
                    val hasMultipleDiscs = displayTracks.map { it.discNumber }.distinct().size > 1
                    itemsIndexed(displayTracks, key = { _, track -> track.id }) { index, track ->
                        val isFirstOfDisc =
                            index == 0 || displayTracks[index - 1].discNumber != track.discNumber
                        if (hasMultipleDiscs && isFirstOfDisc) {
                            Text(
                                text = "Disc ${track.discNumber}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.ink,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = if (index == 0) 16.dp else 24.dp,
                                        bottom = 6.dp
                                    )
                            )
                        }
                        SwipeableSongRow(track = playableTracks[index]) {
                            AlbumTrackRow(
                                trackId = track.id,
                                trackNumber = track.trackNumber,
                                title = track.title,
                                trackArtist = track.artist,
                                albumArtist = displayArtist,
                                isExplicit = track.isExplicit,
                                isPopular = track.isPopular,
                                isCurrentTrack = PlayerManager.currentTrack?.id == track.id,
                                onClick = {
                                    PlayerManager.playTracks(playableTracks, index)
                                },
                                onLongClick = {
                                    SongMenuManager.open(playableTracks[index])
                                }
                            )
                        }
                    }
                    if (displayTracks.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 20.dp)
                            ) {
                                val releaseDate = detail?.releaseDateText
                                if (!releaseDate.isNullOrEmpty()) {
                                    Text(
                                        text = releaseDate,
                                        fontSize = 13.sp,
                                        color = colors.softInk
                                    )
                                }
                                val summary = detail?.summaryText
                                if (!summary.isNullOrEmpty()) {
                                    Text(
                                        text = summary,
                                        fontSize = 13.sp,
                                        color = colors.softInk,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                val copyright = detail?.copyrightText
                                if (!copyright.isNullOrEmpty()) {
                                    Text(
                                        text = copyright.replace("\n", " ").trim(),
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp,
                                        color = colors.softInk,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                val albumVideos = detail?.musicVideos ?: emptyList()
                val moreAlbums = detail?.moreByArtist ?: emptyList()
// 6. Music Videos from this Album
                if (albumVideos.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(top = 8.dp)) {
                            Text(
                                text = "Music Videos",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.ink,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(albumVideos, key = { "album_video_${it.id}" }) { video ->
                                    Column(
                                        modifier = Modifier
                                            .width(240.dp)
                                            .combinedClickable(
                                                onClick = {
                                                    PlayerManager.playTracks(
                                                        listOf(
                                                            PlayingTrack(
                                                                id = video.id,
                                                                title = video.title,
                                                                artist = formatArtistString(video.artist.ifEmpty { displayArtist }),
                                                                albumTitle = displayTitle,
                                                                imageUrl = video.imageUrl,
                                                                isExplicit = video.isExplicit,
                                                                isVideo = true
                                                            )
                                                        ),
                                                        0
                                                    )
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
                                                .height(135.dp)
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
                                                    Text(
                                                        "E",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.background
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = video.artist.ifEmpty { displayArtist },
                                            fontSize = 13.sp,
                                            color = colors.softInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
// 7. More by [Artist] >
                if (moreAlbums.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(top = 18.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showMoreByArtistGrid = true }
                                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 10.dp)
                            ) {
                                Text(
                                    text = "More by $displayArtist",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ink
                                )
                                PackableIcon(
                                    iconKey = "nav_chevron_right",
                                    contentDescription = "More by $displayArtist",
                                    tint = colors.softInk,
                                    fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                                )
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(moreAlbums, key = { "more_by_${it.id}" }) { otherAlbum ->
                                    Column(
                                        modifier = Modifier
                                            .width(160.dp)
                                            .combinedClickable(
                                                onClick = { onAlbumClick(otherAlbum) },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    AlbumMenuManager.open(otherAlbum)
                                                }
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(160.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.surfaceCard)
                                        ) {
                                            if (otherAlbum.imageUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = otherAlbum.imageUrl,
                                                    contentDescription = otherAlbum.title,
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
                                                text = otherAlbum.title,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (otherAlbum.isExplicit) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .padding(start = 5.dp)
                                                        .size(14.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(colors.ink)
                                                ) {
                                                    Text(
                                                        "E",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.background
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = otherAlbum.artist,
                                            fontSize = 13.sp,
                                            color = colors.softInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
// Static Floating Circular ← Back Button
            if (!hideBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(start = 16.dp, top = 12.dp)
                        .size(38.dp)
                ) {
                    PackableIcon(
                        iconKey = "nav_back",
                        contentDescription = "Back",
                        tint = colors.ink,
                        fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Full-Screen 2-Column Grid Sub-Page for "More by [Artist]"
            if (showMoreByArtistGrid) {
                val moreAlbumsList = detail?.moreByArtist ?: emptyList()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                        .statusBarsPadding()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = if (hideBackButton) 14.dp else 10.dp)
                    ) {
                        if (!hideBackButton) {
                            IconButton(
                                onClick = { showMoreByArtistGrid = false },
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .size(38.dp)
                            ) {
                                PackableIcon(
                                    iconKey = "nav_back",
                                    contentDescription = "Back",
                                    tint = colors.ink,
                                    fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = "More by $displayArtist",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = if (hideBackButton) 12.dp else 44.dp)
                        )
                    }
                    val gridColumns = if (isLandscape) 4 else 2
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 170.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(moreAlbumsList.chunked(gridColumns)) { rowAlbums ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = if (isLandscape) 24.dp else 16.dp, vertical = 8.dp)
                            ) {
                                rowAlbums.forEach { otherAlbum ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .combinedClickable(
                                                onClick = {
                                                    showMoreByArtistGrid = false
                                                    onAlbumClick(otherAlbum)
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    AlbumMenuManager.open(otherAlbum)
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
                                            if (otherAlbum.imageUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = otherAlbum.imageUrl,
                                                    contentDescription = otherAlbum.title,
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
                                                text = otherAlbum.title,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (otherAlbum.isExplicit) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .padding(start = 5.dp)
                                                        .size(14.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(colors.ink)
                                                ) {
                                                    Text(
                                                        "E",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.background
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = otherAlbum.artist,
                                            fontSize = 13.sp,
                                            color = colors.softInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                repeat(gridColumns - rowAlbums.size) {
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
    @Composable
    fun AlbumTrackRow(
        trackId: UUID? = null,
        trackNumber: Int,
        title: String,
        trackArtist: String = "",
        albumArtist: String = "",
        isExplicit: Boolean = false,
        isPopular: Boolean = false,
        isCurrentTrack: Boolean = false,
        onClick: () -> Unit = {},
        onLongClick: () -> Unit = {}
    ) {
        val colors = AppTheme.colors
        val haptic = LocalHapticFeedback.current
        val isUnavailableOffline = trackId != null && !PlayerManager.isTrackAvailableForPlayback(trackId)
        val showArtistsSubtitle = trackArtist.isNotBlank() &&
                !trackArtist.equals(albumArtist, ignoreCase = true)
        val formattedArtists = remember(trackArtist) {
            formatArtistString(trackArtist)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Box(
                    modifier = Modifier.width(38.dp)
                ) {
                    if (isPopular && !isCurrentTrack) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 2.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(colors.faintInk)
                        )
                    }
                    if (isCurrentTrack) {
                        PackableIcon(
                            iconKey = "playback_equalizer",
                            contentDescription = "Playing",
                            tint = colors.ink,
                            fallbackVector = Icons.Filled.Equalizer,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(18.dp)
                        )
                    } else {
                        Text(
                            text = trackNumber.toString(),
                            fontSize = 15.sp,
                            color = colors.softInk,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            fontSize = 16.sp,
                            fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Normal,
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
                    if (showArtistsSubtitle) {
                        Text(
                            text = formattedArtists,
                            fontSize = 13.5.sp,
                            color = colors.softInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                if (trackId != null) {
                    TrackDownloadBadge(
                        trackId = trackId,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
            }
            HorizontalDivider(
                color = colors.divider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(start = 50.dp)
            )
        }
    }
@Preview(showBackground = true)
@Composable
fun AlbumDetailScreenPreview() {
    AlbumDetailScreen()
}
@Composable
fun AlbumOptionMenuItem(
    iconKey: String = "action_add",
    icon: ImageVector,
    label: String,
    iconTint: Color = AppTheme.colors.ink,
    textColor: Color = AppTheme.colors.ink,
    onClick: () -> Unit
) {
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
            tint = iconTint,
            fallbackVector = icon,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            color = textColor
        )
    }
}
