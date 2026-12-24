package com.switchlanez08.lunarmusic

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.UUID

internal fun formatPlaybackCacheLabel(mb: Int): String = when (mb) {
    1000 -> "1 GB"
    2000 -> "2 GB"
    5000 -> "5 GB"
    else -> "$mb MB"
}

@Composable
internal fun DownloadStorageLocationScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val hasSdCard = remember { DownloadManager.getSdCardStorageDir(context) != null }
    val useSdCard = AppSettingsManager.useSdCardStorage && hasSdCard
    val freeBytes = remember(useSdCard) {
        DownloadManager.getAvailableFreeBytes(useSdCard, context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        SettingsTopBar(
            title = "Downloads",
            onBackClick = onBackClick,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AppSettingsManager.updateUseSdCardStorage(context, false) }
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "Device Storage",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = InkColor,
                    modifier = Modifier.weight(1f)
                )
                RadioButton(
                    selected = !useSdCard,
                    onClick = { AppSettingsManager.updateUseSdCardStorage(context, false) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentBlue,
                        unselectedColor = AppTheme.colors.faintInk
                    )
                )
            }
            SettingsRowDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = hasSdCard) {
                        AppSettingsManager.updateUseSdCardStorage(context, true)
                    }
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "SD Card",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasSdCard) InkColor else AppTheme.colors.faintInk,
                    modifier = Modifier.weight(1f)
                )
                RadioButton(
                    selected = useSdCard,
                    enabled = hasSdCard,
                    onClick = { AppSettingsManager.updateUseSdCardStorage(context, true) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentBlue,
                        unselectedColor = AppTheme.colors.faintInk,
                        disabledUnselectedColor = AppTheme.colors.faintInk
                    )
                )
            }
        }
        Text(
            text = "${formatStorageSize(freeBytes)} Free.",
            fontSize = 13.sp,
            color = SubInkColor,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 6.dp)
        )
    }
}

@Composable
internal fun MobileDataSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val useMobileData = AppSettingsManager.mobileDataEnabled
    val streamingOn = useMobileData
    val downloadsOn = useMobileData && AppSettingsManager.mobileDataDownloadsEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        SettingsTopBar(
            title = "Mobile Data",
            onBackClick = onBackClick,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
            SettingsToggleRow(
                title = "Use Mobile Data",
                checked = useMobileData,
                onCheckedChange = { AppSettingsManager.updateMobileData(context, it) }
            )
            SettingsRowDivider()
            MobileDataChildToggleRow(
                title = "Streaming",
                checked = streamingOn,
                enabled = useMobileData,
                onCheckedChange = { AppSettingsManager.updateMobileData(context, it) }
            )
            SettingsRowDivider()
            MobileDataChildToggleRow(
                title = "Downloads",
                checked = downloadsOn,
                enabled = useMobileData,
                onCheckedChange = { AppSettingsManager.updateMobileDataDownloads(context, it) }
            )
        }
    }
}

@Composable
internal fun PlaybackCacheSubScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val selectedMb = AppSettingsManager.playbackCacheMb
    val options = listOf(0, 200, 500, 1000, 2000, 5000)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        SettingsTopBar(
            title = "Playback Cache",
            onBackClick = onBackClick,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GroupCardBg)
        ) {
            options.forEachIndexed { index, mb ->
                if (index > 0) SettingsRowDivider()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { AppSettingsManager.updatePlaybackCacheMb(context, mb) }
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp)
                ) {
                    Text(
                        text = formatPlaybackCacheLabel(mb),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkColor,
                        modifier = Modifier.weight(1f)
                    )
                    RadioButton(
                        selected = selectedMb == mb,
                        onClick = { AppSettingsManager.updatePlaybackCacheMb(context, mb) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = AccentBlue,
                            unselectedColor = AppTheme.colors.faintInk
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileDataChildToggleRow(
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) InkColor else AppTheme.colors.faintInk,
            modifier = Modifier.weight(1f).padding(end = 16.dp)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AppTheme.colors.onAccent,
                checkedTrackColor = AccentBlue,
                uncheckedThumbColor = InkColor,
                uncheckedTrackColor = AppTheme.colors.pillFill,
                uncheckedBorderColor = Color.Transparent,
                disabledCheckedThumbColor = AppTheme.colors.onAccent,
                disabledCheckedTrackColor = AppTheme.colors.faintInk,
                disabledUncheckedThumbColor = AppTheme.colors.faintInk,
                disabledUncheckedTrackColor = AppTheme.colors.pillFill,
                disabledUncheckedBorderColor = Color.Transparent
            )
        )
    }
}

