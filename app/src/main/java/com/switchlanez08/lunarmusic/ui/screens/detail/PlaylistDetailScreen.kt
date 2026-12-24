package com.switchlanez08.lunarmusic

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
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.DeleteOutline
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
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import com.switchlanez08.lunarmusic.ui.theme.LocalAppColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: JellyfinPlaylist,
    downloadedOnly: Boolean = false,
    replayTab: com.switchlanez08.lunarmusic.wrapped.model.WrappedTab? = null,
    replayYear: Int = java.time.LocalDate.now().year,
    replayMonth: Int = java.time.LocalDate.now().monthValue,
    onBackClick: () -> Unit,
    onArtistClick: (String, UUID?) -> Unit = { _, _ -> }
) {
    var detail by remember { mutableStateOf<JellyfinPlaylistDetail?>(null) }
    val isFavouriteSongsPlaylist = playlist.id == JellyfinManager.FAVOURITE_SONGS_PLAYLIST_ID
    val adaptiveArtworkUrl = if (isFavouriteSongsPlaylist) {
        null
    } else {
        detail?.imageUrl
            ?: playlist.imageUrl
            ?: detail?.tracks?.firstOrNull { it.imageUrl != null }?.imageUrl
    }
    val colors = rememberDetailAdaptiveColors(adaptiveArtworkUrl)

    androidx.compose.runtime.DisposableEffect(adaptiveArtworkUrl) {
        if (adaptiveArtworkUrl != null) {
            ActiveScreenTheme.activeTopUrl = adaptiveArtworkUrl
        }
        onDispose {
            if (ActiveScreenTheme.activeTopUrl == adaptiveArtworkUrl) {
                ActiveScreenTheme.activeTopUrl = null
            }
        }
    }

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

    LaunchedEffect(playlist.id, replayTab, replayYear, replayMonth, JellyfinManager.favoriteVersion, LibrarySyncManager.syncVersion, DownloadManager.downloadedTracks.size, reloadNonce) {
        if (playlist.id == JellyfinManager.FAVOURITE_SONGS_PLAYLIST_ID) {
            val cachedFavDetail = JellyfinManager.getFavouriteSongsPlaylistDetail(forceNetwork = false)
            if (cachedFavDetail.tracks.isNotEmpty()) {
                detail = cachedFavDetail
                isFavorite = true
                isLoading = false
            } else {
                isLoading = true
            }
            detail = JellyfinManager.getFavouriteSongsPlaylistDetail(forceNetwork = true)
            isFavorite = true
            isLoading = false
            return@LaunchedEffect
        }
        if (replayTab != null) {
            val cachedReplay = JellyfinManager.getWrappedReplayPlaylistDetail(
                tab = replayTab, year = replayYear, month = replayMonth, forceNetwork = false
            )
            if (cachedReplay != null) {
                detail = cachedReplay
                isLoading = false
            } else {
                isLoading = true
            }
            val freshReplay = JellyfinManager.getWrappedReplayPlaylistDetail(
                tab = replayTab, year = replayYear, month = replayMonth, forceNetwork = true
            )
            if (freshReplay != null) {
                detail = freshReplay
            } else if (cachedReplay == null) {
                Toast.makeText(context, "No Replay tracks available yet", Toast.LENGTH_SHORT).show()
                onBackClick()
                return@LaunchedEffect
            }
            isLoading = false
            return@LaunchedEffect
        }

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
    val fallbackReplayDescription = remember(replayTab, replayYear, replayMonth) {
        when (replayTab) {
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.MONTH -> {
                val monthName = java.time.Month.of(replayMonth.coerceIn(1, 12))
                    .getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
                "Your most played songs from $monthName $replayYear."
            }
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR ->
                "Your most played songs of $replayYear."
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.ALL_TIME ->
                "Relive your all-time favourite tracks, all in one place."
            null -> ""
        }
    }
    val displayDescription = detail?.overview?.takeIf { it.isNotBlank() } ?: fallbackReplayDescription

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
            val showEditButton = !hideHeaderButtons && editMetadata != null && replayTab == null
            val hasHeaderButtons = showBackButton || showEditButton
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

            LazyColumn(
                contentPadding = PaddingValues(top = if (replayTab != null) 0.dp else statusBarHeight, bottom = 170.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
            ) {
                if (replayTab != null) {
                    item(key = "replay_playlist_hero") {
                        val targetDate = remember(replayYear, replayMonth) {
                            java.time.LocalDate.of(replayYear, replayMonth.coerceIn(1, 12), 1)
                        }
                        val heroBigText = when (replayTab) {
                            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.MONTH ->
                                targetDate.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
                            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR ->
                                "'${(replayYear % 100).toString().padStart(2, '0')}"
                            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.ALL_TIME -> "All Time"
                        }
                        val gradientColors = remember(replayTab, targetDate) {
                            com.switchlanez08.lunarmusic.wrapped.media.replayGradientColorsFor(replayTab, targetDate)
                        }

                        var isSavingReplay by remember { mutableStateOf(false) }
                        var isReplaySaved by remember { mutableStateOf(false) }

                        com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
                            colors = gradientColors,
                            fadeToColor = colors.background,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isLandscape) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(start = 64.dp, end = 32.dp, top = 28.dp, bottom = 22.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            text = heroBigText,
                                            fontSize = if (replayTab == com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR) 88.sp else 54.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-2).sp,
                                            color = colors.ink,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = displayTitle,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.ink
                                        )
                                        Text(
                                            text = "Lunar Music for You",
                                            fontSize = 14.sp,
                                            color = colors.softInk,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                        if (displayDescription.isNotEmpty()) {
                                            Text(
                                                text = displayDescription,
                                                fontSize = 13.5.sp,
                                                color = colors.ink.copy(alpha = 0.88f),
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.padding(top = 14.dp)
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    if (tracks.isNotEmpty()) PlayerManager.playTracks(tracks.shuffled(), 0)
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
                                                    containerColor = if (colors.ink.red > 0.5f) Color.White else colors.ink,
                                                    contentColor = if (colors.ink.red > 0.5f) Color.Black else colors.background
                                                ),
                                                modifier = Modifier
                                                    .width(156.dp)
                                                    .height(44.dp)
                                            ) {
                                                PackableIcon(
                                                    iconKey = "playback_play",
                                                    contentDescription = "Play",
                                                    tint = if (colors.ink.red > 0.5f) Color.Black else colors.background,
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
                                                enabled = !isSavingReplay && tracks.isNotEmpty(),
                                                onClick = {
                                                    isSavingReplay = true
                                                    coroutineScope.launch {
                                                        val coverBytes = com.switchlanez08.lunarmusic.wrapped.media.renderReplayCoverPng(
                                                            tab = replayTab,
                                                            date = targetDate,
                                                            heroBigText = heroBigText
                                                        )
                                                        val saved = JellyfinManager.createPlaylistWithItems(
                                                            name = displayTitle,
                                                            itemIds = tracks.map { it.id },
                                                            coverImageBytes = coverBytes
                                                        )
                                                        isSavingReplay = false
                                                        if (saved) {
                                                            isReplaySaved = true
                                                            Toast.makeText(context, "Saved \"$displayTitle\" to Playlists", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            Toast.makeText(context, "Could not save playlist", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                Text(
                                                    text = if (isReplaySaved) "✓" else "+",
                                                    fontSize = 24.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.ink
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(top = 74.dp, start = 24.dp, end = 24.dp, bottom = 18.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(258.dp)
                                    ) {
                                        Text(
                                            text = heroBigText,
                                            fontSize = if (replayTab == com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR) 104.sp else 58.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-2).sp,
                                            color = colors.ink,
                                            textAlign = TextAlign.Center
                                        )

                                    }
                                    Text(
                                        text = displayTitle,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.ink,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Lunar Music for You",
                                        fontSize = 15.sp,
                                        color = colors.softInk,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 36.dp, vertical = 20.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (tracks.isNotEmpty()) PlayerManager.playTracks(tracks.shuffled(), 0)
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
                                                if (tracks.isNotEmpty()) PlayerManager.playTracks(tracks, 0)
                                            },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (colors.ink.red > 0.5f) Color.White else colors.ink,
                                                contentColor = if (colors.ink.red > 0.5f) Color.Black else colors.background
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            PackableIcon(
                                                iconKey = "playback_play",
                                                contentDescription = "Play",
                                                tint = if (colors.ink.red > 0.5f) Color.Black else colors.background,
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
                                            enabled = !isSavingReplay && tracks.isNotEmpty(),
                                            onClick = {
                                                isSavingReplay = true
                                                coroutineScope.launch {
                                                    val coverBytes = com.switchlanez08.lunarmusic.wrapped.media.renderReplayCoverPng(
                                                        tab = replayTab,
                                                        date = targetDate,
                                                        heroBigText = heroBigText
                                                    )
                                                    val saved = JellyfinManager.createPlaylistWithItems(
                                                        name = displayTitle,
                                                        itemIds = tracks.map { it.id },
                                                        coverImageBytes = coverBytes
                                                    )
                                                    isSavingReplay = false
                                                    if (saved) {
                                                        isReplaySaved = true
                                                        Toast.makeText(context, "Saved \"$displayTitle\" to Playlists", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, "Could not save playlist", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Text(
                                                text = if (isReplaySaved) "✓" else "+",
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.ink
                                            )
                                        }
                                    }

                                    if (displayDescription.isNotEmpty()) {
                                        Text(
                                            text = displayDescription,
                                            fontSize = 13.5.sp,
                                            color = colors.ink.copy(alpha = 0.88f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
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
                                if (isFavouriteSongsPlaylist) {
                                    com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
                                        colors = listOf(
                                            Color(0xFFFF2D55),
                                            Color(0xFFFF6B35),
                                            Color(0xFF9C1F3B)
                                        ),
                                        modifier = Modifier
                                            .size(185.dp)
                                            .shadow(elevation = 14.dp, shape = RoundedCornerShape(14.dp))
                                            .clip(RoundedCornerShape(14.dp))
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            PackableIcon(
                                                iconKey = "rating_star_filled",
                                                contentDescription = displayTitle,
                                                tint = Color.White,
                                                fallbackVector = Icons.Filled.Star,
                                                modifier = Modifier.size(84.dp)
                                            )
                                        }
                                    }
                                } else {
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
                                            PackableIcon(
                                                iconKey = "lib_playlists",
                                                contentDescription = null,
                                                tint = colors.softInk,
                                                fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                                                modifier = Modifier.size(56.dp)
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(top = 4.dp)
                                ) {
                                    Text(
                                        text = displayTitle,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    detail?.lastUpdatedText?.takeIf { it.isNotBlank() }?.let { updatedText ->
                                        Text(
                                            text = updatedText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.softInk,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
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
                                        if (playlist.id == JellyfinManager.FAVOURITE_SONGS_PLAYLIST_ID) {
                                            val allFavDownloaded = tracks.isNotEmpty() && tracks.all { DownloadManager.isDownloaded(it.id) }
                                            IconButton(
                                                enabled = tracks.isNotEmpty(),
                                                onClick = {
                                                    if (allFavDownloaded) {
                                                        DownloadManager.deleteDownloads(tracks.map { it.id })
                                                        Toast.makeText(context, "Removed Downloads", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        DownloadManager.init(context)
                                                        DownloadManager.enqueueTracks(tracks)
                                                        Toast.makeText(context, "Downloading ${tracks.size} songs", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                PackableIcon(
                                                    iconKey = if (allFavDownloaded) "action_delete" else "action_download",
                                                    contentDescription = if (allFavDownloaded) "Remove Downloads" else "Download All",
                                                    tint = colors.ink,
                                                    fallbackVector = if (allFavDownloaded) Icons.Outlined.DeleteOutline else Icons.Outlined.ArrowDownward,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        } else {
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
                            if (isFavouriteSongsPlaylist) {
                                com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
                                    colors = listOf(
                                        Color(0xFFFF2D55),
                                        Color(0xFFFF6B35),
                                        Color(0xFF9C1F3B)
                                    ),
                                    modifier = Modifier
                                        .size(300.dp)
                                        .shadow(elevation = 14.dp, shape = RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        PackableIcon(
                                            iconKey = "rating_star_filled",
                                            contentDescription = displayTitle,
                                            tint = Color.White,
                                            fallbackVector = Icons.Filled.Star,
                                            modifier = Modifier.size(124.dp)
                                        )
                                    }
                                }
                            } else {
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
                                        PackableIcon(
                                            iconKey = "lib_playlists",
                                            contentDescription = null,
                                            tint = colors.softInk,
                                            fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                                            modifier = Modifier.size(64.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = displayTitle,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.ink,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 18.dp)
                            )
                            detail?.lastUpdatedText?.takeIf { it.isNotBlank() }?.let { updatedText ->
                                Text(
                                    text = updatedText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.softInk,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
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
                            if (playlist.id == JellyfinManager.FAVOURITE_SONGS_PLAYLIST_ID) {
                                val allFavDownloaded = tracks.isNotEmpty() && tracks.all { DownloadManager.isDownloaded(it.id) }
                                IconButton(
                                    enabled = tracks.isNotEmpty(),
                                    onClick = {
                                        if (allFavDownloaded) {
                                            DownloadManager.deleteDownloads(tracks.map { it.id })
                                            Toast.makeText(context, "Removed Downloads", Toast.LENGTH_SHORT).show()
                                        } else {
                                            DownloadManager.init(context)
                                            DownloadManager.enqueueTracks(tracks)
                                            Toast.makeText(context, "Downloading ${tracks.size} songs", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    PackableIcon(
                                        iconKey = if (allFavDownloaded) "action_delete" else "action_download",
                                        contentDescription = if (allFavDownloaded) "Remove Downloads" else "Download All",
                                        tint = colors.ink,
                                        fallbackVector = if (allFavDownloaded) Icons.Outlined.DeleteOutline else Icons.Outlined.ArrowDownward,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            } else {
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
                }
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
                    itemsIndexed(
                        tracks,
                        key = { index, track -> "${track.id}_$index" }) { index, track ->
                        PlaylistTrackRow(
                            track = track,
                            rankNumber = if (replayTab != null) index + 1 else null,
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
                                    PackableIcon(
                                        iconKey = "nav_chevron_right",
                                        contentDescription = "See all Featured Artists",
                                        tint = colors.softInk,
                                        fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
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
                            PackableIcon(
                                iconKey = "nav_back",
                                contentDescription = "Back",
                                tint = colors.ink,
                                fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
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
                            PackableIcon(
                                iconKey = "action_edit",
                                contentDescription = "Edit Playlist",
                                tint = colors.ink,
                                fallbackVector = Icons.Filled.Edit,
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
    rankNumber: Int? = null,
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
                if (rankNumber != null) {
                    Text(
                        text = "$rankNumber",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.softInk,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .width(24.dp)
                            .padding(end = 6.dp)
                    )
                }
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
                            PackableIcon(
                                iconKey = "playback_equalizer",
                                contentDescription = "Playing",
                                tint = Color.White,
                                fallbackVector = Icons.Filled.Equalizer,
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
                PackableIcon(
                    iconKey = "action_more",
                    contentDescription = "Song Options",
                    tint = colors.softInk,
                    fallbackVector = Icons.Filled.MoreVert,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
            HorizontalDivider(
                color = colors.divider,
                thickness = 0.8.dp,
                modifier = Modifier.padding(start = if (rankNumber != null) 100.dp else 76.dp)
            )
        }
    }
}
