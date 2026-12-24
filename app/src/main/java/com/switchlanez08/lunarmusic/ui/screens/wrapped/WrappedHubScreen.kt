package com.switchlanez08.lunarmusic.ui.screens.wrapped

import com.switchlanez08.lunarmusic.wrapped.model.*
import com.switchlanez08.lunarmusic.wrapped.media.*
import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.JellyfinAlbum
import com.switchlanez08.lunarmusic.JellyfinManager
import com.switchlanez08.lunarmusic.PlayerManager
import com.switchlanez08.lunarmusic.PlayingTrack
import com.switchlanez08.lunarmusic.SongMenuManager
import com.switchlanez08.lunarmusic.StaticOriginalImage
import com.switchlanez08.lunarmusic.formatArtistString
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.UUID
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class WrappedMilestoneItem(
    val valueText: String,
    val title: String,
    val subtitle: String,
    val isReached: Boolean,
    val progress: Float
)

@Composable
fun WrappedHubScreen(
    onBackClick: () -> Unit,
    onHighlightReelClick: (tab: WrappedTab, year: Int) -> Unit = { _, _ -> },
    onMonthlyHighlightClick: (year: Int, month: Int) -> Unit = { _, _ -> },
    onReplayPlaylistClick: (tab: WrappedTab, title: String, year: Int, month: Int) -> Unit = { _, _, _, _ -> },
    onArtistClick: (artistName: String, artistId: UUID?) -> Unit = { _, _ -> },
    onAlbumClick: (JellyfinAlbum) -> Unit = {},
    onArtistStatsClick: (artistName: String, artistId: UUID?, year: Int, month: Int?) -> Unit = { _, _, _, _ -> },
    onAlbumStatsClick: (albumName: String, albumArtist: String, albumId: UUID?, year: Int, month: Int?) -> Unit = { _, _, _, _, _ -> }
) {
    val colors = AppTheme.colors
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val now = remember { LocalDate.now() }
    val currentYear = now.year
    val currentMonth = now.monthValue
    var selectedYear by remember { mutableIntStateOf(currentYear) }
    var selectedMonthValue by remember { mutableIntStateOf(currentMonth) }
    val selectedMonthName = remember(selectedMonthValue) {
        Month.of(selectedMonthValue).getDisplayName(TextStyle.FULL, Locale.getDefault())
    }
    var selectedTab by remember { mutableStateOf(WrappedTab.YEAR) }
    val selectedMonth: Int? = if (selectedTab == WrappedTab.MONTH) selectedMonthValue else null

    var statsCache by remember { mutableStateOf<Map<String, WrappedStats>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Discover available years from All-Time yearlyMinutes
    LaunchedEffect(Unit) {
        val allKey = "all_time_${currentYear}_$currentMonth"
        val cachedAll = JellyfinManager.getWrappedStats("all_time", currentYear, currentMonth, forceNetwork = false)
        if (cachedAll != null) statsCache = statsCache + (allKey to cachedAll)
        val freshAll = JellyfinManager.getWrappedStats("all_time", currentYear, currentMonth, forceNetwork = true)
        if (freshAll != null) statsCache = statsCache + (allKey to freshAll)
    }

    val availableYears = remember(statsCache, currentYear) {
        val allStats = statsCache["all_time_${currentYear}_$currentMonth"]
        val fromHistory = allStats?.yearlyMinutes?.keys
            ?.mapNotNull { it.toIntOrNull() }
            ?.filter { it in 2000..currentYear }
            .orEmpty()
        (fromHistory + currentYear).distinct().sortedDescending()
    }

    // Fetch per-month stats for selectedYear ("Your Top Artists/Songs/Albums by Month")
    LaunchedEffect(selectedYear) {
        val maxM = if (selectedYear == currentYear) currentMonth else 12
        for (m in 1..maxM) {
            val mKey = "month_${selectedYear}_$m"
            if (!statsCache.containsKey(mKey)) {
                val cachedM = JellyfinManager.getWrappedStats("month", selectedYear, m, forceNetwork = false)
                if (cachedM != null) statsCache = statsCache + (mKey to cachedM)
                val freshM = JellyfinManager.getWrappedStats("month", selectedYear, m, forceNetwork = true)
                if (freshM != null) statsCache = statsCache + (mKey to freshM)
            }
        }
    }

    val activePeriod = selectedTab.apiParam
    val activeKey = "${activePeriod}_${selectedYear}_$selectedMonthValue"

    LaunchedEffect(activeKey) {
        if (statsCache.containsKey(activeKey)) {
            errorMessage = null
            return@LaunchedEffect
        }
        errorMessage = null
        val cached = JellyfinManager.getWrappedStats(
            period = activePeriod,
            year = selectedYear,
            month = selectedMonthValue,
            forceNetwork = false
        )
        if (cached != null) {
            statsCache = statsCache + (activeKey to cached)
        } else {
            isLoading = true
        }

        var fresh = JellyfinManager.getWrappedStats(
            period = activePeriod,
            year = selectedYear,
            month = selectedMonthValue,
            forceNetwork = true
        )
        // If the server returned 202 (building 2025/All-Time history), retry a few times while keeping the spinner visible
        var attempts = 0
        while (fresh == null && cached == null && attempts < 6) {
            kotlinx.coroutines.delay(3_000L)
            fresh = JellyfinManager.getWrappedStats(
                period = activePeriod,
                year = selectedYear,
                month = selectedMonthValue,
                forceNetwork = true
            )
            attempts++
        }
        if (fresh != null) {
            statsCache = statsCache + (activeKey to fresh)
            errorMessage = null
        } else if (cached == null) {
            errorMessage = "Could not load Wrapped stats for this period. Make sure Creed Music Server Plugin is installed on your server."
        }
        isLoading = false
    }

    val currentStats = statsCache[activeKey]
    val shortYear = "'${(selectedYear % 100).toString().padStart(2, '0')}"

    val shareCurrentStats: () -> Unit = {
        val s = currentStats
        val label = when (selectedTab) {
            WrappedTab.MONTH -> "$selectedMonthName $selectedYear"
            WrappedTab.YEAR -> "$selectedYear"
            WrappedTab.ALL_TIME -> "All Time"
        }
        val text = buildString {
            append("My $label Wrapped on Lunar Music\n")
            if (s != null) {
                append("${numberFmt.format(s.totalMinutes.roundToInt())} minutes listened\n")
                s.topArtists.firstOrNull()?.let { append("Top Artist: ${it.name}\n") }
                s.topSongs.firstOrNull()?.let { append("Top Song: ${it.name} – ${formatArtistString(it.artistName)}\n") }
                s.topAlbums.firstOrNull()?.let { append("Top Album: ${it.name}\n") }
            }
        }.trim()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Wrapped"))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 175.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Warm Top Glow + Clean Header ("Wrapped") + Year / Month / All Time Switcher with Pickers
            item(key = "wrapped_hub_top_header") {
                val topGlowColors = remember(selectedYear, selectedMonthValue, selectedTab, colors.background) {
                    val base = replayGradientColorsFor(
                        tab = selectedTab,
                        date = LocalDate.of(selectedYear, selectedMonthValue, 1)
                    )
                    listOf(
                        base[0].copy(alpha = 0.28f),
                        base[1].copy(alpha = 0.14f),
                        colors.background
                    )
                }

                val hideHeaderButtons = com.switchlanez08.lunarmusic.AppSettingsManager.hideBackAndEditButtons
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(colors = topGlowColors))
                        .statusBarsPadding()
                        .padding(
                            top = if (hideHeaderButtons) 20.dp else 64.dp,
                            bottom = 14.dp,
                            start = 16.dp,
                            end = 16.dp
                        )
                ) {
                    Text(
                        text = "Wrapped",
                        fontSize = 40.sp,
                        fontWeight = FontWeight(1000),
                        letterSpacing = (-1.0).sp,
                        textAlign = TextAlign.Center,
                        color = colors.ink
                    )

                    HubPeriodSelector(
                        tab = selectedTab,
                        onTabChange = { selectedTab = it },
                        selectedYear = selectedYear,
                        onYearChange = { yr ->
                            selectedYear = yr
                            if (yr == currentYear && selectedMonthValue > currentMonth) {
                                selectedMonthValue = currentMonth
                            }
                        },
                        availableYears = availableYears,
                        selectedMonth = selectedMonthValue,
                        onMonthChange = { selectedMonthValue = it },
                        currentYear = currentYear,
                        currentMonth = currentMonth,
                        monthHasData = { y, m -> statsCache["month_${y}_$m"]?.let { it.totalPlays > 0 } }
                    )
                }
            }

            if (isLoading && currentStats == null) {
                item(key = "wrapped_hub_loading") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                    ) {
                        CircularProgressIndicator(color = colors.ink)
                    }
                }
            } else if (errorMessage != null && currentStats == null) {
                item(key = "wrapped_hub_error") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 64.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            fontSize = 14.sp,
                            color = colors.softInk,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (currentStats != null && currentStats.totalPlays == 0 && currentStats.topArtists.isEmpty() && currentStats.topSongs.isEmpty()) {
                item(key = "wrapped_hub_empty_$activeKey") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 80.dp)
                    ) {
                        Text(
                            text = "No listening history recorded for this period yet.",
                            fontSize = 15.sp,
                            color = colors.softInk,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (currentStats != null) {
                // 2. Hero Card (Year / Month / All Time)
                item(key = "wrapped_hub_hero_$activeKey") {
                    val heroGradient = remember(selectedYear, selectedTab) {
                        replayGradientColorsFor(
                            tab = selectedTab,
                            date = LocalDate.of(selectedYear, selectedMonth ?: 1, 1)
                        )
                    }
                    val onOpenReel: () -> Unit = {
                        if (selectedTab == WrappedTab.MONTH) {
                            onMonthlyHighlightClick(selectedYear, selectedMonthValue)
                        } else {
                            onHighlightReelClick(selectedTab, selectedYear)
                        }
                    }
                    val secondLineText = when (selectedTab) {
                        WrappedTab.MONTH -> "your month in music."
                        WrappedTab.YEAR -> "your year in music."
                        WrappedTab.ALL_TIME -> "all your music."
                    }
                    val portraitSecondLine = when (selectedTab) {
                        WrappedTab.MONTH -> "your\nmonth in music."
                        WrappedTab.YEAR -> "your\nyear in music."
                        WrappedTab.ALL_TIME -> "all your\nmusic."
                    }

                    AnimatedReplayCover(
                        colors = heroGradient,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .then(if (isLandscape) Modifier.height(210.dp) else Modifier.aspectRatio(1f))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenReel() }
                    ) {
                        if (isLandscape) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 28.dp, vertical = 20.dp)
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                                            append("Wrapped ")
                                        }
                                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.72f), fontWeight = FontWeight.Bold)) {
                                            append(secondLineText)
                                        }
                                    },
                                    fontSize = 32.sp,
                                    lineHeight = 36.sp,
                                    letterSpacing = (-0.8).sp,
                                    modifier = Modifier.weight(1f)
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.24f))
                                        .clickable { onOpenReel() }
                                        .padding(horizontal = 20.dp, vertical = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Highlight Reel",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Highlight Reel",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
                                            append("Wrapped ")
                                        }
                                        withStyle(SpanStyle(color = Color.White.copy(alpha = 0.72f), fontWeight = FontWeight.Bold)) {
                                            append(portraitSecondLine)
                                        }
                                    },
                                    fontSize = 34.sp,
                                    lineHeight = 38.sp,
                                    letterSpacing = (-0.8).sp,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(22.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.24f))
                                        .clickable { onOpenReel() }
                                        .padding(horizontal = 18.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = "Highlight Reel",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Highlight Reel",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // All Time only: lifetime summary and a tappable year-by-year chart
                if (selectedTab == WrappedTab.ALL_TIME) {
                    item(key = "wrapped_hub_lifetime_$activeKey") {
                        HubLifetimeSummary(stats = currentStats, numberFmt = numberFmt)
                    }
                    val yearEntries = currentStats.yearlyMinutes.entries
                        .mapNotNull { e -> e.key.toIntOrNull()?.let { it to e.value } }
                        .sortedBy { it.first }
                    if (yearEntries.size >= 2) {
                        item(key = "wrapped_hub_years_$activeKey") {
                            HubYearBars(
                                entries = yearEntries,
                                onYearClick = { yr ->
                                    selectedYear = yr
                                    selectedTab = WrappedTab.YEAR
                                }
                            )
                        }
                    }
                }

                // 3. Your Top Artists >
                if (currentStats.topArtists.isNotEmpty()) {
                    item(key = "wrapped_hub_artists_$activeKey") {
                        val sectionHeader = when (selectedTab) {
                            WrappedTab.YEAR -> "Your Top Artists of $selectedYear"
                            WrappedTab.ALL_TIME -> "Your All-Time Top Artists"
                            WrappedTab.MONTH -> "Your Top Artists"
                        }
                        Column(modifier = Modifier.padding(top = 24.dp)) {
                            Text(
                                text = sectionHeader,
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 10.dp)
                            ) {
                                itemsIndexed(
                                    currentStats.topArtists.take(10),
                                    key = { idx, a -> "hub_artist_${activeKey}_${idx}_${a.name}" }
                                ) { idx, artist ->
                                    val artistUuid = wdParseUuid(artist.itemId)
                                    val imgUrl = if (artist.hasPrimaryImage && !artist.itemId.isNullOrBlank()) {
                                        JellyfinManager.buildItemPrimaryImageUrl(artist.itemId, maxWidth = 500)
                                    } else null

                                    Box(
                                        modifier = Modifier
                                            .width(215.dp)
                                            .height(275.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.surfaceCard)
                                            .clickable {
                                                val targetYear = if (selectedTab == WrappedTab.ALL_TIME) 0 else selectedYear
                                                onArtistStatsClick(artist.name, artistUuid, targetYear, selectedMonth)
                                            }
                                    ) {
                                        if (imgUrl != null) {
                                            StaticOriginalImage(
                                                imageUrl = imgUrl,
                                                contentDescription = artist.name,
                                                contentScale = ContentScale.Crop,
                                                maxSizePx = 500,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                Text(
                                                    text = artist.name.take(1).uppercase(),
                                                    fontSize = 64.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.softInk
                                                )
                                            }
                                        }

                                        // Bottom dark gradient for crisp white text
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .height(110.dp)
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(
                                                            Color.Transparent,
                                                            Color.Black.copy(alpha = 0.85f)
                                                        )
                                                    )
                                                )
                                        )

                                        // Top-left rank number
                                        Text(
                                            text = "${idx + 1}",
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(14.dp)
                                        )

                                        // Bottom centered Artist Name + Minutes
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 14.dp)
                                        ) {
                                            Text(
                                                text = artist.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = "${numberFmt.format(artist.minutes.roundToInt())} minutes",
                                                fontSize = 12.5.sp,
                                                color = Color.White.copy(alpha = 0.82f),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Your Top Songs > (4-row horizontal paged columns matching Apple Music Replay)
                if (currentStats.topSongs.isNotEmpty()) {
                    item(key = "wrapped_hub_songs_$activeKey") {
                        val sectionHeader = when (selectedTab) {
                            WrappedTab.YEAR -> "Your Top Songs of $selectedYear"
                            WrappedTab.ALL_TIME -> "Your All-Time Top Songs"
                            WrappedTab.MONTH -> "Your Top Songs"
                        }
                        val topSongsList = currentStats.topSongs.take(12)
                        val playableSongs = remember(topSongsList) {
                            topSongsList.mapNotNull { s ->
                                val clean = s.itemId?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return@mapNotNull null
                                val dashed = if (clean.length == 32 && !clean.contains("-")) {
                                    "${clean.substring(0, 8)}-${clean.substring(8, 12)}-${clean.substring(12, 16)}-${clean.substring(16, 20)}-${clean.substring(20)}"
                                } else clean
                                val tid = runCatching { UUID.fromString(dashed) }.getOrNull() ?: return@mapNotNull null
                                val aid = s.albumId?.let { rawA ->
                                    val c = rawA.trim()
                                    val d = if (c.length == 32 && !c.contains("-")) {
                                        "${c.substring(0, 8)}-${c.substring(8, 12)}-${c.substring(12, 16)}-${c.substring(16, 20)}-${c.substring(20)}"
                                    } else c
                                    runCatching { UUID.fromString(d) }.getOrNull()
                                }
                                val coverId = s.albumId ?: s.itemId
                                PlayingTrack(
                                    id = tid,
                                    title = s.name,
                                    artist = s.artistName,
                                    albumTitle = s.albumName ?: "",
                                    albumId = aid,
                                    imageUrl = coverId?.let { JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = 400) }
                                )
                            }
                        }
                        val songPages = remember(topSongsList) { topSongsList.chunked(4) }
                        val songsPagerState = rememberPagerState(pageCount = { songPages.size })

                        Column(modifier = Modifier.padding(top = 26.dp)) {
                            Text(
                                text = sectionHeader,
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )

                            HorizontalPager(
                                state = songsPagerState,
                                contentPadding = PaddingValues(start = 16.dp, end = 34.dp),
                                pageSpacing = 12.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            ) { pageIndex ->
                                val columnSongs = songPages[pageIndex]
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    columnSongs.forEachIndexed { rowIdx, song ->
                                        val globalRank = pageIndex * 4 + rowIdx + 1
                                        val coverId = song.albumId ?: song.itemId
                                        val songImgUrl = coverId?.let {
                                            JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = 200)
                                        }
                                        val playableIdx = playableSongs.indexOfFirst {
                                            it.title.equals(song.name, ignoreCase = true)
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .combinedClickable(
                                                    onClick = {
                                                        if (playableIdx >= 0) {
                                                            PlayerManager.playTracks(playableSongs, playableIdx)
                                                        } else {
                                                            scope.launch {
                                                                val all = JellyfinManager.getAllSongs()
                                                                val match = all.firstOrNull {
                                                                    it.title.equals(song.name, ignoreCase = true)
                                                                }
                                                                if (match != null) {
                                                                    PlayerManager.playTracks(listOf(match), 0)
                                                                }
                                                            }
                                                        }
                                                    },
                                                    onLongClick = {
                                                        if (playableIdx >= 0) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            SongMenuManager.open(playableSongs[playableIdx])
                                                        }
                                                    }
                                                )
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(vertical = 7.dp)
                                            ) {
                                                Text(
                                                    text = "$globalRank",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.ink,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier
                                                        .width(24.dp)
                                                        .padding(end = 6.dp)
                                                )

                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .size(50.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(colors.surfaceCard)
                                                ) {
                                                    if (songImgUrl != null) {
                                                        StaticOriginalImage(
                                                            imageUrl = songImgUrl,
                                                            contentDescription = song.name,
                                                            contentScale = ContentScale.Crop,
                                                            maxSizePx = 160,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = Icons.Filled.MusicNote,
                                                            contentDescription = null,
                                                            tint = colors.faintInk,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }

                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(start = 12.dp)
                                                ) {
                                                    Text(
                                                        text = song.name,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.ink,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${formatArtistString(song.artistName)} · ${numberFmt.format(song.playCount)} ${if (song.playCount == 1) "Play" else "Plays"}",
                                                        fontSize = 12.5.sp,
                                                        color = colors.softInk,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        if (playableIdx >= 0) {
                                                            SongMenuManager.open(playableSongs[playableIdx])
                                                        }
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.MoreVert,
                                                        contentDescription = "Song Options",
                                                        tint = colors.softInk,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            if (rowIdx < columnSongs.lastIndex) {
                                                HorizontalDivider(
                                                    color = colors.divider,
                                                    thickness = 0.7.dp,
                                                    modifier = Modifier.padding(start = 90.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Your Top Albums >
                if (currentStats.topAlbums.isNotEmpty()) {
                    item(key = "wrapped_hub_albums_$activeKey") {
                        val sectionHeader = when (selectedTab) {
                            WrappedTab.YEAR -> "Your Top Albums of $selectedYear"
                            WrappedTab.ALL_TIME -> "Your All-Time Top Albums"
                            WrappedTab.MONTH -> "Your Top Albums"
                        }
                        Column(modifier = Modifier.padding(top = 26.dp)) {
                            Text(
                                text = sectionHeader,
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(top = 10.dp)
                            ) {
                                itemsIndexed(
                                    currentStats.topAlbums.take(10),
                                    key = { idx, alb -> "hub_album_${activeKey}_${idx}_${alb.name}" }
                                ) { idx, album ->
                                    val cleanId = album.itemId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                                    val dashedId = if (cleanId != null && cleanId.length == 32 && !cleanId.contains("-")) {
                                        "${cleanId.substring(0, 8)}-${cleanId.substring(8, 12)}-${cleanId.substring(12, 16)}-${cleanId.substring(16, 20)}-${cleanId.substring(20)}"
                                    } else cleanId
                                    val albumUuid = dashedId?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                                    val imgUrl = cleanId?.let {
                                        JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = 400)
                                    }

                                    Column(
                                        modifier = Modifier
                                            .width(172.dp)
                                            .clickable {
                                                val targetYear = if (selectedTab == WrappedTab.ALL_TIME) 0 else selectedYear
                                                onAlbumStatsClick(album.name, album.artistName, albumUuid, targetYear, selectedMonth)
                                            }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.surfaceCard)
                                        ) {
                                            if (imgUrl != null) {
                                                StaticOriginalImage(
                                                    imageUrl = imgUrl,
                                                    contentDescription = album.name,
                                                    contentScale = ContentScale.Crop,
                                                    maxSizePx = 360,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.MusicNote,
                                                    contentDescription = null,
                                                    tint = colors.faintInk,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                        }

                                        Text(
                                            text = "${idx + 1}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.ink,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                        Text(
                                            text = album.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatArtistString(album.artistName),
                                            fontSize = 12.5.sp,
                                            color = colors.softInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${numberFmt.format(album.minutes.roundToInt())} minutes",
                                            fontSize = 12.sp,
                                            color = colors.softInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5B. Your Top Genres (shown on Year & All Time tabs)
                if (selectedTab != WrappedTab.MONTH && currentStats.topGenres.isNotEmpty()) {
                    item(key = "wrapped_hub_top_genres_$activeKey") {
                        val top5Genres = currentStats.topGenres.take(5)
                        val genreCardGlow = remember(selectedYear, selectedTab) {
                            replayGradientColorsFor(selectedTab, LocalDate.of(selectedYear, 1, 1))
                        }
                        val genreTitle = if (selectedTab == WrappedTab.ALL_TIME) {
                            "Your All-Time Top Genres"
                        } else {
                            "Your Top Genres of $selectedYear"
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 26.dp, start = 16.dp, end = 16.dp)
                        ) {
                            Text(
                                text = genreTitle,
                                fontSize = 20.sp,
                                fontWeight = FontWeight(900),
                                color = colors.ink,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(275.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colors.surfaceCard)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                genreCardGlow[0].copy(alpha = 0.42f),
                                                genreCardGlow[1].copy(alpha = 0.25f),
                                                Color.Transparent
                                            ),
                                            center = Offset(720f, 180f),
                                            radius = 780f
                                        )
                                    )
                                    .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                                    .padding(22.dp)
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.align(Alignment.TopStart)
                                ) {
                                    top5Genres.forEachIndexed { idx, genre ->
                                        val alpha = when (idx) {
                                            0 -> 1f
                                            1 -> 0.88f
                                            2 -> 0.72f
                                            3 -> 0.52f
                                            else -> 0.36f
                                        }
                                        Text(
                                            text = genre.name,
                                            fontSize = 28.sp,
                                            lineHeight = 32.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-0.5).sp,
                                            color = colors.ink.copy(alpha = alpha),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // All Time only: personal records
                if (selectedTab == WrappedTab.ALL_TIME) {
                    item(key = "wrapped_hub_records_$activeKey") {
                        HubRecordsGrid(stats = currentStats, numberFmt = numberFmt)
                    }
                }

                if (selectedTab == WrappedTab.YEAR) {
                    val maxMonth = if (selectedYear == currentYear) currentMonth else 12
                    val monthlyEntries = (1..maxMonth).mapNotNull { m ->
                        val st = statsCache["month_${selectedYear}_$m"]
                        if (st != null && (st.topArtists.isNotEmpty() || st.topSongs.isNotEmpty() || st.topAlbums.isNotEmpty())) {
                            m to st
                        } else null
                    }

                    // Your Top Artists by Month
                    val artistMonths = monthlyEntries.filter { it.second.topArtists.isNotEmpty() }
                    if (artistMonths.isNotEmpty()) {
                        item(key = "wrapped_hub_artists_by_month_$selectedYear") {
                            Column(modifier = Modifier.padding(top = 26.dp)) {
                                Text(
                                    text = "Your Top Artists by Month",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.padding(top = 10.dp)
                                ) {
                                    itemsIndexed(
                                        artistMonths,
                                        key = { _, (m, _) -> "by_month_artist_${selectedYear}_$m" }
                                    ) { _, (monthNum, mStats) ->
                                        val topArtist = mStats.topArtists.first()
                                        val monthUpper = Month.of(monthNum)
                                            .getDisplayName(TextStyle.FULL, Locale.getDefault())
                                            .uppercase()
                                        val artistUuid = topArtist.itemId?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                                        val imgUrl = if (topArtist.hasPrimaryImage && !topArtist.itemId.isNullOrBlank()) {
                                            JellyfinManager.buildItemPrimaryImageUrl(topArtist.itemId, maxWidth = 400)
                                        } else null

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(164.dp)
                                                .clickable { onArtistStatsClick(topArtist.name, artistUuid, selectedYear, monthNum) }
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(164.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.surfaceCard)
                                            ) {
                                                if (imgUrl != null) {
                                                    StaticOriginalImage(
                                                        imageUrl = imgUrl,
                                                        contentDescription = topArtist.name,
                                                        contentScale = ContentScale.Crop,
                                                        maxSizePx = 360,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Text(
                                                        text = topArtist.name.take(1).uppercase(),
                                                        fontSize = 48.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.softInk
                                                    )
                                                }
                                            }
                                            Text(
                                                text = monthUpper,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.6.sp,
                                                color = colors.softInk,
                                                modifier = Modifier.padding(top = 10.dp)
                                            )
                                            Text(
                                                text = topArtist.name,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Your Top Songs by Month
                    val songMonths = monthlyEntries.filter { it.second.topSongs.isNotEmpty() }
                    if (songMonths.isNotEmpty()) {
                        item(key = "wrapped_hub_songs_by_month_$selectedYear") {
                            val songMonthPages = remember(songMonths) { songMonths.chunked(4) }
                            val songMonthPager = rememberPagerState(pageCount = { songMonthPages.size })

                            Column(modifier = Modifier.padding(top = 26.dp)) {
                                Text(
                                    text = "Your Top Songs by Month",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )

                                HorizontalPager(
                                    state = songMonthPager,
                                    contentPadding = PaddingValues(start = 16.dp, end = 34.dp),
                                    pageSpacing = 12.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                ) { pageIdx ->
                                    val chunk = songMonthPages[pageIdx]
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        chunk.forEachIndexed { rIdx, (monthNum, mStats) ->
                                            val topSong = mStats.topSongs.first()
                                            val monthUpper = Month.of(monthNum)
                                                .getDisplayName(TextStyle.FULL, Locale.getDefault())
                                                .uppercase()
                                            val coverId = topSong.albumId ?: topSong.itemId
                                            val imgUrl = coverId?.let {
                                                JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = 200)
                                            }

                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        scope.launch {
                                                            val all = JellyfinManager.getAllSongs()
                                                            val match = all.firstOrNull {
                                                                it.title.equals(topSong.name, ignoreCase = true)
                                                            }
                                                            if (match != null) {
                                                                PlayerManager.playTracks(listOf(match), 0)
                                                            }
                                                        }
                                                    }
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(vertical = 8.dp)
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(54.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(colors.surfaceCard)
                                                    ) {
                                                        if (imgUrl != null) {
                                                            StaticOriginalImage(
                                                                imageUrl = imgUrl,
                                                                contentDescription = topSong.name,
                                                                contentScale = ContentScale.Crop,
                                                                maxSizePx = 160,
                                                                modifier = Modifier.fillMaxSize()
                                                            )
                                                        } else {
                                                            Icon(
                                                                imageVector = Icons.Filled.MusicNote,
                                                                contentDescription = null,
                                                                tint = colors.faintInk,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                    }

                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .padding(start = 12.dp)
                                                    ) {
                                                        Text(
                                                            text = monthUpper,
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            letterSpacing = 0.5.sp,
                                                            color = colors.softInk
                                                        )
                                                        Text(
                                                            text = topSong.name,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = colors.ink,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = formatArtistString(topSong.artistName),
                                                            fontSize = 12.5.sp,
                                                            color = colors.softInk,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                if (rIdx < chunk.lastIndex) {
                                                    HorizontalDivider(
                                                        color = colors.divider,
                                                        thickness = 0.7.dp,
                                                        modifier = Modifier.padding(start = 66.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Your Top Albums by Month
                    val albumMonths = monthlyEntries.filter { it.second.topAlbums.isNotEmpty() }
                    if (albumMonths.isNotEmpty()) {
                        item(key = "wrapped_hub_albums_by_month_$selectedYear") {
                            Column(modifier = Modifier.padding(top = 26.dp)) {
                                Text(
                                    text = "Your Top Albums by Month",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight(900),
                                    color = colors.ink,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                )

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(top = 10.dp)
                                ) {
                                    itemsIndexed(
                                        albumMonths,
                                        key = { _, (m, _) -> "by_month_album_${selectedYear}_$m" }
                                    ) { _, (monthNum, mStats) ->
                                        val topAlb = mStats.topAlbums.first()
                                        val monthUpper = Month.of(monthNum)
                                            .getDisplayName(TextStyle.FULL, Locale.getDefault())
                                            .uppercase()
                                        val cleanId = topAlb.itemId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                                        val dashedId = if (cleanId != null && cleanId.length == 32 && !cleanId.contains("-")) {
                                            "${cleanId.substring(0, 8)}-${cleanId.substring(8, 12)}-${cleanId.substring(12, 16)}-${cleanId.substring(16, 20)}-${cleanId.substring(20)}"
                                        } else cleanId
                                        val albumUuid = dashedId?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                                        val imgUrl = cleanId?.let {
                                            JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = 400)
                                        }

                                        Column(
                                            modifier = Modifier
                                                .width(172.dp)
                                                .clickable {
                                                    onAlbumStatsClick(topAlb.name, topAlb.artistName, albumUuid, selectedYear, monthNum)
                                                }
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(colors.surfaceCard)
                                            ) {
                                                if (imgUrl != null) {
                                                    StaticOriginalImage(
                                                        imageUrl = imgUrl,
                                                        contentDescription = topAlb.name,
                                                        contentScale = ContentScale.Crop,
                                                        maxSizePx = 360,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Filled.MusicNote,
                                                        contentDescription = null,
                                                        tint = colors.faintInk,
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                }
                                            }

                                            Text(
                                                text = monthUpper,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp,
                                                color = colors.softInk,
                                                modifier = Modifier.padding(top = 8.dp)
                                            )
                                            Text(
                                                text = topAlb.name,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatArtistString(topAlb.artistName),
                                                fontSize = 12.5.sp,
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

                // 6. Your Milestones >
                item(key = "wrapped_hub_milestones_$activeKey") {
                    val milestones = remember(currentStats) {
                        buildMilestones(currentStats, numberFmt)
                    }
                    val milestoneGlow = remember(selectedYear, selectedMonthValue, selectedTab) {
                        replayGradientColorsFor(
                            tab = selectedTab,
                            date = LocalDate.of(selectedYear, selectedMonthValue, 1)
                        ).first()
                    }
                    Column(modifier = Modifier.padding(top = 26.dp)) {
                        Text(
                            text = "Your Milestones",
                            fontSize = 20.sp,
                            fontWeight = FontWeight(900),
                            color = colors.ink,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(top = 10.dp)
                        ) {
                            items(milestones.size, key = { "milestone_${activeKey}_$it" }) { idx ->
                                MilestoneBadgeCard(
                                    milestone = milestones[idx],
                                    glowColor = milestoneGlow
                                )
                            }
                        }
                    }
                }

                // 7. Bottom Replay Playlist Card
                item(key = "wrapped_hub_playlist_card_$activeKey") {
                    val cardTitle = when (selectedTab) {
                        WrappedTab.YEAR -> "Wrapped Your Top Songs of $selectedYear"
                        WrappedTab.ALL_TIME -> "Wrapped Your All-Time Top Songs"
                        WrappedTab.MONTH -> "Wrapped Your Top Songs of $selectedMonthName"
                    }
                    val topArtistsCaption = remember(currentStats) {
                        val names = currentStats.topArtists.take(5).map { it.name }
                        if (names.isNotEmpty()) "${names.joinToString(", ")}, and more"
                        else "Your most played songs in one playlist"
                    }
                    val cardGradient = remember(selectedYear, selectedMonthValue, selectedTab) {
                        replayGradientColorsFor(
                            tab = selectedTab,
                            date = LocalDate.of(selectedYear, selectedMonthValue, 1)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 28.dp, start = 16.dp, end = 16.dp)
                    ) {
                        Text(
                            text = cardTitle,
                            fontSize = 20.sp,
                            fontWeight = FontWeight(900),
                            color = colors.ink,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        val periodBadgeText = when (selectedTab) {
                            WrappedTab.YEAR -> shortYear
                            WrappedTab.ALL_TIME -> "All Time"
                            WrappedTab.MONTH -> Month.of(selectedMonthValue).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        }
                        val onOpenReplayPlaylist: () -> Unit = {
                            when (selectedTab) {
                                WrappedTab.YEAR -> onReplayPlaylistClick(WrappedTab.YEAR, "Replay $shortYear", selectedYear, selectedMonthValue)
                                WrappedTab.ALL_TIME -> onReplayPlaylistClick(WrappedTab.ALL_TIME, "All-Time Replay", selectedYear, selectedMonthValue)
                                WrappedTab.MONTH -> onReplayPlaylistClick(WrappedTab.MONTH, "$selectedMonthName Replay", selectedYear, selectedMonthValue)
                            }
                        }

                        AnimatedReplayCover(
                            colors = cardGradient,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isLandscape) 220.dp else 420.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenReplayPlaylist() }
                        ) {
                            if (isLandscape) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 28.dp, vertical = 20.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "Wrapped",
                                            fontSize = 34.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.8).sp,
                                            color = Color.White
                                        )
                                        Text(
                                            text = periodBadgeText,
                                            fontSize = when (selectedTab) {
                                                WrappedTab.YEAR -> 88.sp
                                                WrappedTab.MONTH -> 64.sp
                                                WrappedTab.ALL_TIME -> 52.sp
                                            },
                                            lineHeight = when (selectedTab) {
                                                WrappedTab.YEAR -> 88.sp
                                                WrappedTab.MONTH -> 68.sp
                                                WrappedTab.ALL_TIME -> 56.sp
                                            },
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-3).sp,
                                            color = Color.White
                                        )
                                    }

                                    Text(
                                        text = topArtistsCaption,
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.92f),
                                        textAlign = TextAlign.End,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .width(260.dp)
                                            .padding(start = 16.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(22.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(bottom = 24.dp)
                                    ) {
                                        Text(
                                            text = "Wrapped",
                                            fontSize = 36.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.8).sp,
                                            color = Color.White
                                        )
                                        Text(
                                            text = periodBadgeText,
                                            fontSize = when (selectedTab) {
                                                WrappedTab.YEAR -> 144.sp
                                                WrappedTab.MONTH -> 92.sp
                                                WrappedTab.ALL_TIME -> 64.sp
                                            },
                                            lineHeight = when (selectedTab) {
                                                WrappedTab.YEAR -> 144.sp
                                                WrappedTab.MONTH -> 96.sp
                                                WrappedTab.ALL_TIME -> 68.sp
                                            },
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-5).sp,
                                            color = Color.White,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                    }

                                    Text(
                                        text = topArtistsCaption,
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.92f),
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Top Bar: [←] on left
        if (!com.switchlanez08.lunarmusic.AppSettingsManager.hideBackAndEditButtons) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun buildMilestones(
    stats: WrappedStats,
    numberFmt: NumberFormat
): List<WrappedMilestoneItem> {
    val mins = stats.totalMinutes.roundToInt()
    val minuteTargets = listOf(500, 1_000, 2_500, 5_000, 10_000, 25_000, 50_000)
    val reachedMinTarget = minuteTargets.lastOrNull { mins >= it }
    val nextMinTarget = minuteTargets.firstOrNull { mins < it } ?: 50_000

    val artists = stats.uniqueArtists
    val artistTargets = listOf(25, 50, 100, 250, 500)
    val reachedArtistTarget = artistTargets.lastOrNull { artists >= it }
    val nextArtistTarget = artistTargets.firstOrNull { artists < it } ?: 500

    val songs = stats.uniqueSongs
    val songTargets = listOf(100, 250, 500, 1_000, 2_500)
    val reachedSongTarget = songTargets.lastOrNull { songs >= it }
    val nextSongTarget = songTargets.firstOrNull { songs < it } ?: 2_500

    val list = mutableListOf<WrappedMilestoneItem>()

    if (reachedArtistTarget != null) {
        list.add(
            WrappedMilestoneItem(
                valueText = numberFmt.format(reachedArtistTarget),
                title = "Artists Played",
                subtitle = "${numberFmt.format(artists)} total artists",
                isReached = true,
                progress = 1f
            )
        )
    } else {
        list.add(
            WrappedMilestoneItem(
                valueText = numberFmt.format(nextArtistTarget),
                title = "Artists Played",
                subtitle = "${numberFmt.format(artists)} of $nextArtistTarget",
                isReached = false,
                progress = (artists.toFloat() / nextArtistTarget).coerceIn(0.04f, 1f)
            )
        )
    }

    if (reachedMinTarget != null) {
        list.add(
            WrappedMilestoneItem(
                valueText = numberFmt.format(reachedMinTarget),
                title = "Minutes Played",
                subtitle = "${numberFmt.format(mins)} total minutes",
                isReached = true,
                progress = 1f
            )
        )
    } else {
        list.add(
            WrappedMilestoneItem(
                valueText = numberFmt.format(nextMinTarget),
                title = "Minutes Played",
                subtitle = "${numberFmt.format(mins)} of ${numberFmt.format(nextMinTarget)}",
                isReached = false,
                progress = (mins.toFloat() / nextMinTarget).coerceIn(0.04f, 1f)
            )
        )
    }

    if (reachedSongTarget != null) {
        list.add(
            WrappedMilestoneItem(
                valueText = numberFmt.format(reachedSongTarget),
                title = "Songs Played",
                subtitle = "${numberFmt.format(songs)} unique songs",
                isReached = true,
                progress = 1f
            )
        )
    } else {
        list.add(
            WrappedMilestoneItem(
                valueText = numberFmt.format(nextSongTarget),
                title = "Songs Played",
                subtitle = "${numberFmt.format(songs)} of ${numberFmt.format(nextSongTarget)}",
                isReached = false,
                progress = (songs.toFloat() / nextSongTarget).coerceIn(0.04f, 1f)
            )
        )
    }

    if (stats.longestStreakDays > 0) {
        list.add(
            WrappedMilestoneItem(
                valueText = "${stats.longestStreakDays}",
                title = "Day Streak",
                subtitle = "Longest daily run",
                isReached = true,
                progress = 1f
            )
        )
    }

    return list
}

@Composable
private fun MilestoneBadgeCard(
    milestone: WrappedMilestoneItem,
    glowColor: Color
) {
    val colors = AppTheme.colors
    val ink = colors.ink

    Box(
        modifier = Modifier
            .width(196.dp)
            .height(236.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceCard)
            .then(
                if (milestone.isReached) {
                    Modifier.background(
                        Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.28f),
                                glowColor.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(260f, 180f),
                            radius = 420f
                        )
                    )
                } else {
                    Modifier
                }
            )
            .border(1.dp, colors.border, RoundedCornerShape(18.dp))
            .padding(18.dp)
    ) {
        // Subtle concentric vinyl grooves behind the number
        Canvas(
            modifier = Modifier
                .size(150.dp)
                .align(Alignment.Center)
        ) {
            val maxR = size.minDimension / 2f
            val ringAlpha = if (milestone.isReached) 0.11f else 0.06f
            listOf(1.0f, 0.82f, 0.64f).forEach { factor ->
                drawCircle(
                    color = ink.copy(alpha = ringAlpha),
                    radius = maxR * factor,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            if (!milestone.isReached) {
                drawArc(
                    color = ink.copy(alpha = 0.45f),
                    startAngle = -90f,
                    sweepAngle = 360f * milestone.progress,
                    useCenter = false,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize()
        ) {
            // Top status pill
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (milestone.isReached) ink
                        else ink.copy(alpha = 0.08f)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (milestone.isReached) "UNLOCKED" else "IN PROGRESS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = if (milestone.isReached) colors.background else colors.softInk
                )
            }

            // Center bold milestone figure
            Text(
                text = milestone.valueText,
                fontSize = when {
                    milestone.valueText.length >= 6 -> 36.sp
                    milestone.valueText.length >= 4 -> 42.sp
                    else -> 48.sp
                },
                lineHeight = 50.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.5).sp,
                color = if (milestone.isReached) ink else ink.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            // Bottom title, subtitle, and sleek progress bar
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = milestone.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = milestone.subtitle,
                    fontSize = 12.sp,
                    color = colors.softInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(milestone.progress)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(if (milestone.isReached) ink else ink.copy(alpha = 0.5f))
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Period picker: Year / Month / All Time, with year chips or a year stepper + month grid
// ---------------------------------------------------------------------------
@Composable
private fun HubPeriodSelector(
    tab: WrappedTab,
    onTabChange: (WrappedTab) -> Unit,
    selectedYear: Int,
    onYearChange: (Int) -> Unit,
    availableYears: List<Int>,
    selectedMonth: Int,
    onMonthChange: (Int) -> Unit,
    currentYear: Int,
    currentMonth: Int,
    monthHasData: (year: Int, month: Int) -> Boolean?
) {
    val colors = AppTheme.colors
    val haptic = LocalHapticFeedback.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .animateContentSize()
    ) {
        // Segmented control
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.ink.copy(alpha = 0.08f))
                .padding(3.dp)
        ) {
            listOf(
                WrappedTab.YEAR to "Year",
                WrappedTab.MONTH to "Month",
                WrappedTab.ALL_TIME to "All Time"
            ).forEach { (t, label) ->
                val selected = tab == t
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) colors.ink else Color.Transparent)
                        .clickable {
                            if (!selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTabChange(t)
                        }
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = label,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) colors.background else colors.ink
                    )
                }
            }
        }

        when (tab) {
            WrappedTab.YEAR -> {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                ) {
                    itemsIndexed(availableYears, key = { _, yr -> "year_chip_$yr" }) { _, yr ->
                        val selected = yr == selectedYear
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) colors.ink.copy(alpha = 0.16f) else colors.ink.copy(alpha = 0.05f))
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.ink else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { onYearChange(yr) }
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "$yr",
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = colors.ink
                            )
                        }
                    }
                }
            }

            WrappedTab.MONTH -> {
                val older = availableYears.filter { it < selectedYear }.maxOrNull()
                val newer = availableYears.filter { it > selectedYear }.minOrNull()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    IconButton(onClick = { older?.let(onYearChange) }, enabled = older != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous year",
                            tint = colors.ink.copy(alpha = if (older != null) 1f else 0.25f)
                        )
                    }
                    Text(
                        text = "$selectedYear",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(72.dp)
                    )
                    IconButton(onClick = { newer?.let(onYearChange) }, enabled = newer != null) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next year",
                            tint = colors.ink.copy(alpha = if (newer != null) 1f else 0.25f)
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    (1..12).chunked(4).forEach { rowMonths ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowMonths.forEach { m ->
                                val inFuture = selectedYear == currentYear && m > currentMonth
                                val selected = m == selectedMonth && !inFuture
                                val empty = !inFuture && monthHasData(selectedYear, m) == false
                                val label = Month.of(m).getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) colors.ink else colors.ink.copy(alpha = 0.07f))
                                        .clickable(enabled = !inFuture) { onMonthChange(m) }
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 14.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            selected -> colors.background
                                            inFuture -> colors.ink.copy(alpha = 0.25f)
                                            empty -> colors.ink.copy(alpha = 0.45f)
                                            else -> colors.ink
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            WrappedTab.ALL_TIME -> Unit
        }
    }
}

// ---------------------------------------------------------------------------
// All Time hub sections
// ---------------------------------------------------------------------------
private fun hubFormatHour(hour: Int): String {
    val h = ((hour % 24) + 24) % 24
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "$h12 ${if (h < 12) "AM" else "PM"}"
}

private fun hubCompactMinutes(v: Double): String =
    if (v >= 1000.0) String.format(Locale.US, "%.1fk", v / 1000.0) else "${v.roundToInt()}"

@Composable
private fun HubSectionTitle(text: String, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight(900),
        color = colors.ink,
        modifier = modifier
    )
}

@Composable
private fun HubLifetimeSummary(stats: WrappedStats, numberFmt: NumberFormat) {
    val colors = AppTheme.colors
    val days = stats.totalMinutes / 1440.0
    val big = if (days >= 2) numberFmt.format(days.roundToInt())
    else numberFmt.format((stats.totalMinutes / 60.0).roundToInt().coerceAtLeast(1))
    val bigLabel = if (days >= 2) "days of music" else "hours of music"
    val firstYear = stats.yearlyMinutes.keys.minOrNull()
    val line = "${numberFmt.format(stats.totalPlays)} plays" + (firstYear?.let { " since $it" } ?: "")

    Column(modifier = Modifier.padding(top = 24.dp, start = 16.dp, end = 16.dp)) {
        Text(
            text = "YOUR LIFETIME",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            color = colors.softInk
        )
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 4.dp)) {
            Text(
                text = big,
                fontSize = 56.sp,
                lineHeight = 58.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-2).sp,
                color = colors.ink
            )
            Text(
                text = bigLabel,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.ink,
                modifier = Modifier.padding(start = 10.dp, bottom = 9.dp)
            )
        }
        Text(text = line, fontSize = 15.sp, color = colors.softInk)

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            HubStatTile(numberFmt.format(stats.uniqueArtists), "artists", Modifier.weight(1f))
            HubStatTile(numberFmt.format(stats.uniqueSongs), "songs", Modifier.weight(1f))
            HubStatTile(numberFmt.format(stats.uniqueAlbums), "albums", Modifier.weight(1f))
        }
    }
}

@Composable
private fun HubStatTile(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceCard)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = colors.ink, maxLines = 1)
        Text(label, fontSize = 12.5.sp, color = colors.softInk)
    }
}

/** One bar per year; tap a bar to open that year's Wrapped. */
@Composable
private fun HubYearBars(entries: List<Pair<Int, Double>>, onYearClick: (Int) -> Unit) {
    val colors = AppTheme.colors
    val maxValue = (entries.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)
    val peakYear = entries.maxByOrNull { it.second }?.first
    val chartHeight = 150.dp

    Column(modifier = Modifier.padding(top = 26.dp)) {
        HubSectionTitle("Your Years", Modifier.padding(horizontal = 16.dp))
        Text(
            text = "Tap a year to open it",
            fontSize = 13.sp,
            color = colors.softInk,
            modifier = Modifier.padding(start = 16.dp, top = 2.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 14.dp)
        ) {
            itemsIndexed(entries, key = { _, e -> "year_bar_${e.first}" }) { _, (year, minutes) ->
                val isPeak = year == peakYear
                val fraction = (minutes / maxValue).toFloat().coerceIn(0.03f, 1f)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .width(62.dp)
                        .height(chartHeight + 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onYearClick(year) }
                ) {
                    Text(
                        text = hubCompactMinutes(minutes),
                        fontSize = 12.sp,
                        fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal,
                        color = if (isPeak) colors.ink else colors.softInk
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .fillMaxWidth()
                            .height(chartHeight * fraction)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPeak) colors.ink else colors.ink.copy(alpha = 0.22f))
                    )
                    Text(
                        text = "$year",
                        fontSize = 13.sp,
                        fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium,
                        color = colors.ink,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HubRecordsGrid(stats: WrappedStats, numberFmt: NumberFormat) {
    val colors = AppTheme.colors
    val biggest = stats.yearlyMinutes.entries.maxByOrNull { it.value }
    val avgPlay = if (stats.totalPlays > 0) stats.totalMinutes / stats.totalPlays else 0.0

    data class Record(val title: String, val value: String, val sub: String)
    val records = buildList {
        if (biggest != null && stats.yearlyMinutes.size >= 2) {
            add(Record("Biggest year", biggest.key, "${numberFmt.format(biggest.value.roundToInt())} minutes"))
        }
        if (stats.longestStreakDays > 0) {
            add(
                Record(
                    "Longest streak",
                    "${stats.longestStreakDays}",
                    if (stats.longestStreakDays == 1) "day in a row" else "days in a row"
                )
            )
        }
        add(Record("Peak hour", hubFormatHour(stats.peakHour), "when you play most"))
        if (stats.peakDayOfWeek.isNotBlank()) {
            add(Record("Favourite day", stats.peakDayOfWeek, "of the week"))
        }
        if (avgPlay > 0.0) {
            add(Record("Average play", String.format(Locale.US, "%.1f min", avgPlay), "per song played"))
        }
    }

    Column(modifier = Modifier.padding(top = 26.dp, start = 16.dp, end = 16.dp)) {
        HubSectionTitle("Your Records")
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 12.dp)
        ) {
            records.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { r ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surfaceCard)
                                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Text(r.title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.softInk)
                            Text(
                                text = r.value,
                                fontSize = 26.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Text(r.sub, fontSize = 12.5.sp, color = colors.softInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
