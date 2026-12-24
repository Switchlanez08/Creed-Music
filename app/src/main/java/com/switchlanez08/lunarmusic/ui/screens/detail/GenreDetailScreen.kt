package com.switchlanez08.lunarmusic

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.res.Configuration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme

@Composable
fun GenreDetailScreen(
    genreName: String,
    onBackClick: () -> Unit,
    onAlbumClick: (JellyfinAlbum) -> Unit = {},
    onPlaylistClick: (JellyfinPlaylist) -> Unit = {},
    onArtistClick: (JellyfinArtist) -> Unit = {}
) {
    val colors = AppTheme.colors
    var detail by remember { mutableStateOf<JellyfinGenreDetail?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var activeSection by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = activeSection != null) {
        activeSection = null
    }

    LaunchedEffect(genreName, LibrarySyncManager.syncVersion) {
        isLoading = true
        detail = JellyfinManager.getGenreDetails(genreName)
        isLoading = false
    }

    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (isLoading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(color = colors.ink)
            }
        } else {
            val data = detail
            LazyColumn(
                contentPadding = PaddingValues(top = statusBarHeight, bottom = 170.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Large Genre Title
                item {
                    val hideGenreBack = AppSettingsManager.hideBackAndEditButtons
                    Text(
                        text = genreName,
                        fontSize = 34.sp,
                        fontWeight = FontWeight(900),
                        color = colors.ink,
                        modifier = Modifier.padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = if (hideGenreBack) 16.dp else 58.dp,
                            bottom = 12.dp
                        )
                    )
                }

                // 1. Featured Albums Banner Carousel (Albums only, sorted by release date)
                if (!data?.featuredBanners.isNullOrEmpty()) {
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(data!!.featuredBanners, key = { "genre_banner_${it.id}" }) { banner ->
                                if (banner.isPlaylist) {
                                    val plObj = JellyfinPlaylist(
                                        id = banner.id,
                                        title = banner.title,
                                        songCount = banner.songCount,
                                        imageUrl = banner.squareCoverUrl ?: banner.bannerUrl
                                    )
                                    GenreFeaturedBannerCard(
                                        banner = banner,
                                        onClick = { onPlaylistClick(plObj) },
                                        onLongClick = { PlaylistMenuManager.open(plObj) }
                                    )
                                } else {
                                    val albumObj = JellyfinAlbum(
                                        id = banner.id,
                                        title = banner.title,
                                        artist = banner.subtitle,
                                        imageUrl = banner.squareCoverUrl ?: banner.bannerUrl,
                                        overview = banner.caption
                                    )
                                    GenreFeaturedBannerCard(
                                        banner = banner,
                                        onClick = { onAlbumClick(albumObj) },
                                        onLongClick = { AlbumMenuManager.open(albumObj) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Playlists >
                if (!data?.playlists.isNullOrEmpty()) {
                    item {
                        GenreTwoRowPlaylistSection(
                            sectionTitle = "Playlists",
                            itemsList = data!!.playlists,
                            onHeaderClick = { activeSection = "Playlists" },
                            onPlaylistClick = onPlaylistClick
                        )
                    }
                }

                // 3. All [Genre] Releases >
                if (!data?.newReleases.isNullOrEmpty()) {
                    val allReleasesTitle = "All $genreName Releases"
                    item {
                        GenreSingleRowAlbumSection(
                            sectionTitle = allReleasesTitle,
                            albums = data!!.newReleases,
                            onHeaderClick = { activeSection = allReleasesTitle },
                            onAlbumClick = onAlbumClick
                        )
                    }
                }

                // 4. Essential [Genre] Albums >
                if (!data?.essentialAlbums.isNullOrEmpty()) {
                    val essentialTitle = "Essential $genreName Albums"
                    item {
                        GenreTwoRowAlbumSection(
                            sectionTitle = essentialTitle,
                            albums = data!!.essentialAlbums,
                            onHeaderClick = { activeSection = essentialTitle },
                            onAlbumClick = onAlbumClick
                        )
                    }
                }

                // 5. Featured Artists >
                if (!data?.artists.isNullOrEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(top = 24.dp)) {
                            GenreSectionHeader(
                                title = "Featured Artists",
                                onClick = { activeSection = "Featured Artists" }
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(data!!.artists, key = { "genre_artist_${it.id}" }) { artist ->
                                    SimilarArtistCard(
                                        artist = artist,
                                        onClick = { onArtistClick(artist) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Artist Playlists >
                if (!data?.artistPlaylists.isNullOrEmpty()) {
                    item {
                        GenreSingleRowPlaylistSection(
                            sectionTitle = "Artist Playlists",
                            itemsList = data!!.artistPlaylists,
                            onHeaderClick = { activeSection = "Artist Playlists" },
                            onPlaylistClick = onPlaylistClick
                        )
                    }
                }

                // 7. New Music Videos >
                if (!data?.musicVideos.isNullOrEmpty()) {
                    item {
                        Column(modifier = Modifier.padding(top = 24.dp)) {
                            GenreSectionHeader(
                                title = "New Music Videos",
                                onClick = { activeSection = "New Music Videos" }
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(data!!.musicVideos, key = { "genre_video_${it.id}" }) { video ->
                                    GenreMusicVideoCard(video = video)
                                }
                            }
                        }
                    }
                }

                // 8. Hits by Decade >
                if (!data?.hitsByDecade.isNullOrEmpty()) {
                    item {
                        GenreSingleRowPlaylistSection(
                            sectionTitle = "Hits by Decade",
                            itemsList = data!!.hitsByDecade,
                            onHeaderClick = { activeSection = "Hits by Decade" },
                            onPlaylistClick = onPlaylistClick
                        )
                    }
                }
// 9. Hits by Year >
                if (!data?.hitsByYear.isNullOrEmpty()) {
                    item {
                        GenreSingleRowPlaylistSection(
                            sectionTitle = "Hits by Year",
                            itemsList = data!!.hitsByYear,
                            onHeaderClick = { activeSection = "Hits by Year" },
                            onPlaylistClick = onPlaylistClick
                        )
                    }
                }
            }
        }
// Static Floating Circular ← Back & ⋮ Buttons
        if (!AppSettingsManager.hideBackAndEditButtons) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(38.dp)
                ) {
                    com.switchlanez08.lunarmusic.PackableIcon(
                        iconKey = "nav_back",
                        contentDescription = "Back",
                        tint = colors.ink,
                        fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
// Full-Screen 2-Column Grid Sub-Page Overlay
        if (activeSection != null && detail != null) {
            val section = activeSection!!
            val data = detail!!
            val hideSubBack = AppSettingsManager.hideBackAndEditButtons
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .statusBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = if (hideSubBack) 14.dp else 10.dp)
                ) {
                    if (!hideSubBack) {
                        IconButton(
                            onClick = { activeSection = null },
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .size(38.dp)
                        ) {
                            com.switchlanez08.lunarmusic.PackableIcon(
                                iconKey = "nav_back",
                                contentDescription = "Back",
                                tint = colors.ink,
                                fallbackVector = Icons.AutoMirrored.Filled.ArrowBack,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = section,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
                val squareColumns = if (isLandscape) 4 else 2
                val videoColumns = if (isLandscape) 3 else 2
                val gridHPad = if (isLandscape) 24.dp else 16.dp

                LazyColumn(
                    contentPadding = PaddingValues(bottom = 170.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    when (section) {
                        "Playlists", "Artist Playlists", "Hits by Decade", "Hits by Year" -> {
                            val list = when (section) {
                                "Playlists" -> data.playlists
                                "Artist Playlists" -> data.artistPlaylists
                                "Hits by Decade" -> data.hitsByDecade
                                else -> data.hitsByYear
                            }
                            items(list.chunked(squareColumns)) { rowItems ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = gridHPad, vertical = 8.dp)
                                ) {
                                    rowItems.forEach { plItem ->
                                        val plObj = JellyfinPlaylist(
                                            id = plItem.id,
                                            title = plItem.title,
                                            songCount = plItem.songCount,
                                            imageUrl = plItem.squareCoverUrl ?: plItem.bannerUrl
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            GenreSquarePlaylistCard(
                                                item = plItem,
                                                fillWidth = true,
                                                onClick = { onPlaylistClick(plObj) },
                                                onLongClick = { PlaylistMenuManager.open(plObj) }
                                            )
                                        }
                                    }
                                    repeat(squareColumns - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        "All $genreName Releases", "Essential $genreName Albums" -> {
                            val list = if (section == "All $genreName Releases") data.newReleases else data.essentialAlbums
                            items(list.chunked(squareColumns)) { rowAlbums ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = gridHPad, vertical = 8.dp)
                                ) {
                                    rowAlbums.forEach { album ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            GenreSquareAlbumCard(
                                                album = album,
                                                fillWidth = true,
                                                onClick = { onAlbumClick(album) }
                                            )
                                        }
                                    }
                                    repeat(squareColumns - rowAlbums.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        "Featured Artists" -> {
                            items(data.artists.chunked(squareColumns)) { rowArtists ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = if (isLandscape) 28.dp else 20.dp, vertical = 10.dp)
                                ) {
                                    rowArtists.forEach { artist ->
                                        val haptic = LocalHapticFeedback.current
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .weight(1f)
                                                .combinedClickable(
                                                    onClick = { onArtistClick(artist) },
                                                    onLongClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        ArtistMenuManager.open(artist)
                                                    }
                                                )
                                        ) {
                                            Box(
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
                                                }
                                            }
                                            Text(
                                                text = artist.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                        }
                                    }
                                    repeat(squareColumns - rowArtists.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        "New Music Videos" -> {
                            items(data.musicVideos.chunked(videoColumns)) { rowVideos ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = gridHPad, vertical = 8.dp)
                                ) {
                                    rowVideos.forEach { video ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            GenreMusicVideoCard(video = video, fillWidth = true)
                                        }
                                    }
                                    repeat(videoColumns - rowVideos.size) {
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
}
@Composable
private fun GenreSectionHeader(title: String, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(start = 16.dp, end = 8.dp, bottom = 12.dp)
    ) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight(900),
            color = colors.ink
        )
        com.switchlanez08.lunarmusic.PackableIcon(
            iconKey = "nav_chevron_right",
            contentDescription = "See all $title",
            tint = colors.softInk,
            fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
        )
    }
}
@Composable
private fun GenreFeaturedBannerCard(
    banner: JellyfinNewBannerItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(315.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        Text(
            text = banner.eyebrow,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            color = colors.softInk
        )
        Text(
            text = banner.title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp)
        )
        Text(
            text = banner.subtitle,
            fontSize = 16.sp,
            color = colors.softInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(205.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceCard)
        ) {
            if (banner.bannerUrl != null) {
                StaticOriginalImage(
                    imageUrl = banner.bannerUrl,
                    contentDescription = banner.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (banner.caption.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.5f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.72f)
                            )
                        )
                )
                Text(
                    text = banner.caption,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                )
            }
        }
    }
}
@Composable
private fun GenreTwoRowPlaylistSection(
    sectionTitle: String,
    itemsList: List<JellyfinNewBannerItem>,
    onHeaderClick: () -> Unit,
    onPlaylistClick: (JellyfinPlaylist) -> Unit
) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        GenreSectionHeader(title = sectionTitle, onClick = onHeaderClick)
        val columns = itemsList.chunked(2)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(columns.size) { colIndex ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.width(160.dp)
                ) {
                    columns[colIndex].forEach { plItem ->
                        val plObj = JellyfinPlaylist(
                            id = plItem.id,
                            title = plItem.title,
                            songCount = plItem.songCount,
                            imageUrl = plItem.squareCoverUrl ?: plItem.bannerUrl
                        )
                        GenreSquarePlaylistCard(
                            item = plItem,
                            onClick = { onPlaylistClick(plObj) },
                            onLongClick = { PlaylistMenuManager.open(plObj) }
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun GenreSingleRowPlaylistSection(
    sectionTitle: String,
    itemsList: List<JellyfinNewBannerItem>,
    onHeaderClick: () -> Unit,
    onPlaylistClick: (JellyfinPlaylist) -> Unit
) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        GenreSectionHeader(title = sectionTitle, onClick = onHeaderClick)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(itemsList, key = { "${sectionTitle}_${it.id}" }) { plItem ->
                val plObj = JellyfinPlaylist(
                    id = plItem.id,
                    title = plItem.title,
                    songCount = plItem.songCount,
                    imageUrl = plItem.squareCoverUrl ?: plItem.bannerUrl
                )
                GenreSquarePlaylistCard(
                    item = plItem,
                    onClick = { onPlaylistClick(plObj) },
                    onLongClick = { PlaylistMenuManager.open(plObj) }
                )
            }
        }
    }
}
@Composable
private fun GenreSquarePlaylistCard(
    item: JellyfinNewBannerItem,
    fillWidth: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(160.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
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
            val cover = item.squareCoverUrl ?: item.bannerUrl
            if (cover != null) {
                StaticOriginalImage(
                    imageUrl = cover,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = item.title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
        Text(
            text = item.subtitle,
            fontSize = 13.sp,
            color = colors.softInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
@Composable
private fun GenreSingleRowAlbumSection(
    sectionTitle: String,
    albums: List<JellyfinAlbum>,
    onHeaderClick: () -> Unit,
    onAlbumClick: (JellyfinAlbum) -> Unit
) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        GenreSectionHeader(title = sectionTitle, onClick = onHeaderClick)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(albums, key = { "${sectionTitle}_${it.id}" }) { album ->
                GenreSquareAlbumCard(album = album, onClick = { onAlbumClick(album) })
            }
        }
    }
}
@Composable
private fun GenreTwoRowAlbumSection(
    sectionTitle: String,
    albums: List<JellyfinAlbum>,
    onHeaderClick: () -> Unit,
    onAlbumClick: (JellyfinAlbum) -> Unit
) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        GenreSectionHeader(title = sectionTitle, onClick = onHeaderClick)
        val columns = albums.chunked(2)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(columns.size) { colIndex ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.width(160.dp)
                ) {
                    columns[colIndex].forEach { album ->
                        GenreSquareAlbumCard(album = album, onClick = { onAlbumClick(album) })
                    }
                }
            }
        }
    }
}
@Composable
private fun GenreSquareAlbumCard(
    album: JellyfinAlbum,
    fillWidth: Boolean = false,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(160.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    AlbumMenuManager.open(album)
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
            if (album.imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = album.imageUrl,
                    contentDescription = album.title,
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
                text = album.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (album.isExplicit) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 5.dp)
                        .size(14.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.ink)
                ) {
                    Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
                }
            }
        }
        Text(
            text = album.artist,
            fontSize = 13.sp,
            color = colors.softInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
@Composable
private fun GenreMusicVideoCard(
    video: JellyfinMusicVideo,
    fillWidth: Boolean = false
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    val isUnavailableOffline = !PlayerManager.isTrackAvailableForPlayback(video.id)
    Column(
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(245.dp))
            .graphicsLayer(alpha = if (isUnavailableOffline) 0.38f else 1f)
            .combinedClickable(
                enabled = !isUnavailableOffline,
                onClick = {
                    PlayerManager.playTracks(
                        listOf(
                            PlayingTrack(
                                id = video.id,
                                title = video.title,
                                artist = formatArtistString(video.artist),
                                albumTitle = "Music Video",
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
                .aspectRatio(16f / 9f)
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
                    Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = colors.background)
                }
            }
        }
        if (video.artist.isNotEmpty()) {
            Text(
                text = video.artist,
                fontSize = 13.sp,
                color = colors.softInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
