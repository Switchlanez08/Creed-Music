package com.switchlanez08.lunarmusic

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Remove

private data class LibraryAutocompleteIndex(
    val artists: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val albums: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val moods: List<String> = emptyList()
)
@Composable
fun SmartPlaylistCreatorSheet(
    existingPlaylistId: UUID? = null,
    initialTitle: String = "",
    initialDescription: String = "",
    initialImageUrl: String? = null,
    initialTags: List<String> = emptyList(),
    initialSmartConfig: SmartPlaylistConfig? = null,
    onDismiss: () -> Unit,
    onSaved: (JellyfinPlaylist) -> Unit
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val existingArtistTag = remember(initialTags) {
        initialTags.firstOrNull {
            it.startsWith("ARTIST:", ignoreCase = true) || it.startsWith("ARTIST=", ignoreCase = true)
        }?.substringAfter(':')?.substringAfter('=')?.trim().orEmpty()
    }
    val existingGenreTags = remember(initialTags) {
        JellyfinManager.extractTagGenres(initialTags)
    }

    var name by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf(SmartPlaylistSerializer.stripMetadata(initialDescription)) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var customImageUrl by remember { mutableStateOf("") }
    var showCoverMenu by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showCustomLimitDialog by remember { mutableStateOf(false) }

    var tagTpfy by remember { mutableStateOf(initialTags.any { it.equals("TPFY", ignoreCase = true) }) }
    var tagMood by remember { mutableStateOf(initialTags.any { it.equals("MOOD", ignoreCase = true) }) }
    var tagSars by remember { mutableStateOf(initialTags.any { it.equals("SARS", ignoreCase = true) }) }
    var tagArtistEnabled by remember { mutableStateOf(existingArtistTag.isNotEmpty()) }
    var tagArtistName by remember { mutableStateOf(existingArtistTag) }
    var tagGenreEnabled by remember { mutableStateOf(existingGenreTags.isNotEmpty()) }
    var selectedGenres by remember { mutableStateOf(existingGenreTags) }

    var autoDownloadEnabled by remember(existingPlaylistId) {
        mutableStateOf(existingPlaylistId?.let { JellyfinManager.isPlaylistAutoDownloadEnabled(it) } ?: false)
    }
    var isSmartEnabled by remember { mutableStateOf(existingPlaylistId == null || initialSmartConfig != null) }
    var rootMatchMode by remember { mutableStateOf(initialSmartConfig?.matchMode ?: SmartMatchMode.ALL) }
    var ruleNodes by remember {
        mutableStateOf(initialSmartConfig?.nodes ?: listOf<SmartRuleNode>(SmartRuleNode.Rule()))
    }
    var limitCount by remember { mutableStateOf<Int?>(initialSmartConfig?.limitCount ?: 50) }
    var sortBy by remember { mutableStateOf(initialSmartConfig?.sortBy ?: SmartSortBy.RANDOM) }

    var matchedTracksPreview by remember { mutableStateOf<List<TrackEntity>?>(null) }
    var previewFailed by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var autocompleteIndex by remember { mutableStateOf(LibraryAutocompleteIndex()) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedImageUri = uri
            customImageUrl = ""
        }
    }

    val currentConfig = remember(isSmartEnabled, rootMatchMode, ruleNodes, limitCount, sortBy) {
        if (!isSmartEnabled) null
        else SmartPlaylistConfig(
            matchMode = rootMatchMode,
            nodes = ruleNodes,
            limitCount = limitCount,
            sortBy = sortBy
        )
    }

    LaunchedEffect(Unit) {
        launch { runCatching { SmartPlaylistEvaluator.prefetch() } }

        // 1. Instant 0ms local Room + disk snapshot hydration
        launch {
            val (artists, albums, localGenres) = withContext(Dispatchers.IO) {
                val allAlbums = if (LibrarySyncManager.isReady()) LibrarySyncManager.dao().getAllAlbumsOnce() else emptyList()
                val a = if (LibrarySyncManager.isReady()) {
                    LibrarySyncManager.dao().getAllArtistsOnce()
                        .map { it.name.trim() }
                        .filter { it.isNotEmpty() }
                        .distinctBy { it.lowercase() }
                        .sorted()
                } else emptyList()
                val al = allAlbums
                    .map { it.title.trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .sorted()
                val roomGenres = allAlbums
                    .flatMap { alb ->
                        alb.genreAndYear.substringBefore(" · ")
                            .split("/", ",")
                    }
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.equals("Music", ignoreCase = true) }
                val g = (roomGenres + SmartPlaylistEvaluator.getCachedGenres() + existingGenreTags)
                    .distinctBy { it.lowercase() }
                    .sorted()
                Triple(a, al, g)
            }
            autocompleteIndex = autocompleteIndex.copy(
                artists = (autocompleteIndex.artists + artists).distinctBy { it.lowercase() }.sorted(),
                albums = (autocompleteIndex.albums + albums).distinctBy { it.lowercase() }.sorted(),
                genres = (autocompleteIndex.genres + localGenres).distinctBy { it.lowercase() }.sorted()
            )
        }

        // 2. Load Jellyfin genre cards (same source as SearchScreen)
        launch {
            val networkGenres = withContext(Dispatchers.IO) {
                val cached = runCatching { JellyfinManager.getMusicGenres(forceNetwork = false) }.getOrDefault(emptyList())
                val resolved = cached.ifEmpty {
                    runCatching { JellyfinManager.getMusicGenres(forceNetwork = true) }.getOrDefault(emptyList())
                }
                resolved.map { it.name.trim() }.filter { it.isNotEmpty() }
            }
            if (networkGenres.isNotEmpty()) {
                autocompleteIndex = autocompleteIndex.copy(
                    genres = (autocompleteIndex.genres + networkGenres)
                        .distinctBy { it.lowercase() }
                        .sorted()
                )
            }
        }

        // 3. Hydrate tags & moods independently once smart_track_meta finishes
        launch {
            val (tags, moods) = withContext(Dispatchers.IO) {
                val t = runCatching { SmartPlaylistEvaluator.getAllAvailableTags() }.getOrDefault(emptyList())
                val m = runCatching { SmartPlaylistEvaluator.getAllAvailableMoods() }.getOrDefault(emptyList())
                t to m
            }
            autocompleteIndex = autocompleteIndex.copy(tags = tags, moods = moods)
        }
    }

    var isEvaluatingPreview by remember { mutableStateOf(false) }

    LaunchedEffect(currentConfig) {
        previewFailed = false
        val config = currentConfig ?: run {
            matchedTracksPreview = null
            isEvaluatingPreview = false
            return@LaunchedEffect
        }
        isEvaluatingPreview = true
        delay(260.milliseconds)
        try {
            matchedTracksPreview = SmartPlaylistEvaluator.evaluateLocalTracks(config)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            previewFailed = true
        } finally {
            isEvaluatingPreview = false
        }
    }

    if (showCustomLimitDialog) {
        var tempLimit by remember { mutableStateOf((limitCount ?: 50).toString()) }
        AlertDialog(
            onDismissRequest = { showCustomLimitDialog = false },
            containerColor = colors.surfaceGrouped,
            title = { Text("Custom Song Limit", color = colors.ink, fontWeight = FontWeight.Bold) },
            text = {
                CompactInput(
                    value = tempLimit,
                    onValueChange = { tempLimit = it.filter { ch -> ch.isDigit() } },
                    placeholder = "e.g. 75",
                    containerColor = colors.pillFill,
                    keyboardType = KeyboardType.Number
                )
            },
            confirmButton = {
                val canSet = (tempLimit.toIntOrNull() ?: 0) > 0
                TextButton(
                    enabled = canSet,
                    onClick = {
                        val parsed = tempLimit.toIntOrNull()
                        if (parsed != null && parsed > 0) {
                            limitCount = parsed
                        }
                        showCustomLimitDialog = false
                    }
                ) {
                    Text("Set Limit", color = if (canSet) colors.accent else colors.faintInk, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomLimitDialog = false }) {
                    Text("Cancel", color = colors.softInk)
                }
            }
        )
    }

    if (showUrlDialog) {
        var tempUrl by remember { mutableStateOf(customImageUrl) }
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            containerColor = colors.surfaceGrouped,
            title = { Text("Cover Image URL", color = colors.ink, fontWeight = FontWeight.Bold) },
            text = {
                CompactInput(
                    value = tempUrl,
                    onValueChange = { tempUrl = it },
                    placeholder = "https://example.com",
                    containerColor = colors.pillFill
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    customImageUrl = tempUrl.trim()
                    if (customImageUrl.isNotEmpty()) selectedImageUri = null
                    showUrlDialog = false
                }) {
                    Text("Use URL", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) {
                    Text("Cancel", color = colors.softInk)
                }
            }
        )
    }
    val onSave: () -> Unit = {
        isSaving = true
        scope.launch {
            val tags = buildList {
                if (tagTpfy) add("TPFY")
                if (tagMood) add("MOOD")
                if (tagSars) add("SARS")
                if (tagArtistEnabled && tagArtistName.trim().isNotEmpty()) {
                    add("ARTIST: ${tagArtistName.trim()}")
                }
                if (tagGenreEnabled) {
                    selectedGenres
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinctBy { it.lowercase() }
                        .forEach { add("GENRE:$it") }
                }
            }
            val hasCustomCover = selectedImageUri != null ||
                    customImageUrl.isNotBlank() ||
                    !initialImageUrl.isNullOrBlank()
            val resolvedCoverUri = selectedImageUri ?: if (existingPlaylistId == null && !hasCustomCover) {
                withContext(Dispatchers.Default) {
                    generateWrappedPlaylistCoverUri(
                        context = context,
                        title = name.trim()
                    )
                }
            } else {
                null
            }
            val created = JellyfinManager.createOrUpdateUserPlaylist(
                context = context,
                existingId = existingPlaylistId,
                name = name.trim(),
                description = description.trim(),
                tags = tags,
                coverUri = resolvedCoverUri,
                coverUrl = customImageUrl.takeIf { it.isNotBlank() },
                smartConfig = currentConfig,
                autoDownload = autoDownloadEnabled
            )
            isSaving = false
            if (created != null) {
                Toast.makeText(
                    context,
                    if (existingPlaylistId != null) "Playlist updated" else "Playlist created",
                    Toast.LENGTH_SHORT
                ).show()
                onSaved(created)
            } else {
                Toast.makeText(context, "Could not save playlist on server", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val formSnapshot: List<Any?> = listOf(
        name, description, selectedImageUri, customImageUrl,
        tagTpfy, tagMood, tagSars,
        tagArtistEnabled, tagArtistName, tagGenreEnabled, selectedGenres,
        autoDownloadEnabled, isSmartEnabled, rootMatchMode, ruleNodes, limitCount, sortBy
    )
    val originalSnapshot = remember { formSnapshot }
    var showDiscardDialog by remember { mutableStateOf(false) }
    val requestDismiss: () -> Unit = {
        if (!isSaving) {
            if (formSnapshot != originalSnapshot) showDiscardDialog = true else onDismiss()
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = colors.surfaceGrouped,
            title = { Text("Discard changes?", color = colors.ink, fontWeight = FontWeight.Bold) },
            text = { Text("Your changes to this playlist won't be saved.", color = colors.softInk) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onDismiss()
                }) {
                    Text("Discard", color = colors.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep editing", color = colors.softInk)
                }
            }
        )
    }

    Dialog(
        onDismissRequest = requestDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        val isDark = colors.isOledDark
        val hideStatusBar = AppSettingsManager.hideStatusBar
        val cameraCutoutPadding = AppSettingsManager.cameraCutoutPadding
        SideEffect {
            val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
            if (dialogWindow != null) {
                WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                dialogWindow.clearFlags(android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
                dialogWindow.addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                @Suppress("DEPRECATION")
                dialogWindow.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                dialogWindow.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    dialogWindow.attributes = dialogWindow.attributes.apply {
                        layoutInDisplayCutoutMode =
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                            } else {
                                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                            }
                    }
                }
                val insetsController = WindowCompat.getInsetsController(dialogWindow, dialogView)
                insetsController.isAppearanceLightStatusBars = !isDark
                insetsController.isAppearanceLightNavigationBars = !isDark
                insetsController.systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (hideStatusBar) {
                    insetsController.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                } else {
                    insetsController.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                }
            }
        }
        val dialogCutoutTop = if (hideStatusBar && cameraCutoutPadding) {
            maxOf(
                WindowInsets.displayCutout.asPaddingValues().calculateTopPadding(),
                24.dp
            )
        } else {
            0.dp
        }
        Surface(
            color = DsBlack,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
                    .then(
                        if (hideStatusBar) Modifier.padding(top = dialogCutoutTop)
                        else Modifier.statusBarsPadding()
                    )
            ) {
                // Top bar: Cancel | title | Done
                Box(modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 10.dp)) {
                    val canSave = name.trim().isNotEmpty() && !isSaving
                    Text(
                        text = "Cancel",
                        fontSize = 17.sp,
                        color = colors.accent,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .clip(CircleShape)
                            .clickable(enabled = !isSaving) { requestDismiss() }
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                    )
                    Text(
                        text = if (existingPlaylistId != null) "Edit Playlist" else "New Playlist",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DsWhite,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .clip(CircleShape)
                            .clickable(enabled = canSave) { onSave() }
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Text(
                                text = if (existingPlaylistId != null) "Done" else "Create",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canSave) colors.accent else colors.faintInk
                            )
                        }
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f)
                ) {
                    // 1. Cover + name + description (no card)
                    item(key = "card_meta") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val hasCoverImage = selectedImageUri != null || customImageUrl.isNotBlank() || initialImageUrl != null
                            Box {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(248.dp)
                                        .then(
                                            if (hasCoverImage) {
                                                Modifier.shadow(elevation = 12.dp, shape = RoundedCornerShape(12.dp))
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(DsCard)
                                        .clickable { showCoverMenu = true }
                                ) {
                                    when {
                                        selectedImageUri != null -> {
                                            AsyncImage(
                                                model = selectedImageUri,
                                                contentDescription = "Selected Cover",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        customImageUrl.isNotBlank() -> {
                                            AsyncImage(
                                                model = customImageUrl,
                                                contentDescription = "URL Cover",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        initialImageUrl != null -> {
                                            StaticOriginalImage(
                                                imageUrl = initialImageUrl,
                                                contentDescription = "Current Cover",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        else -> Unit
                                    }
                                    // Camera badge
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .align(if (hasCoverImage) Alignment.BottomEnd else Alignment.Center)
                                            .padding(10.dp)
                                            .size(if (hasCoverImage) 36.dp else 64.dp)
                                            .clip(CircleShape)
                                            .background(DsField)
                                    ) {
                                        PackableIcon(
                                            iconKey = "action_camera",
                                            contentDescription = "Edit Cover",
                                            tint = colors.accent,
                                            fallbackVector = Icons.Filled.CameraAlt,
                                            modifier = Modifier.size(if (hasCoverImage) 18.dp else 30.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showCoverMenu,
                                    onDismissRequest = { showCoverMenu = false },
                                    containerColor = AppTheme.colors.surfaceGrouped,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            PackableIcon(iconKey = "action_image", contentDescription = null, tint = DsWhite, fallbackVector = Icons.Filled.Image, modifier = Modifier.size(20.dp))
                                        },
                                        text = { Text("Choose Photo", color = DsWhite, fontSize = 17.sp) },
                                        modifier = Modifier.height(44.dp),
                                        onClick = {
                                            showCoverMenu = false
                                            photoPickerLauncher.launch("image/*")
                                        }
                                    )
                                    HorizontalDivider(color = DsStroke, thickness = 0.7.dp)
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            PackableIcon(iconKey = "action_link", contentDescription = null, tint = DsWhite, fallbackVector = Icons.Filled.Link, modifier = Modifier.size(20.dp))
                                        },
                                        text = { Text("Image URL", color = DsWhite, fontSize = 17.sp) },
                                        modifier = Modifier.height(44.dp),
                                        onClick = {
                                            showCoverMenu = false
                                            showUrlDialog = true
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            val nameFieldState = rememberTextFieldState(name)
                            LaunchedEffect(nameFieldState) {
                                snapshotFlow { nameFieldState.text.toString() }.collectLatest { name = it }
                            }
                            BasicTextField(
                                state = nameFieldState,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                textStyle = TextStyle(
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DsWhite,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(DsWhite),
                                decorator = { innerTextField ->
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                    ) {
                                        if (nameFieldState.text.isEmpty()) {
                                            Text(
                                                text = "Playlist Name",
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = DsGray,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            HorizontalDivider(color = DsDivider, thickness = 0.7.dp)
                            val descFieldState = rememberTextFieldState(description)
                            LaunchedEffect(descFieldState) {
                                snapshotFlow { descFieldState.text.toString() }.collectLatest { description = it }
                            }
                            BasicTextField(
                                state = descFieldState,
                                lineLimits = TextFieldLineLimits.MultiLine(1, 3),
                                textStyle = TextStyle(
                                    fontSize = 17.sp,
                                    lineHeight = 22.sp,
                                    color = DsWhite,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(DsWhite),
                                decorator = { innerTextField ->
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 36.dp)
                                    ) {
                                        if (descFieldState.text.isEmpty()) {
                                            Text(
                                                text = "Add a description",
                                                fontSize = 17.sp,
                                                color = DsGray,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            HorizontalDivider(color = DsDivider, thickness = 0.7.dp)
                        }
                    }
                    // 3. Smart playlist toggle, rules, limit
                    item(key = "card_smart_rules") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DsCard)
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(
                                            text = "Smart Playlist",
                                            fontSize = 17.sp,
                                            color = DsWhite
                                        )
                                        Text(
                                            text = if (isSmartEnabled) "Songs are picked by your rules"
                                            else "You add songs yourself",
                                            fontSize = 13.sp,
                                            color = DsGray,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                    Switch(
                                        checked = isSmartEnabled,
                                        onCheckedChange = { isSmartEnabled = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = Color(0xFF34C759),
                                            checkedBorderColor = Color.Transparent,
                                            uncheckedThumbColor = DsGray2,
                                            uncheckedTrackColor = DsField,
                                            uncheckedBorderColor = Color.Transparent
                                        )
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = isSmartEnabled,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Spacer(modifier = Modifier.height(28.dp))
                                    if (ruleNodes.size > 1) {
                                        MatchModeHeader(
                                            mode = rootMatchMode,
                                            onModeChange = { rootMatchMode = it },
                                            modifier = Modifier.padding(start = 16.dp, bottom = 10.dp)
                                        )
                                    }
                                    ruleNodes.forEachIndexed { idx, node ->
                                        androidx.compose.runtime.key(node.id) {
                                            if (idx > 0) Spacer(modifier = Modifier.height(10.dp))
                                            when (node) {
                                                is SmartRuleNode.Rule -> {
                                                    SmartRuleRow(
                                                        rule = node,
                                                        autocompleteIndex = autocompleteIndex,
                                                        canRemove = ruleNodes.size > 1,
                                                        onUpdate = { updated ->
                                                            ruleNodes = ruleNodes.map { if (it.id == node.id) updated else it }
                                                        },
                                                        onRemove = {
                                                            ruleNodes = ruleNodes.filterNot { it.id == node.id }
                                                        }
                                                    )
                                                }
                                                is SmartRuleNode.Group -> {
                                                    SmartRuleGroupCard(
                                                        group = node,
                                                        autocompleteIndex = autocompleteIndex,
                                                        onUpdateGroup = { updatedGroup ->
                                                            ruleNodes = ruleNodes.map { if (it.id == node.id) updatedGroup else it }
                                                        },
                                                        onRemoveGroup = {
                                                            ruleNodes = ruleNodes.filterNot { it.id == node.id }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(DsCard)
                                    ) {
                                        ListActionRow(
                                            icon = Icons.Filled.AddCircleOutline,
                                            label = "Add Rule",
                                            onClick = { ruleNodes = ruleNodes + SmartRuleNode.Rule() }
                                        )
                                        HorizontalDivider(
                                            color = DsDivider,
                                            thickness = 0.7.dp,
                                            modifier = Modifier.padding(start = 50.dp)
                                        )
                                        ListActionRow(
                                            icon = Icons.Filled.AddCircleOutline,
                                            label = "Add group (mix all and any)",
                                            onClick = { ruleNodes = ruleNodes + SmartRuleNode.Group() }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(28.dp))
                                    // Limit & Selected by
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(DsCard)
                                            .padding(horizontal = 16.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                        ) {
                                            Text("Limit to", fontSize = 17.sp, color = DsWhite)
                                            val presetLimits = listOf(
                                                25 to "25 songs",
                                                50 to "50 songs",
                                                100 to "100 songs",
                                                null to "All matching"
                                            )
                                            val allOptions = presetLimits.map { it.second } + "Custom…"
                                            val currentLimitLabel = when (val c = limitCount) {
                                                null -> "All matching"
                                                1 -> "1 song"
                                                else -> "$c songs"
                                            }
                                            InlineSelectorPill(
                                                currentLabel = currentLimitLabel,
                                                options = allOptions,
                                                onSelectIndex = { idx ->
                                                    if (idx < presetLimits.size) {
                                                        limitCount = presetLimits[idx].first
                                                    } else {
                                                        showCustomLimitDialog = true
                                                    }
                                                },
                                                variant = SelectorVariant.VALUE
                                            )
                                        }
                                        HorizontalDivider(color = DsDivider, thickness = 0.7.dp)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                        ) {
                                            Text("Sort by", fontSize = 17.sp, color = DsWhite)
                                            val sorts = SmartSortBy.entries
                                            InlineSelectorPill(
                                                currentLabel = sortBy.label,
                                                options = sorts.map { it.label },
                                                onSelectIndex = { sortBy = sorts[it] },
                                                variant = SelectorVariant.VALUE
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(28.dp))
                                    val count = matchedTracksPreview?.size
                                    SectionTitle("Songs")
                                    Text(
                                        text = when {
                                            previewFailed -> "Can't preview matches"
                                            isEvaluatingPreview || count == null -> "Finding songs…"
                                            count == 0 -> "No songs match these rules"
                                            else -> "$count ${if (count == 1) "song" else "songs"} matching"
                                        },
                                        fontSize = 13.sp,
                                        color = DsGray2,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                    matchedTracksPreview.orEmpty().take(5).forEach { track ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().height(60.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(DsField)
                                            ) {
                                                if (track.imageUrl != null) {
                                                    StaticOriginalImage(
                                                        imageUrl = track.imageUrl,
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    PackableIcon(
                                                        iconKey = "lib_playlists",
                                                        contentDescription = null,
                                                        tint = DsGray,
                                                        fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = track.title,
                                                fontSize = 16.sp,
                                                color = DsWhite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(start = 12.dp)
                                            )
                                        }
                                        HorizontalDivider(color = DsDivider, thickness = 0.7.dp, modifier = Modifier.padding(start = 60.dp))
                                    }
                                }
                            }
                        }
                    }
                    // 2. Show on
                    item(key = "card_tags") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            SectionTitle("Show On")
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DsCard)
                                    .padding(horizontal = 14.dp)
                            ) {
                                Column {
                                    TagRow(
                                        label = "Top Picks",
                                        selected = tagTpfy,
                                        onClick = { tagTpfy = !tagTpfy }
                                    )
                                    TagRow(
                                        label = "Mood",
                                        selected = tagMood,
                                        onClick = { tagMood = !tagMood }
                                    )
                                    TagRow(
                                        label = "Stations",
                                        selected = tagSars,
                                        onClick = { tagSars = !tagSars }
                                    )
                                    TagRow(
                                        label = "Artist Page",
                                        selected = tagArtistEnabled,
                                        onClick = {
                                            val next = !tagArtistEnabled
                                            tagArtistEnabled = next
                                            if (next && tagArtistName.isBlank()) {
                                                val inferredArtist = ruleNodes
                                                    .filterIsInstance<SmartRuleNode.Rule>()
                                                    .firstOrNull { it.field == SmartRuleField.ARTIST && it.value.isNotBlank() }
                                                    ?.value?.trim().orEmpty()
                                                if (inferredArtist.isNotEmpty()) {
                                                    tagArtistName = inferredArtist
                                                }
                                            }
                                        }
                                    )
                                    TagRow(
                                        label = "Genre",
                                        selected = tagGenreEnabled,
                                        onClick = {
                                            val next = !tagGenreEnabled
                                            tagGenreEnabled = next
                                            if (next && selectedGenres.isEmpty()) {
                                                val inferredGenre = ruleNodes
                                                    .filterIsInstance<SmartRuleNode.Rule>()
                                                    .firstOrNull { it.field == SmartRuleField.GENRE && it.value.isNotBlank() }
                                                    ?.value?.trim().orEmpty()
                                                if (inferredGenre.isNotEmpty()) {
                                                    selectedGenres = listOf(inferredGenre)
                                                }
                                            }
                                        }
                                    )
                                }

                                AnimatedVisibility(
                                    visible = tagGenreEnabled,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(modifier = Modifier.padding(top = 12.dp)) {
                                        if (autocompleteIndex.genres.isNotEmpty()) {
                                            var genreQuery by remember { mutableStateOf("") }
                                            CompactInput(
                                                value = genreQuery,
                                                onValueChange = { genreQuery = it },
                                                placeholder = "Search genres",
                                                containerColor = DsField
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            val query = genreQuery.trim()
                                            val others = autocompleteIndex.genres.filter { genre ->
                                                selectedGenres.none { it.equals(genre, ignoreCase = true) } &&
                                                        genre.contains(query, ignoreCase = true)
                                            }
                                            val shownOthers = others.take(10)
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                // Selected genres always stay visible, even while searching
                                                (selectedGenres + shownOthers).forEach { genreName ->
                                                    val isChecked = selectedGenres.any { it.equals(genreName, ignoreCase = true) }
                                                    TagSelectPill(
                                                        label = genreName,
                                                        selected = isChecked,
                                                        onClick = {
                                                            selectedGenres = if (isChecked) {
                                                                selectedGenres.filterNot { it.equals(genreName, ignoreCase = true) }
                                                            } else {
                                                                selectedGenres + genreName
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                            val hidden = others.size - shownOthers.size
                                            if (hidden > 0 || others.isEmpty() && query.isNotEmpty()) {
                                                Text(
                                                    text = if (hidden > 0) "$hidden more. Search to find them."
                                                    else "No other genres match.",
                                                    fontSize = 13.sp,
                                                    color = DsGray,
                                                    modifier = Modifier.padding(top = 8.dp)
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "No genres found in library yet.",
                                                fontSize = 13.sp,
                                                color = DsGray
                                            )
                                        }
                                    }
                                }
                                AnimatedVisibility(
                                    visible = tagArtistEnabled,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(modifier = Modifier.padding(top = 12.dp)) {
                                        CompactInput(
                                            value = tagArtistName,
                                            onValueChange = { tagArtistName = it },
                                            placeholder = "Artist name (e.g. Shenseea)",
                                            containerColor = DsField
                                        )
                                        AutocompleteSuggestionRow(
                                            query = tagArtistName,
                                            candidates = autocompleteIndex.artists,
                                            onSelect = { tagArtistName = it }
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Only you can see this playlist. Tagged playlists appear on your Home or Artist pages.",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = DsGray,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                            )
                        }
                    }
                    // 2b. Auto-Download toggle
                    item(key = "card_auto_download") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(DsCard)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Auto-Download",
                                    fontSize = 17.sp,
                                    color = DsWhite
                                )
                                Text(
                                    text = "Automatically download songs in this playlist for offline playback",
                                    fontSize = 13.sp,
                                    color = DsGray,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Switch(
                                checked = autoDownloadEnabled,
                                onCheckedChange = { autoDownloadEnabled = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF34C759),
                                    checkedBorderColor = Color.Transparent,
                                    uncheckedThumbColor = DsGray2,
                                    uncheckedTrackColor = DsField,
                                    uncheckedBorderColor = Color.Transparent
                                )
                            )
                        }
                    }
                }

            }
        }
    }
}

// ---- Theme-adaptive design tokens (OledBwColors & LightBwColors) ----
private val DsBlack: Color
    @Composable get() = AppTheme.colors.background
private val DsWhite: Color
    @Composable get() = AppTheme.colors.ink
private val DsCard: Color
    @Composable get() = AppTheme.colors.surfaceCard
private val DsField: Color
    @Composable get() = AppTheme.colors.pillFill
private val DsDivider: Color
    @Composable get() = AppTheme.colors.divider
private val DsStroke: Color
    @Composable get() = AppTheme.colors.border
private val DsGray: Color
    @Composable get() = AppTheme.colors.faintInk
private val DsGray2: Color
    @Composable get() = AppTheme.colors.softInk

private enum class SelectorVariant { PILL, COMPACT, VALUE }

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 13.sp,
        letterSpacing = 0.4.sp,
        color = DsGray,
        modifier = modifier
    )
}

@Composable
private fun MatchModeHeader(
    mode: SmartMatchMode,
    onModeChange: (SmartMatchMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        SectionLabel("Match")
        InlineSelectorPill(
            currentLabel = mode.label,
            options = SmartMatchMode.entries.map { it.label },
            onSelectIndex = { onModeChange(SmartMatchMode.entries[it]) },
            variant = SelectorVariant.COMPACT
        )
        SectionLabel("of the following")
    }
}

@Composable
private fun SmartRuleGroupCard(
    group: SmartRuleNode.Group,
    autocompleteIndex: LibraryAutocompleteIndex,
    onUpdateGroup: (SmartRuleNode.Group) -> Unit,
    onRemoveGroup: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DsCard)
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            MatchModeHeader(
                mode = group.matchMode,
                onModeChange = { onUpdateGroup(group.copy(matchMode = it)) }
            )
            RemoveCircleButton(onClick = onRemoveGroup, description = "Remove Group")
        }
        group.children.forEachIndexed { childIdx, child ->
            if (child is SmartRuleNode.Rule) {
                SmartRuleRow(
                    rule = child,
                    autocompleteIndex = autocompleteIndex,
                    canRemove = group.children.size > 1,
                    cardColor = DsBlack,
                    onUpdate = { updatedChild ->
                        val nextChildren = group.children.toMutableList().apply { set(childIdx, updatedChild) }
                        onUpdateGroup(group.copy(children = nextChildren))
                    },
                    onRemove = {
                        val nextChildren = group.children.toMutableList().apply { removeAt(childIdx) }
                        onUpdateGroup(group.copy(children = nextChildren))
                    }
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(DsBlack)
        ) {
            ListActionRow(
                icon = Icons.Filled.AddCircleOutline,
                label = "Add Rule to Group",
                onClick = {
                    onUpdateGroup(group.copy(children = group.children + SmartRuleNode.Rule()))
                }
            )
        }
    }
}

@Composable
private fun RemoveCircleButton(onClick: () -> Unit, description: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(0xFFFF3B30))
        ) {
            PackableIcon(
                iconKey = "action_remove",
                contentDescription = description,
                tint = Color.White,
                fallbackVector = Icons.Filled.Remove,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SmartRuleRow(
    rule: SmartRuleNode.Rule,
    autocompleteIndex: LibraryAutocompleteIndex,
    canRemove: Boolean,
    onUpdate: (SmartRuleNode.Rule) -> Unit,
    onRemove: () -> Unit,
    cardColor: Color = DsCard
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardColor)
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val fields = SmartRuleField.entries
            InlineSelectorPill(
                currentLabel = rule.field.label,
                options = fields.map { it.label },
                onSelectIndex = { idx ->
                    val newField = fields[idx]
                    val defaultVal = when (newField.valueKind) {
                        SmartValueKind.BOOLEAN -> "true"
                        SmartValueKind.QUALITY -> "Lossless"
                        SmartValueKind.RELATIVE_AGE -> if (newField == SmartRuleField.RELEASE_DATE) "2:years" else "30:days"
                        else -> ""
                    }
                    onUpdate(
                        rule.copy(
                            field = newField,
                            operator = newField.operators.first(),
                            value = defaultVal
                        )
                    )
                }
            )
            InlineSelectorPill(
                currentLabel = rule.operator.label,
                options = rule.field.operators.map { it.label },
                onSelectIndex = { idx ->
                    onUpdate(rule.copy(operator = rule.field.operators[idx]))
                }
            )
            Spacer(modifier = Modifier.weight(1f))
            if (canRemove) {
                RemoveCircleButton(onClick = onRemove, description = "Remove Rule")
            }
        }
        when (rule.field.valueKind) {
            SmartValueKind.BOOLEAN -> {
                val options = listOf("Yes", "No")
                val isYes = !rule.value.equals("false", ignoreCase = true)
                InlineSelectorPill(
                    currentLabel = if (isYes) "Yes" else "No",
                    options = options,
                    onSelectIndex = { onUpdate(rule.copy(value = if (it == 0) "true" else "false")) }
                )
            }
            SmartValueKind.QUALITY -> {
                val options = listOf("Lossless", "Hi-Res Lossless", "Lossy")
                InlineSelectorPill(
                    currentLabel = rule.value.ifBlank { "Lossless" },
                    options = options,
                    onSelectIndex = { onUpdate(rule.copy(value = options[it])) }
                )
            }
            SmartValueKind.RELATIVE_AGE -> {
                if (rule.operator == SmartRuleOperator.NEVER_PLAYED) return@Column
                val fallbackAge = if (rule.field == SmartRuleField.RELEASE_DATE) "2:years" else "30:days"
                val parts = rule.value.ifBlank { fallbackAge }.split(":")
                val amountStr = parts.getOrNull(0)?.filter { it.isDigit() }.orEmpty().ifEmpty { "2" }
                val units = listOf("days", "weeks", "months", "years")
                val currentUnit = parts.getOrNull(1)?.lowercase()?.takeIf { it in units } ?: "years"
                val latestRule by androidx.compose.runtime.rememberUpdatedState(rule)
                val latestOnUpdate by androidx.compose.runtime.rememberUpdatedState(onUpdate)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        CompactInput(
                            value = amountStr,
                            onValueChange = { next ->
                                val digits = next.filter { it.isDigit() }
                                latestOnUpdate(latestRule.copy(value = "$digits:$currentUnit"))
                            },
                            placeholder = "2",
                            containerColor = DsField,
                            keyboardType = KeyboardType.Number
                        )
                    }
                    InlineSelectorPill(
                        currentLabel = currentUnit,
                        options = units,
                        onSelectIndex = { idx ->
                            val keepAmount = amountStr.ifEmpty { "2" }
                            latestOnUpdate(latestRule.copy(value = "$keepAmount:${units[idx]}"))
                        }
                    )
                }
            }
            SmartValueKind.NUMBER -> {
                if (rule.operator != SmartRuleOperator.HAS_ANY) {
                    val latestRule by androidx.compose.runtime.rememberUpdatedState(rule)
                    val latestOnUpdate by androidx.compose.runtime.rememberUpdatedState(onUpdate)
                    CompactInput(
                        value = rule.value,
                        onValueChange = { next -> latestOnUpdate(latestRule.copy(value = next.filter { it.isDigit() })) },
                        placeholder = when (rule.field) {
                            SmartRuleField.TOP_TRACKS -> "e.g. 5"
                            SmartRuleField.PLAY_COUNT -> "e.g. 10"
                            else -> "e.g. 2020"
                        },
                        containerColor = DsField,
                        keyboardType = KeyboardType.Number
                    )
                }
            }
            SmartValueKind.TEXT -> {
                Column {
                    val latestRule by androidx.compose.runtime.rememberUpdatedState(rule)
                    val latestOnUpdate by androidx.compose.runtime.rememberUpdatedState(onUpdate)
                    CompactInput(
                        value = rule.value,
                        onValueChange = { latestOnUpdate(latestRule.copy(value = it)) },
                        placeholder = "Enter ${rule.field.label.lowercase()}",
                        containerColor = DsField
                    )
                    val candidates = when (rule.field) {
                        SmartRuleField.ARTIST -> autocompleteIndex.artists
                        SmartRuleField.GENRE -> autocompleteIndex.genres
                        SmartRuleField.ALBUM -> autocompleteIndex.albums
                        SmartRuleField.TAG -> autocompleteIndex.tags
                        SmartRuleField.MOOD -> autocompleteIndex.moods
                        else -> emptyList()
                    }
                    if (rule.field == SmartRuleField.MOOD && candidates.isNotEmpty() && rule.value.isBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            candidates.forEach { moodItem ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clip(CircleShape)
                                        .background(DsField)
                                        .border(1.dp, DsStroke, CircleShape)
                                        .clickable { onUpdate(rule.copy(value = moodItem)) }
                                        .padding(horizontal = 14.dp)
                                ) {
                                    Text(text = moodItem, fontSize = 14.sp, color = DsWhite, maxLines = 1)
                                }
                            }
                        }
                    } else {
                        AutocompleteSuggestionRow(
                            query = rule.value,
                            candidates = candidates,
                            onSelect = { onUpdate(rule.copy(value = it)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    containerColor: Color,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val textFieldState = rememberTextFieldState(value)
    val latestValue by androidx.compose.runtime.rememberUpdatedState(value)
    val latestOnValueChange by androidx.compose.runtime.rememberUpdatedState(onValueChange)
    var lastEmitted by remember { mutableStateOf(value) }

    LaunchedEffect(value) {
        if (value != lastEmitted && textFieldState.text.toString() != value) {
            lastEmitted = value
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collectLatest { latest ->
            if (latest != lastEmitted) {
                lastEmitted = latest
                if (latest != latestValue) {
                    latestOnValueChange(latest)
                }
            }
        }
    }

    BasicTextField(
        state = textFieldState,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = TextStyle(fontSize = 17.sp, color = DsWhite),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        inputTransformation = if (keyboardType == KeyboardType.Number) {
            InputTransformation {
                val filtered = asCharSequence().filter { it.isDigit() }
                if (filtered.length != length) replace(0, length, filtered)
            }
        } else null,
        cursorBrush = SolidColor(DsWhite),
        decorator = { innerTextField ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(containerColor)
                    .padding(horizontal = 14.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (textFieldState.text.isEmpty()) {
                        Text(text = placeholder, fontSize = 17.sp, color = DsGray, maxLines = 1)
                    }
                    innerTextField()
                }
                if (textFieldState.text.isNotEmpty()) {
                    PackableIcon(
                        iconKey = "nav_close",
                        contentDescription = "Clear",
                        tint = DsGray,
                        fallbackVector = Icons.Filled.Close,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                textFieldState.clearText()
                                onValueChange("")
                            }
                            .padding(9.dp)
                    )
                }
            }
        }
    )
}

@Composable
private fun AutocompleteSuggestionRow(
    query: String,
    candidates: List<String>,
    onSelect: (String) -> Unit
) {
    val trimmed = query.trim()
    val suggestions = remember(trimmed, candidates) {
        if (trimmed.isEmpty() || candidates.isEmpty()) emptyList()
        else candidates
            .filter { it.contains(trimmed, ignoreCase = true) && !it.equals(trimmed, ignoreCase = true) }
            .sortedBy { !it.startsWith(trimmed, ignoreCase = true) }
            .take(6)
    }
    if (suggestions.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .horizontalScroll(rememberScrollState())
    ) {
        suggestions.forEach { item ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(DsField)
                    .border(1.dp, DsStroke, CircleShape)
                    .clickable { onSelect(item) }
                    .padding(horizontal = 14.dp)
            ) {
                Text(text = item, fontSize = 14.sp, color = DsWhite, maxLines = 1)
            }
        }
    }
}

@Composable
private fun InlineSelectorPill(
    currentLabel: String,
    options: List<String>,
    onSelectIndex: (Int) -> Unit,
    variant: SelectorVariant = SelectorVariant.PILL
) {
    var expanded by remember { mutableStateOf(false) }
    val isValue = variant == SelectorVariant.VALUE
    val isCompact = variant == SelectorVariant.COMPACT
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 6.dp),
            modifier = Modifier
                .height(if (isCompact) 32.dp else 44.dp)
                .clip(RoundedCornerShape(if (isCompact) 16.dp else 10.dp))
                .then(if (isValue) Modifier else Modifier.background(DsField))
                .clickable { expanded = true }
                .padding(horizontal = if (isValue) 0.dp else if (isCompact) 12.dp else 14.dp)
        ) {
            Text(
                text = currentLabel,
                fontSize = when (variant) {
                    SelectorVariant.PILL -> 16.sp
                    SelectorVariant.COMPACT -> 15.sp
                    SelectorVariant.VALUE -> 17.sp
                },
                fontWeight = if (isCompact) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isValue) DsGray2 else DsWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            PackableIcon(
                iconKey = if (isValue) "nav_chevron_right" else "nav_chevron_down",
                contentDescription = null,
                tint = DsGray2,
                fallbackVector = if (isValue) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Filled.KeyboardArrowDown,
                modifier = Modifier.size(if (isCompact) 14.dp else 16.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = AppTheme.colors.background,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .width(230.dp)
                .border(1.dp, AppTheme.colors.border, RoundedCornerShape(14.dp))
        ) {
            options.forEachIndexed { idx, option ->
                DropdownMenuItem(
                    text = { Text(option, color = DsWhite, fontSize = 17.sp) },
                    trailingIcon = if (option == currentLabel) {
                        {
                            PackableIcon(
                                iconKey = "action_check",
                                contentDescription = null,
                                tint = DsWhite,
                                fallbackVector = Icons.Filled.Check,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    modifier = Modifier.height(44.dp),
                    onClick = {
                        expanded = false
                        onSelectIndex(idx)
                    }
                )
                if (idx < options.lastIndex) {
                    HorizontalDivider(color = DsStroke, thickness = 0.7.dp)
                }
            }
        }
    }
}

@Composable
private fun ListActionRow(
    iconKey: String = "action_add",
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable { onClick() }
            .padding(horizontal = 16.dp)
    ) {
        PackableIcon(iconKey = iconKey, contentDescription = null, tint = AppTheme.colors.accent, fallbackVector = icon, modifier = Modifier.size(22.dp))
        Text(text = label, fontSize = 17.sp, color = AppTheme.colors.accent)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = DsWhite,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun TagRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(48.dp).clickable { onClick() }
    ) {
        Text(text = label, fontSize = 17.sp, color = DsWhite, modifier = Modifier.weight(1f))
        if (selected) {
            PackableIcon(
                iconKey = "action_check",
                contentDescription = "Selected",
                tint = AppTheme.colors.accent,
                fallbackVector = Icons.Filled.Check,
                modifier = Modifier.size(20.dp)
            )
        }
    }
    HorizontalDivider(color = DsDivider, thickness = 0.7.dp)
}

@Composable
private fun TagSelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) DsWhite else DsField)
            .border(1.dp, if (selected) DsWhite else DsStroke, RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp)
    ) {
        if (selected) {
            PackableIcon(
                iconKey = "action_check",
                contentDescription = null,
                tint = DsBlack,
                fallbackVector = Icons.Filled.Check,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            fontSize = 15.sp,
            color = if (selected) DsBlack else DsWhite
        )
    }
}

private fun generateWrappedPlaylistCoverUri(
    context: android.content.Context,
    title: String,
    sizePx: Int = 1000
): Uri? = runCatching {
    val cleanTitle = title.trim().ifEmpty { "Playlist" }
    val hash = kotlin.math.abs(cleanTitle.hashCode())
    val tabs = com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.entries
    val palette = com.switchlanez08.lunarmusic.wrapped.media.replayGradientColorsFor(
        tabs[hash % tabs.size],
        java.time.LocalDate.of(2026, (hash % 12) + 1, 1)
    ).map { color ->
        android.graphics.Color.argb(
            (color.alpha * 255f).toInt().coerceIn(0, 255),
            (color.red * 255f).toInt().coerceIn(0, 255),
            (color.green * 255f).toInt().coerceIn(0, 255),
            (color.blue * 255f).toInt().coerceIn(0, 255)
        )
    }.toIntArray()

    val gradientColors = when {
        palette.size >= 2 -> palette
        palette.size == 1 -> intArrayOf(palette[0], android.graphics.Color.BLACK)
        else -> intArrayOf(0xFFFFB800.toInt(), 0xFFFF7B1C.toInt(), 0xFF9C1F22.toInt())
    }

    val bitmap = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)

    val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
            0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
            gradientColors,
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), bgPaint)

    val scrimPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
            0f, sizePx * 0.35f, 0f, sizePx.toFloat(),
            0x00000000,
            0x44000000,
            android.graphics.Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), scrimPaint)

    val textSizePx = when {
        cleanTitle.length <= 10 -> sizePx * 0.135f
        cleanTitle.length <= 22 -> sizePx * 0.105f
        else -> sizePx * 0.082f
    }
    val textPaint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = textSizePx
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        letterSpacing = -0.03f
    }
    val padPx = (sizePx * 0.09f).toInt()
    val layout = android.text.StaticLayout.Builder
        .obtain(cleanTitle, 0, cleanTitle.length, textPaint, (sizePx - padPx * 2).coerceAtLeast(1))
        .setAlignment(android.text.Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, 1.02f)
        .setMaxLines(4)
        .build()

    canvas.save()
    canvas.translate(padPx.toFloat(), (sizePx - layout.height) * 0.5f)
    layout.draw(canvas)
    canvas.restore()

    val outFile = java.io.File(context.cacheDir, "playlist_cover_${System.currentTimeMillis()}.jpg")
    outFile.outputStream().use { stream ->
        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, stream)
    }
    bitmap.recycle()
    Uri.fromFile(outFile)
}.getOrNull()
