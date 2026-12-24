package com.switchlanez08.lunarmusic.ui.screens.wrapped

import com.switchlanez08.lunarmusic.wrapped.model.*
import com.switchlanez08.lunarmusic.wrapped.media.*
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.switchlanez08.lunarmusic.JellyfinManager
import com.switchlanez08.lunarmusic.PlayingTrack
import com.switchlanez08.lunarmusic.StaticOriginalImage
import org.jellyfin.sdk.model.UUID
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Shared pieces for the artist and album stats screens.
// ---------------------------------------------------------------------------
internal val WdWhite = Color(0xFFFFFFFF)
internal val WdSoft = Color(0xB3FFFFFF)
internal val WdGlass = Color(0x1AFFFFFF)
internal val WdGlassBorder = Color(0x1FFFFFFF)
internal val WdControl = Color(0x33FFFFFF)

// ----- Data helpers -----

internal fun wdParseUuid(raw: String?): UUID? {
    val clean = raw?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
    val dashed = if (clean.length == 32 && !clean.contains("-")) {
        "${clean.substring(0, 8)}-${clean.substring(8, 12)}-${clean.substring(12, 16)}-${clean.substring(16, 20)}-${clean.substring(20)}"
    } else clean
    return runCatching { UUID.fromString(dashed) }.getOrNull()
}

private fun wdSameId(a: String?, b: String?): Boolean {
    val x = a?.replace("-", "")?.lowercase().orEmpty()
    val y = b?.replace("-", "")?.lowercase().orEmpty()
    return x.isNotBlank() && x == y
}

internal fun wdFindArtist(
    list: List<WrappedArtistItem>,
    name: String,
    id: UUID?
): Pair<Int, WrappedArtistItem>? {
    val idStr = id?.toString()
    val byId = list.indexOfFirst { wdSameId(it.itemId, idStr) }
    val idx = if (byId >= 0) byId else list.indexOfFirst { it.name.equals(name, ignoreCase = true) }
    return if (idx >= 0) idx to list[idx] else null
}

internal fun wdFindAlbum(
    list: List<WrappedAlbumItem>,
    name: String,
    artist: String,
    id: UUID?
): Pair<Int, WrappedAlbumItem>? {
    val idStr = id?.toString()
    val byId = list.indexOfFirst { wdSameId(it.itemId, idStr) }
    if (byId >= 0) return byId to list[byId]
    val artistKey = artist.substringBefore(",").substringBefore("&").trim()
    val exact = list.indexOfFirst {
        it.name.equals(name, ignoreCase = true) &&
            (artistKey.isBlank() || it.artistName.contains(artistKey, ignoreCase = true))
    }
    val idx = if (exact >= 0) exact else list.indexOfFirst { it.name.equals(name, ignoreCase = true) }
    return if (idx >= 0) idx to list[idx] else null
}

internal fun wdArtistUrl(a: WrappedArtistItem, w: Int): String? =
    if (a.hasPrimaryImage && !a.itemId.isNullOrBlank()) {
        JellyfinManager.buildItemPrimaryImageUrl(a.itemId, maxWidth = w)
    } else null

internal fun wdAlbumUrl(a: WrappedAlbumItem, w: Int): String? =
    a.itemId?.trim()?.takeIf { it.isNotBlank() && it != "null" }
        ?.let { JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = w) }

internal fun wdSongUrl(x: WrappedSongItem, w: Int): String? =
    (x.albumId ?: x.itemId)?.let { JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = w) }

internal fun wdSongToTrack(x: WrappedSongItem): PlayingTrack? {
    val tid = wdParseUuid(x.itemId) ?: return null
    val aid = wdParseUuid(x.albumId)
    val coverId = x.albumId ?: x.itemId
    return PlayingTrack(
        id = tid,
        title = x.name,
        artist = x.artistName,
        albumTitle = x.albumName ?: "",
        albumId = aid,
        imageUrl = coverId?.let { JellyfinManager.buildItemPrimaryImageUrl(it, maxWidth = 400) }
    )
}

/** Finds a playable library track for a Wrapped song, searching by name when the ID is missing. */
internal class WdTrackResolver {
    private val cache = mutableMapOf<String, PlayingTrack?>()

    suspend fun resolve(x: WrappedSongItem): PlayingTrack? {
        val key = x.name.lowercase() + "|" + x.artistName.lowercase()
        if (cache.containsKey(key)) return cache[key]
        val resolved = wdSongToTrack(x) ?: run {
            val results = runCatching<List<PlayingTrack>> {
                JellyfinManager.searchLibrary(x.name).songs
            }.getOrDefault(emptyList())
            val artistKey = x.artistName.substringBefore(",").substringBefore("&").trim()
            results.firstOrNull {
                it.title.equals(x.name, ignoreCase = true) && it.artist.contains(artistKey, ignoreCase = true)
            } ?: results.firstOrNull { it.title.equals(x.name, ignoreCase = true) }
        }
        cache[key] = resolved
        return resolved
    }
}

