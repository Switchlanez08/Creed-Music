package com.switchlanez08.lunarmusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import android.content.res.Configuration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

sealed class RecentSearchItem {
    data class Artist(val artist: JellyfinArtist) : RecentSearchItem()
    data class Song(val track: PlayingTrack) : RecentSearchItem()
    data class Album(val album: JellyfinAlbum) : RecentSearchItem()
    data class Playlist(val playlist: JellyfinPlaylist) : RecentSearchItem()
}

private object RecentSearchStore {
    private const val PREFS_NAME = "lunar_recent_searches"
    private const val KEY_ITEMS = "recent_items_json"
    private var appContext: android.content.Context? = null
    private var loaded = false

    val items = mutableStateListOf<RecentSearchItem>()

    fun init(context: android.content.Context) {
        appContext = context.applicationContext
        if (loaded) return
        loaded = true
        val raw = appContext
            ?.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            ?.getString(KEY_ITEMS, null) ?: return

        runCatching {
            val arr = org.json.JSONArray(raw)
            items.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val type = obj.getString("type")
                val id = java.util.UUID.fromString(obj.getString("id"))
                val imageUrl = obj.optString("imageUrl").takeIf { it.isNotEmpty() }
                when (type) {
                    "artist" -> items.add(
                        RecentSearchItem.Artist(
                            JellyfinArtist(
                                id = id,
                                name = obj.getString("name"),
                                imageUrl = imageUrl
                            )
                        )
                    )
                    "song" -> items.add(
                        RecentSearchItem.Song(
                            PlayingTrack(
                                id = id,
                                title = obj.getString("title"),
                                artist = obj.getString("artist"),
                                albumTitle = obj.optString("albumTitle", ""),
                                imageUrl = imageUrl,
                                isLossless = obj.optBoolean("isLossless", false),
                                losslessLabel = obj.optString("losslessLabel").takeIf { it.isNotEmpty() },
                                audioDetails = obj.optString("audioDetails").takeIf { it.isNotEmpty() },
                                isExplicit = obj.optBoolean("isExplicit", false),
                                isVideo = obj.optBoolean("isVideo", false)
                            )
                        )
                    )
                    "album" -> items.add(
                        RecentSearchItem.Album(
                            JellyfinAlbum(
                                id = id,
                                title = obj.getString("title"),
                                artist = obj.getString("artist"),
                                imageUrl = imageUrl,
                                isFavorite = obj.optBoolean("isFavorite", false),
                                isExplicit = obj.optBoolean("isExplicit", false),
                                overview = obj.optString("overview", "")
                            )
                        )
                    )
                    "playlist" -> items.add(
                        RecentSearchItem.Playlist(
                            JellyfinPlaylist(
                                id = id,
                                title = obj.getString("title"),
                                songCount = obj.optInt("songCount", 0),
                                imageUrl = imageUrl
                            )
                        )
                    )
                }
            }
        }
    }

    private fun save() {
        val ctx = appContext ?: return
        val arr = org.json.JSONArray()
        items.forEach { item ->
            val obj = org.json.JSONObject()
            when (item) {
                is RecentSearchItem.Artist -> {
                    obj.put("type", "artist")
                    obj.put("id", item.artist.id.toString())
                    obj.put("name", item.artist.name)
                    obj.put("imageUrl", item.artist.imageUrl ?: "")
                }
                is RecentSearchItem.Song -> {
                    obj.put("type", "song")
                    obj.put("id", item.track.id.toString())
                    obj.put("title", item.track.title)
                    obj.put("artist", item.track.artist)
                    obj.put("albumTitle", item.track.albumTitle)
                    obj.put("imageUrl", item.track.imageUrl ?: "")
                    obj.put("isLossless", item.track.isLossless)
                    obj.put("losslessLabel", item.track.losslessLabel ?: "")
                    obj.put("audioDetails", item.track.audioDetails ?: "")
                    obj.put("isExplicit", item.track.isExplicit)
                    obj.put("isVideo", item.track.isVideo)
                }
                is RecentSearchItem.Album -> {
                    obj.put("type", "album")
                    obj.put("id", item.album.id.toString())
                    obj.put("title", item.album.title)
                    obj.put("artist", item.album.artist)
                    obj.put("imageUrl", item.album.imageUrl ?: "")
                    obj.put("isFavorite", item.album.isFavorite)
                    obj.put("isExplicit", item.album.isExplicit)
                    obj.put("overview", item.album.overview)
                }
                is RecentSearchItem.Playlist -> {
                    obj.put("type", "playlist")
                    obj.put("id", item.playlist.id.toString())
                    obj.put("title", item.playlist.title)
                    obj.put("songCount", item.playlist.songCount)
                    obj.put("imageUrl", item.playlist.imageUrl ?: "")
                }
            }
            arr.put(obj)
        }
        ctx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    fun record(item: RecentSearchItem) {
        items.removeAll { existing ->
            when {
                existing is RecentSearchItem.Artist && item is RecentSearchItem.Artist -> existing.artist.id == item.artist.id
                existing is RecentSearchItem.Song && item is RecentSearchItem.Song -> existing.track.id == item.track.id
                existing is RecentSearchItem.Album && item is RecentSearchItem.Album -> existing.album.id == item.album.id
                existing is RecentSearchItem.Playlist && item is RecentSearchItem.Playlist -> existing.playlist.id == item.playlist.id
                else -> false
            }
        }
        items.add(0, item)
        while (items.size > 25) items.removeAt(items.lastIndex)
        save()
    }

    fun clear() {
        items.clear()
        save()
    }
}

