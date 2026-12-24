package com.switchlanez08.lunarmusic

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme

@Composable
fun ArtistScreen(
    onBackClick: () -> Unit,
    onArtistClick: (JellyfinArtist) -> Unit = {},
    downloadedOnly: Boolean = false
) {
    val colors = AppTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var artists by remember { mutableStateOf<List<JellyfinArtist>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    val favoritesOnly = AppSettingsManager.libraryFavoritesOnly

    LaunchedEffect(downloadedOnly, favoritesOnly, JellyfinManager.favoriteVersion, LibrarySyncManager.syncVersion, DownloadManager.downloadedTracks.size) {
        artists = if (favoritesOnly && !downloadedOnly) {
            JellyfinManager.getFavoriteArtists()
        } else if (downloadedOnly) {
            val allArtists = JellyfinManager.getArtists(forceNetwork = false)
            val downloadedArtistNames = DownloadManager.downloadedTracks.values
                .flatMap { it.artist.split(",", ";", "/", "&", " feat. ", " ft. ") }
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
            allArtists.filter { it.name.trim().lowercase() in downloadedArtistNames }
        } else {
            JellyfinManager.getArtists()
        }
        isLoading = false
    }

    val filteredArtists = artists.filter {
        it.name.contains(searchQuery, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        val hideBackButton = AppSettingsManager.hideBackAndEditButtons
        if (!hideBackButton) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp)
            ) {
                com.switchlanez08.lunarmusic.PackableIcon(
                    iconKey = "nav_back",
                    contentDescription = "Back",
                    tint = colors.ink,
                    fallbackVector = Icons.AutoMirrored.Filled.ArrowBack
                )
            }
        }

        Text(
            text = "Artists",
            fontSize = 34.sp,
            fontWeight = FontWeight(900),
            color = colors.ink,
            modifier = Modifier.padding(
                start = 16.dp,
                top = if (hideBackButton) 16.dp else 4.dp,
                bottom = 12.dp
            )
        )

        TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search in Artists", color = colors.softInk) },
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
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
        )

        if (isLoading) {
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
                items(filteredArtists, key = { it.id }) { artist ->
                    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
                    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                    ArtistRow(
                        name = artist.name,
                        imageUrl = artist.imageUrl,
                        onClick = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onArtistClick(artist)
                        },
                        onLongClick = { ArtistMenuManager.open(artist) }
                    )
                }
            }
        }
    }
}

@Composable
fun ArtistRow(
    name: String,
    imageUrl: String?,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = {}
) {
    val colors = AppTheme.colors
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceCard)
            ) {
                if (imageUrl != null) {
                    StaticOriginalImage(
                        imageUrl = imageUrl,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    com.switchlanez08.lunarmusic.PackableIcon(
                        iconKey = "nav_account",
                        contentDescription = null,
                        tint = colors.softInk,
                        fallbackVector = Icons.Filled.Person,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Text(
                text = name,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            )

            com.switchlanez08.lunarmusic.PackableIcon(
                iconKey = "nav_chevron_right",
                contentDescription = null,
                tint = colors.softInk,
                fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
            )
        }

        HorizontalDivider(
            color = colors.divider,
            thickness = 0.8.dp,
            modifier = Modifier.padding(start = 84.dp)
        )
    }
}