private data class DownloadedSongEntry(
    val id: UUID,
    val title: String,
    val artist: String,
    val albumTitle: String,
    val imageUrl: String?,
    val sizeBytes: Long
)

private data class DownloadedAlbumEntry(
    val title: String,
    val artist: String,
    val imageUrl: String?,
    val songs: List<DownloadedSongEntry>,
    val totalBytes: Long
)

private data class DownloadedArtistEntry(
    val name: String,
    val imageUrl: String?,
    val albums: List<DownloadedAlbumEntry>,
    val totalSongs: Int,
    val totalBytes: Long
)

@Composable
internal fun DownloadedStorageManagerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    var allSongs by remember { mutableStateOf<List<DownloadedSongEntry>>(emptyList()) }
    var artistAvatars by remember { mutableStateOf<Map<String, String?>>(emptyMap()) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var selectedArtistName by remember { mutableStateOf<String?>(null) }
    var selectedAlbumTitle by remember { mutableStateOf<String?>(null) }
    var isEditing by remember { mutableStateOf(false) }
    val selectedTrackIds = remember { mutableStateListOf<UUID>() }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(refreshTrigger) {
        val loaded = withContext(Dispatchers.IO) {
            val downloadedIds = DownloadManager.getDownloadedTrackIds()
            val dao = if (LibrarySyncManager.isReady()) LibrarySyncManager.dao() else null
            val cachedTracksById = dao?.getAllTracksOnce()?.associateBy { it.id }.orEmpty()
            val cachedArtists = dao?.getAllArtistsOnce().orEmpty()
            val avatarMap = cachedArtists.associate { it.name.lowercase().trim() to it.imageUrl }
            val entries = downloadedIds.mapNotNull { id ->
                val size = DownloadManager.getDownloadedFileSize(id)
                if (size <= 0L) return@mapNotNull null
                val entity = cachedTracksById[id.toString()]
                DownloadedSongEntry(
                    id = id,
                    title = entity?.title ?: "Track $id",
                    artist = entity?.artist?.ifBlank { "Unknown Artist" } ?: "Unknown Artist",
                    albumTitle = entity?.albumTitle?.ifBlank { "Unknown Album" } ?: "Unknown Album",
                    imageUrl = entity?.imageUrl,
                    sizeBytes = size
                )
            }
            entries to avatarMap
        }
        allSongs = loaded.first
        artistAvatars = loaded.second
    }

    val groupedArtists = remember(allSongs, artistAvatars) {
        allSongs
            .groupBy { it.artist }
            .map { (artistName, songs) ->
                val albums = songs
                    .groupBy { it.albumTitle }
                    .map { (albumTitle, albumSongs) ->
                        DownloadedAlbumEntry(
                            title = albumTitle,
                            artist = artistName,
                            imageUrl = albumSongs.firstNotNullOfOrNull { it.imageUrl },
                            songs = albumSongs.sortedBy { it.title.lowercase() },
                            totalBytes = albumSongs.sumOf { it.sizeBytes }
                        )
                    }
                    .sortedByDescending { it.totalBytes }
                val directAvatar = artistAvatars[artistName.lowercase().trim()]
                    ?: artistName.split("&", ",").firstNotNullOfOrNull { part ->
                        artistAvatars[part.lowercase().trim()]
                    }
                    ?: albums.firstNotNullOfOrNull { it.imageUrl }
                DownloadedArtistEntry(
                    name = artistName,
                    imageUrl = directAvatar,
                    albums = albums,
                    totalSongs = songs.size,
                    totalBytes = songs.sumOf { it.sizeBytes }
                )
            }
            .sortedByDescending { it.totalBytes }
    }

    val currentArtist = groupedArtists.find { it.name == selectedArtistName }
    val currentAlbum = currentArtist?.albums?.find { it.title == selectedAlbumTitle }

    val handleLevelBack: () -> Unit = {
        if (isEditing) {
            isEditing = false
            selectedTrackIds.clear()
        } else if (selectedAlbumTitle != null) {
            selectedAlbumTitle = null
        } else if (selectedArtistName != null) {
            selectedArtistName = null
        } else {
            onBackClick()
        }
    }

    BackHandler(onBack = handleLevelBack)

    val topTitle = when {
        currentAlbum != null -> currentAlbum.title
        currentArtist != null -> currentArtist.name
        else -> "Downloaded"
    }

    fun toggleTrackSelection(ids: List<UUID>) {
        val allSelected = ids.isNotEmpty() && ids.all { it in selectedTrackIds }
        if (allSelected) {
            selectedTrackIds.removeAll(ids)
        } else {
            ids.forEach { if (it !in selectedTrackIds) selectedTrackIds.add(it) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .statusBarsPadding()
    ) {
        val hasTrailingAction = isEditing || allSongs.isNotEmpty()
        SettingsTopBar(
            title = topTitle,
            onBackClick = handleLevelBack,
            hasTrailingAction = hasTrailingAction,
            titleHorizontalPaddingDp = 96,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            if (isEditing) {
                if (selectedTrackIds.isNotEmpty()) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(GroupCardBg)
                    ) {
                        PackableIcon(
                            iconKey = "action_delete",
                            contentDescription = "Delete selected",
                            tint = InkColor,
                            fallbackVector = Icons.Filled.DeleteOutline,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = {
                        isEditing = false
                        selectedTrackIds.clear()
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(AccentBlue)
                ) {
                    PackableIcon(
                        iconKey = "action_check",
                        contentDescription = "Done",
                        tint = AppTheme.colors.onAccent,
                        fallbackVector = Icons.Filled.Check,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else if (allSongs.isNotEmpty()) {
                IconButton(
                    onClick = {
                        selectedTrackIds.clear()
                        isEditing = true
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(GroupCardBg)
                ) {
                    PackableIcon(
                        iconKey = "action_edit",
                        contentDescription = "Edit Downloads",
                        tint = InkColor,
                        fallbackVector = Icons.Filled.Edit,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (allSongs.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = "No Downloaded Music",
                    fontSize = 16.sp,
                    color = SubInkColor
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 170.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    currentAlbum != null -> {
                        item(key = "album_songs") {
                            SettingsSection(header = "SONGS") {
                                currentAlbum.songs.forEachIndexed { index, song ->
                                    if (index > 0) SettingsRowDivider()
                                    val checked = song.id in selectedTrackIds
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = isEditing) {
                                                toggleTrackSelection(listOf(song.id))
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(AppTheme.colors.pillFill)
                                        ) {
                                            if (song.imageUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = song.imageUrl,
                                                    contentDescription = song.title,
                                                    contentScale = ContentScale.Crop,
                                                    maxSizePx = 150,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.MusicNote,
                                                    contentDescription = null,
                                                    tint = SubInkColor
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Text(
                                            text = song.title,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = InkColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                                        )
                                        Text(
                                            text = formatStorageSize(song.sizeBytes),
                                            fontSize = 15.sp,
                                            color = SubInkColor
                                        )
                                        if (isEditing) {
                                            Spacer(modifier = Modifier.width(12.dp))
                                            LunarSquareCheckbox(checked = checked)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    currentArtist != null -> {
                        item(key = "artist_albums") {
                            SettingsSection(header = "ALBUMS") {
                                currentArtist.albums.forEachIndexed { index, album ->
                                    if (index > 0) SettingsRowDivider()
                                    val albumIds = album.songs.map { it.id }
                                    val checked = albumIds.isNotEmpty() && albumIds.all { it in selectedTrackIds }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (isEditing) {
                                                    toggleTrackSelection(albumIds)
                                                } else {
                                                    selectedAlbumTitle = album.title
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(AppTheme.colors.pillFill)
                                        ) {
                                            if (album.imageUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = album.imageUrl,
                                                    contentDescription = album.title,
                                                    contentScale = ContentScale.Crop,
                                                    maxSizePx = 150,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.MusicNote,
                                                    contentDescription = null,
                                                    tint = SubInkColor
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = album.title,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = InkColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${album.songs.size} ${if (album.songs.size == 1) "song" else "songs"}",
                                                fontSize = 13.sp,
                                                color = SubInkColor
                                            )
                                        }
                                        Text(
                                            text = formatStorageSize(album.totalBytes),
                                            fontSize = 15.sp,
                                            color = SubInkColor
                                        )
                                        if (isEditing) {
                                            Spacer(modifier = Modifier.width(12.dp))
                                            LunarSquareCheckbox(checked = checked)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        item(key = "music_summary") {
                            val totalBytes = allSongs.sumOf { it.sizeBytes }
                            val allIds = allSongs.map { it.id }
                            val allChecked = allIds.isNotEmpty() && allIds.all { it in selectedTrackIds }
                            SettingsSection(header = "MUSIC") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = isEditing) {
                                            toggleTrackSelection(allIds)
                                        }
                                        .padding(horizontal = 18.dp, vertical = 16.dp)
                                ) {
                                    Text(
                                        text = "All Downloads",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = InkColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatStorageSize(totalBytes),
                                        fontSize = 15.sp,
                                        color = SubInkColor
                                    )
                                    if (isEditing) {
                                        Spacer(modifier = Modifier.width(12.dp))
                                        LunarSquareCheckbox(checked = allChecked)
                                    }
                                }
                            }
                        }
                        item(key = "artists_breakdown") {
                            SettingsSection(header = "ARTISTS") {
                                groupedArtists.forEachIndexed { index, artist ->
                                    if (index > 0) SettingsRowDivider()
                                    val artistTrackIds = artist.albums.flatMap { alb -> alb.songs.map { it.id } }
                                    val checked = artistTrackIds.isNotEmpty() && artistTrackIds.all { it in selectedTrackIds }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (isEditing) {
                                                    toggleTrackSelection(artistTrackIds)
                                                } else {
                                                    selectedArtistName = artist.name
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(AppTheme.colors.pillFill)
                                        ) {
                                            if (artist.imageUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = artist.imageUrl,
                                                    contentDescription = artist.name,
                                                    contentScale = ContentScale.Crop,
                                                    maxSizePx = 150,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Person,
                                                    contentDescription = null,
                                                    tint = SubInkColor
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(
                                                text = artist.name,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = InkColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${artist.totalSongs} ${if (artist.totalSongs == 1) "song" else "songs"}",
                                                fontSize = 13.sp,
                                                color = SubInkColor
                                            )
                                        }
                                        Text(
                                            text = formatStorageSize(artist.totalBytes),
                                            fontSize = 15.sp,
                                            color = SubInkColor
                                        )
                                        if (isEditing) {
                                            Spacer(modifier = Modifier.width(12.dp))
                                            LunarSquareCheckbox(checked = checked)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        val count = selectedTrackIds.size
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = if (count == 1) "Remove Download?" else "Remove $count Downloads?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor
                )
            },
            text = {
                Text(
                    text = "These downloaded files will be deleted from your device storage.",
                    fontSize = 14.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        DownloadManager.deleteDownloads(selectedTrackIds.toList())
                        selectedTrackIds.clear()
                        isEditing = false
                        showDeleteConfirm = false
                        refreshTrigger++
                        Toast.makeText(context, "Downloads removed", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Remove", color = AccentRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