private val GenreCardPalette = listOf(
    Color(0xFFE91E63), // Vibrant Pink/Red
    Color(0xFFD4A017), // Gold
    Color(0xFFE65100), // Deep Orange
    Color(0xFF827717), // Olive
    Color(0xFF00A86B), // Emerald
    Color(0xFF3949AB), // Indigo
    Color(0xFFEC407A), // Rose
    Color(0xFF7E57C2), // Purple
    Color(0xFF0097A7), // Teal
    Color(0xFF9E9D24), // Lime Olive
    Color(0xFF7CB342), // Fresh Green
    Color(0xFF5C6BC0)  // Periwinkle
)

@Composable
fun SearchScreen(
    onAlbumClick: (JellyfinAlbum) -> Unit = {},
    onPlaylistClick: (JellyfinPlaylist) -> Unit = {},
    onArtistClick: (JellyfinArtist) -> Unit = {},
    onGenreClick: (String) -> Unit = {}
) {
    val colors = AppTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var isSearchActive by remember { mutableStateOf(false) }
    var selectedGenre by remember { mutableStateOf<String?>(null) }

    var genres by remember { mutableStateOf<List<JellyfinGenreCard>>(emptyList()) }
    var searchResults by remember {
        mutableStateOf(JellyfinSearchResults(emptyList(), emptyList(), emptyList()))
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    var isSearching by remember { mutableStateOf(false) }
    val recentSearches = RecentSearchStore.items

    // Load saved recent searches & Jellyfin Music Genres on open (and refresh on sync)
    LaunchedEffect(LibrarySyncManager.syncVersion) {
        RecentSearchStore.init(context)
        genres = JellyfinManager.getMusicGenres()
    }

    // Debounced live search whenever query or genre changes
    LaunchedEffect(searchQuery, selectedGenre) {
        if (searchQuery.isBlank() && selectedGenre == null) {
            searchResults = JellyfinSearchResults(emptyList(), emptyList(), emptyList())
            isSearching = false
        } else {
            isSearching = true
            delay(250.milliseconds)
            searchResults = JellyfinManager.searchLibrary(
                query = searchQuery,
                genreFilter = selectedGenre
            )
            isSearching = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (!isSearchActive && selectedGenre == null) {
            // 1A. DEFAULT BROWSE HEADER ("Search" + circular ⋮ button)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp)
            ) {
                Text(
                    text = "Search",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink
                )
            }
        }

        // SEARCH BAR ROW (Includes ← Back button when active or filtering by genre)
        val showSearchBack = (isSearchActive || selectedGenre != null) && !AppSettingsManager.hideBackAndEditButtons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (showSearchBack) 6.dp else 16.dp,
                    end = 16.dp,
                    top = if (isSearchActive || selectedGenre != null) 10.dp else 0.dp,
                    bottom = 10.dp
                )
        ) {
            if (showSearchBack) {
                IconButton(
                    onClick = {
                        searchQuery = ""
                        selectedGenre = null
                        isSearchActive = false
                        focusManager.clearFocus()
                    }
                ) {
                    com.switchlanez08.lunarmusic.PackableIcon(
                        iconKey = "nav_back",
                        contentDescription = "Back",
                        tint = colors.ink,
                        fallbackVector = Icons.AutoMirrored.Filled.ArrowBack
                    )
                }
            }

            TextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    isSearchActive = true
                },
                placeholder = {
                    Text(
                        text = selectedGenre?.let { "Search in $it" } ?: "Artists, Songs, Lyrics and more",
                        color = colors.softInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = if (!isSearchActive && selectedGenre == null) {
                    {
                        com.switchlanez08.lunarmusic.PackableIcon(
                            iconKey = "nav_search",
                            contentDescription = null,
                            tint = colors.softInk,
                            fallbackVector = Icons.Filled.Search
                        )
                    }
                } else null,
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            com.switchlanez08.lunarmusic.PackableIcon(
                                iconKey = "nav_close",
                                contentDescription = "Clear",
                                tint = colors.softInk,
                                fallbackVector = Icons.Filled.Close,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = colors.ink,
                    unfocusedTextColor = colors.ink,
                    cursorColor = colors.ink,
                    focusedContainerColor = colors.surfaceCard,
                    unfocusedContainerColor = colors.surfaceCard,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            isSearchActive = true
                        }
                    }
            )
        }