/** Uses what is saved on the phone when it can, and only asks the server when it cannot. */
internal suspend fun wdStatsCachedOrFresh(period: String, year: Int, month: Int): WrappedStats? =
    JellyfinManager.getWrappedStats(period, year, month, forceNetwork = false)
        ?: JellyfinManager.getWrappedStats(period, year, month, forceNetwork = true)

internal fun wdTime(minutes: Double): String =
    if (minutes >= 60.0) "${(minutes / 60.0).roundToInt()} hrs" else "${minutes.roundToInt().coerceAtLeast(1)} min"

// ----- Building blocks -----

@Composable
internal fun WdTopBar(onBack: () -> Unit, onShare: (() -> Unit)?) {
    if (com.switchlanez08.lunarmusic.AppSettingsManager.hideBackAndEditButtons) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(16.dp)
        )
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onBack() }
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = WdWhite, modifier = Modifier.size(24.dp))
        }
        if (onShare != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onShare() }
            ) {
                Icon(Icons.Filled.Share, "Share", tint = WdWhite, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
internal fun WdSectionTitle(title: String, subtitle: String? = null) {
    Column(modifier = Modifier.padding(top = 36.dp, bottom = 14.dp)) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = WdWhite)
        if (subtitle != null) {
            Text(subtitle, fontSize = 14.sp, color = WdSoft, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
internal fun WdChip(text: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(WdGlass)
            .border(1.dp, WdGlassBorder, CircleShape)
            .padding(horizontal = 14.dp)
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = WdWhite) }
}

@Composable
internal fun WdGlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(WdGlass)
            .border(1.dp, WdGlassBorder, RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) { content() }
}

@Composable
internal fun WdStatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(WdGlass)
            .border(1.dp, WdGlassBorder, RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = WdWhite, maxLines = 1)
        Text(label, fontSize = 13.sp, color = WdSoft, maxLines = 2)
    }
}

@Composable
internal fun WdPillButton(
    label: String,
    icon: ImageVector?,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fg = if (filled) Color.Black else WdWhite
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(if (filled) WdWhite else WdGlass)
            .then(if (filled) Modifier else Modifier.border(1.dp, WdGlassBorder, CircleShape))
            .clickable { onClick() }
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Text(
            label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = fg,
            modifier = Modifier.padding(start = if (icon != null) 8.dp else 0.dp)
        )
    }
}

/** One song row: rank, cover, title, plays, and a bar showing how it compares. */
@Composable
internal fun WdSongRow(
    rank: Int,
    url: String?,
    seed: Int,
    title: String,
    sub: String,
    plays: String,
    fraction: Float,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Text("$rank", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = WdSoft, modifier = Modifier.width(26.dp))
        WdCoverCard(url = url, seed = seed, shape = RoundedCornerShape(12.dp), maxSizePx = 300, modifier = Modifier.size(56.dp))
        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(
                    title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = WdWhite, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                if (highlight) {
                    Box(
                        modifier = Modifier.padding(start = 6.dp).clip(CircleShape).background(WdWhite)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) { Text("Repeat", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Black) }
                }
                Text(plays, fontSize = 13.sp, color = WdSoft, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
            }
            Text(sub, fontSize = 13.sp, color = WdSoft, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp, bottom = 6.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(WdGlass)) {
                if (fraction > 0f) {
                    Box(
                        Modifier.fillMaxWidth(fraction.coerceIn(0.04f, 1f)).height(4.dp).clip(CircleShape)
                            .background(if (highlight) WdWhite else WdWhite.copy(alpha = 0.55f))
                    )
                }
            }
        }
    }
}

