@file:OptIn(ExperimentalLayoutApi::class)

package com.switchlanez08.lunarmusic.ui.screens.wrapped

import com.switchlanez08.lunarmusic.wrapped.model.*
import com.switchlanez08.lunarmusic.wrapped.media.*
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.JellyfinManager
import com.switchlanez08.lunarmusic.PlayerManager
import com.switchlanez08.lunarmusic.PlayingTrack
import com.switchlanez08.lunarmusic.formatArtistString
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.UUID
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Stats for one artist in one period.
 * month == null shows the whole year, otherwise that single month.
 */
@Composable
fun WrappedArtistStatsScreen(
    artistName: String,
    artistId: UUID?,
    year: Int,
    month: Int?,
    onBackClick: () -> Unit,
    onOpenArtist: (artistName: String, artistId: UUID?) -> Unit = { _, _ -> },
    onAlbumClick: (albumName: String, albumArtist: String, albumId: UUID?) -> Unit = { _, _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val now = remember { LocalDate.now() }
    val resolver = remember { WdTrackResolver() }
    val locale = Locale.getDefault()

    val isAllTime = year <= 0
    val isMonth = !isAllTime && month != null
    val monthName = month?.let { Month.of(it).getDisplayName(TextStyle.FULL, locale) }
    val periodLabel = when {
        isAllTime -> "All Time"
        month == null -> "$year"
        year == now.year -> monthName ?: ""
        else -> "$monthName $year"
    }
    val thisMonthWords = when {
        isAllTime -> "all time"
        !isMonth -> "of $year"
        year == now.year && month == now.monthValue -> "this month"
        else -> "in ${monthName ?: ""}"
    }

    var stats by remember { mutableStateOf<WrappedStats?>(null) }
    var failed by remember { mutableStateOf(false) }
    var monthly by remember { mutableStateOf<Map<YearMonth, WrappedStats>>(emptyMap()) }
    var logoUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(artistId, artistName) {
        val cachedLogo = JellyfinManager.getArtistDetails(artistId, artistName, forceNetwork = false)?.logoImageUrl
        logoUrl = cachedLogo ?: JellyfinManager.getArtistDetails(artistId, artistName, forceNetwork = true)?.logoImageUrl
    }

    // Months shown in the graph: empty for all-time, 12 for a year, the last 6 for a month
    val graphMonths: List<YearMonth> = remember(year, month) {
        when {
            isAllTime -> emptyList()
            month == null -> (1..12).map { YearMonth.of(year, it) }
            else -> (5 downTo 0).map { YearMonth.of(year, month).minusMonths(it.toLong()) }
        }
    }

    LaunchedEffect(year, month) {
        failed = false
        val period = when {
            isAllTime -> "all_time"
            month == null -> "year"
            else -> "month"
        }
        val queryYear = if (isAllTime) now.year else year
        val m = month ?: now.monthValue
        val cached = JellyfinManager.getWrappedStats(period, queryYear, m, forceNetwork = false)
        if (cached != null) stats = cached
        val fresh = JellyfinManager.getWrappedStats(period, queryYear, m, forceNetwork = true)
        if (fresh != null) stats = fresh else if (cached == null) failed = true
    }
    LaunchedEffect(year, month) {
        val last = YearMonth.from(now)
        val targets = graphMonths.filter { !it.isAfter(last) && !monthly.containsKey(it) }
        if (targets.isEmpty()) return@LaunchedEffect

        // 1. Load all cached months immediately in one batch
        val cachedMap = mutableMapOf<YearMonth, WrappedStats>()
        for (ym in targets) {
            JellyfinManager.getWrappedStats("month", ym.year, ym.monthValue, forceNetwork = false)?.let {
                cachedMap[ym] = it
            }
        }
        if (cachedMap.isNotEmpty()) {
            monthly = monthly + cachedMap
        }

        // 2. Fetch any uncached months in parallel
        val missing = targets.filter { it !in cachedMap }
        if (missing.isNotEmpty()) {
            val fetched = coroutineScope {
                missing.map { ym ->
                    async {
                        JellyfinManager.getWrappedStats("month", ym.year, ym.monthValue, forceNetwork = true)
                            ?.let { ym to it }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
            if (fetched.isNotEmpty()) {
                monthly = monthly + fetched
            }
        }
    }

    val s = stats
    if (s == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(Color.Black)
        ) {
            if (failed) {
                Text(
                    "Could not load stats for $artistName. Make sure Creed Music Server Plugin is installed on your Jellyfin server.",
                    fontSize = 15.sp, color = WdSoft, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp)
                )
            } else {
                CircularProgressIndicator(color = WdWhite)
            }
            Box(Modifier.align(Alignment.TopStart)) { WdTopBar(onBack = onBackClick, onShare = null) }
        }
        return
    }

    // ----- Numbers for this artist -----
    val found = wdFindArtist(s.topArtists, artistName, artistId)
    val artistItem = found?.second
    val rank = found?.first?.plus(1)
    val coverUrl = artistItem?.let { wdArtistUrl(it, 900) }
        ?: artistId?.let { JellyfinManager.buildItemPrimaryImageUrl(it.toString(), maxWidth = 900) }

    fun rankIn(ym: YearMonth): Int? =
        monthly[ym]?.let { wdFindArtist(it.topArtists, artistName, artistId)?.first?.plus(1) }

    fun minutesIn(ym: YearMonth): Double =
        monthly[ym]?.let { wdFindArtist(it.topArtists, artistName, artistId)?.second?.minutes } ?: 0.0

    val graphLabels = graphMonths.map {
        it.month.getDisplayName(if (isMonth) TextStyle.SHORT else TextStyle.NARROW, locale)
    }
    val graphValues = graphMonths.map { minutesIn(it) }
    val peakIndex = graphValues.indices.maxByOrNull { graphValues[it] } ?: 0
    val hasGraph = graphValues.any { it > 0.0 }

    // Chips: rank, how it moved, how often in the top 10
    val chips = buildList {
        if (rank != null) add("#$rank artist $thisMonthWords")
        val latest: YearMonth? = if (isMonth) YearMonth.of(year, month!!)
        else graphMonths.lastOrNull { !it.isAfter(YearMonth.from(now)) }
        val prev = latest?.minusMonths(1)
        val curRank = latest?.let { if (isMonth) rank else rankIn(it) }
        val prevRank = prev?.let { rankIn(it) }
        if (curRank != null && prevRank != null && prev != null) {
            val d = prevRank - curRank
            val prevName = prev.month.getDisplayName(TextStyle.FULL, locale)
            add(
                when {
                    d > 0 -> "\u25B2 $d ${if (d == 1) "spot" else "spots"} vs $prevName"
                    d < 0 -> "\u25BC ${-d} ${if (-d == 1) "spot" else "spots"} vs $prevName"
                    else -> "Same spot as $prevName"
                }
            )
        }
        if (isMonth && artistItem != null && prev != null) {
            val before = minutesIn(prev)
            if (before > 0.0) {
                val pct = (((artistItem.minutes - before) / before) * 100).roundToInt()
                if (pct != 0) add(if (pct > 0) "Up $pct%" else "Down ${abs(pct)}%")
            }
        } else if (!isMonth && !isAllTime) {
            val top10 = graphMonths.count { (rankIn(it) ?: 99) <= 10 }
            if (top10 > 0) add("Top 10 for $top10 ${if (top10 == 1) "month" else "months"}")
        }
    }

    val songs = remember(s) {
        s.topSongs.filter { it.artistName.contains(artistName, ignoreCase = true) }.take(4)
    }
    var librarySongArtMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(songs) {
        if (songs.isNotEmpty() && librarySongArtMap.isEmpty()) {
            val allSongs = runCatching { JellyfinManager.getAllSongs() }.getOrDefault(emptyList())
            val map = mutableMapOf<String, String>()
            for (t in allSongs) {
                val img = t.imageUrl ?: continue
                map[t.id.toString().replace("-", "").lowercase()] = img
                map["title:${t.title.lowercase()}"] = img
                if (t.albumTitle.isNotBlank()) {
                    map["album:${t.albumTitle.lowercase()}"] = img
                }
            }
            librarySongArtMap = map
        }
    }
    val albums = remember(s) {
        s.topAlbums.filter { it.artistName.contains(artistName, ignoreCase = true) }
    }
    var trackCountByAlbumKey by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    LaunchedEffect(albums) {
        if (albums.isNotEmpty() && trackCountByAlbumKey.isEmpty()) {
            val allSongs = runCatching { JellyfinManager.getAllSongs() }.getOrDefault(emptyList())
            val counts = mutableMapOf<String, Int>()
            for (song in allSongs) {
                song.albumId?.toString()?.replace("-", "")?.lowercase()?.let { idKey ->
                    counts[idKey] = (counts[idKey] ?: 0) + 1
                }
                if (song.albumTitle.isNotBlank()) {
                    val titleKey = "title:${song.albumTitle.lowercase()}"
                    counts[titleKey] = (counts[titleKey] ?: 0) + 1
                }
            }
            trackCountByAlbumKey = counts
        }
    }
    val groupedAlbums = remember(albums, trackCountByAlbumKey) {
        fun classifyRelease(al: WrappedAlbumItem): String {
            val rawId = al.itemId?.replace("-", "")?.lowercase()
            val trackCount = (if (!rawId.isNullOrBlank()) trackCountByAlbumKey[rawId] else null)
                ?: trackCountByAlbumKey["title:${al.name.lowercase()}"]
            val lower = al.name.lowercase()
            return when {
                lower.contains(" - ep") || lower.endsWith(" ep") -> "EPs"
                lower.contains(" - single") || lower.endsWith(" single") -> "Singles"
                trackCount == 1 -> "Singles"
                trackCount != null && trackCount in 2..6 -> "EPs"
                else -> "Albums"
            }
        }
        val order = listOf("Albums", "EPs", "Singles")
        albums.groupBy { classifyRelease(it) }
            .entries
            .sortedBy { order.indexOf(it.key).let { idx -> if (idx < 0) 99 else idx } }
    }
    val maxPlays = (songs.maxOfOrNull { it.playCount.toDouble() } ?: 1.0).coerceAtLeast(1.0)

    // ----- Actions -----
    val playSongs: (WrappedSongItem?) -> Unit = { tapped ->
        scope.launch {
            val tracks = songs.mapNotNull { resolver.resolve(it) }
            if (tracks.isEmpty()) {
                Toast.makeText(context, "Could not find these songs in your library", Toast.LENGTH_SHORT).show()
            } else {
                val first: PlayingTrack? = tapped?.let { resolver.resolve(it) }
                val start = tracks.indexOfFirst { it.id == first?.id }.coerceAtLeast(0)
                PlayerManager.playTracks(tracks, start)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        WdBackdrop(imageUrl = coverUrl, modifier = Modifier.fillMaxSize())
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLand = maxWidth > maxHeight
            val cover = if (isLand) minOf(maxHeight * 0.62f, 220.dp) else minOf(maxWidth - 40.dp, 380.dp)
            val maxColWidth = if (isLand) 760.dp else 560.dp
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 140.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "top_bar") {
                    WdTopBar(onBack = onBackClick, onShare = null)
                }
                if (isLand) {
                        item(key = "hero_landscape") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier.widthIn(max = maxColWidth).fillMaxWidth().padding(top = 4.dp)
                            ) {
                                WdCoverCard(
                                    url = coverUrl, seed = 0, shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(cover)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "YOUR ${periodLabel.uppercase()} WITH",
                                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp, color = WdSoft
                                    )
                                    if (logoUrl != null) {
                                        com.switchlanez08.lunarmusic.StaticOriginalImage(
                                            imageUrl = logoUrl,
                                            contentDescription = artistName,
                                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                            alignment = Alignment.CenterStart,
                                            maxSizePx = 700,
                                            modifier = Modifier
                                                .padding(top = 6.dp)
                                                .height(64.dp)
                                                .widthIn(max = 260.dp)
                                        )
                                    } else {
                                        Text(
                                            artistName, fontSize = 36.sp, lineHeight = 40.sp,
                                            fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp, color = WdWhite,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                    if (artistItem == null) {
                                        Text(
                                            "Not in your top artists for $periodLabel yet.",
                                            fontSize = 15.sp, color = WdSoft, modifier = Modifier.padding(top = 8.dp)
                                        )
                                    } else if (chips.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(top = 12.dp)
                                        ) { chips.forEach { WdChip(it) } }
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "cover") {
                            WdCoverCard(
                                url = coverUrl, seed = 0, shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(cover)
                            )
                        }
                        item(key = "title") {
                            Column(modifier = Modifier.widthIn(max = maxColWidth).fillMaxWidth().padding(top = 24.dp)) {
                                Text(
                                    "YOUR ${periodLabel.uppercase()} WITH",
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp, color = WdSoft
                                )
                                if (logoUrl != null) {
                                    com.switchlanez08.lunarmusic.StaticOriginalImage(
                                        imageUrl = logoUrl,
                                        contentDescription = artistName,
                                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                        alignment = Alignment.CenterStart,
                                        maxSizePx = 800,
                                        modifier = Modifier
                                            .padding(top = 8.dp)
                                            .height(74.dp)
                                            .widthIn(max = 280.dp)
                                    )
                                } else {
                                    Text(
                                        artistName, fontSize = 44.sp, lineHeight = 48.sp,
                                        fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.5).sp, color = WdWhite,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                if (artistItem == null) {
                                    Text(
                                        "Not in your top artists for $periodLabel yet.",
                                        fontSize = 16.sp, color = WdSoft, modifier = Modifier.padding(top = 10.dp)
                                    )
                                } else if (chips.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(top = 14.dp)
                                    ) { chips.forEach { WdChip(it) } }
                                }
                            }
                        }
                    }
                    if (artistItem != null) {
                        item(key = "tiles") {
                            val share = if (s.totalMinutes > 0) {
                                ((artistItem.minutes / s.totalMinutes) * 100).roundToInt().coerceIn(0, 100)
                            } else 0
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 24.dp)
                            ) {
                                WdStatTile(numberFmt.format(artistItem.playCount), "plays", Modifier.weight(1f))
                                WdStatTile(wdTime(artistItem.minutes), "of listening", Modifier.weight(1f))
                                WdStatTile(
                                    "$share%",
                                    when {
                                        isAllTime -> "of all listening"
                                        isMonth -> "of your month"
                                        else -> "of your year"
                                    },
                                    Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    if (hasGraph) {
                        item(key = "graph") {
                            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                                WdSectionTitle(
                                    title = if (isMonth) "Last 6 months" else "Month by month",
                                    subtitle = "Peak: " + graphMonths[peakIndex].month.getDisplayName(TextStyle.FULL, locale) +
                                        " \u00B7 ${numberFmt.format(graphValues[peakIndex].roundToInt())} minutes"
                                )
                                WdGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    WdDotColumns(graphLabels, graphValues, peakIndex)
                                }
                            }
                        }
                    }
                    item(key = "buttons") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 24.dp)
                        ) {
                            WdPillButton("Open artist page", null, true, { onOpenArtist(artistName, artistId) })
                        }
                    }
                    if (songs.isNotEmpty()) {
                        item(key = "songs") {
                            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                                WdSectionTitle("Top songs")
                                songs.forEachIndexed { i, x ->
                                    val resolvedSongUrl = x.itemId?.replace("-", "")?.lowercase()?.let { librarySongArtMap[it] }
                                        ?: x.albumName?.lowercase()?.let { librarySongArtMap["album:$it"] }
                                        ?: librarySongArtMap["title:${x.name.lowercase()}"]
                                        ?: wdSongUrl(x, 300)
                                    WdSongRow(
                                        rank = i + 1,
                                        url = resolvedSongUrl,
                                        seed = i + 1,
                                        title = x.name,
                                        sub = x.albumName?.takeIf { it.isNotBlank() } ?: formatArtistString(x.artistName),
                                        plays = "${numberFmt.format(x.playCount)} plays",
                                        fraction = (x.playCount.toDouble() / maxPlays).toFloat(),
                                        onClick = { playSongs(x) }
                                    )
                                }
                            }
                        }
                    }
                    if (groupedAlbums.isNotEmpty()) {
                        groupedAlbums.forEach { (releaseType, groupItems) ->
                            item(key = "albums_$releaseType") {
                                Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                                    WdSectionTitle(if (groupedAlbums.size == 1) "Releases you played" else releaseType)
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        itemsIndexed(groupItems, key = { i, al -> "${releaseType}_${i}_${al.name}" }) { i, al ->
                                            Column(
                                                modifier = Modifier
                                                    .width(156.dp)
                                                    .clickable {
                                                        onAlbumClick(al.name, al.artistName, wdParseUuid(al.itemId))
                                                    }
                                            ) {
                                                WdCoverCard(
                                                    url = wdAlbumUrl(al, 500), seed = i + 2,
                                                    shape = RoundedCornerShape(12.dp), maxSizePx = 500,
                                                    modifier = Modifier.size(156.dp)
                                                )
                                                Text(
                                                    al.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WdWhite,
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(top = 8.dp)
                                                )
                                                Text("${numberFmt.format(al.playCount)} plays", fontSize = 13.sp, color = WdSoft)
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
}
