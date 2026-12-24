package com.switchlanez08.lunarmusic

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@OptIn(ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onOpenDownloadedMusic: () -> Unit = {},
    onLoggedOut: () -> Unit = {},
    startOnAudioQuality: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AppSettingsManager.init(context)
    var subPage by remember {
        mutableStateOf(if (startOnAudioQuality) SettingsSubPage.AUDIO_QUALITY else SettingsSubPage.MAIN)
    }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var isRefreshingImages by remember { mutableStateOf(false) }
    var showUpdateImagesDialog by remember { mutableStateOf(false) }
    var imagesToUpdateCount by remember { mutableIntStateOf(0) }

    val handleBack: () -> Unit = {
        when (subPage) {
            SettingsSubPage.MAIN -> onBackClick()
            SettingsSubPage.AUDIO_QUALITY -> {
                if (startOnAudioQuality) onBackClick() else subPage = SettingsSubPage.MAIN
            }
            SettingsSubPage.CROSSFADE,
            SettingsSubPage.EQUALIZER,
            SettingsSubPage.DOWNLOAD_STORAGE,
            SettingsSubPage.DOWNLOADED_MANAGER,
            SettingsSubPage.MOBILE_DATA,
            SettingsSubPage.PLAYBACK_CACHE,
            SettingsSubPage.THEME,
            SettingsSubPage.MOTION,
            SettingsSubPage.INTERFACE -> subPage = SettingsSubPage.MAIN
            SettingsSubPage.MOBILE_STREAMING,
            SettingsSubPage.WIFI_STREAMING,
            SettingsSubPage.DOWNLOAD_QUALITY -> subPage = SettingsSubPage.AUDIO_QUALITY
        }
    }

    BackHandler(onBack = handleBack)

    when (subPage) {
        SettingsSubPage.DOWNLOAD_STORAGE -> {
            DownloadStorageLocationScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.DOWNLOADED_MANAGER -> {
            DownloadedStorageManagerScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.CROSSFADE -> {
            CrossfadeScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.EQUALIZER -> {
            EqualizerSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.AUDIO_QUALITY -> {
            AudioQualityScreen(
                onBackClick = handleBack,
                onOpenMobileStreaming = { subPage = SettingsSubPage.MOBILE_STREAMING },
                onOpenWifiStreaming = { subPage = SettingsSubPage.WIFI_STREAMING },
                onOpenDownloadQuality = { subPage = SettingsSubPage.DOWNLOAD_QUALITY }
            )
            return
        }
        SettingsSubPage.THEME -> {
            ThemeSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.MOTION -> {
            MotionSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.INTERFACE -> {
            InterfaceSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.MOBILE_DATA -> {
            MobileDataSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.MOBILE_STREAMING -> {
            QualityPickerSubScreen(
                title = "Mobile Data Streaming",
                options = listOf(
                    AudioQualityTier.HIGH_EFFICIENCY,
                    AudioQualityTier.HIGH_QUALITY,
                    AudioQualityTier.LOSSLESS,
                    AudioQualityTier.HI_RES_LOSSLESS
                ),
                selectedOption = AppSettingsManager.mobileDataQuality,
                isDownloadPicker = false,
                warnOnMobileData = true,
                onSelect = { AppSettingsManager.updateMobileDataQuality(context, it) },
                onBackClick = handleBack
            )
            return
        }
        SettingsSubPage.PLAYBACK_CACHE -> {
            PlaybackCacheSubScreen(onBackClick = handleBack)
            return
        }
        SettingsSubPage.WIFI_STREAMING -> {
            QualityPickerSubScreen(
                title = "Wi-Fi Streaming",
                options = listOf(
                    AudioQualityTier.HIGH_QUALITY,
                    AudioQualityTier.LOSSLESS,
                    AudioQualityTier.HI_RES_LOSSLESS
                ),
                selectedOption = AppSettingsManager.wifiStreamingQuality,
                isDownloadPicker = false,
                warnOnMobileData = false,
                onSelect = { AppSettingsManager.updateWifiStreamingQuality(context, it) },
                onBackClick = handleBack
            )
            return
        }
        SettingsSubPage.DOWNLOAD_QUALITY -> {
            QualityPickerSubScreen(
                title = "Downloads",
                options = listOf(
                    AudioQualityTier.HIGH_QUALITY,
                    AudioQualityTier.LOSSLESS,
                    AudioQualityTier.HI_RES_LOSSLESS
                ),
                selectedOption = AppSettingsManager.downloadQuality,
                isDownloadPicker = true,
                warnOnMobileData = AppSettingsManager.mobileDataEnabled && AppSettingsManager.mobileDataDownloadsEnabled,
                onSelect = { AppSettingsManager.updateDownloadQuality(context, it) },
                onBackClick = handleBack
            )
            return
        }
        SettingsSubPage.MAIN -> Unit
    }

    val crossfadeSummary = when (AppSettingsManager.crossfadeMode) {
        CrossfadeMode.AUTOMATIC -> "Automatic"
        CrossfadeMode.MANUAL -> {
            val s = AppSettingsManager.crossfadeManualSeconds
            if (s == 1) "1 Second" else "$s Seconds"
        }
        CrossfadeMode.OFF -> "Off"
    }
    val storageSummary = if (AppSettingsManager.useSdCardStorage && DownloadManager.getSdCardStorageDir(context) != null) {
        "SD Card"
    } else {
        "Device Storage"
    }
    val hideBackButton = AppSettingsManager.hideBackAndEditButtons

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp + statusTop, bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
    ) {
        item(key = "settings_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (hideBackButton) 12.dp else 4.dp)
            ) {
                if (!hideBackButton) {
                    IconButton(
                        onClick = handleBack,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(38.dp)
                    ) {
                        PackableIcon(
                            iconKey = "nav_back",
                            contentDescription = "Back",
                            tint = InkColor,
                            fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = "Settings",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // ── 1. AUDIO ──
        item(key = "sec_audio") {
            SettingsSection(header = "AUDIO") {
                SettingsNavRow(
                    title = "Audio Quality",
                    onClick = { subPage = SettingsSubPage.AUDIO_QUALITY }
                )
                SettingsRowDivider()
                SettingsNavRow(
                    title = "Crossfade",
                    subtitle = crossfadeSummary,
                    onClick = { subPage = SettingsSubPage.CROSSFADE }
                )
                SettingsRowDivider()
                val eqSubtitle = when {
                    com.switchlanez08.lunarmusic.playback.equalizer.AutoEqManager.engine ==
                            com.switchlanez08.lunarmusic.playback.equalizer.EqualizerEngine.SYSTEM -> "System Equaliser"
                    com.switchlanez08.lunarmusic.playback.equalizer.AutoEqManager.enabled ->
                        com.switchlanez08.lunarmusic.playback.equalizer.AutoEqManager.activeProfileName
                    else -> "Off"
                }
                SettingsNavRow(
                    title = "Equaliser",
                    subtitle = eqSubtitle,
                    onClick = { subPage = SettingsSubPage.EQUALIZER }
                )
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Sound Check",
                    subtitle = "Automatically adjusts song playback volume to the same level.",
                    checked = AppSettingsManager.soundCheckEnabled,
                    onCheckedChange = { AppSettingsManager.updateSoundCheck(context, it) }
                )
            }
        }

        // ── 2. DOWNLOAD OPTIONS ──
        item(key = "sec_downloads") {
            SettingsSection(header = "DOWNLOAD OPTIONS") {
                SettingsNavRow(
                    title = "Downloads",
                    subtitle = storageSummary,
                    showChevron = false,
                    onClick = { subPage = SettingsSubPage.DOWNLOAD_STORAGE }
                )
                SettingsRowDivider()
                SettingsNavRow(
                    title = "Downloaded Music",
                    showChevron = false,
                    onClick = { subPage = SettingsSubPage.DOWNLOADED_MANAGER }
                )
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Auto-download Favourites",
                    subtitle = "Automatically download songs, albums, and playlists when marked as favourite.",
                    checked = AppSettingsManager.autoDownloadFavorites,
                    onCheckedChange = { AppSettingsManager.updateAutoDownloadFavorites(context, it) }
                )
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Download Animated Covers",
                    subtitle = "Save animated album covers for offline playback when downloading songs.",
                    checked = AppSettingsManager.downloadAnimatedCovers,
                    onCheckedChange = { AppSettingsManager.updateDownloadAnimatedCovers(context, it) }
                )
                SettingsRowDivider()
                SettingsNavRow(
                    title = if (isRefreshingImages) "Updating Images…" else "Update Images",
                    showChevron = false,
                    onClick = {
                        if (!isRefreshingImages) {
                            scope.launch {
                                val count = withContext(Dispatchers.IO) {
                                    if (LibrarySyncManager.isReady()) {
                                        val dao = LibrarySyncManager.dao()
                                        val albumUrls = dao.getAllAlbumsOnce().mapNotNull { it.imageUrl }
                                        val playlistUrls = dao.getAllPlaylistsOnce().mapNotNull { it.imageUrl }
                                        val artistUrls = if (AppSettingsManager.syncArtistImages) {
                                            dao.getAllArtistsOnce().flatMap { listOfNotNull(it.imageUrl, it.heroImageUrl) }
                                        } else {
                                            emptyList()
                                        }
                                        (albumUrls + playlistUrls + artistUrls)
                                            .filter { it.isNotBlank() }
                                            .distinct()
                                            .size
                                    } else {
                                        0
                                    }
                                }
                                imagesToUpdateCount = count.coerceAtLeast(1)
                                showUpdateImagesDialog = true
                            }
                        }
                    }
                )
            }
        }

        // ── 2B. LIBRARY SYNC ──
        item(key = "sec_library_sync") {
            var isSyncingLibrary by remember { mutableStateOf(false) }
            var isRebuildingLibrary by remember { mutableStateOf(false) }
            var showFullResyncConfirm by remember { mutableStateOf(false) }
            val busy = isSyncingLibrary || isRebuildingLibrary

            if (showFullResyncConfirm) {
                AlertDialog(
                    onDismissRequest = { showFullResyncConfirm = false },
                    containerColor = GroupCardBg,
                    shape = RoundedCornerShape(22.dp),
                    title = {
                        Text(
                            text = "Re-sync Full Library?",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = InkColor
                        )
                    },
                    text = {
                        Text(
                            text = "This will clear the local library database and rebuild everything from your Jellyfin server.",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = SubInkColor
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showFullResyncConfirm = false
                                isRebuildingLibrary = true
                                scope.launch {
                                    LibrarySyncManager.syncAllCaches()
                                    isRebuildingLibrary = false
                                    Toast.makeText(context, "Full library re-synced", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Text("Re-sync", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showFullResyncConfirm = false }) {
                            Text("Cancel", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
            }

            SettingsSection(header = "LIBRARY SYNC") {
                SettingsToggleRow(
                    title = "Sync on Every Startup",
                    subtitle = "Automatically check for new and updated music every time you open the app.",
                    checked = AppSettingsManager.syncOnEveryStartup,
                    onCheckedChange = { AppSettingsManager.updateSyncOnEveryStartup(context, it) }
                )
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Persistent Image Cache",
                    subtitle = "Keep synced album, playlist, and artist artwork cached on disk for instant offline viewing.",
                    checked = AppSettingsManager.persistentImageCache,
                    onCheckedChange = { enabled ->
                        AppSettingsManager.updatePersistentImageCache(context, enabled)
                        if (!enabled) {
                            scope.launch(Dispatchers.IO) {
                                Coil.imageLoader(context).diskCache?.clear()
                            }
                        }
                    }
                )
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Sync Artist Images",
                    subtitle = "Cache artist portraits and backdrop banners locally for offline browsing.",
                    checked = AppSettingsManager.syncArtistImages,
                    enabled = AppSettingsManager.persistentImageCache,
                    onCheckedChange = { AppSettingsManager.updateSyncArtistImages(context, it) }
                )
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Sync MP4 Animated Covers",
                    subtitle = "Pre-download animated motion cover videos during sync so they play offline.",
                    checked = AppSettingsManager.syncMp4Covers,
                    onCheckedChange = { AppSettingsManager.updateSyncMp4Covers(context, it) }
                )
                SettingsRowDivider()
                SettingsNavRow(
                    title = if (isSyncingLibrary) "Syncing Library…" else "Sync Library",
                    subtitle = "Check for newly added or modified songs, albums & playlists.",
                    showChevron = false,
                    enabled = !busy,
                    onClick = {
                        if (!busy) {
                            isSyncingLibrary = true
                            scope.launch {
                                LibrarySyncManager.syncRecentDelta()
                                isSyncingLibrary = false
                                Toast.makeText(context, "Library up to date", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
                SettingsRowDivider()
                SettingsNavRow(
                    title = if (isRebuildingLibrary) "Re-syncing Full Library…" else "Re-sync Full Library",
                    subtitle = "Clear the local database and perform a complete sync from Jellyfin.",
                    showChevron = false,
                    enabled = !busy,
                    onClick = {
                        if (!busy) {
                            showFullResyncConfirm = true
                        }
                    }
                )
            }
        }

        // ── 3. DATA ──
        item(key = "sec_data") {
            SettingsSection(header = "DATA") {
                SettingsNavRow(
                    title = "Mobile Data",
                    subtitle = "Manage the use of mobile data for updating your library and loading artwork.",
                    showChevron = false,
                    onClick = { subPage = SettingsSubPage.MOBILE_DATA }
                )
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Mobile Data Saver",
                    subtitle = "Sets your music and images quality to low and disables downloads.",
                    checked = AppSettingsManager.mobileDataSaverEnabled,
                    onCheckedChange = { AppSettingsManager.updateMobileDataSaver(context, it) }
                )
                SettingsRowDivider()
                SettingsNavRow(
                    title = "Playback Cache",
                    subtitle = "Temporarily stores music on this device while you're listening to provide smoother playback and reduced data usage. Currently ${
                        formatPlaybackCacheLabel(
                            AppSettingsManager.playbackCacheMb
                        )
                    }.",
                    showChevron = false,
                    onClick = { subPage = SettingsSubPage.PLAYBACK_CACHE }
                )
            }
        }

        // ── 4. DISPLAY OPTIONS ──
        item(key = "sec_display") {
            SettingsSection(header = "DISPLAY OPTIONS") {
                SettingsNavRow(
                    title = "Theme",
                    subtitle = AppSettingsManager.themeMode.title,
                    showChevron = false,
                    onClick = { subPage = SettingsSubPage.THEME }
                )
                SettingsRowDivider()
                SettingsNavRow(
                    title = "Interface",
                    subtitle = "Customize navigation, mini player gestures, and layout.",
                    showChevron = false,
                    onClick = { subPage = SettingsSubPage.INTERFACE }
                )
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Adaptive Background",
                    subtitle = "Match album, artist, playlist, and Now Playing backgrounds to the artwork.",
                    checked = AppSettingsManager.adaptiveBackgroundEnabled,
                    onCheckedChange = {
                        AppSettingsManager.updateAdaptiveBackgroundEnabled(context, it)
                    }
                )
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Artist Logos",
                    subtitle = "Display custom artist logos on artist pages instead of text titles.",
                    checked = AppSettingsManager.artistLogosEnabled,
                    onCheckedChange = {
                        AppSettingsManager.updateArtistLogosEnabled(context, it)
                    }
                )
                SettingsRowDivider()
                SettingsNavRow(
                    title = "Motion",
                    subtitle = "Manage how animations are displayed.",
                    showChevron = false,
                    onClick = { subPage = SettingsSubPage.MOTION }
                )
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = GroupCardBg,
            title = { Text("Sign Out?", fontWeight = FontWeight.Bold, color = InkColor) },
            text = { Text("You will need to enter your Jellyfin server URL and credentials again.", color = SubInkColor) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        JellyfinManager.logout()
                        onLoggedOut()
                    }
                ) {
                    Text("Sign Out", color = AccentRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = AccentBlue)
                }
            }
        )
    }

    if (showUpdateImagesDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateImagesDialog = false },
            containerColor = GroupCardBg,
            shape = RoundedCornerShape(22.dp),
            title = {
                Text(
                    text = "Update Images",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkColor
                )
            },
            text = {
                Text(
                    text = "Lunar Music needs to update $imagesToUpdateCount ${if (imagesToUpdateCount == 1) "image" else "images"} in your library.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = SubInkColor
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUpdateImagesDialog = false
                        isRefreshingImages = true
                        scope.launch {
                            val updatedCount = withContext(Dispatchers.IO) {
                                val loader = Coil.imageLoader(context)
                                loader.diskCache?.clear()
                                loader.memoryCache?.clear()

                                if (!LibrarySyncManager.isReady()) return@withContext 0
                                val dao = LibrarySyncManager.dao()
                                val albumUrls = dao.getAllAlbumsOnce().mapNotNull { it.imageUrl }
                                val playlistUrls = dao.getAllPlaylistsOnce().mapNotNull { it.imageUrl }
                                val artistUrls = if (AppSettingsManager.syncArtistImages) {
                                    dao.getAllArtistsOnce().flatMap { listOfNotNull(it.imageUrl, it.heroImageUrl) }
                                } else {
                                    emptyList()
                                }

                                val allUrls = (albumUrls + playlistUrls + artistUrls)
                                    .filter { it.isNotBlank() }
                                    .distinct()

                                for (chunk in allUrls.chunked(8)) {
                                    chunk.map { url ->
                                        async {
                                            runCatching {
                                                loader.execute(
                                                    coil.request.ImageRequest.Builder(context)
                                                        .data(url)
                                                        .build()
                                                )
                                            }
                                        }
                                    }.awaitAll()
                                }
                                LibrarySyncManager.notifyPlaylistsChanged()
                                allUrls.size
                            }
                            isRefreshingImages = false
                            Toast.makeText(
                                context,
                                "Updated $updatedCount ${if (updatedCount == 1) "image" else "images"}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                ) {
                    Text("OK", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateImagesDialog = false }) {
                    Text("LATER", color = AccentBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