// CONTENT BODY
        if (!isSearchActive && selectedGenre == null) {
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val genreColumns = if (isLandscape) 3 else 2
            val indexedGenres = remember(genres) { genres.withIndex().toList() }
            LazyColumn(
                contentPadding = PaddingValues(bottom = 170.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(indexedGenres.chunked(genreColumns), key = { row -> row.joinToString("-") { it.value.id.toString() } }) { rowGenres ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isLandscape) 24.dp else 16.dp, vertical = 6.dp)
                    ) {
                        rowGenres.forEach { (genreIdx, genre) ->
                            val cardColor = GenreCardPalette[genreIdx % GenreCardPalette.size]
                            GenreCategoryCard(
                                title = genre.name,
                                imageUrl = genre.imageUrl,
                                tintColor = cardColor,
                                modifier = Modifier.weight(1f),
                                onClick = { onGenreClick(genre.name) }
                            )
                        }
                        repeat(genreColumns - rowGenres.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        } else if (searchQuery.isBlank() && selectedGenre == null) {
// RECENTLY SEARCHED VIEW
            LazyColumn(
                contentPadding = PaddingValues(bottom = 170.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Recently Searched",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink
                        )
                        if (recentSearches.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = colors.ink,
                                modifier = Modifier.clickable { RecentSearchStore.clear() }
                            )
                        }
                    }
                }
                if (recentSearches.isEmpty()) {
                    item {
                        Text(
                            text = "Search your Jellyfin library for songs, albums, and playlists.",
                            fontSize = 14.sp,
                            color = colors.softInk,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                } else {
                    items(
                        recentSearches,
                        key = { item ->
                            when (item) {
                                is RecentSearchItem.Artist -> "recent_artist_${item.artist.id}"
                                is RecentSearchItem.Song -> "recent_song_${item.track.id}"
                                is RecentSearchItem.Album -> "recent_album_${item.album.id}"
                                is RecentSearchItem.Playlist -> "recent_playlist_${item.playlist.id}"
                            }
                        }
                    ) { recent ->
                        when (recent) {
                            is RecentSearchItem.Artist -> {
                                SearchResultRow(
                                    title = recent.artist.name,
                                    subtitle = "Artist",
                                    imageUrl = recent.artist.imageUrl,
                                    isCircular = true,
                                    showMoreIcon = false,
                                    onClick = { onArtistClick(recent.artist) },
                                    onLongClick = { ArtistMenuManager.open(recent.artist) }
                                )
                            }
                            is RecentSearchItem.Song -> {
                                val isUnavailable = !PlayerManager.isTrackAvailableForPlayback(recent.track.id)
                                SwipeableSongRow(track = recent.track) {
                                    SearchResultRow(
                                        title = recent.track.title,
                                        subtitle = "Song · ${recent.track.artist}",
                                        imageUrl = recent.track.imageUrl,
                                        isExplicit = recent.track.isExplicit,
                                        showMoreIcon = false,
                                        isDisabledOffline = isUnavailable,
                                        onClick = {
                                            PlayerManager.playTracks(listOf(recent.track), 0)
                                        },
                                        onLongClick = {
                                            SongMenuManager.open(recent.track)
                                        }
                                    )
                                }
                            }
                            is RecentSearchItem.Album -> {
                                SearchResultRow(
                                    title = recent.album.title,
                                    subtitle = "Album · ${recent.album.artist}",
                                    imageUrl = recent.album.imageUrl,
                                    onClick = { onAlbumClick(recent.album) },
                                    onLongClick = { AlbumMenuManager.open(recent.album) }
                                )
                            }
                            is RecentSearchItem.Playlist -> {
                                SearchResultRow(
                                    title = recent.playlist.title,
                                    subtitle = "Playlist · ${recent.playlist.songCount} songs",
                                    imageUrl = recent.playlist.imageUrl,
                                    onClick = { onPlaylistClick(recent.playlist) },
                                    onLongClick = { PlaylistMenuManager.open(recent.playlist) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
// LIVE SEARCH / GENRE FILTER RESULTS
            if (isSearching) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    CircularProgressIndicator(color = colors.ink)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 170.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (selectedGenre != null) {
                        item {
                            Text(
                                text = selectedGenre!!,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.ink,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
// Artists Section
                    items(searchResults.artists, key = { "artist_${it.id}" }) { artist ->
                        SearchResultRow(
                            title = artist.name,
                            subtitle = "Artist",
                            imageUrl = artist.imageUrl,
                            isCircular = true,
                            showMoreIcon = false,
                            onClick = {
                                RecentSearchStore.record(RecentSearchItem.Artist(artist))
                                onArtistClick(artist)
                            },
                            onLongClick = { ArtistMenuManager.open(artist) }
                        )
                    }
// Albums Section
                    items(searchResults.albums, key = { "album_${it.id}" }) { album ->
                        SearchResultRow(
                            title = album.title,
                            subtitle = "Album · ${album.artist}",
                            imageUrl = album.imageUrl,
                            onClick = {
                                RecentSearchStore.record(RecentSearchItem.Album(album))
                                onAlbumClick(album)
                            },
                            onLongClick = { AlbumMenuManager.open(album) }
                        )
                    }
// Songs Section
                    itemsIndexed(searchResults.songs, key = { idx, song -> "song_${song.id}$idx" }) { index, song ->
                        val isUnavailable = !PlayerManager.isTrackAvailableForPlayback(song.id)
                        SwipeableSongRow(track = song) {
                            SearchResultRow(
                                title = song.title,
                                subtitle = "Song · ${song.artist}",
                                imageUrl = song.imageUrl,
                                isExplicit = song.isExplicit,
                                showMoreIcon = false,
                                isDisabledOffline = isUnavailable,
                                onClick = {
                                    RecentSearchStore.record(RecentSearchItem.Song(song))
                                    PlayerManager.playTracks(searchResults.songs, index)
                                },
                                onLongClick = {
                                    SongMenuManager.open(song)
                                }
                            )
                        }
                    }
// Playlists Section
                    items(searchResults.playlists, key = { "pl${it.id}" }) { playlist ->
                        SearchResultRow(
                            title = playlist.title,
                            subtitle = "Playlist · ${playlist.songCount} songs",
                            imageUrl = playlist.imageUrl,
                            onClick = {
                                RecentSearchStore.record(RecentSearchItem.Playlist(playlist))
                                onPlaylistClick(playlist)
                            },
                            onLongClick = { PlaylistMenuManager.open(playlist) }
                        )
                    }
                }
            }
        }
    }
}
@Composable
fun GenreCategoryCard(
    title: String,
    imageUrl: String?,
    tintColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .aspectRatio(1.68f)
            .clip(RoundedCornerShape(12.dp))
            .background(tintColor)
            .clickable { onClick() }
    ) {
        if (imageUrl != null) {
            StaticOriginalImage(
                imageUrl = imageUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.tint(tintColor.copy(alpha = 0.72f), BlendMode.Multiply),
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.25f))
                    )
                )
        )
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        )
    }
}
@Composable
fun SearchResultRow(
    title: String,
    subtitle: String,
    imageUrl: String?,
    isExplicit: Boolean = false,
    isCircular: Boolean = false,
    showMoreIcon: Boolean = true,
    isDisabledOffline: Boolean = false,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    val colors = AppTheme.colors
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(alpha = if (isDisabledOffline) 0.38f else 1f)
            .combinedClickable(
                enabled = !isDisabledOffline,
                onClick = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    onClick()
                },
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .clip(if (isCircular) CircleShape else RoundedCornerShape(8.dp))
                    .background(colors.surfaceCard)
            ) {
                if (imageUrl != null) {
                    StaticOriginalImage(
                        imageUrl = imageUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        maxSizePx = 150,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    com.switchlanez08.lunarmusic.PackableIcon(
                        iconKey = "lib_playlists",
                        contentDescription = null,
                        tint = colors.softInk,
                        fallbackVector = Icons.AutoMirrored.Filled.QueueMusic
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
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
                            Text("E", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.background)
                        }
                    }
                }
                Text(
                    text = subtitle,
                    fontSize = 13.5.sp,
                    color = colors.softInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (showMoreIcon) {
                com.switchlanez08.lunarmusic.PackableIcon(
                    iconKey = "action_more",
                    contentDescription = "More",
                    tint = colors.softInk,
                    fallbackVector = Icons.Filled.MoreVert,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        HorizontalDivider(
            color = colors.divider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(start = 80.dp)
        )
    }
}
