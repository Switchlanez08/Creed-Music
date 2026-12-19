package com.creed.music

import android.content.res.Configuration
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import java.util.UUID
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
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
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creed.music.ui.theme.AppTheme
import com.creed.music.ui.theme.LocalAppColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: JellyfinPlaylist,
    downloadedOnly: Boolean = false,
    onBackClick: () -> Unit,
    onArtistClick: (String, UUID?) -> Unit = { _, _ -> }
) {
    var detail by remember { mutableStateOf<JellyfinPlaylistDetail?>(null) }
    val colors = rememberDetailAdaptiveColors(detail?.imageUrl ?: playlist.imageUrl)
    var isLoading by remember { mutableStateOf(true) }
    var showFullNotesSheet by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showAllFeaturedArtists by remember { mutableStateOf(false) }
    var editMetadata by remember { mutableStateOf<Triple<String, List<String>, SmartPlaylistConfig?>?>(null) }
    var reloadNonce by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var isFavorite by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val toggleFavorite: () -> Unit = {
        val targetId = detail?.id ?: playlist.id
        val newState = !isFavorite
        isFavorite = newState
        detail = detail?.copy(isFavorite = newState)
        coroutineScope.launch {
            val success = JellyfinManager.setFavorite(targetId, newState)
            if (success) {
                val refreshed = JellyfinManager.getPlaylistDetails(targetId, forceNetwork = true)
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

    LaunchedEffect(playlist.id, LibrarySyncManager.syncVersion, reloadNonce) {
        val cached = JellyfinManager.getPlaylistDetails(playlist.id, forceNetwork = false)
        if (cached != null) {
            detail = cached
            isFavorite = cached.isFavorite
            isLoading = false
        } else {
            isLoading = true
        }

        // Load smart playlist metadata & auto-sync matching tracks in appScope so back-navigation never cuts it off
        val meta = JellyfinManager.getPlaylistEditMetadata(playlist.id)
        editMetadata = meta
        val didRefreshSmart = if (meta?.third != null) {
            JellyfinManager.refreshSmartPlaylistTracksIfNeeded(playlist.id)
        } else {
            false
        }

        if (didRefreshSmart || cached == null) {
            val fresh = JellyfinManager.getPlaylistDetails(playlist.id, forceNetwork = true)
            if (fresh != null) {
                detail = fresh
                isFavorite = fresh.isFavorite
            } else if (cached == null) {
                val offlineTracks = DownloadManager.downloadedTracks.values
                    .filter { !it.isVideo }
                    .toList()
                if (downloadedOnly && offlineTracks.isNotEmpty()) {
                    detail = JellyfinPlaylistDetail(
                        id = playlist.id,
                        title = playlist.title,
                        imageUrl = playlist.imageUrl,
                        summaryText = "${offlineTracks.size} ${if (offlineTracks.size == 1) "song" else "songs"}",
                        tracks = offlineTracks
                    )
                } else {
                    onBackClick()
                    return@LaunchedEffect
                }
            }
        }
        isLoading = false
    }

    val displayTitle = detail?.title ?: playlist.title
    val displayImageUrl = detail?.imageUrl ?: playlist.imageUrl
    val displayDescription = detail?.overview ?: ""

    if (showEditDialog) {
        val meta = editMetadata
        SmartPlaylistCreatorSheet(
            existingPlaylistId = playlist.id,
            initialTitle = displayTitle,
            initialDescription = meta?.first ?: displayDescription,
            initialImageUrl = displayImageUrl,
            initialTags = meta?.second ?: emptyList(),
            initialSmartConfig = meta?.third,
            onDismiss = { showEditDialog = false },
            onSaved = {
                showEditDialog = false
                reloadNonce++
            }
        )
    }
    val rawTracks = detail?.tracks ?: emptyList()
    val tracks = remember(rawTracks, downloadedOnly, DownloadManager.trackStates.size, DownloadManager.downloadedTracks.size) {
        val base = if (downloadedOnly) rawTracks.filter { DownloadManager.isDownloaded(it.id) } else rawTracks
        base.map { t -> DownloadManager.getOfflineTrack(t.id) ?: t }
    }

    var featuredArtists by remember { mutableStateOf<List<JellyfinArtist>>(emptyList()) }
    LaunchedEffect(tracks) {
        if (tracks.isEmpty()) {
            featuredArtists = emptyList()
            return@LaunchedEffect
        }
        val namesInOrder = tracks
            .mapNotNull { t ->
                t.artist.split(",", "&", "feat.", "ft.", " x ", " X ")
                    .firstOrNull()
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() && !it.equals("Unknown Artist", ignoreCase = true) }
            }
            .distinctBy { it.lowercase() }
            .take(15)

        val allKnownArtists = runCatching { JellyfinManager.getArtists(forceNetwork = false) }
            .getOrDefault(emptyList())
        val byName = allKnownArtists.associateBy { it.name.trim().lowercase() }

        featuredArtists = namesInOrder.map { artistName ->
            byName[artistName.lowercase()] ?: JellyfinArtist(
                id = UUID.nameUUIDFromBytes(artistName.lowercase().toByteArray()),
                name = artistName,
                imageUrl = null
            )
        }
    }

    val haptic = LocalHapticFeedback.current
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val currentPlaylistObj = playlist.copy(
        title = displayTitle,
        imageUrl = displayImageUrl,
        songCount = if (tracks.isNotEmpty()) tracks.size else playlist.songCount
    )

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

    CompositionLocalProvider(
        LocalAppColors provides colors
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
        ) {
            if (showAllFeaturedArtists) {
                androidx.activity.compose.BackHandler { showAllFeaturedArtists = false }
                val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                val artistColumns = if (isLandscape) 4 else 2
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                        .statusBarsPadding()
                ) {
                    val hideBack = AppSettingsManager.hideBackAndEditButtons
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = if (hideBack) 16.dp else 10.dp)
                    ) {
                        if (!hideBack) {
                            IconButton(
                                onClick = { showAllFeaturedArtists = false },
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = colors.ink,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = "Featured Artists",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 170.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(featuredArtists.chunked(artistColumns)) { rowArtists ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = if (isLandscape) 28.dp else 20.dp, vertical = 10.dp)
                            ) {
                                rowArtists.forEach { artist ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .combinedClickable(
                                                onClick = {
                                                    showAllFeaturedArtists = false
                                                    onArtistClick(artist.name, artist.id)
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    ArtistMenuManager.open(artist)
                                                }
                                            )
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(CircleShape)
                                                .background(colors.surfaceCard)
                                        ) {
                                            if (artist.imageUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = artist.imageUrl,
                                                    contentDescription = artist.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Text(
                                                    text = artist.name.take(1).uppercase(),
                                                    fontSize = 32.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.softInk
                                                )
                                            }
                                        }
                                        Text(
                                            text = artist.name,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.ink,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                    }
                                }
                                repeat(artistColumns - rowArtists.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                return@Box
            }

            val hideHeaderButtons = AppSettingsManager.hideBackAndEditButtons
            val showBackButton = !hideHeaderButtons
            val showEditButton = !hideHeaderButtons && editMetadata != null
            val hasHeaderButtons = showBackButton || showEditButton
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

            LazyColumn(
                contentPadding = PaddingValues(top = statusBarHeight, bottom = 170.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Spacer(modifier = Modifier.height(if (hasHeaderButtons) if (isLandscape) 48.dp else 62.dp else 16.dp))
                }

                if (isLandscape) {
                    item(key = "playlist_landscape_hero") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 64.dp, end = 32.dp, bottom = 20.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(185.dp)
                                        .shadow(elevation = 14.dp, shape = RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surfaceCard)
                                        .combinedClickable(
                                            onClick = {},
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                PlaylistMenuManager.open(currentPlaylistObj)
                                            }
                                        )
                                ) {
                                    if (displayImageUrl != null) {
                                        SingleAnimatedCover(
                                            ownerId = "playlist_detail_${playlist.id}",
                                            imageUrl = displayImageUrl,
                                            contentDescription = displayTitle,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                            contentDescription = null,
                                            tint = colors.softInk,
                                            modifier = Modifier.size(56.dp)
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
                                            fontWeight = FontWeight.Bold,
                                            color = colors.ink,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (displayTitle.equals("Favourite Songs", ignoreCase = true) ||
                                            displayTitle.equals("Favorite Songs", ignoreCase = true)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = "Favourite Playlist",
                                                tint = colors.faintInk,
                                                modifier = Modifier
                                                    .padding(start = 6.dp)
                                                    .size(15.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = detail?.lastUpdatedText ?: "Just Updated",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.softInk,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )

                                    if (displayDescription.isNotEmpty()) {
                                        Row(
                                            verticalAlignment = Alignment.Bottom,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { showFullNotesSheet = true }
                                                .padding(top = 8.dp)
                                        ) {
                                            Text(
                                                text = displayDescription,
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp,
                                                color = colors.softInk,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "MORE",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.ink,
                                                modifier = Modifier.padding(start = 6.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(top = 14.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (tracks.isNotEmpty()) PlayerManager.playTracks(
                                                    tracks.shuffled(),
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
                                                if (tracks.isNotEmpty()) PlayerManager.playTracks(tracks, 0)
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
                                                tint = colors.onAccent,
                                                fallbackVector = Icons.Filled.PlayArrow,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                "Play",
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
                                                contentDescription = if (isFavorite) "Unfavorite Playlist" else "Favorite Playlist",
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
                    // Centered Artwork + Title ★ + Curator + Quality Subtitle
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(300.dp)
                                    .shadow(elevation = 14.dp, shape = RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceCard)
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            PlaylistMenuManager.open(currentPlaylistObj)
                                        }
                                    )
                            ) {
                                if (displayImageUrl != null) {
                                    SingleAnimatedCover(
                                        ownerId = "playlist_detail_${playlist.id}",
                                        imageUrl = displayImageUrl,
                                        contentDescription = displayTitle,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                        contentDescription = null,
                                        tint = colors.softInk,
                                        modifier = Modifier.size(64.dp)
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
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ink,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (displayTitle.equals("Favourite Songs", ignoreCase = true) ||
                                    displayTitle.equals("Favorite Songs", ignoreCase = true)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Favourite Playlist",
                                        tint = colors.faintInk,
                                        modifier = Modifier
                                            .padding(start = 5.dp)
                                            .size(15.dp)
                                    )
                                }
                            }
                            Text(
                                text = detail?.lastUpdatedText ?: "Just Updated",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.softInk,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                    // 3-Button Action Row: [Shuffle]  [▶ Play]  [↓ Download]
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
                                    if (tracks.isNotEmpty()) PlayerManager.playTracks(
                                        tracks.shuffled(),
                                        0
                                    )
                                },
                                modifier = Modifier
                                    .size(48.dp)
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
                                    if (tracks.isNotEmpty()) PlayerManager.playTracks(tracks, 0)
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.accent,
                                    contentColor = colors.onAccent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            ) {
                                PackableIcon(
                                    iconKey = "playback_play",
                                    contentDescription = "Play",
                                    tint = colors.onAccent,
                                    fallbackVector = Icons.Filled.PlayArrow,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "Play",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight(700),
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }
                            IconButton(
                                onClick = toggleFavorite,
                                modifier = Modifier.size(48.dp)
                            ) {
                                 PackableIcon(
                                    iconKey = if (isFavorite) "rating_star_filled" else "rating_star",
                                    contentDescription = if (isFavorite) "Unfavorite Playlist" else "Favorite Playlist",
                                    tint = colors.ink,
                                    fallbackVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        if (displayDescription.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showFullNotesSheet = true }
                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                            ) {
                                Text(
                                    text = displayDescription,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = colors.softInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "MORE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.ink,
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = colors.divider, thickness = 0.8.dp)
                    }
                }
                if (isLoading) {
                    item {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp)
                        ) {
                            CircularProgressIndicator(color = colors.ink)
                        }
                    }
                } else {
                    itemsIndexed(
                        tracks,
                        key = { index, track -> "${track.id}_$index" }) { index, track ->
                        PlaylistTrackRow(
                            track = track,
                            isCurrentTrack = PlayerManager.currentTrack?.id == track.id,
                            onClick = { PlayerManager.playTracks(tracks, index) }
                        )
                    }
                    if (tracks.isNotEmpty()) {
                        item {
                            val fallbackSummary = "${tracks.size} ${if (tracks.size == 1) "song" else "songs"}"
                            val footerSummary = if (!downloadedOnly && !detail?.summaryText.isNullOrEmpty()) {
                                detail!!.summaryText
                            } else {
                                fallbackSummary
                            }
                            Text(
                                text = footerSummary,
                                fontSize = 13.sp,
                                color = colors.softInk,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
                            )
                        }
                    }
                    if (featuredArtists.isNotEmpty()) {
                        item(key = "featured_artists_section") {
                            val sectionHPad = if (isLandscape) 24.dp else 16.dp
                            val avatarSize = if (isLandscape) 124.dp else 104.dp
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showAllFeaturedArtists = true }
                                        .padding(horizontal = sectionHPad, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Featured Artists",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.ink
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "See all Featured Artists",
                                        tint = colors.softInk,
                                        modifier = Modifier
                                            .padding(start = 2.dp)
                                            .size(22.dp)
                                    )
                                }

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = sectionHPad),
                                    horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 18.dp else 14.dp)
                                ) {
                                    items(featuredArtists, key = { it.id }) { artist ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(avatarSize + 4.dp)
                                                .combinedClickable(
                                                    onClick = { onArtistClick(artist.name, artist.id) },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        ArtistMenuManager.open(artist)
                                                    }
                                                )
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(avatarSize)
                                                    .clip(CircleShape)
                                                    .background(colors.surfaceCard)
                                            ) {
                                                if (artist.imageUrl != null) {
                                                    StaticOriginalImage(
                                                        imageUrl = artist.imageUrl,
                                                        contentDescription = artist.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Text(
                                                        text = artist.name.take(1).uppercase(),
                                                        fontSize = 32.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.softInk
                                                    )
                                                }
                                            }
                                            Text(
                                                text = artist.name,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.ink,
                                                textAlign = TextAlign.Center,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // Static Floating Top Bar: [←] on left, [Edit] on right
            if (hasHeaderButtons) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.ink,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(1.dp))
                    }

                    if (showEditButton) {
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier
                                .size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit Playlist",
                                tint = colors.ink,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
fun PlaylistTrackRow(
    track: PlayingTrack,
    isCurrentTrack: Boolean,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    val isUnavailableOffline = !PlayerManager.isTrackAvailableForPlayback(track.id)
    SwipeableSongRow(track = track) {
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
            modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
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
                                "E",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.background
                            )
                        }
                    }
                }
                Text(
                    text = formatArtistString(track.artist),
                    fontSize = 14.sp,
                    color = colors.softInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TrackDownloadBadge(
                trackId = track.id,
                modifier = Modifier.padding(start = 6.dp)
            )
            IconButton(
                onClick = { SongMenuManager.open(track) },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Song Options",
                    tint = colors.softInk,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
            HorizontalDivider(
                color = colors.divider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(start = 84.dp)
            )
        }
    }
}
