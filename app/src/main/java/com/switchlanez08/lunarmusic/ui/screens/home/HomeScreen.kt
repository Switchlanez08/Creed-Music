package com.switchlanez08.lunarmusic

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun HomeScreen(
    onPlaylistClick: (JellyfinPlaylist) -> Unit = {},
    onAlbumClick: (JellyfinAlbum) -> Unit = {},
    onGenreClick: (String) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onAccountClick: () -> Unit = {},
    onWrappedStoriesClick: () -> Unit = {},
    onYearlyHighlightClick: (year: Int) -> Unit = {},
    onMonthlyHighlightClick: (year: Int, month: Int) -> Unit = { _, _ -> },
    onReplayPlaylistClick: (com.switchlanez08.lunarmusic.wrapped.model.WrappedTab, String, Int, Int) -> Unit = { _, _, _, _ -> }
) {
    var topPicks by remember { mutableStateOf<List<JellyfinHomeTopPick>>(emptyList()) }
    var recommendedPlaylists by remember { mutableStateOf<List<JellyfinHomeTopPick>>(emptyList()) }
    var recentlyPlayed by remember { mutableStateOf<List<JellyfinAlbum>>(emptyList()) }
    var favoriteAlbums by remember { mutableStateOf<List<JellyfinAlbum>>(emptyList()) }
    var favoritePlaylists by remember { mutableStateOf<List<JellyfinPlaylist>>(emptyList()) }
    var stations by remember { mutableStateOf<List<JellyfinPlaylist>>(emptyList()) }

    LaunchedEffect(JellyfinManager.favoriteVersion, LibrarySyncManager.syncVersion) {
        favoriteAlbums = JellyfinManager.getFavoriteAlbums()
        favoritePlaylists = JellyfinManager.getFavoritePlaylists()
    }
    var moods by remember { mutableStateOf<List<JellyfinPlaylist>>(emptyList()) }
    var moreLikeSection by remember { mutableStateOf<JellyfinMoreLikeSection?>(null) }
    var secondMoreLikeSection by remember { mutableStateOf<JellyfinMoreLikeSection?>(null) }
    var newReleases by remember { mutableStateOf<List<JellyfinAlbum>>(emptyList()) }
    var essentialGenreSection by remember { mutableStateOf<JellyfinHomeEssentialGenreSection?>(null) }
    var genreSection by remember { mutableStateOf<JellyfinHomeGenreSection?>(null) }
    var secondGenreSection by remember { mutableStateOf<JellyfinHomeGenreSection?>(null) }
    var decadeSection by remember { mutableStateOf<JellyfinDecadeSection?>(null) }
    var secondDecadeSection by remember { mutableStateOf<JellyfinDecadeSection?>(null) }
    var replayMonthStats by remember { mutableStateOf<com.switchlanez08.lunarmusic.wrapped.model.WrappedStats?>(null) }
    var replayYearStats by remember { mutableStateOf<com.switchlanez08.lunarmusic.wrapped.model.WrappedStats?>(null) }
    var replayAllTimeStats by remember { mutableStateOf<com.switchlanez08.lunarmusic.wrapped.model.WrappedStats?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var activeGridTitle by remember { mutableStateOf<String?>(null) }
    var activeGridAlbums by remember { mutableStateOf<List<JellyfinAlbum>>(emptyList()) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSyncingLibrary by remember { mutableStateOf(false) }

    BackHandler(enabled = activeGridTitle != null || showMoreMenu) {
        when {
            showMoreMenu -> showMoreMenu = false
            activeGridTitle != null -> activeGridTitle = null
        }
    }


    LaunchedEffect(LibrarySyncManager.syncVersion) {
        kotlinx.coroutines.coroutineScope {
            val topPicksJob = async { JellyfinManager.getHomeTopPicks() }
            val recommendedJob = async { JellyfinManager.getRecommendedPlaylists() }
            val recentJob = async { JellyfinManager.getRecentlyPlayedAlbums() }
            val stationsJob = async { JellyfinManager.getStationsForYou() }
            val moodsJob = async { JellyfinManager.getMoodPlaylists() }
            val newReleasesJob = async { JellyfinManager.getNewReleasesForYou() }
            val essentialJob = async { JellyfinManager.getRandomHomeEssentialGenreSection() }
            val genreJob = async { JellyfinManager.getRandomHomeGenreSection() }
            val decadeJob = async { JellyfinManager.getRandomDecadeSection() }
            val cachedMoreLike1Job = async {
                JellyfinManager.getMoreLikeRecentAlbum(emptyList(), slotKey = "slot_1", forceNetwork = false)
            }
            val cachedMoreLike2Job = async {
                JellyfinManager.getMoreLikeRecentAlbum(emptyList(), slotKey = "slot_2", forceNetwork = false)
            }

            topPicks = topPicksJob.await()
            recommendedPlaylists = recommendedJob.await()
            val recent = recentJob.await()
            recentlyPlayed = recent
            stations = stationsJob.await()
            moods = moodsJob.await()
            newReleases = newReleasesJob.await()
            essentialGenreSection = essentialJob.await()
            moreLikeSection = cachedMoreLike1Job.await()
            secondMoreLikeSection = cachedMoreLike2Job.await()

            // Paint Home immediately with cached shelves
            isLoading = false

            // Fill in the remaining dynamic shelves in parallel
            val firstGenre = genreJob.await()
            val firstDecade = decadeJob.await()
            genreSection = firstGenre
            decadeSection = firstDecade

            val secondGenreJob = async {
                JellyfinManager.getRandomHomeGenreSection(excludeGenreName = firstGenre?.genreName)
            }
            val secondDecadeJob = async {
                JellyfinManager.getRandomDecadeSection(excludeDecadeLabel = firstDecade?.decadeLabel)
            }
            secondGenreSection = secondGenreJob.await()
            secondDecadeSection = secondDecadeJob.await()

            launch {
                val nowDate = java.time.LocalDate.now()
                val prevMonthDate = nowDate.minusMonths(1)
                val targetReplayYear = if (nowDate.monthValue == 1 && nowDate.dayOfMonth <= 15) {
                    nowDate.year - 1
                } else {
                    nowDate.year
                }
                replayMonthStats = JellyfinManager.getWrappedStats(
                    period = "month",
                    year = prevMonthDate.year,
                    month = prevMonthDate.monthValue,
                    forceNetwork = false
                ) ?: JellyfinManager.getWrappedStats(
                    period = "month",
                    year = prevMonthDate.year,
                    month = prevMonthDate.monthValue,
                    forceNetwork = true
                )
                replayYearStats = JellyfinManager.getWrappedStats(
                    period = "year",
                    year = targetReplayYear,
                    month = nowDate.monthValue,
                    forceNetwork = false
                ) ?: JellyfinManager.getWrappedStats(
                    period = "year",
                    year = targetReplayYear,
                    month = nowDate.monthValue,
                    forceNetwork = true
                )
                replayAllTimeStats = JellyfinManager.getWrappedStats(
                    period = "all",
                    year = nowDate.year,
                    month = nowDate.monthValue,
                    forceNetwork = false
                ) ?: JellyfinManager.getWrappedStats(
                    period = "all",
                    year = nowDate.year,
                    month = nowDate.monthValue,
                    forceNetwork = true
                )
            }

            // Refresh Recently Played & both More Like shelves once on app launch
            launch {
                val freshRecent = JellyfinManager.getRecentlyPlayedAlbums(forceNetwork = true)
                val seedSource = freshRecent.ifEmpty { recent }
                if (freshRecent.isNotEmpty()) {
                    recentlyPlayed = freshRecent
                }
                if (seedSource.isNotEmpty()) {
                    val freshFirstMore = JellyfinManager.getMoreLikeRecentAlbum(
                        recentAlbums = seedSource,
                        slotKey = "slot_1",
                        forceNetwork = true
                    )
                    if (freshFirstMore != null) {
                        moreLikeSection = freshFirstMore
                        val freshSecondMore = JellyfinManager.getMoreLikeRecentAlbum(
                            recentAlbums = seedSource,
                            excludeAlbumId = freshFirstMore.seedAlbum.id,
                            slotKey = "slot_2",
                            forceNetwork = true
                        )
                        if (freshSecondMore != null) {
                            secondMoreLikeSection = freshSecondMore
                        }
                    }
                }
            }
        }
    }

    // Refresh Recently Played when a new track starts (More Like shelves refresh only on app launch)
    val currentTrackId = PlayerManager.currentTrack?.id
    LaunchedEffect(currentTrackId) {
        if (currentTrackId != null) {
            delay(1500.milliseconds)
            val freshRecent = JellyfinManager.getRecentlyPlayedAlbums(forceNetwork = true)
            if (freshRecent.isNotEmpty()) {
                recentlyPlayed = freshRecent
            }
        }
    }
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val colors = AppTheme.colors

    var isMoreButtonVisible by remember { mutableStateOf(true) }
    val moreButtonNestedScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -6f && !showMoreMenu) {
                    isMoreButtonVisible = false
                } else if (available.y > 6f) {
                    isMoreButtonVisible = true
                }
                return Offset.Zero
            }
        }
    }
    val moreButtonProgress by animateFloatAsState(
        targetValue = if (isMoreButtonVisible || showMoreMenu) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "more_button_visibility"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .nestedScroll(moreButtonNestedScroll)
    ) {
        if (isLoading) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(color = colors.ink)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    top = statusBarHeight,
                    bottom = 170.dp
                ),
                modifier = Modifier.fillMaxSize()
            ) {
                // Scrollable Large Title (scrolls up with the rest of the page)
                item(key = "home_large_title") {
                    Text(
                        text = "Home", // Change to "Home" if you want the original title back
                        fontSize = 30.sp,
                        fontWeight = FontWeight(1000),
                        color = colors.ink,
                        modifier = Modifier.padding(start = 16.dp, end = 64.dp, top = 16.dp, bottom = 10.dp)
                    )
                }
                val nowDate = java.time.LocalDate.now()
                val dayOfMonth = nowDate.dayOfMonth
                val prevMonthDate = nowDate.minusMonths(1)
                val prevMonthName = prevMonthDate.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())

                val showMonthlyInTopPicks = (dayOfMonth in 1..5) && replayMonthStats != null
                val showMonthlyInReplay = replayMonthStats != null

                val isLastWeekOfNov = nowDate.monthValue == 11 && dayOfMonth >= 24
                val showYearInTopPicks = (isLastWeekOfNov || nowDate.monthValue == 12) && replayYearStats != null
                val targetReplayYear = if (nowDate.monthValue == 1 && dayOfMonth <= 15) nowDate.year - 1 else nowDate.year
                val showYearInReplay = ((nowDate.monthValue == 12) || (nowDate.monthValue == 1 && dayOfMonth <= 15)) && replayYearStats != null
                val showAllTimeInReplay = replayAllTimeStats != null
                val targetShortYear = "'${(targetReplayYear % 100).toString().padStart(2, '0')}"

                // 1. Top Picks for You
                if (topPicks.isNotEmpty() || showMonthlyInTopPicks || showYearInTopPicks) {
                    item(key = "section_top_picks", contentType = "top_picks_row") {
                        Column(modifier = Modifier.padding(top = 6.dp)) {
                            Text(
                                text = "Top Picks for You",
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                if (showYearInTopPicks) {
                                    item(key = "top_pick_yearly_replay") {
                                        val yearNames = replayYearStats?.topArtists?.take(4)?.map { it.name }.orEmpty()
                                        val yearOverview = if (yearNames.isNotEmpty()) "${yearNames.joinToString(", ")}, and more"
                                        else "Your most played tracks of $targetReplayYear."
                                        HomeTopPickReplayCard(
                                            tab = com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR,
                                            date = java.time.LocalDate.of(targetReplayYear, 12, 1),
                                            bigHeadline = targetShortYear,
                                            fadedLine = null,
                                            subtitle = "Wrapped $targetShortYear",
                                            title = "Replay $targetShortYear",
                                            overview = yearOverview,
                                            onClick = {
                                                onReplayPlaylistClick(
                                                    com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR,
                                                    "Replay $targetShortYear",
                                                    targetReplayYear,
                                                    nowDate.monthValue
                                                )
                                            }
                                        )
                                    }
                                }

                                if (showMonthlyInTopPicks) {
                                    item(key = "top_pick_monthly_replay") {
                                        HomeTopPickReplayCard(
                                            tab = com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.MONTH,
                                            date = prevMonthDate,
                                            bigHeadline = "Your\n$prevMonthName\nReplay",
                                            fadedLine = "is here.",
                                            subtitle = "Replay Monthly",
                                            title = "$prevMonthName Replay",
                                            overview = "Your most played songs from $prevMonthName ${prevMonthDate.year}.",
                                            onClick = {
                                                onReplayPlaylistClick(
                                                    com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.MONTH,
                                                    "$prevMonthName Replay",
                                                    prevMonthDate.year,
                                                    prevMonthDate.monthValue
                                                )
                                            }
                                        )
                                    }
                                }

                                items(topPicks, key = { "top_pick_${it.id}" }) { pick ->
                                    val playlistObj = JellyfinPlaylist(
                                        id = pick.id,
                                        title = pick.title,
                                        songCount = pick.songCount,
                                        imageUrl = pick.imageUrl
                                    )
                                    TopPickCard(
                                        pick = pick,
                                        onClick = { onPlaylistClick(playlistObj) },
                                        onLongClick = { PlaylistMenuManager.open(playlistObj) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 1B. Yearly Highlight Reel Banner (entire month of December) or Monthly Highlight Reel Banner (days 1-7)
                if (nowDate.monthValue == 12 && replayYearStats != null) {
                    item(key = "section_yearly_highlight_reel", contentType = "yearly_highlight_card") {
                        HomeYearlyHighlightCard(
                            year = targetReplayYear,
                            onClick = { onYearlyHighlightClick(targetReplayYear) }
                        )
                    }
                } else if (dayOfMonth in 1..7 && replayMonthStats != null) {
                    item(key = "section_monthly_highlight_reel", contentType = "monthly_highlight_card") {
                        HomeMonthlyHighlightCard(
                            year = prevMonthDate.year,
                            month = prevMonthDate.monthValue,
                            monthName = prevMonthName,
                            onClick = { onMonthlyHighlightClick(prevMonthDate.year, prevMonthDate.monthValue) }
                        )
                    }
                }

                    // 2. Recently Played >
                if (recentlyPlayed.isNotEmpty()) {
                    item(key = "section_recently_played", contentType = "album_row") {
                    Column(modifier = Modifier.padding(top = 26.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            activeGridTitle = "Recently Played"
                                            activeGridAlbums = recentlyPlayed
                                        }
                                        .padding(start = 16.dp, end = 8.dp, bottom = 12.dp)
                                ) {
                                    Text(
                                        text = "Recently Played",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight(900),
                                        color = colors.ink
                                    )
                                    PackableIcon(
                                        iconKey = "nav_chevron_right",
                                        contentDescription = "See all Recently Played",
                                        tint = colors.softInk,
                                        fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                                    )
                                }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recentlyPlayed, key = { "recent_played_${it.id}" }) { album ->
                                HomeSquareAlbumCard(
                                    album = album,
                                    onClick = { onAlbumClick(album) }
                                )
                            }
                        }
                    }
                    }
                }

                // 2B. Your Favourites (Favourited Albums & Playlists)
                if (favoriteAlbums.isNotEmpty() || favoritePlaylists.isNotEmpty()) {
                    item(key = "section_your_favourites", contentType = "favourites_row") {
                        HomeYourFavouritesShelf(
                            albums = favoriteAlbums,
                            playlists = favoritePlaylists,
                            onAlbumClick = onAlbumClick,
                            onPlaylistClick = onPlaylistClick
                        )
                    }
                }

                val playStationShuffled: (JellyfinPlaylist) -> Unit = { station ->
                    scope.launch {
                        val detail = JellyfinManager.getPlaylistDetails(station.id)
                        val tracks = detail?.tracks.orEmpty()
                        if (tracks.isNotEmpty()) {
                            PlayerManager.playTracks(tracks.shuffled(), 0)
                        } else {
                            Toast.makeText(context, "No tracks in ${station.title}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                // 3. Stations for You (Playlists tagged "SARS", shuffled each launch)
                if (stations.isNotEmpty()) {
                    item(key = "section_stations", contentType = "station_row") {
                        Column(modifier = Modifier.padding(top = 26.dp)) {
                            Text(
                                text = "Stations for You",
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(stations, key = { "station_${it.id}" }) { station ->
                                    StationForYouCard(
                                        station = station,
                                        onClick = { playStationShuffled(station) },
                                        onLongClick = { PlaylistMenuManager.open(station) }
                                    )
                                }
                            }
                        }
                    }
                }
                // 4. Find Your Mood (Playlists tagged "MOOD")
                if (moods.isNotEmpty()) {
                    item(key = "section_moods", contentType = "station_row") {
                        Column(modifier = Modifier.padding(top = 26.dp)) {
                            Text(
                                text = "Find Your Mood",
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(moods, key = { "mood_${it.id}" }) { mood ->
                                    StationForYouCard(
                                        station = mood,
                                        onClick = { playStationShuffled(mood) },
                                        onLongClick = { PlaylistMenuManager.open(mood) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 4A. Replay: Your Top Music (calendar-filtered Monthly, Year, and All Time)
                if (showMonthlyInReplay || showYearInReplay || showAllTimeInReplay) {
                    item(key = "section_replay_shelf", contentType = "replay_row") {
                        HomeReplayShelf(
                            yearStats = replayYearStats,
                            allTimeStats = replayAllTimeStats,
                            showMonthly = showMonthlyInReplay,
                            monthlyDate = prevMonthDate,
                            showYear = showYearInReplay,
                            showAllTime = showAllTimeInReplay,
                            replayYear = targetReplayYear,
                            onCardClick = onReplayPlaylistClick
                        )
                    }
                }

                // 5. More Like [Recently Played Album] >
                    val moreLike = moreLikeSection
                if (moreLike != null && moreLike.similarAlbums.isNotEmpty()) {
                    item(key = "section_more_like_1", contentType = "more_like_row") {
                    Column(modifier = Modifier.padding(top = 28.dp)) {
                                // Header: Seed Album Thumbnail + "More Like" + Bold Seed Album Title >
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            activeGridTitle = "More Like ${moreLike.seedAlbum.title}"
                                            activeGridAlbums = moreLike.similarAlbums
                                        }
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.surfaceCard)
                                            .clickable { onAlbumClick(moreLike.seedAlbum) }
                                    ) {
                                        if (moreLike.seedAlbum.imageUrl != null) {
                                            StaticOriginalImage(
                                                imageUrl = moreLike.seedAlbum.imageUrl,
                                                contentDescription = moreLike.seedAlbum.title,
                                                contentScale = ContentScale.Crop,
                                                maxSizePx = 150,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 12.dp)
                                    ) {
                                        Text(
                                            text = "More Like",
                                            fontSize = 13.sp,
                                            color = colors.softInk
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = moreLike.seedAlbum.title,
                                                fontSize = 20.sp,
                                                fontWeight = FontWeight(900),
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            PackableIcon(
                                                iconKey = "nav_chevron_right",
                                                contentDescription = "See all similar albums",
                                                tint = colors.softInk,
                                                fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                                            )
                                        }
                                    }
                                }

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 10.dp)
                                ) {
                                    items(moreLike.similarAlbums, key = { "more_like_${it.id}" }) { album ->
                                        HomeSquareAlbumCard(
                                            album = album,
                                            onClick = { onAlbumClick(album) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // 6. New Releases for You >
                if (newReleases.isNotEmpty()) {
                    item(key = "section_new_releases", contentType = "album_row") {
                    Column(modifier = Modifier.padding(top = 26.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            activeGridTitle = "New Releases for You"
                                            activeGridAlbums = newReleases
                                        }
                                        .padding(start = 16.dp, end = 8.dp, bottom = 12.dp)
                                ) {
                                    Text(
                                        text = "New Releases for You",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight(900),
                                        color = colors.ink
                                    )
                                    PackableIcon(
                                        iconKey = "nav_chevron_right",
                                        contentDescription = "See all New Releases for You",
                                        tint = colors.softInk,
                                        fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                                    )
                                }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(newReleases, key = { "home_new_rel_${it.id}" }) { album ->
                                HomeSquareAlbumCard(
                                    album = album,
                                    onClick = { onAlbumClick(album) }
                                )
                            }
                        }
                    }
                    }
                }

                // 4B. Recommended Playlists (Tall color-sampled cards matching Top Picks for You)
                if (recommendedPlaylists.isNotEmpty()) {
                    item(key = "section_recommended_playlists", contentType = "top_picks_row") {
                        Column(modifier = Modifier.padding(top = 26.dp)) {
                            Text(
                                text = "Recommended Playlists",
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(recommendedPlaylists, key = { "rec_pl_${it.id}" }) { pick ->
                                    val playlistObj = JellyfinPlaylist(
                                        id = pick.id,
                                        title = pick.title,
                                        songCount = pick.songCount,
                                        imageUrl = pick.imageUrl
                                    )
                                    TopPickCard(
                                        pick = pick,
                                        onClick = { onPlaylistClick(playlistObj) },
                                        onLongClick = { PlaylistMenuManager.open(playlistObj) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 6B. Essential [Random Genre] Albums >
                val essentialSection = essentialGenreSection
                if (essentialSection != null && essentialSection.albums.isNotEmpty()) {
                    val sectionTitle = "Essential ${essentialSection.genreName} Albums"
                    item(key = "section_essential_albums", contentType = "album_row") {
                        Column(modifier = Modifier.padding(top = 26.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        activeGridTitle = sectionTitle
                                        activeGridAlbums = essentialSection.albums
                                    }
                                    .padding(start = 16.dp, end = 8.dp, bottom = 12.dp)
                            ) {
                                Text(
                                    text = sectionTitle,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink
                                )
                                PackableIcon(
                                    iconKey = "nav_chevron_right",
                                    contentDescription = "See all $sectionTitle",
                                    tint = colors.softInk,
                                    fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                                )
                            }

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(essentialSection.albums, key = { "home_essential_${it.id}" }) { album ->
                                    HomeSquareAlbumCard(
                                        album = album,
                                        onClick = { onAlbumClick(album) }
                                    )
                                }
                            }
                        }
                    }
                }
                // 7. Random Genre Spotlight (Different genre & random order every launch)
                    val randomGenre = genreSection
                if (randomGenre != null && randomGenre.items.isNotEmpty()) {
                    item(key = "section_genre", contentType = "genre_row") {
                    Column(modifier = Modifier.padding(top = 26.dp)) {
                                Text(
                                    text = randomGenre.genreName,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onGenreClick(randomGenre.genreName) }
                                        .padding(start = 16.dp, end = 8.dp, bottom = 12.dp)
                                )

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(randomGenre.items, key = { "home_genre_${it.id}" }) { entry ->
                                        HomeGenreMixedCard(
                                            item = entry,
                                            onClick = {
                                                if (entry.isPlaylist) {
                                                    onPlaylistClick(
                                                        JellyfinPlaylist(
                                                            id = entry.id,
                                                            title = entry.title,
                                                            songCount = entry.songCount,
                                                            imageUrl = entry.imageUrl
                                                        )
                                                    )
                                                } else {
                                                    onAlbumClick(
                                                        JellyfinAlbum(
                                                            id = entry.id,
                                                            title = entry.title,
                                                            artist = entry.subtitle,
                                                            imageUrl = entry.imageUrl,
                                                            isExplicit = entry.isExplicit
                                                        )
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // 8. Decade Spotlight (e.g., "2010s")
                    val decade = decadeSection
                    if (decade != null && decade.albums.isNotEmpty()) {
                        item(key = "section_decade", contentType = "album_row") {
                    Column(modifier = Modifier.padding(top = 26.dp)) {
                                Text(
                                    text = decade.decadeLabel,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink,
                                    modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
                                )

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(decade.albums, key = { "home_decade_${it.id}" }) { album ->
                                        HomeSquareAlbumCard(
                                            album = album,
                                            onClick = { onAlbumClick(album) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                // 9. Second More Like [Different Recent Album] >
                val secondMoreLike = secondMoreLikeSection
                if (secondMoreLike != null && secondMoreLike.similarAlbums.isNotEmpty()) {
                    item(key = "section_more_like_2", contentType = "more_like_row") {
                        HomeMoreLikeRow(
                            section = secondMoreLike,
                            onSeedClick = { onAlbumClick(secondMoreLike.seedAlbum) },
                            onHeaderClick = {
                                activeGridTitle = "More Like ${secondMoreLike.seedAlbum.title}"
                                activeGridAlbums = secondMoreLike.similarAlbums
                            },
                            onAlbumClick = onAlbumClick
                        )
                    }
                }
                // 10. Second Genre Spotlight (Guaranteed different genre from section 7)
                val secondRandomGenre = secondGenreSection
                if (secondRandomGenre != null && secondRandomGenre.items.isNotEmpty()) {
                    item(key = "section_genre_2", contentType = "genre_row") {
                        Column(modifier = Modifier.padding(top = 26.dp)) {
                            Text(
                                text = secondRandomGenre.genreName,
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onGenreClick(secondRandomGenre.genreName) }
                                    .padding(start = 16.dp, end = 8.dp, bottom = 12.dp)
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(secondRandomGenre.items, key = { "home_genre_2_${it.id}" }) { entry ->
                                    HomeGenreMixedCard(
                                        item = entry,
                                        onClick = {
                                            if (entry.isPlaylist) {
                                                onPlaylistClick(
                                                    JellyfinPlaylist(
                                                        id = entry.id,
                                                        title = entry.title,
                                                        songCount = entry.songCount,
                                                        imageUrl = entry.imageUrl
                                                    )
                                                )
                                            } else {
                                                onAlbumClick(
                                                    JellyfinAlbum(
                                                        id = entry.id,
                                                        title = entry.title,
                                                        artist = entry.subtitle,
                                                        imageUrl = entry.imageUrl,
                                                        isExplicit = entry.isExplicit
                                                    )
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                // 11. Second Decade Spotlight (Guaranteed different decade from section 8)
                val secondDecade = secondDecadeSection
                if (secondDecade != null && secondDecade.albums.isNotEmpty()) {
                    item(key = "section_decade_2", contentType = "album_row") {
                        Column(modifier = Modifier.padding(top = 26.dp)) {
                            Text(
                                text = secondDecade.decadeLabel,
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(secondDecade.albums, key = { "home_decade_2_${it.id}" }) { album ->
                                    HomeSquareAlbumCard(
                                        album = album,
                                        onClick = { onAlbumClick(album) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 12. Listen Back (Full-Width Highlight Reel Story Card at the very bottom)
                if (replayYearStats != null || replayAllTimeStats != null) {
                    item(key = "section_listen_back", contentType = "listen_back_card") {
                        HomeListenBackCard(onClick = onWrappedStoriesClick)
                    }
                }
            }
        }

        // Floating Circular ⋮ Button (hides when scrolling down, reappears immediately when scrolling up)
        if (moreButtonProgress > 0.01f) {
            IconButton(
                onClick = { showMoreMenu = !showMoreMenu },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 18.dp, end = 16.dp)
                    .graphicsLayer {
                        alpha = moreButtonProgress
                        translationY = -(1f - moreButtonProgress) * 56.dp.toPx()
                    }
                    .size(36.dp)
                    .shadow(elevation = 4.dp, shape = CircleShape)
                    .clip(CircleShape)
                    .background(colors.surfaceCard)
            ) {
                PackableIcon(
                    iconKey = "action_more",
                    contentDescription = "More",
                    tint = colors.ink,
                    fallbackVector = Icons.Filled.MoreVert,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Translucent "More" Dropdown Menu (Settings / Account)

        if (showMoreMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showMoreMenu = false }
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 60.dp, end = 16.dp)
                        .width(195.dp)
                        .shadow(elevation = 16.dp, shape = RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.floatingBar)
                        .border(
                            width = 1.dp,
                            color = colors.border,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = "Settings",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showMoreMenu = false
                                onSettingsClick()
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isSyncingLibrary) {
                                showMoreMenu = false
                                isSyncingLibrary = true
                                Toast.makeText(context, "Syncing library with server…", Toast.LENGTH_SHORT).show()
                                scope.launch {
                                    LibrarySyncManager.syncAllCaches()
                                    // Reload Home sections with freshly synced data
                                    topPicks = JellyfinManager.getHomeTopPicks(forceNetwork = true)
                                    recommendedPlaylists = JellyfinManager.getRecommendedPlaylists()
                                    val recent = JellyfinManager.getRecentlyPlayedAlbums(forceNetwork = true)
                                    recentlyPlayed = recent
                                    stations = JellyfinManager.getStationsForYou()
                                    moods = JellyfinManager.getMoodPlaylists(forceNetwork = true)
                                    newReleases = JellyfinManager.getNewReleasesForYou(forceNetwork = true)
                                    essentialGenreSection = JellyfinManager.getRandomHomeEssentialGenreSection()
                                    isSyncingLibrary = false
                                    Toast.makeText(context, "Library synced", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = if (isSyncingLibrary) "Syncing…" else "Sync Library",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ink
                        )
                        if (isSyncingLibrary) {
                            CircularProgressIndicator(
                                color = colors.ink,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "Account",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.ink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showMoreMenu = false
                                onAccountClick()
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
            }
        }
        // Full-Screen 2-Column Album Sub-Page (Recently Played / More Like)
        if (activeGridTitle != null) {
            val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val gridColumns = if (isLandscape) 4 else 2
            LazyColumn(
                contentPadding = PaddingValues(top = statusBarHeight, bottom = 170.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
            ) {
                item(key = "home_subpage_header") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = activeGridTitle ?: "",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 48.dp)
                        )
                    }
                }
                items(activeGridAlbums.chunked(gridColumns), key = { row -> row.joinToString("-") { it.id.toString() } }) { rowAlbums ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isLandscape) 24.dp else 16.dp, vertical = 8.dp)
                        ) {
                            rowAlbums.forEach { album ->
                                Box(modifier = Modifier.weight(1f)) {
                                    HomeSquareAlbumCard(
                                        album = album,
                                        fillWidth = true,
                                        onClick = { onAlbumClick(album) }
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
private val topPickSwatchCache = java.util.concurrent.ConcurrentHashMap<String, Color>()

@Composable
private fun TopPickCard(
    pick: JellyfinHomeTopPick,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    // Extract the dominant bottom-region swatch using Palette so colors stay vibrant and accurate
    var sampledColor by remember(pick.imageUrl) {
        mutableStateOf(pick.imageUrl?.let { topPickSwatchCache[it] } ?: Color(0xFF1C1C1E))
    }

    LaunchedEffect(pick.imageUrl) {
        val url = pick.imageUrl ?: return@LaunchedEffect
        topPickSwatchCache[url]?.let {
            sampledColor = it
            return@LaunchedEffect
        }
        val color = withContext(Dispatchers.Default) {
            val loader = Coil.imageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(url)
                .allowHardware(false)
                .size(160, 160)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                val bmp: Bitmap = result.drawable.toBitmap()
                val w = bmp.width
                val h = bmp.height
                if (w > 0 && h > 0) {
                    val regionTop = (h * 0.68f).toInt().coerceIn(0, h - 1)
                    val palette = androidx.palette.graphics.Palette.from(bmp)
                        .setRegion(0, regionTop, w, h)
                        .maximumColorCount(16)
                        .generate()

                    val swatch = palette.dominantSwatch
                        ?: palette.vibrantSwatch
                        ?: palette.mutedSwatch
                        ?: palette.darkVibrantSwatch
                        ?: palette.darkMutedSwatch
                        ?: androidx.palette.graphics.Palette.from(bmp).maximumColorCount(16).generate().dominantSwatch

                    if (swatch != null) {
                        return@withContext Color(swatch.rgb)
                    }
                }
            }
            null
        }
        if (color != null) {
            topPickSwatchCache[url] = color
            sampledColor = color
        }
    }

    // Decide crisp light vs dark text depending on background brightness
    val luminance = (0.299f * sampledColor.red + 0.587f * sampledColor.green + 0.114f * sampledColor.blue)
    val isLightBg = luminance > 0.72f
    val primaryText = if (isLightBg) Color.Black else Color.White
    val secondaryText = if (isLightBg) Color.Black.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.82f)

    Box(
        modifier = Modifier
            .width(265.dp)
            .height(345.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(sampledColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        // 1. Full uncropped 1:1 square cover pinned to the top
        if (pick.imageUrl != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .align(Alignment.TopCenter)
            ) {
                StaticOriginalImage(
                    imageUrl = pick.imageUrl,
                    contentDescription = pick.title,
                    contentScale = ContentScale.Crop,
                    maxSizePx = 540,
                    modifier = Modifier.fillMaxSize()
                )
                // Smooth bottom fade into the sampled card color
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    sampledColor.copy(alpha = 0f),
                                    sampledColor
                                )
                            )
                        )
                )
            }
        }

        // 2. Bottom text block ("Recently Added" / subtitle + Bold Title + Overview)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Text(
                text = pick.subtitle.ifBlank { "Recently Added" },
                fontSize = 13.sp,
                fontWeight = FontWeight(900),
                color = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pick.title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
            if (pick.overview.isNotBlank()) {
                Text(
                    text = pick.overview,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}
@Composable
private fun HomeSquareAlbumCard(
    album: JellyfinAlbum,
    fillWidth: Boolean = false,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(180.dp))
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
                    maxSizePx = 400,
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
private fun StationForYouCard(
    station: JellyfinPlaylist,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(180.dp)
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
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceCard)
        ) {
            if (station.imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = station.imageUrl,
                    contentDescription = station.title,
                    contentScale = ContentScale.Crop,
                    maxSizePx = 400,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = station.title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
        Text(
            text = "Radio Station",
            fontSize = 13.sp,
            color = colors.softInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeGenreMixedCard(
    item: JellyfinHomeGenreItem,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(180.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (item.isPlaylist) {
                        PlaylistMenuManager.open(
                            JellyfinPlaylist(
                                id = item.id,
                                title = item.title,
                                songCount = item.songCount,
                                imageUrl = item.imageUrl
                            )
                        )
                    } else {
                        AlbumMenuManager.open(
                            JellyfinAlbum(
                                id = item.id,
                                title = item.title,
                                artist = item.subtitle,
                                imageUrl = item.imageUrl,
                                isExplicit = item.isExplicit
                            )
                        )
                    }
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
            if (item.imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = item.imageUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    maxSizePx = 400,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Text(
                text = item.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (item.isExplicit) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(start = 5.dp)
                        .size(14.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.Gray.copy(alpha = 0.7f))
                ) {
                    Text("E", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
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
private fun HomeMoreLikeRow(
    section: JellyfinMoreLikeSection,
    onSeedClick: () -> Unit,
    onHeaderClick: () -> Unit,
    onAlbumClick: (JellyfinAlbum) -> Unit
) {
    val colors = AppTheme.colors
    Column(modifier = Modifier.padding(top = 28.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onHeaderClick() }
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceCard)
                    .clickable { onSeedClick() }
            ) {
                if (section.seedAlbum.imageUrl != null) {
                    StaticOriginalImage(
                        imageUrl = section.seedAlbum.imageUrl,
                        contentDescription = section.seedAlbum.title,
                        contentScale = ContentScale.Crop,
                        maxSizePx = 150,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                Text(
                    text = "More Like",
                    fontSize = 13.sp,
                    color = colors.softInk
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = section.seedAlbum.title,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    PackableIcon(
                        iconKey = "nav_chevron_right",
                        contentDescription = "See all similar albums",
                        tint = colors.softInk,
                        fallbackVector = Icons.AutoMirrored.Filled.KeyboardArrowRight
                    )
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 10.dp)
        ) {
            items(section.similarAlbums, key = { "more_like_2_${it.id}" }) { album ->
                HomeSquareAlbumCard(
                    album = album,
                    onClick = { onAlbumClick(album) }
                )
            }
        }
    }
}

@Composable
private fun HomeTopPickReplayCard(
    tab: com.switchlanez08.lunarmusic.wrapped.model.WrappedTab,
    date: java.time.LocalDate,
    bigHeadline: String,
    fadedLine: String?,
    subtitle: String,
    title: String,
    overview: String,
    onClick: () -> Unit
) {
    val gradient = remember(tab, date) {
        com.switchlanez08.lunarmusic.wrapped.media.replayGradientColorsFor(tab, date)
    }
    com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
        colors = gradient,
        modifier = Modifier
            .width(265.dp)
            .height(345.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(bottom = 44.dp)
            ) {
                Text(
                    text = bigHeadline,
                    fontSize = if (tab == com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR) 96.sp else 34.sp,
                    lineHeight = if (tab == com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR) 98.sp else 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = if (tab == com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR) (-3.5).sp else (-0.8).sp,
                    color = Color.White
                )
                if (fadedLine != null) {
                    Text(
                        text = fadedLine,
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp,
                        color = Color.White.copy(alpha = 0.42f)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
            ) {
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight(900),
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = overview,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeMonthlyHighlightCard(
    year: Int,
    month: Int,
    monthName: String,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val gradient = remember(year, month) {
        com.switchlanez08.lunarmusic.wrapped.media.replayGradientColorsFor(
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.MONTH,
            java.time.LocalDate.of(year, month, 1)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, start = 16.dp, end = 16.dp)
    ) {
        Text(
            text = "$monthName Highlight Reel",
            fontSize = 20.sp,
            fontWeight = FontWeight(900),
            color = colors.ink,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
            colors = gradient,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscape) 150.dp else 180.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onClick() }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$monthName Wrapped",
                        fontSize = 26.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                        color = Color.White
                    )
                    Text(
                        text = "Your month in music.",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "▶ Watch",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeYourFavouritesShelf(
    albums: List<JellyfinAlbum>,
    playlists: List<JellyfinPlaylist>,
    onAlbumClick: (JellyfinAlbum) -> Unit,
    onPlaylistClick: (JellyfinPlaylist) -> Unit
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current

    data class FavEntry(
        val key: String,
        val title: String,
        val subtitle: String,
        val imageUrl: String?,
        val isExplicit: Boolean,
        val timestamp: Long,
        val onClick: () -> Unit,
        val onLongClick: () -> Unit
    )

    val combined = remember(albums, playlists) {
        val albumEntries = albums.map { alb ->
            FavEntry(
                key = "fav_alb_${alb.id}",
                title = alb.title,
                subtitle = alb.artist,
                imageUrl = alb.imageUrl,
                isExplicit = alb.isExplicit,
                timestamp = JellyfinManager.getFavoriteTimestamp(alb.id),
                onClick = { onAlbumClick(alb) },
                onLongClick = { AlbumMenuManager.open(alb) }
            )
        }
        val playlistEntries = playlists.map { pl ->
            FavEntry(
                key = "fav_pl_${pl.id}",
                title = pl.title,
                subtitle = "Playlist",
                imageUrl = pl.imageUrl,
                isExplicit = false,
                timestamp = JellyfinManager.getFavoriteTimestamp(pl.id),
                onClick = { onPlaylistClick(pl) },
                onLongClick = { PlaylistMenuManager.open(pl) }
            )
        }
        (albumEntries + playlistEntries).sortedByDescending { it.timestamp }
    }

    Column(modifier = Modifier.padding(top = 26.dp)) {
        Text(
            text = "Your Favourites",
            fontSize = 20.sp,
            fontWeight = FontWeight(900),
            color = colors.ink,
            modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(combined, key = { it.key }) { entry ->
                Column(
                    modifier = Modifier
                        .width(180.dp)
                        .combinedClickable(
                            onClick = entry.onClick,
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                entry.onLongClick()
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
                        if (entry.imageUrl != null) {
                            StaticOriginalImage(
                                imageUrl = entry.imageUrl,
                                contentDescription = entry.title,
                                contentScale = ContentScale.Crop,
                                maxSizePx = 400,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Text(
                            text = entry.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (entry.isExplicit) {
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
                        text = entry.subtitle,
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

@Composable
private fun HomeYearlyHighlightCard(
    year: Int,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val shortYear = remember(year) { "\u2019${(year % 100).toString().padStart(2, '0')}" }
    val gradient = remember(year) {
        com.switchlanez08.lunarmusic.wrapped.media.replayGradientColorsFor(
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR,
            java.time.LocalDate.of(year, 12, 1)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, start = 16.dp, end = 16.dp)
    ) {
        Text(
            text = "$year Highlight Reel",
            fontSize = 20.sp,
            fontWeight = FontWeight(900),
            color = colors.ink,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
            colors = gradient,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscape) 150.dp else 180.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onClick() }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wrapped $shortYear",
                        fontSize = 26.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
                        color = Color.White
                    )
                    Text(
                        text = "Your year in music.",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "▶ Watch",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeReplayShelf(
    yearStats: com.switchlanez08.lunarmusic.wrapped.model.WrappedStats?,
    allTimeStats: com.switchlanez08.lunarmusic.wrapped.model.WrappedStats?,
    showMonthly: Boolean,
    monthlyDate: java.time.LocalDate,
    showYear: Boolean,
    showAllTime: Boolean,
    replayYear: Int,
    onCardClick: (com.switchlanez08.lunarmusic.wrapped.model.WrappedTab, String, Int, Int) -> Unit
) {
    val colors = AppTheme.colors
    val now = remember { java.time.LocalDate.now() }
    val monthName = remember(monthlyDate) {
        monthlyDate.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
    }
    val shortYear = remember(replayYear) { "'${(replayYear % 100).toString().padStart(2, '0')}" }

    val yearArtistsText = remember(yearStats, replayYear) {
        val names = yearStats?.topArtists?.take(5)?.map { it.name }.orEmpty()
        if (names.isNotEmpty()) "${names.joinToString(", ")}, and more"
        else "Your top artists, songs, and albums of $replayYear"
    }
    val allTimeArtistsText = remember(allTimeStats, yearStats) {
        val names = (allTimeStats?.topArtists ?: yearStats?.topArtists)?.take(5)?.map { it.name }.orEmpty()
        if (names.isNotEmpty()) "${names.joinToString(", ")}, and more"
        else "Your all-time favorite artists, songs, and albums"
    }

    Column(modifier = Modifier.padding(top = 26.dp)) {
        Text(
            text = "Replay: Your Top Music",
            fontSize = 20.sp,
            fontWeight = FontWeight(900),
            color = colors.ink,
            modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showMonthly) {
                item(key = "replay_card_month") {
                    com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
                        colors = com.switchlanez08.lunarmusic.wrapped.media.replayGradientColorsFor(
                            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.MONTH,
                            monthlyDate
                        ),
                        modifier = Modifier
                            .width(265.dp)
                            .height(345.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onCardClick(
                                    com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.MONTH,
                                    "$monthName Replay",
                                    monthlyDate.year,
                                    monthlyDate.monthValue
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(bottom = 28.dp)
                            ) {
                                Text(
                                    text = "Your\n$monthName\nReplay",
                                    fontSize = 34.sp,
                                    lineHeight = 38.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.8).sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "is here.",
                                    fontSize = 34.sp,
                                    lineHeight = 38.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.8).sp,
                                    color = Color.White.copy(alpha = 0.42f)
                                )
                            }
                            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                                Text(
                                    text = "Replay Monthly",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Revisit the artists, songs and albums that defined your month.",
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (showYear) {
                item(key = "replay_card_year") {
                    com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
                        colors = com.switchlanez08.lunarmusic.wrapped.media.replayGradientColorsFor(
                            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR,
                            java.time.LocalDate.of(replayYear, 12, 1)
                        ),
                        modifier = Modifier
                            .width(265.dp)
                            .height(345.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onCardClick(
                                    com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR,
                                    "Replay $shortYear",
                                    replayYear,
                                    now.monthValue
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(bottom = 12.dp)
                            ) {
                                Text(
                                    text = "Replay",
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp,
                                    color = Color.White
                                )
                                Text(
                                    text = shortYear,
                                    fontSize = 112.sp,
                                    lineHeight = 112.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-4).sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            Text(
                                text = yearArtistsText,
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomStart)
                            )
                        }
                    }
                }
            }

            if (showAllTime) {
                item(key = "replay_card_all_time") {
                    com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
                        colors = com.switchlanez08.lunarmusic.wrapped.media.replayGradientColorsFor(
                            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.ALL_TIME,
                            now
                        ),
                        modifier = Modifier
                            .width(265.dp)
                            .height(345.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onCardClick(
                                    com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.ALL_TIME,
                                    "Replay All Time",
                                    now.year,
                                    now.monthValue
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(bottom = 16.dp)
                            ) {
                                Text(
                                    text = "Replay",
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp,
                                    color = Color.White
                                )
                                Text(
                                    text = "All\nTime",
                                    fontSize = 68.sp,
                                    lineHeight = 66.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-2).sp,
                                    color = Color.White,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                            Text(
                                text = allTimeArtistsText,
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomStart)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeListenBackCard(onClick: () -> Unit) {
    val colors = AppTheme.colors
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val now = remember { java.time.LocalDate.now() }
    val shortYear = remember(now) { "\u2019${(now.year % 100).toString().padStart(2, '0')}" }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 26.dp, start = 16.dp, end = 16.dp)
    ) {
        Text(
            text = "Listen Back",
            fontSize = 20.sp,
            fontWeight = FontWeight(900),
            color = colors.ink,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        com.switchlanez08.lunarmusic.wrapped.media.AnimatedReplayCover(
            colors = listOf(
                Color(0xFFFFB800),
                Color(0xFFFF7B1C),
                Color(0xFF9C1F22)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscape) 220.dp else 440.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onClick() }
        ) {
            if (isLandscape) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 20.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wrapped $shortYear",
                            fontSize = 34.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp,
                            color = Color.White
                        )
                        Text(
                            text = "Hit rewind on your artists.",
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp,
                            color = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Text(
                        text = "Reflect on your year and go back to day one with All Time.",
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier
                            .width(240.dp)
                            .padding(start = 16.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = 18.dp)
                    ) {
                        Text(
                            text = "Wrapped $shortYear",
                            fontSize = 38.sp,
                            lineHeight = 42.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp,
                            color = Color.White,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Text(
                            text = "Hit rewind\non your\nartists.",
                            fontSize = 38.sp,
                            lineHeight = 42.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.8).sp,
                            color = Color.White.copy(alpha = 0.72f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }

                    Text(
                        text = "Reflect on your year and go back to day one with All Time.",
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}