/** Each column is a stack of 8 dots, filled in proportion to its value. */
@Composable
internal fun WdDotColumns(
    labels: List<String>,
    values: List<Double>,
    peakIndex: Int,
    modifier: Modifier = Modifier
) {
    val maxValue = (values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
    val dot = if (labels.size <= 6) 18.dp else 12.dp
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier.fillMaxWidth()) {
        labels.forEachIndexed { idx, label ->
            val v = values.getOrElse(idx) { 0.0 }
            val filled = if (v <= 0.0) 0 else ((v / maxValue) * 8).roundToInt().coerceIn(1, 8)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f)
            ) {
                for (row in 0 until 8) {
                    val on = row >= 8 - filled
                    Box(
                        Modifier.size(dot).clip(CircleShape).background(
                            when {
                                !on -> WdGlass
                                idx == peakIndex -> WdWhite
                                else -> WdWhite.copy(alpha = 0.5f)
                            }
                        )
                    )
                }
                Text(
                    label, fontSize = 11.sp,
                    fontWeight = if (idx == peakIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == peakIndex) WdWhite else WdSoft, maxLines = 1,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

/** Row of circles, one per month, filled where something happened. */
@Composable
internal fun WdMonthStrip(labels: List<String>, active: List<Boolean>, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Box(
                    Modifier.size(if (labels.size <= 6) 28.dp else 20.dp).clip(CircleShape)
                        .background(if (active.getOrElse(i) { false }) WdWhite else WdGlass)
                )
                Text(label, fontSize = 11.sp, color = WdSoft, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

/** Large, sharp cover with a soft shadow. Falls back to a pattern when there is no image. */
@Composable
internal fun WdCoverCard(
    url: String?,
    seed: Int,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    maxSizePx: Int = 900
) {
    Box(
        modifier = modifier
            .shadow(20.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .border(1.dp, WdGlassBorder, shape)
    ) {
        WdArt(imageUrl = url, seed = seed, maxSizePx = maxSizePx, modifier = Modifier.fillMaxSize())
    }
}

/** Soft glow made from the artwork itself (needs Android 12+, otherwise plain dark). */
@Composable
internal fun WdBackdrop(imageUrl: String?, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(Color.Black)) {
        if (imageUrl != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            StaticOriginalImage(
                imageUrl = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                maxSizePx = 300,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }
                    .blur(70.dp, BlurredEdgeTreatment.Unbounded)
            )
        } else {
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF2C2C2E), Color.Black)))
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.7f), Color.Black.copy(alpha = 0.95f))
                )
            )
        )
    }
}

/** Real picture (with .mp4 motion cover support on hero cards) when there is one, otherwise a black, white and gray pattern. */
@Composable
internal fun WdArt(
    imageUrl: String?,
    seed: Int,
    maxSizePx: Int,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color(0xFF2C2C2E))) {
        if (imageUrl != null && maxSizePx >= 900) {
            com.switchlanez08.lunarmusic.SingleAnimatedCover(
                ownerId = "wrapped_detail_$seed",
                imageUrl = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (imageUrl != null) {
            StaticOriginalImage(
                imageUrl = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                maxSizePx = maxSizePx,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val m = size.minDimension
                when (((seed % 5) + 5) % 5) {
                    0 -> {
                        drawRect(Color(0xFF1C1C1E))
                        listOf(0.44f to 0.9f, 0.34f to 0.7f, 0.24f to 0.5f, 0.14f to 0.9f).forEach { (r, a) ->
                            drawCircle(Color.White.copy(alpha = a), radius = m * r, center = center, style = Stroke(width = m * 0.03f))
                        }
                        drawCircle(Color.White, radius = m * 0.05f, center = center)
                    }
                    1 -> {
                        drawRect(Color(0xFF2C2C2E))
                        for (i in 0 until 10) {
                            drawLine(
                                Color(0xFFAEAEB2),
                                Offset(m * (-0.2f + i * 0.16f), m * 1.2f),
                                Offset(m * (0.4f + i * 0.16f), -m * 0.2f),
                                strokeWidth = m * 0.05f
                            )
                        }
                    }
                    2 -> {
                        drawRect(Color(0xFFE5E5EA))
                        drawCircle(Color.Black, radius = m * 0.46f, center = Offset(size.width * 0.5f, size.height))
                        drawCircle(Color.Black, radius = m * 0.12f, center = Offset(size.width * 0.5f, size.height * 0.3f))
                    }
                    3 -> {
                        drawRect(Color.Black)
                        for (x in 0 until 5) for (y in 0 until 5) {
                            drawCircle(
                                if ((x * y) % 7 == 3) Color.White else Color(0xFF636366),
                                radius = m * (if ((x + y) % 3 == 0) 0.06f else 0.03f),
                                center = Offset(size.width * (0.14f + x * 0.18f), size.height * (0.14f + y * 0.18f))
                            )
                        }
                    }
                    else -> {
                        drawRect(Color(0xFF1C1C1E))
                        listOf(0.30f, 0.52f, 0.74f, 0.46f, 0.84f, 0.60f, 0.38f, 0.68f).forEachIndexed { i, h ->
                            drawRoundRect(
                                Color.White.copy(alpha = 0.5f + h / 2f),
                                topLeft = Offset(size.width * (0.08f + i * 0.11f), size.height * (1f - h - 0.08f)),
                                size = Size(size.width * 0.07f, size.height * h),
                                cornerRadius = CornerRadius(m * 0.035f, m * 0.035f)
                            )
                        }
                    }
                }
            }
        }
    }
}
