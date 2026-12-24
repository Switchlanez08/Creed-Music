@file:OptIn(ExperimentalLayoutApi::class)

package com.switchlanez08.lunarmusic.ui.screens.wrapped

import com.switchlanez08.lunarmusic.wrapped.model.*
import com.switchlanez08.lunarmusic.wrapped.media.*
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import kotlin.math.roundToInt

/**
 * Stats for one album in one period.
 * month == null shows the whole year, otherwise that single month.
 */
@Composable
fun WrappedAlbumStatsScreen(
    albumName: String,
    albumArtist: String,
    albumId: UUID?,
    year: Int,
    month: Int?,
    onBackClick: () -> Unit,
    onOpenArtist: (artistName: String, artistId: UUID?) -> Unit = { _, _ -> }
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
    val whenWords = when {
        isAllTime -> "all time"
        !isMonth -> "of $year"
        year == now.year && month == now.monthValue -> "this month"
        else -> "in ${monthName ?: ""}"
    }

    var stats by remember { mutableStateOf<WrappedStats?>(null) }
    var failed by remember { mutableStateOf(false) }
    var monthly by remember { mutableStateOf<Map<YearMonth, WrappedStats>>(emptyMap()) }

    val stripMonths: List<YearMonth> = remember(year, month) {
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
        val targets = stripMonths.filter { !it.isAfter(last) && !monthly.containsKey(it) }
        if (targets.isEmpty()) return@LaunchedEffect

        val cachedMap = mutableMapOf<YearMonth, WrappedStats>()
        for (ym in targets) {
            JellyfinManager.getWrappedStats("month", ym.year, ym.monthValue, forceNetwork = false)?.let {
                cachedMap[ym] = it
            }
        }
        if (cachedMap.isNotEmpty()) {
            monthly = monthly + cachedMap
        }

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
                    "Could not load stats for $albumName. Make sure Creed Music Server Plugin is installed on your Jellyfin server.",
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

    // ----- Numbers for this album -----
    val found = wdFindAlbum(s.topAlbums, albumName, albumArtist, albumId)
    val albumItem = found?.second
    val rank = found?.first?.plus(1)
    val coverUrl = albumItem?.let { wdAlbumUrl(it, 900) }
        ?: albumId?.let { JellyfinManager.buildItemPrimaryImageUrl(it.toString(), maxWidth = 900) }
    val artistLine = formatArtistString(albumItem?.artistName ?: albumArtist)

    fun playedIn(ym: YearMonth): Boolean =
        monthly[ym]?.let { wdFindAlbum(it.topAlbums, albumName, albumArtist, albumId) } != null

    val stripLabels = stripMonths.map {
        it.month.getDisplayName(if (isMonth) TextStyle.SHORT else TextStyle.NARROW, locale)
    }
    val stripActive = stripMonths.map { playedIn(it) }
    val monthsActive = stripActive.count { it }
    val firstActive = stripMonths.firstOrNull { playedIn(it) }

    val resolvedAlbumUuid = remember(albumId, albumItem?.itemId) {
        albumId ?: wdParseUuid(albumItem?.itemId)
    }
    var pluginAlbumTracks by remember { mutableStateOf<List<WrappedSongItem>?>(null) }

    LaunchedEffect(resolvedAlbumUuid, year, month) {
        val aid = resolvedAlbumUuid ?: return@LaunchedEffect
        val period = when {
            isAllTime -> "all_time"
            month == null -> "year"
            else -> "month"
        }
        val queryYear = if (isAllTime) now.year else year
        val m = month ?: now.monthValue
        val cached = JellyfinManager.getWrappedAlbumTracks(
            albumId = aid,
            albumName = albumName,
            albumArtist = artistLine,
            period = period,
            year = queryYear,
            month = m,
            forceNetwork = false
        )
        if (cached != null) pluginAlbumTracks = cached
        val fresh = JellyfinManager.getWrappedAlbumTracks(
            albumId = aid,
            albumName = albumName,
            albumArtist = artistLine,
            period = period,
            year = queryYear,
            month = m,
            forceNetwork = true
        )
        if (fresh != null) pluginAlbumTracks = fresh
    }

    val tracks = remember(s, pluginAlbumTracks) {
        val fromEndpoint = pluginAlbumTracks
        if (!fromEndpoint.isNullOrEmpty()) {
            fromEndpoint.sortedByDescending { it.playCount }
        } else {
            s.topSongs
                .filter { it.albumName.equals(albumName, ignoreCase = true) }
                .sortedByDescending { it.playCount.toDouble() }
        }
    }
    val maxPlays = (tracks.maxOfOrNull { it.playCount.toDouble() } ?: 1.0).coerceAtLeast(1.0)

    val chips = buildList {
        if (rank != null) add("#$rank album $whenWords")
        if (isMonth && rank != null) {
            val prev = YearMonth.of(year, month!!).minusMonths(1)
            val prevRank = monthly[prev]?.let { wdFindAlbum(it.topAlbums, albumName, albumArtist, albumId)?.first?.plus(1) }
            if (prevRank != null) {
                val d = prevRank - rank
                val prevName = prev.month.getDisplayName(TextStyle.FULL, locale)
                add(
                    when {
                        d > 0 -> "\u25B2 $d ${if (d == 1) "spot" else "spots"} vs $prevName"
                        d < 0 -> "\u25BC ${-d} ${if (-d == 1) "spot" else "spots"} vs $prevName"
                        else -> "Same spot as $prevName"
                    }
                )
            }
        }
        val playedCount = tracks.count { it.playCount > 0 }
        if (tracks.isNotEmpty()) {
            add(
                if (playedCount < tracks.size) "$playedCount of ${tracks.size} tracks played"
                else "${tracks.size} ${if (tracks.size == 1) "track" else "tracks"} played"
            )
        }
    }

    // ----- Actions -----
    val playTracks: (WrappedSongItem?) -> Unit = { tapped ->
        scope.launch {
            val list = tracks.mapNotNull { resolver.resolve(it) }
            if (list.isEmpty()) {
                Toast.makeText(context, "Could not find these songs in your library", Toast.LENGTH_SHORT).show()
            } else {
                val first: PlayingTrack? = tapped?.let { resolver.resolve(it) }
                val start = list.indexOfFirst { it.id == first?.id }.coerceAtLeast(0)
                PlayerManager.playTracks(list, start)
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
                                    url = coverUrl, seed = 4, shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(cover)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "TOP ALBUM \u00B7 ${periodLabel.uppercase()}",
                                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp, color = WdSoft
                                    )
                                    Text(
                                        albumName, fontSize = 36.sp, lineHeight = 40.sp,
                                        fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.2).sp, color = WdWhite,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                    Text(
                                        artistLine, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                        color = WdWhite.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 3.dp)
                                    )
                                    if (albumItem == null) {
                                        Text(
                                            "Not in your top albums for $periodLabel yet.",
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
                                url = coverUrl, seed = 4, shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(cover)
                            )
                        }
                        item(key = "title") {
                            Column(modifier = Modifier.widthIn(max = maxColWidth).fillMaxWidth().padding(top = 24.dp)) {
                                Text(
                                    "TOP ALBUM \u00B7 ${periodLabel.uppercase()}",
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp, color = WdSoft
                                )
                                Text(
                                    albumName, fontSize = 44.sp, lineHeight = 48.sp,
                                    fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.5).sp, color = WdWhite,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Text(
                                    artistLine, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                                    color = WdWhite.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                if (albumItem == null) {
                                    Text(
                                        "Not in your top albums for $periodLabel yet.",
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
                    if (albumItem != null) {
                        item(key = "tiles") {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 24.dp)
                            ) {
                                WdStatTile(numberFmt.format(albumItem.playCount), "plays", Modifier.weight(1f))
                                WdStatTile(wdTime(albumItem.minutes), "of listening", Modifier.weight(1f))
                                if (isMonth || isAllTime) {
                                    WdStatTile(if (rank != null) "#$rank" else "\u2014", "album rank", Modifier.weight(1f))
                                } else {
                                    WdStatTile(
                                        "$monthsActive ${if (monthsActive == 1) "month" else "months"}",
                                        "in rotation", Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    if (stripActive.any { it }) {
                        item(key = "strip") {
                            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                                WdSectionTitle(
                                    title = "When you played it",
                                    subtitle = if (!isMonth && firstActive != null) {
                                        "Since it first appeared in " + firstActive.month.getDisplayName(TextStyle.FULL, locale)
                                    } else if (isMonth) "Last 6 months" else null
                                )
                                WdGlassCard(modifier = Modifier.fillMaxWidth()) {
                                    WdMonthStrip(stripLabels, stripActive)
                                }
                            }
                        }
                    }
                    item(key = "buttons") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 24.dp)
                        ) {
                            if (tracks.isNotEmpty()) {
                                WdPillButton("Play album", Icons.Filled.PlayArrow, true, { playTracks(null) })
                            }
                            WdPillButton("Open artist page", null, false, { onOpenArtist(artistLine, null) })
                        }
                    }
                    item(key = "tracks") {
                        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                            WdSectionTitle("Track by track")
                            if (tracks.isEmpty()) {
                                Text(
                                    "Track stats show up once songs from this album reach your top songs.",
                                    fontSize = 15.sp, color = WdSoft
                                )
                            }
                            tracks.forEachIndexed { i, x ->
                                WdSongRow(
                                    rank = i + 1,
                                    url = coverUrl ?: wdSongUrl(x, 300),
                                    seed = i + 1,
                                    title = x.name,
                                    sub = formatArtistString(x.artistName),
                                    plays = "${numberFmt.format(x.playCount)} ${if (x.playCount == 1) "play" else "plays"}",
                                    fraction = if (x.playCount > 0) (x.playCount.toDouble() / maxPlays).toFloat() else 0f,
                                    highlight = i == 0 && x.playCount > 0 && tracks.size > 1,
                                    onClick = { playTracks(x) }
                                )
                            }
                        }
                    }
            }
        }
    }
}
