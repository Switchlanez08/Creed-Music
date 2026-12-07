package com.creed.music

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import androidx.compose.runtime.CompositionLocalProvider
import com.creed.music.ui.theme.LocalAppColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import com.creed.music.ui.theme.AppTheme
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.zIndex
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.StayCurrentLandscape
import androidx.compose.material.icons.filled.StayCurrentPortrait
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.ui.PlayerView
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.withFrameNanos
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import java.util.UUID
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.math.abs
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

/* ════════════════════════════════════════════════════════════════════════════
 *  Creed Music Now Playing screen
 *
 *  Tweak the constants here if something looks a few dp off on your device.
 * ════════════════════════════════════════════════════════════════════════════ */

private val HPad = 30.dp                       // screen side padding
private val MiniArtSize = 56.dp                // artwork in the compact header (lyrics / queue)
private val PillHeight = 35.dp                 // shuffle / repeat / autoplay pills
private val HistoryHeaderHeight = 60.dp
private val SectionHeaderHeight = 50.dp
private val ScreenBackground: Color
    @Composable get() = AppTheme.colors.background
private val Ink: Color
    @Composable get() = AppTheme.colors.ink
private val SoftInk: Color
    @Composable get() = AppTheme.colors.softInk
private val FaintInk: Color
    @Composable get() = AppTheme.colors.faintInk
private val PillBg: Color
    @Composable get() = AppTheme.colors.pillFill

/** Default background colours (base, light blob, dark blob, mid blob). Pass colours taken from the artwork. */

val DefaultNowPlayingBackground = listOf(
    Color(0xFF85878E),
    Color(0xFFB7B8BB),
    Color(0xFF30323A),
    Color(0xFF5C5E66)
)

/* ───────────────────────────── Public data models ───────────────────────────── */

/** Lightweight row model used by History / Autoplay lists. */
data class NowPlayingListItem(
    val id: String,
    val title: String,
    val artist: String,
    val imageUrl: String? = null,
    val isExplicit: Boolean = false
)

/** Optional per-word timing (for the karaoke style highlight). `text` should include its trailing space. */
private val LyricInk: Color
    @Composable get() = AppTheme.colors.ink

/** `text` keeps its trailing space. `endMs` = -1 means "unknown, use the next word's start". */
data class LyricWord(val startMs: Long, val text: String, val endMs: Long = -1L)

enum class LyricAlign { Start, Center, End }

data class LyricLine(
    val startMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    /** Long.MAX_VALUE = unknown (LRC); the UI then uses the next line's start. */
    val endMs: Long = Long.MAX_VALUE,
    val align: LyricAlign = LyricAlign.Start,
    /** Small "background vocal" style line, e.g. "(Shine, shine)". */
    val isBackground: Boolean = false
)

private val lrcLineTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
private val lrcWordTag = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
private val lrcOffsetTag = Regex("""^\[offset:([+-]?\d+)]$""", RegexOption.IGNORE_CASE)

private fun matchToMillis(m: MatchResult): Long {
    val minutes = m.groupValues[1].toLong()
    val seconds = m.groupValues[2].toLong()
    val frac = m.groupValues[3]
    val millis = when (frac.length) {
        0 -> 0L
        1 -> frac.toLong() * 100
        2 -> frac.toLong() * 10
        else -> frac.take(3).toLong()
    }
    return minutes * 60_000L + seconds * 1_000L + millis
}

/** Parses Enhanced LRC `<mm:ss.xx>` inline word tags into clean text + [LyricWord]s. */
fun parseEnhancedLrcWords(rawText: String, baseStartMs: Long, offsetMs: Long = 0L): Pair<String, List<LyricWord>> {
    val wordMatches = lrcWordTag.findAll(rawText).toList()
    if (wordMatches.isEmpty()) {
        return rawText.trim() to emptyList()
    }

    val rawWords = mutableListOf<LyricWord>()
    val firstStart = wordMatches.first().range.first
    if (firstStart > 0) {
        val leading = rawText.substring(0, firstStart)
        if (leading.isNotBlank()) {
            rawWords += LyricWord(startMs = baseStartMs, text = leading, endMs = -1L)
        }
    }

    for (i in wordMatches.indices) {
        val m = wordMatches[i]
        val wStart = (matchToMillis(m) + offsetMs).coerceAtLeast(0L)
        val textStart = m.range.last + 1
        val textEnd = if (i < wordMatches.lastIndex) wordMatches[i + 1].range.first else rawText.length
        val segment = rawText.substring(textStart, textEnd)
        if (segment.isNotEmpty()) {
            rawWords += LyricWord(startMs = wStart, text = segment, endMs = -1L)
        }
    }

    if (rawWords.isEmpty()) return "" to emptyList()

    val normalized = rawWords.map { it.copy(text = it.text.replace(Regex("\\s+"), " ")) }.toMutableList()
    normalized[0] = normalized[0].copy(text = normalized[0].text.trimStart())
    normalized[normalized.lastIndex] = normalized[normalized.lastIndex].copy(text = normalized[normalized.lastIndex].text.trimEnd())
    val filtered = normalized.filter { it.text.isNotEmpty() }.toMutableList()
    if (filtered.isEmpty()) return "" to emptyList()

    for (i in 0 until filtered.lastIndex) {
        val nextStart = filtered[i + 1].startMs
        if (nextStart > filtered[i].startMs) {
            filtered[i] = filtered[i].copy(endMs = nextStart)
        }
    }

    val cleanText = filtered.joinToString("") { it.text }.trim()
    return cleanText to filtered
}

/** Parses standard `.lrc` and Enhanced `.lrc` (`<mm:ss.xx>`) text into [LyricLine]s. */
fun parseLrc(raw: String): List<LyricLine> {
    var offsetMs = 0L
    raw.lineSequence().forEach { line ->
        val m = lrcOffsetTag.find(line.trim())
        if (m != null) {
            offsetMs = m.groupValues[1].toLongOrNull() ?: 0L
        }
    }

    val out = mutableListOf<LyricLine>()
    raw.lineSequence().forEach { line ->
        val trimmed = line.trim()
        val tags = lrcLineTag.findAll(trimmed).toList()
        if (tags.isEmpty()) return@forEach
        val rawBody = trimmed.substring(tags.last().range.last + 1).trim()
        if (rawBody.isEmpty()) return@forEach

        tags.forEach { m ->
            val startMs = (matchToMillis(m) + offsetMs).coerceAtLeast(0L)
            val deltaMs = if (tags.size > 1) startMs - matchToMillis(tags.first()) else 0L
            val (cleanText, words) = parseEnhancedLrcWords(rawBody, startMs, offsetMs + deltaMs)
            if (cleanText.isNotEmpty()) {
                out += LyricLine(
                    startMs = startMs,
                    text = cleanText,
                    words = words
                )
            }
        }
    }
    return out.sortedBy { it.startMs }
}

private class SpanCtx(val isBg: Boolean, val ignore: Boolean, val beginMs: Long, val endMs: Long) {
    val text = StringBuilder()
    var children = 0
}

/** Which side each singer sits on. 1st agent = centre, 2nd = right, anyone else = left. Tweak to taste. */
private fun alignForAgentIndex(i: Int) = when (i) {
    0 -> LyricAlign.Center
    1 -> LyricAlign.End
    else -> LyricAlign.Start
}

/** Reads an attribute by LOCAL name, whatever prefix the file uses (ttm:agent, ttm:role, xml:id ...). */
private fun XmlPullParser.attr(local: String): String? {
    for (i in 0 until attributeCount) if (getAttributeName(i) == local) return getAttributeValue(i)
    return null
}

fun parseTtml(raw: String): List<LyricLine> {
    // (paragraph begin, lines of that paragraph) - kept grouped so a bg line stays next to its main line
    val groups = mutableListOf<Pair<Long, List<LyricLine>>>()
    try {
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser().apply { setInput(raw.reader()) }

        val agentAlignMap = mutableMapOf<String, LyricAlign>()
        val personAgents = mutableListOf<String>()

        var inP = false
        var pBegin = -1L
        var pEnd = -1L
        var pAgent: String? = null
        val plain = StringBuilder()
        val mainWords = mutableListOf<LyricWord>()
        val bgWords = mutableListOf<LyricWord>()
        val stack = mutableListOf<SpanCtx>()
        var bgDepth = 0
        var lastList: MutableList<LyricWord>? = null

        fun addTrailingSpace(list: MutableList<LyricWord>?) {
            if (list.isNullOrEmpty()) return
            val last = list.last()
            if (!last.text.last().isWhitespace()) list[list.lastIndex] = last.copy(text = last.text + " ")
        }

        fun cleanWords(words: List<LyricWord>): List<LyricWord> {
            if (words.isEmpty()) return words
            val m = words.map { it.copy(text = it.text.replace(Regex("\\s+"), " ")) }.toMutableList()
            m[0] = m[0].copy(text = m[0].text.trimStart())
            m[m.lastIndex] = m[m.lastIndex].copy(text = m[m.lastIndex].text.trimEnd())
            return m.filter { it.text.isNotEmpty() }
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.lowercase()) {
                    "agent" -> {
                        val id = parser.attr("id")
                        val type = parser.attr("type")?.lowercase()
                        if (!id.isNullOrBlank()) {
                            if (type == "group" || id.equals("v1000", ignoreCase = true) || id.contains("all", ignoreCase = true)) {
                                agentAlignMap[id] = LyricAlign.Center
                            } else {
                                if (id !in personAgents) personAgents += id
                                agentAlignMap[id] = if (personAgents.indexOf(id) % 2 == 0) LyricAlign.Start else LyricAlign.End
                            }
                        }
                    }
                    "p" -> {
                        inP = true
                        pBegin = parser.attr("begin")?.let(::parseTtmlTimestamp) ?: -1L
                        pEnd = parser.attr("end")?.let(::parseTtmlTimestamp) ?: -1L
                        pAgent = parser.attr("agent")
                        plain.clear(); mainWords.clear(); bgWords.clear(); stack.clear()
                        bgDepth = 0; lastList = null
                    }
                    "span" -> if (inP) {
                        stack.lastOrNull()?.let { it.children++ }
                        val role = parser.attr("role")?.lowercase()
                        val isBg = role == "x-bg"
                        if (isBg) bgDepth++
                        stack += SpanCtx(
                            isBg = isBg,
                            ignore = role == "x-translation" || role == "x-roman",
                            beginMs = parser.attr("begin")?.let(::parseTtmlTimestamp) ?: -1L,
                            endMs = parser.attr("end")?.let(::parseTtmlTimestamp) ?: -1L
                        )
                    }
                    "br" -> if (inP && stack.isEmpty()) plain.append(' ')
                }

                XmlPullParser.TEXT -> if (inP) {
                    val t = parser.text ?: ""
                    if (t.isBlank()) {
                        // whitespace between <span>s is the space between words
                        addTrailingSpace(lastList)
                    } else {
                        val top = stack.lastOrNull()
                        if (top != null) top.text.append(t) else plain.append(t)
                    }
                }

                XmlPullParser.END_TAG -> when (parser.name.lowercase()) {
                    "span" -> if (inP && stack.isNotEmpty()) {
                        val ctx = stack.removeAt(stack.lastIndex)
                        if (ctx.isBg) bgDepth--
                        val isLeaf = ctx.children == 0
                        val txt = ctx.text.toString()
                        if (isLeaf && !ctx.ignore && txt.isNotBlank()) {
                            val begin = ctx.beginMs.takeIf { it >= 0 }
                                ?: stack.lastOrNull()?.beginMs?.takeIf { it >= 0 }
                                ?: pBegin.coerceAtLeast(0L)
                            val target = if (ctx.isBg || bgDepth > 0) bgWords else mainWords
                            target.add(LyricWord(startMs = begin, text = txt, endMs = ctx.endMs))
                            lastList = target
                        }
                    }
                    "p" -> if (inP) {
                        inP = false
                        val align = when {
                            pAgent.isNullOrBlank() -> LyricAlign.Start
                            agentAlignMap.containsKey(pAgent) -> agentAlignMap.getValue(pAgent!!)
                            pAgent.equals("v1000", ignoreCase = true) -> LyricAlign.Center
                            else -> {
                                if (pAgent !in personAgents) personAgents += pAgent!!
                                if (personAgents.indexOf(pAgent) % 2 == 0) LyricAlign.Start else LyricAlign.End
                            }
                        }
                        val out = mutableListOf<LyricLine>()

                        val bg = cleanWords(bgWords)
                        if (bg.isNotEmpty()) {
                            val bgStart = bg.first().startMs
                            val bgEnd = bg.last().endMs.takeIf { it >= 0 } ?: (bg.last().startMs + 1500)
                            out += LyricLine(
                                startMs = bgStart,
                                text = bg.joinToString("") { it.text },
                                words = bg,
                                endMs = bgEnd,
                                align = align,
                                isBackground = true
                            )
                        }

                        val main = cleanWords(mainWords)
                        val mainStart = if (pBegin >= 0) pBegin else main.firstOrNull()?.startMs ?: 0L
                        if (main.isNotEmpty()) {
                            out += LyricLine(
                                startMs = mainStart,
                                text = main.joinToString("") { it.text },
                                words = main,
                                endMs = pEnd.takeIf { it >= 0 }
                                    ?: main.last().endMs.takeIf { it >= 0 }
                                    ?: Long.MAX_VALUE,
                                align = align
                            )
                        } else {
                            val line = plain.toString().replace(Regex("\\s+"), " ").trim()
                            if (line.isNotEmpty()) {
                                out += LyricLine(
                                    startMs = mainStart,
                                    text = line,
                                    endMs = pEnd.takeIf { it >= 0 } ?: Long.MAX_VALUE,
                                    align = align
                                )
                            }
                        }
                        if (out.isNotEmpty()) groups += (mainStart to out)
                    }
                }
            }
            event = parser.next()
        }
    } catch (e: Throwable) {
        android.util.Log.e("TtmlParser", "Failed to parse TTML lyrics", e)
    }
    return groups.sortedBy { it.first }.flatMap { it.second }
}

private fun parseTtmlTimestamp(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    val value = raw.trim()
    if (value.endsWith("ms", ignoreCase = true)) {
        return (value.dropLast(2).toDoubleOrNull() ?: 0.0).toLong()
    }
    if (value.endsWith("s", ignoreCase = true)) {
        return ((value.dropLast(1).toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
    }
    val parts = value.split(":")
    return when (parts.size) {
        3 -> {
            val h = parts[0].toLongOrNull() ?: 0L
            val m = parts[1].toLongOrNull() ?: 0L
            val s = parts[2].toDoubleOrNull() ?: 0.0
            (h * 3_600_000L) + (m * 60_000L) + (s * 1000.0).toLong()
        }
        2 -> {
            val m = parts[0].toLongOrNull() ?: 0L
            val s = parts[1].toDoubleOrNull() ?: 0.0
            (m * 60_000L) + (s * 1000.0).toLong()
        }
        else -> ((value.toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
    }
}

/** Play history shown in the queue view. Lives outside the composable so it survives closing the screen. */
object NowPlayingHistory {
    private const val PREFS_NAME = "now_playing_history_prefs"
    private const val KEY_ITEMS = "history_items_json"
    private var appContext: Context? = null
    private var loaded = false

    val items = mutableStateListOf<NowPlayingListItem>()

    fun init(context: Context) {
        appContext = context.applicationContext
        if (loaded) return
        loaded = true
        val raw = appContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(KEY_ITEMS, null) ?: return

        runCatching {
            val arr = org.json.JSONArray(raw)
            items.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                items.add(
                    NowPlayingListItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        artist = obj.getString("artist"),
                        imageUrl = obj.optString("imageUrl").takeIf { it.isNotEmpty() },
                        isExplicit = obj.optBoolean("isExplicit", false)
                    )
                )
            }
        }
    }

    private fun save() {
        val ctx = appContext ?: return
        val arr = org.json.JSONArray()
        items.forEach { item ->
            arr.put(
                org.json.JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("artist", item.artist)
                    put("imageUrl", item.imageUrl ?: "")
                    put("isExplicit", item.isExplicit)
                }
            )
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    fun record(item: NowPlayingListItem) {
        if (items.lastOrNull()?.id == item.id) return
        items.add(item)
        while (items.size > 50) items.removeAt(0)
        save()
    }

    fun clear() {
        items.clear()
        save()
    }
}

private enum class NpMode { Artwork, Lyrics, Queue }
private enum class QueueSection { History, Continue, Autoplay }
private enum class Glyph { Play, Pause, Rewind, Forward }
private data class QueueEntry(val item: NowPlayingListItem, val originalIndex: Int)
private data class PinnedState(val section: QueueSection, val translationY: Float, val cutY: Float)

/* ───────────────────────────────── Main screen ───────────────────────────────── */

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    songTitle: String = "Not Playing",
    artistName: String = "Select a track",
    coverColor: Color = Color(0xFFE5E5EA),
    isExplicit: Boolean = false,
    isLossless: Boolean = false,
    onDismiss: () -> Unit = {},
    onOpenAudioQualitySettings: () -> Unit = {},
    onGoToArtist: (artistName: String, artistId: UUID?) -> Unit = { _, _ -> },
    onGoToAlbum: (albumTitle: String, artistName: String, albumId: UUID?, imageUrl: String?) -> Unit = { _, _, _, _ -> },
    /** Time-synced lyrics. Use [parseLrc] if you have `.lrc` text. */
    lyrics: List<LyricLine> = emptyList(),
    /** "Similar music will keep playing" suggestions shown when Autoplay is on. */
    autoplayItems: List<NowPlayingListItem> = emptyList(),
    /** No longer used (the background is plain white); kept so existing callers still compile. */
    backgroundColors: List<Color> = DefaultNowPlayingBackground,
    onShuffleChanged: (Boolean) -> Unit = {},
    onRepeatChanged: (Boolean) -> Unit = {},
    onAutoplayChanged: (Boolean) -> Unit = {},
    onAutoplayItemClick: (NowPlayingListItem) -> Unit = {},
    onHistoryItemClick: (NowPlayingListItem) -> Unit = {},
    /** If set, replaces the built-in "Cast to" dialog (e.g. open a real MediaRouteChooserDialog). */
    onCastClick: (() -> Unit)? = null
) {
    val track = PlayerManager.currentTrack
    val isPlaying = PlayerManager.isPlaying
    val totalDurMs = PlayerManager.durationMs
    val queueList = PlayerManager.queue
    var loadedLyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }

    LaunchedEffect(track?.id) {
        val currentId = track?.id
        loadedLyrics = if (currentId != null) {
            JellyfinManager.getTrackLyrics(currentId)
        } else {
            emptyList()
        }
    }

    val activeLyrics = lyrics.ifEmpty { loadedLyrics }

    val displayTitle = track?.title ?: songTitle
    val displayArtist = formatArtistString(track?.artist ?: artistName)
    val displayAlbum = track?.albumTitle ?: "Queue"
    val displayImageUrl = track?.imageUrl
    val displayIsVideo = track?.isVideo == true
    val context = androidx.compose.ui.platform.LocalContext.current
    val isDownloaded =
        remember(track?.id) { track?.id?.let { DownloadManager.isDownloaded(it) } == true }
    val activeStreamBitrate = AppSettingsManager.resolveActiveStreamBitrate(context)
    val isTranscodingActive = !displayIsVideo && !isDownloaded && activeStreamBitrate != null

    val isDolbyAtmos = !isTranscodingActive && (
            track?.losslessLabel?.contains("Atmos", ignoreCase = true) == true ||
                    track?.audioDetails?.contains("Atmos", ignoreCase = true) == true ||
                    track?.audioDetails?.contains("Dolby", ignoreCase = true) == true
            )

    val displayLossless =
        if (isTranscodingActive || isDolbyAtmos) false else (track?.isLossless ?: isLossless)
    val displayExplicit = track?.isExplicit ?: isExplicit

    val qualityBadgeKey: String? = when {
        isTranscodingActive -> null
        isDolbyAtmos -> "spatial_audio"
        track?.losslessLabel?.startsWith("Hi-Res") == true -> "hires_lossless"
        displayLossless -> "lossless"
        else -> null
    }

    val displayQualityLabel = when {
        isTranscodingActive -> {
            if (activeStreamBitrate!! <= AudioQualityTier.HIGH_EFFICIENCY.maxBitrate!!) {
                "High Efficiency"
            } else {
                "High Quality"
            }
        }

        isDolbyAtmos -> CustomIconPackManager.getLabel("spatial_audio", "Spatial Audio")
        qualityBadgeKey != null -> CustomIconPackManager.getLabel(
            qualityBadgeKey,
            track?.losslessLabel ?: "Lossless"
        )
        else -> track?.losslessLabel
    }

    val displayQualityDetails = when {
        isTranscodingActive -> {
            if (activeStreamBitrate!! <= AudioQualityTier.HIGH_EFFICIENCY.maxBitrate!!) {
                "AAC 128 kbps"
            } else {
                "AAC 256 kbps"
            }
        }

        isDolbyAtmos -> track?.audioDetails ?: "${displayQualityLabel ?: "Spatial Audio"} · Multichannel"
        else -> track?.audioDetails
            ?: if (displayLossless) "16-bit/44.1 kHz Lossless" else "High Efficiency Audio"
    }


    // Music videos use the same white background as audio tracks
    val screenBg = ScreenBackground
    var isVideoFullscreen by rememberSaveable { mutableStateOf(false) }

    // System back leaves fullscreen instead of closing the whole player
    BackHandler(enabled = isVideoFullscreen) { isVideoFullscreen = false }

    var mode by remember { mutableStateOf(NpMode.Artwork) }

    LaunchedEffect(displayIsVideo) {
        if (!displayIsVideo) {
            isVideoFullscreen = false
        } else if (mode == NpMode.Lyrics) {
            mode = NpMode.Artwork
        }
    }


    var isFavourite by remember(track?.id) {
        mutableStateOf(track?.id?.let { JellyfinManager.isTrackFavorite(it) } == true)
    }
    val favScope = androidx.compose.runtime.rememberCoroutineScope()

    LaunchedEffect(track?.id) {
        val currentId = track?.id ?: return@LaunchedEffect
        isFavourite = JellyfinManager.syncTrackFavoriteStatus(currentId)
    }

    val toggleFavorite: () -> Unit = {
        val currentId = track?.id
        if (currentId != null) {
            val optimistic = !isFavourite
            isFavourite = optimistic
            favScope.launch {
                val actual = JellyfinManager.toggleTrackFavorite(currentId)
                isFavourite = actual
            }
        }
    }

    val shuffleOn = PlayerManager.isShuffleEnabled
    val repeatMode = PlayerManager.repeatMode
    val autoplayOn = PlayerManager.isAutoplayEnabled
    val fetchedAutoplayTracks = PlayerManager.autoplayQueue

    val effectiveAutoplayItems = if (autoplayItems.isNotEmpty()) {
        autoplayItems
    } else {
        fetchedAutoplayTracks.map {
            NowPlayingListItem(
                id = it.id.toString(),
                title = it.title,
                artist = it.artist,
                imageUrl = it.imageUrl,
                isExplicit = it.isExplicit
            )
        }
    }

    var showCastDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var showGoToSheet by remember { mutableStateOf(false) }
    var resolvedArtists by remember { mutableStateOf<List<Triple<String, UUID?, String?>>>(emptyList()) }
    var resolvedAlbumId by remember { mutableStateOf<UUID?>(null) }

    LaunchedEffect(showGoToSheet, track?.id) {
        if (showGoToSheet && track != null) {
            val artistNames = displayArtist
                .split(",", "&", "feat.", "ft.")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val allArtists = JellyfinManager.getArtists()

            resolvedArtists = artistNames.map { name ->
                val match = allArtists.firstOrNull { it.name.equals(name, ignoreCase = true) }
                Triple(name, match?.id, match?.imageUrl)
            }

            val albumMatch = JellyfinManager.getAlbums().firstOrNull {
                it.title.equals(displayAlbum, ignoreCase = true)
            }
            resolvedAlbumId = albumMatch?.id
        }
    }

    // Swipe-down to collapse
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isDismissing = false
        dragOffsetY = 0f
    }
    val animatedOffsetY by animateFloatAsState(
        targetValue = if (isDismissing) dragOffsetY else dragOffsetY,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
        label = "dismiss_drag"
    )
    val dismissThresholdPx = with(LocalDensity.current) { 90.dp.toPx() }


    // Tick at 60fps in Lyrics view for silky word-by-word sweep, 500ms otherwise
    // Tick at 60fps in Lyrics view for silky word-by-word sweep, 500ms otherwise
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            PlayerManager.syncProgress()
            delay(250.milliseconds)
        }
    }

    // Controls slide away while scrolling the lists, come back when scrolling up / reaching the top
    LaunchedEffect(mode) { controlsVisible = true }
    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (mode != NpMode.Artwork) {
                    if (available.y < -6f) controlsVisible = false
                    else if (available.y > 6f) controlsVisible = true
                }
                return Offset.Zero
            }
        }
    }

    // Dark status-bar icons over the white background
    val adaptiveNp = rememberNowPlayingAdaptiveGradient(displayImageUrl)
    val isDarkTheme = AppTheme.colors.isOledDark || adaptiveNp.isActive
    val effectiveColors = if (adaptiveNp.isActive) {
        AppTheme.colors.copy(
            isOledDark = true,
            background = adaptiveNp.bottomColor,
            surface = adaptiveNp.middleColor,
            surfaceCard = Color.White.copy(alpha = 0.14f),
            surfaceGrouped = adaptiveNp.bottomColor.copy(alpha = 0.96f),
            pillFill = adaptiveNp.pillFill,
            ink = adaptiveNp.ink,
            softInk = adaptiveNp.softInk,
            faintInk = adaptiveNp.faintInk,
            accent = Color.White,
            onAccent = adaptiveNp.bottomColor
        )
    } else {
        AppTheme.colors
    }
    val view = LocalView.current
    DisposableEffect(view, isDarkTheme) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val previous = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = !isDarkTheme
        onDispose {
            if (controller != null && previous != null) controller.isAppearanceLightStatusBars =
                previous
        }
    }


    DisposableEffect(Unit) {
        AnimatedCoverManager.isNowPlayingOpen = true
        onDispose {
            AnimatedCoverManager.isNowPlayingOpen = false
        }
    }


    // Queue data (only built while the queue view is open)
    val currentIndex = PlayerManager.currentIndex
    val continueEntries: List<QueueEntry> = if (mode == NpMode.Queue) {
        queueList.withIndex()
            .filter { it.index > currentIndex }
            .map {
                QueueEntry(
                    NowPlayingListItem(
                        id = it.value.id.toString(),
                        title = it.value.title,
                        artist = it.value.artist,
                        imageUrl = it.value.imageUrl,
                        isExplicit = it.value.isExplicit == true
                    ),
                    it.index
                )
            }
    } else emptyList()

    CompositionLocalProvider(LocalAppColors provides effectiveColors) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, animatedOffsetY.roundToInt().coerceAtLeast(0)) }
                .pointerInput(isVideoFullscreen) {
                    if (isVideoFullscreen) return@pointerInput
                    detectVerticalDragGestures(
                        onVerticalDrag = { change, dragAmount ->
                            if (isDismissing) return@detectVerticalDragGestures
                            change.consume()
                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                        },
                        onDragEnd = {
                            if (dragOffsetY >= dismissThresholdPx) {
                                isDismissing = true
                                onDismiss()
                            } else {
                                dragOffsetY = 0f
                            }
                        },
                        onDragCancel = {
                            if (!isDismissing) dragOffsetY = 0f
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (adaptiveNp.isActive) {
                            Modifier.background(
                                Brush.verticalGradient(
                                    listOf(
                                        adaptiveNp.topColor,
                                        adaptiveNp.middleColor,
                                        adaptiveNp.bottomColor
                                    )
                                )
                            )
                        } else {
                            Modifier.background(screenBg)
                        }
                    )
            )


            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    // ── Artwork mode ──
                    Reveal(
                        visible = mode == NpMode.Artwork,
                        enter = fadeIn(tween(300)),
                        exit = fadeOut(tween(200))
                    ) {
                        ArtworkContent(
                            title = displayTitle,
                            artist = displayArtist,
                            imageUrl = displayImageUrl,
                            coverColor = coverColor,
                            isExplicit = displayExplicit,
                            isFavourite = isFavourite,
                            isPlaying = isPlaying,
                            isVideo = displayIsVideo,
                            isVideoFullscreen = isVideoFullscreen,
                            onEnterFullscreen = { isVideoFullscreen = true },
                            onTitleArtistClick = { if (track != null) showGoToSheet = true },
                            onFavouriteClick = toggleFavorite,
                            onMoreClick = { track?.let { SongMenuManager.open(it) } }
                        )
                    }

                    // ── Lyrics / Queue mode (compact header + body) ──
                    Reveal(
                        visible = mode != NpMode.Artwork,
                        enter = fadeIn(tween(300)),
                        exit = fadeOut(tween(200))
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            MiniPlayerHeader(
                                songTitle = displayTitle,
                                artistName = displayArtist,
                                imageUrl = displayImageUrl,
                                coverColor = coverColor,
                                isExplicit = displayExplicit,
                                isFavourite = isFavourite,
                                onTitleArtistClick = { if (track != null) showGoToSheet = true },
                                onFavouriteClick = toggleFavorite,
                                onMoreClick = { track?.let { SongMenuManager.open(it) } }
                            )
                            Crossfade(
                                targetState = mode,
                                animationSpec = tween(250),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                label = "np_body"
                            ) { m ->
                                when (m) {
                                    NpMode.Lyrics -> LyricsContent(
                                        lyrics = activeLyrics,
                                        durationMs = totalDurMs,
                                        scrollConnection = scrollConnection,
                                        onAtTop = { controlsVisible = true }
                                    )

                                    NpMode.Queue -> QueueContent(
                                        album = displayAlbum,
                                        continueItems = continueEntries,
                                        autoplayItems = effectiveAutoplayItems,
                                        shuffleOn = shuffleOn,
                                        repeatMode = repeatMode,
                                        autoplayOn = autoplayOn,
                                        onShuffle = {
                                            PlayerManager.toggleShuffle()
                                            onShuffleChanged(PlayerManager.isShuffleEnabled)
                                        },
                                        onRepeat = {
                                            PlayerManager.cycleRepeatMode()
                                            onRepeatChanged(PlayerManager.repeatMode != RepeatMode.OFF)
                                        },
                                        onAutoplay = {
                                            PlayerManager.toggleAutoplay()
                                            onAutoplayChanged(PlayerManager.isAutoplayEnabled)
                                        },
                                        onContinueClick = { originalIndex ->
                                            PlayerManager.playTracks(queueList, originalIndex)
                                        },
                                        onAutoplayItemClick = { item ->
                                            val idx =
                                                fetchedAutoplayTracks.indexOfFirst { it.id.toString() == item.id }
                                            if (idx >= 0) {
                                                PlayerManager.playFromAutoplay(idx)
                                            } else {
                                                onAutoplayItemClick(item)
                                            }
                                        },
                                        onHistoryItemClick = { item ->
                                            val idx =
                                                queueList.indexOfFirst { it.id.toString() == item.id }
                                            if (idx >= 0) {
                                                PlayerManager.playTracks(queueList, idx)
                                            } else {
                                                runCatching { UUID.fromString(item.id) }.getOrNull()
                                                    ?.let { uuid ->
                                                        val historyTrack = PlayingTrack(
                                                            id = uuid,
                                                            title = item.title,
                                                            artist = item.artist,
                                                            albumTitle = "History",
                                                            imageUrl = item.imageUrl,
                                                            isExplicit = item.isExplicit
                                                        )
                                                        PlayerManager.playTracks(
                                                            listOf(historyTrack),
                                                            0
                                                        )
                                                    }
                                                onHistoryItemClick(item)
                                            }
                                        },
                                        scrollConnection = scrollConnection,
                                        onAtTop = { controlsVisible = true }
                                    )

                                    NpMode.Artwork -> Box(modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                    }
                }

                // ── Shared bottom controls ──
                AnimatedVisibility(
                    visible = controlsVisible || mode == NpMode.Artwork,
                    enter = fadeIn(tween(220)) + expandVertically(tween(260)),
                    exit = fadeOut(tween(180)) + shrinkVertically(tween(260))
                ) {
                    PlayerControls(
                        isPlaying = isPlaying,
                        isVideo = displayIsVideo,
                        qualityLabel = displayQualityLabel,
                        qualityBadgeKey = qualityBadgeKey,
                        mode = mode,
                        onQualityClick = { showQualityDialog = true },
                        onLyricsClick = {
                            if (!displayIsVideo) {
                                mode = if (mode == NpMode.Lyrics) NpMode.Artwork else NpMode.Lyrics
                            }
                        },
                        onCastClick = {
                            if (onCastClick != null) onCastClick() else showCastDialog = true
                        },
                        onQueueClick = {
                            mode = if (mode == NpMode.Queue) NpMode.Artwork else NpMode.Queue
                        }
                    )
                }
            }

            if (showCastDialog) {
                CastChooserDialog(onDismiss = { showCastDialog = false })
            }

            if (showQualityDialog) {
                AudioQualityDialog(
                    title = displayQualityLabel ?: "Lossless",
                    subtitle = displayQualityDetails,
                    badgeKey = qualityBadgeKey,
                    onDismiss = { showQualityDialog = false },
                    onSettingsClick = {
                        showQualityDialog =
                            false // (or whatever boolean state controls AudioQualityDialog)
                        onDismiss()
                        onOpenAudioQualitySettings()
                    }
                )
            }
            if (isVideoFullscreen && displayIsVideo) {
                VideoFullscreen(
                    player = PlayerManager.exoPlayer,
                    title = displayTitle,
                    artist = displayArtist,
                    isPlaying = isPlaying,
                    onClose = { isVideoFullscreen = false },
                    onLyricsClick = {
                        isVideoFullscreen = false
                        mode = NpMode.Lyrics
                    }
                )
            }

            if (showGoToSheet && track != null) {
                val fallbackNames = displayArtist.split(",", "&", "feat.", "ft.").map { it.trim() }
                    .filter { it.isNotEmpty() }
                val artistsToShow = resolvedArtists.ifEmpty {
                    fallbackNames.map { Triple(it, null, null) }
                }
                val primaryArtist = artistsToShow.firstOrNull()?.first ?: displayArtist

                ModalBottomSheet(
                    onDismissRequest = { showGoToSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = AppTheme.colors.background,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    dragHandle = null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // 1. Go to Artist (for every credited artist)
                        artistsToShow.forEach { (artistNameItem, artistIdItem, artistImageUrlItem) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showGoToSheet = false
                                        onDismiss()
                                        onGoToArtist(artistNameItem, artistIdItem)
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(AppTheme.colors.surfaceCard)
                                ) {
                                    if (artistImageUrlItem != null) {
                                        StaticOriginalImage(
                                            imageUrl = artistImageUrlItem,
                                            contentDescription = artistNameItem,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = artistNameItem.take(1).uppercase(),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Ink
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(start = 16.dp)) {
                                    Text(
                                        text = "Go to Artist",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Ink
                                    )
                                    Text(
                                        text = artistNameItem,
                                        fontSize = 14.sp,
                                        color = SoftInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // 2. Go to Album (hidden when playing a music video)
                        if (!displayIsVideo) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showGoToSheet = false
                                        onDismiss()
                                        onGoToAlbum(
                                            displayAlbum,
                                            primaryArtist,
                                            resolvedAlbumId,
                                            displayImageUrl
                                        )
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AppTheme.colors.surfaceCard)
                                ) {
                                    if (displayImageUrl != null) {
                                        StaticOriginalImage(
                                            imageUrl = displayImageUrl,
                                            contentDescription = displayAlbum,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Column(modifier = Modifier.padding(start = 16.dp)) {
                                    Text(
                                        text = "Go to Album",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Ink
                                    )
                                    Text(
                                        text = displayAlbum,
                                        fontSize = 14.sp,
                                        color = SoftInk,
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
    }
}

/* ───────────────────────────────── Artwork view ───────────────────────────────── */

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ArtworkContent(
    title: String,
    artist: String,
    imageUrl: String?,
    coverColor: Color,
    isExplicit: Boolean,
    isFavourite: Boolean,
    isPlaying: Boolean,
    isVideo: Boolean = false,
    isVideoFullscreen: Boolean = false,
    onEnterFullscreen: () -> Unit = {},
    onTitleArtistClick: () -> Unit = {},
    onFavouriteClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    // Same dark-on-white styling for audio and video
    val primaryInk = Ink
    val secondaryInk = SoftInk
    val pillBg = PillBg

    val exoPlayer = PlayerManager.exoPlayer

    // Sizes the video box to the video's own aspect ratio (it is not letterboxed into 16:9)
    val videoAspect by animateFloatAsState(
        targetValue = rememberVideoAspectRatio(exoPlayer),
        animationSpec = tween(250),
        label = "video_aspect"
    )

    val scale by animateFloatAsState(
        targetValue = if (isVideo || isPlaying) 1f else 0.89f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "art_scale"
    )
    val shape = RoundedCornerShape(if (isVideo) 14.dp else 6.dp)

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = if (isVideo) 22.dp else 18.dp)
        ) {
            Box(
                modifier = Modifier
                    .then(if (isVideo) Modifier else Modifier.fillMaxWidth())
                    .aspectRatio(if (isVideo) videoAspect else 1f)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = 14.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.30f),
                        spotColor = Color.Black.copy(alpha = 0.30f)
                    )
                    .clip(shape)
                    .background(if (isVideo) Color.Black else coverColor)
            ) {
                if (isVideo) {
                    // While the fullscreen player is up it owns the video surface; hand it back afterwards
                    VideoSurface(
                        player = if (isVideoFullscreen) null else exoPlayer,
                        modifier = Modifier.fillMaxSize()
                    )
                    FullscreenGlyphButton(
                        onClick = onEnterFullscreen,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                } else if (imageUrl != null) {
                    SingleAnimatedCover(
                        ownerId = "now_playing_screen",
                        imageUrl = imageUrl,
                        contentDescription = title,
                        startupDelayMs = 240L,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = HPad, end = HPad - 7.dp, bottom = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTitleArtistClick
                    )
                    .padding(end = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 21.sp,
                        fontWeight = FontWeight(760),
                        letterSpacing = (-0.4).sp,
                        color = primaryInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isExplicit) ExplicitBadge(size = 12.dp, modifier = Modifier.padding(start = 5.dp))
                }
                Text(
                    text = artist,
                    fontSize = 18.sp,
                    fontWeight = FontWeight(450),
                    letterSpacing = (-0.2).sp,
                    color = secondaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CircleIconButton(
                iconKey = if (isFavourite) "rating_star_filled" else "rating_star",
                fallbackVector = if (isFavourite) Icons.Filled.Star else Icons.Filled.StarBorder,
                description = "Favourite",
                tint = primaryInk,
                onClick = onFavouriteClick
            )
            CircleIconButton(
                iconKey = "action_more",
                fallbackVector = Icons.Filled.MoreHoriz,
                description = "More",
                tint = primaryInk,
                onClick = onMoreClick
            )
        }
    }
}

/* ────────────────────────────────── Music video ────────────────────────────────── */

/**
 * The video surface. It is inflated from XML because `surface_type="texture_view"` can only be set
 * from XML. A TextureView (unlike the default SurfaceView) respects rounded-corner clipping,
 * graphicsLayer scaling, alpha fades and the swipe-down drag, which is what the Now Playing screen needs.
 *
 * Pass `player = null` to detach the video (used while the fullscreen player owns the surface).
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(
    player: Player?,
    modifier: Modifier = Modifier,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.np_video_player_view, null, false) as PlayerView).apply {
                useController = false
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                setKeepContentOnPlayerReset(true)
            }
        },
        update = { view ->
            view.resizeMode = resizeMode
            if (view.player !== player) view.player = player
        },
        onRelease = { view -> view.player = null }
    )
}

/** Live width / height of the current video (falls back to 16:9 until the size is known). */
@Composable
private fun rememberVideoAspectRatio(player: Player?): Float {
    var ratio by remember(player) { mutableFloatStateOf(videoRatioOf(player?.videoSize)) }
    DisposableEffect(player) {
        if (player == null) return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                ratio = videoRatioOf(videoSize)
            }
        }
        player.addListener(listener)
        ratio = videoRatioOf(player.videoSize)
        onDispose { player.removeListener(listener) }
    }
    return ratio
}

private fun videoRatioOf(size: VideoSize?): Float {
    if (size == null || size.width <= 0 || size.height <= 0) return 16f / 9f
    val w = size.width * size.pixelWidthHeightRatio
    val h = size.height.toFloat()
    val rotated = size.unappliedRotationDegrees % 180 != 0
    return (if (rotated) h / w else w / h).coerceIn(0.5f, 2.4f)
}

/** The four-corner "expand" glyph shown in the top-left of the inline video. */
@Composable
private fun FullscreenGlyphButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(6.dp)
            .size(32.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        PackableIcon(
            iconKey = "interface_overscan",
            contentDescription = "Fullscreen",
            tint = Color.White,
            fallbackVector = Icons.Filled.Fullscreen,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun VideoRoundButton(
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clickable(onClick = onClick)
    ) { content() }
}

/** What the expanded video asks the activity for. */
private const val VIDEO_ORIENT_AUTO = 0
private const val VIDEO_ORIENT_LANDSCAPE = 1
private const val VIDEO_ORIENT_PORTRAIT = 2

/** true = expanding a wide video turns the screen to landscape straight away. false = free rotation. */
private const val VideoExpandsToLandscape = true

/**
 * Fullscreen video layout:
 *   ✕ (top-left) · mute (top-right) · ⟲10 / play-pause / 10⟳ (centre)
 *   artist + title and a lyrics button (bottom), then scrubber with elapsed / remaining time.
 * Tap anywhere to show / hide the controls; they also hide by themselves while playing.
 * Hides the system bars while it is open. A wide video opens in landscape (see [VideoExpandsToLandscape]);
 * the rotate button in the top bar switches between landscape and portrait.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoFullscreen(
    player: Player?,
    title: String,
    artist: String,
    isPlaying: Boolean,
    onClose: () -> Unit,
    onLyricsClick: () -> Unit
) {
    val view = LocalView.current
    val activity = remember(view) { view.context.findActivity() }

    // Capture the orientation before opening fullscreen so we can cleanly restore it on exit
    val originalOrientation = rememberSaveable {
        activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    val videoAspect = rememberVideoAspectRatio(player)
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Default to horizontal for wide videos when VideoExpandsToLandscape is true
    var orientMode by rememberSaveable {
        mutableIntStateOf(
            if (VideoExpandsToLandscape && videoAspect >= 1f) {
                VIDEO_ORIENT_LANDSCAPE
            } else {
                VIDEO_ORIENT_PORTRAIT
            }
        )
    }

    // Apply requested orientation immediately whenever orientMode changes
    DisposableEffect(activity, orientMode) {
        activity?.requestedOrientation = when (orientMode) {
            VIDEO_ORIENT_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            VIDEO_ORIENT_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
        onDispose { }
    }

    // Hide system bars while fullscreen, restore system bars + original orientation on exit
    DisposableEffect(view, activity) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        val previousBehavior = controller?.systemBarsBehavior
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (controller != null && previousBehavior != null) {
                controller.systemBarsBehavior = previousBehavior
            }
            activity?.requestedOrientation = originalOrientation
        }
    }

    // Mute only affects this video; previous volume is restored on exit
    val restoreVolume = remember(player) { (player?.volume ?: 1f).takeIf { it > 0f } ?: 1f }
    var muted by remember { mutableStateOf(false) }
    LaunchedEffect(muted, player) { player?.volume = if (muted) 0f else restoreVolume }
    DisposableEffect(player) { onDispose { player?.volume = restoreVolume } }

    // Auto-hide controls 3.5s after the last interaction while playing
    var controlsVisible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    LaunchedEffect(controlsVisible, isPlaying, interaction) {
        if (controlsVisible && isPlaying) {
            delay(3500.milliseconds)
            controlsVisible = false
        }
    }

    fun seekBy(deltaMs: Long) {
        val dur = PlayerManager.durationMs
        if (dur <= 0L) return
        val target = (PlayerManager.currentPositionMs + deltaMs).coerceIn(0L, dur)
        PlayerManager.seekToFraction(target.toFloat() / dur.toFloat())
        PlayerManager.syncProgress()
        interaction++
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { controlsVisible = !controlsVisible } }
    ) {
        VideoSurface(player = player, modifier = Modifier.fillMaxSize())

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Scrims keep the white controls legible over bright frames
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(if (isLandscape) 96.dp else 140.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(if (isLandscape) 150.dp else 220.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
                )

                Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                    // Top bar: Close · Orientation toggle · Mute
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        VideoRoundButton(size = 40.dp, onClick = onClose) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            VideoRoundButton(
                                size = 40.dp,
                                onClick = {
                                    orientMode = if (isLandscape) {
                                        VIDEO_ORIENT_PORTRAIT
                                    } else {
                                        VIDEO_ORIENT_LANDSCAPE
                                    }
                                    interaction++
                                }
                            ) {
                                Icon(
                                    imageVector = if (isLandscape) {
                                        Icons.Filled.StayCurrentPortrait
                                    } else {
                                        Icons.Filled.StayCurrentLandscape
                                    },
                                    contentDescription = if (isLandscape) "Switch to portrait" else "Switch to landscape",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            VideoRoundButton(size = 40.dp, onClick = { muted = !muted; interaction++ }) {
                                Icon(
                                    imageVector = if (muted) Icons.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (muted) "Unmute" else "Mute",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Center transport: ⟲10 · play / pause · 10⟳
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        VideoRoundButton(size = if (isLandscape) 56.dp else 64.dp, onClick = { seekBy(-10_000L) }) {
                            Icon(
                                imageVector = Icons.Filled.Replay10,
                                contentDescription = "Back 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        VideoRoundButton(
                            size = if (isLandscape) 76.dp else 88.dp,
                            onClick = {
                                PlayerManager.togglePlayPause()
                                interaction++
                            }
                        ) {
                            PackableIcon(
                                iconKey = if (isPlaying) "playback_pause" else "playback_play",
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                fallbackVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                modifier = Modifier.size(46.dp)
                            )
                        }
                        VideoRoundButton(size = if (isLandscape) 56.dp else 64.dp, onClick = { seekBy(10_000L) }) {
                            Icon(
                                imageVector = Icons.Filled.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    // Bottom metadata + lyrics + scrubber
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = artist,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = title,
                                fontSize = 24.sp,
                                fontWeight = FontWeight(760),
                                letterSpacing = (-0.4).sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        VideoScrubBar(onInteract = { interaction++ })
                    }
                }
            }
        }
    }
}
/** White scrubber + elapsed / remaining labels for the fullscreen video. */
@Composable
private fun VideoScrubBar(onInteract: () -> Unit, modifier: Modifier = Modifier) {
    val currentOnInteract by rememberUpdatedState(onInteract)
    val totalDurMs = PlayerManager.durationMs
    val currentPosMs = PlayerManager.currentPositionMs
    val progressFraction = if (totalDurMs > 0L) {
        (currentPosMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    if (!isDragging) scrubFraction = progressFraction
    var barWidthPx by remember { mutableIntStateOf(1) }
    val barHeight by animateDpAsState(if (isDragging) 10.dp else 6.dp, label = "video_bar_height")
    val shownPos = if (isDragging) (scrubFraction * totalDurMs).toLong() else currentPosMs

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val f = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        scrubFraction = f
                        PlayerManager.seekToFraction(f)
                        currentOnInteract()
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubFraction = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                            currentOnInteract()
                        },
                        onDragEnd = {
                            PlayerManager.seekToFraction(scrubFraction)
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.3f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(scrubFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = formatMillis(shownPos), fontSize = 12.sp, color = Color.White.copy(alpha = 0.75f))
            Text(
                text = "-${formatMillis((totalDurMs - shownPos).coerceAtLeast(0L))}",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.75f)
            )
        }
    }
}


/* ────────────────────────────────── Lyrics view ────────────────────────────────── */

@Composable
private fun LyricsContent(
    lyrics: List<LyricLine>,
    durationMs: Long,
    scrollConnection: NestedScrollConnection,
    onAtTop: () -> Unit
) {
    if (lyrics.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = HPad, end = HPad, top = 60.dp)
        ) {
            Text(
                text = "No synced lyrics available for this track",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 32.sp,
                color = FaintInk
            )
        }
        return
    }

    val isPlaying = PlayerManager.isPlaying
    var livePosMs by remember { mutableLongStateOf(PlayerManager.currentPositionMs) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) {
            livePosMs = PlayerManager.exoPlayer?.currentPosition ?: PlayerManager.currentPositionMs
            return@LaunchedEffect
        }
        while (true) {
            withFrameNanos {
                val rawPos = PlayerManager.exoPlayer?.currentPosition ?: PlayerManager.currentPositionMs
                val next = rawPos + 65L
                // ignore small backwards blips from the player clock; real seeks (bigger jumps) still go through
                if (next >= livePosMs || livePosMs - next > 250L) livePosMs = next
            }
        }
    }

    val listState = rememberLazyListState()

    val ends = remember(lyrics) {
        LongArray(lyrics.size) { i ->
            val l = lyrics[i]
            if (l.endMs != Long.MAX_VALUE) l.endMs
            else lyrics.subList(i + 1, lyrics.size)
                .firstOrNull { !it.isBackground && it.startMs > l.startMs }?.startMs
                ?: Long.MAX_VALUE
        }
    }

    // 220ms pre-roll so the scroll glides smoothly into place right as the vocal begins
    val focusIdx by remember(lyrics) {
        derivedStateOf {
            lyrics.indexOfLast { !it.isBackground && it.startMs <= (livePosMs + 220L) }
        }
    }

    LaunchedEffect(focusIdx) {
        if (focusIdx >= 0 && !listState.isScrollInProgress) {
            val target = if (focusIdx > 0 && lyrics[focusIdx - 1].isBackground) focusIdx - 1 else focusIdx
            val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
            if (visibleItem != null) {
                listState.animateScrollBy(
                    value = visibleItem.offset.toFloat(),
                    animationSpec = spring(
                        dampingRatio = 0.92f,
                        stiffness = 115f
                    )
                )
            } else {
                listState.animateScrollToItem(index = target, scrollOffset = 0)
            }
        }
    }

    val atTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
    }
    LaunchedEffect(atTop) { if (atTop) onAtTop() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val topPad = maxHeight * 0.28f
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = HPad, end = HPad, top = topPad, bottom = 320.dp),
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollConnection)
                .fadingEdges(top = 42.dp, bottom = 95.dp)
        ) {
            itemsIndexed(lyrics, key = { index, line -> "${line.startMs}_$index" }) { index, line ->
                val focus = focusIdx
                LyricLineItem(
                    line = line,
                    endMs = ends[index],
                    currentPosProvider = { livePosMs },
                    signedOffset = if (focus < 0) index + 1 else index - focus,
                    tightTop = index > 0 && lyrics[index - 1].isBackground && !line.isBackground,
                    onClick = {
                        if (durationMs > 0L) {
                            PlayerManager.seekToFraction((line.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                )
            }
        }
    }
}

/** Every lyric line rests at this ink level; the lit sweep is painted on top while the line is sung. */
private const val LyricDimAlpha = 0.42f

@Composable
private fun LyricLineItem(
    line: LyricLine,
    endMs: Long,
    currentPosProvider: () -> Long,
    signedOffset: Int,
    tightTop: Boolean,
    onClick: () -> Unit
) {
    val isActive by remember(line, endMs) {
        derivedStateOf {
            val p = currentPosProvider()
            p >= line.startMs && p < endMs
        }
    }

    val distance = abs(signedOffset)
    val near = distance.coerceAtMost(4)

    // Progressive spring stiffness: lines further down naturally trail behind with fluid momentum
    val rowStiffness = (180f - (distance.coerceAtMost(5) * 18f)).coerceAtLeast(90f)
    val lineSpring = spring<Float>(dampingRatio = 0.86f, stiffness = rowStiffness)

    // Resting ink is already dim (see LyricDimAlpha), so only the distance fade-off is applied here
    val alpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 1f - 0.13f * (near - 1).coerceAtLeast(0),
        animationSpec = tween(durationMillis = 380),
        label = "lyric_alpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.0f else 0.90f,
        animationSpec = lineSpring,
        label = "lyric_scale"
    )
    val cascadeY by animateFloatAsState(
        targetValue = when {
            isActive -> 0f
            signedOffset > 0 -> signedOffset.coerceAtMost(5) * 5f
            else -> -4f
        },
        animationSpec = lineSpring,
        label = "lyric_cascade"
    )
    // Quick fade-in when the line starts, slow fade-out to the resting dim colour when it ends
    val litAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(durationMillis = if (isActive) 120 else 420),
        label = "lyric_lit"
    )

    val staticBlur = if (isActive) 0.dp else (near * 0.65f).dp
    val fontSize = if (line.isBackground) 20.sp else 32.sp
    val lineHeight = if (line.isBackground) 24.sp else 34.sp

    var textLayout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
    // Where every word really sits on screen. Rebuilt only when the text is (re)laid out.
    val geo = remember(line, endMs, textLayout) { textLayout?.let { buildKaraokeGeo(line, endMs, it) } }

    val originX = when (line.align) {
        LyricAlign.Start -> 0f
        LyricAlign.Center -> 0.5f
        LyricAlign.End -> 1f
    }

    val lyricInk = LyricInk


    Text(
        text = line.text,
        color = LyricInk.copy(alpha = LyricDimAlpha),
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = FontWeight(900),
        letterSpacing = (-0.5).sp,
        onTextLayout = { textLayout = it },
        textAlign = when (line.align) {
            LyricAlign.Start -> TextAlign.Start
            LyricAlign.Center -> TextAlign.Center
            LyricAlign.End -> TextAlign.End
        },
        modifier = Modifier
            .padding(
                top = if (tightTop) 2.dp else 12.dp,
                bottom = if (line.isBackground) 2.dp else 12.dp
            )
            .fillMaxWidth()
            .then(if (staticBlur > 0.dp) Modifier.blur(staticBlur, BlurredEdgeTreatment.Unbounded) else Modifier)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                translationY = cascadeY
                transformOrigin = TransformOrigin(originX, 0.5f)
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            // Innermost on purpose: the sweep is painted in the DRAW phase, so the playback position
            // never triggers a recomposition or a text re-layout (that was the old per-frame cost).
            .drawWithContent {
                val layout = textLayout
                if (layout == null || !(isActive || litAlpha > 0.001f)) {
                    drawContent()
                    return@drawWithContent
                }
                val fontPx = fontSize.toPx()
                drawKaraoke(
                    layout = layout,
                    geo = geo,
                    pos = currentPosProvider(),
                    lit = lyricInk.copy(alpha = litAlpha),
                    fontPx = fontPx,
                    drawBase = { this@drawWithContent.drawContent() }
                )
            }
    )
}

/* ─────────────────────────── Karaoke highlight (word geometry + drawing) ─────────────────────────── */

/** One visual piece of a sung unit (a unit that wraps onto a second row has two pieces). */
private class WordSeg(
    val row: Int,
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    /** Share of the unit's total width that lies before / up to the end of this piece (0..1). */
    val from: Float,
    val to: Float
)

/** The thing the sweep runs across: one TTML span (a syllable or a whole word). */
private class UnitGeo(val startMs: Long, val endMs: Long, val segs: List<WordSeg>)

private class KaraokeGeo(val units: List<UnitGeo>)

/** Measures where each timed span sits in the laid-out text. Returns null for lines without word timing. */
private fun buildKaraokeGeo(line: LyricLine, lineEndMs: Long, layout: TextLayoutResult): KaraokeGeo? {
    val words = line.words
    if (words.isEmpty()) return null
    val text = layout.layoutInput.text.text
    if (words.joinToString("") { it.text } != text) return null

    val units = mutableListOf<UnitGeo>()

    var offset = 0
    for (i in words.indices) {
        val w = words[i]
        val s = offset
        val e = offset + w.text.length
        offset = e

        var te = e
        while (te > s && text[te - 1].isWhitespace()) te--
        if (te <= s) continue

        val start = w.startMs
        val end = when {
            w.endMs > start -> w.endMs
            i < words.lastIndex -> words[i + 1].startMs
            lineEndMs != Long.MAX_VALUE -> lineEndMs
            else -> start + 600L
        }.coerceAtLeast(start + 1L)

        // Pixel extent of the glyphs on every visual row this span touches
        val pieces = mutableListOf<Triple<Int, Float, Float>>()
        for (r in layout.getLineForOffset(s)..layout.getLineForOffset(te - 1)) {
            val rs = maxOf(s, layout.getLineStart(r))
            val re = minOf(te, layout.getLineEnd(r))
            if (re <= rs) continue
            val a = layout.getBoundingBox(rs).left
            val b = layout.getBoundingBox(re - 1).right
            pieces += Triple(r, minOf(a, b), maxOf(a, b))
        }
        if (pieces.isEmpty()) continue

        val total = pieces.sumOf { (it.third - it.second).toDouble() }.toFloat()
        var acc = 0f
        val segs = pieces.map { (r, l, rr) ->
            val from = if (total > 0f) acc / total else 0f
            acc += rr - l
            val to = if (total > 0f) acc / total else 1f
            WordSeg(r, l, rr, layout.getLineTop(r), layout.getLineBottom(r), from, to)
        }
        val unit = UnitGeo(start, end, segs)
        units += unit
    }
    return KaraokeGeo(units)
}

private fun unitProgress(u: UnitGeo, pos: Long): Float =
    ((pos - u.startMs).toFloat() / (u.endMs - u.startMs).toFloat()).coerceIn(0f, 1f)

/**
 * Paints the lit part of the line over the dim text: finished spans solid, the span being sung with a soft
 * leading edge that moves across the span's real glyph bounds.
 */
private fun DrawScope.drawSweep(
    layout: TextLayoutResult,
    units: List<UnitGeo>,
    pos: Long,
    lit: Color,
    fontPx: Float
) {
    val litClear = lit.copy(alpha = 0f)

    val solidRight = FloatArray(layout.lineCount) { -1f }
    for (u in units) {
        if (unitProgress(u, pos) < 1f) continue
        for (s in u.segs) if (s.right > solidRight[s.row]) solidRight[s.row] = s.right
    }
    for (r in 0 until layout.lineCount) {
        if (solidRight[r] <= 0f) continue
        clipRect(left = 0f, top = layout.getLineTop(r), right = solidRight[r], bottom = layout.getLineBottom(r)) {
            drawText(layout, color = lit)
        }
    }

    for (u in units) {
        val p = unitProgress(u, pos)
        if (p <= 0f || p >= 1f) continue
        for (s in u.segs) {
            val sp = ((p - s.from) / (s.to - s.from).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
            if (sp <= 0f) continue
            val w = s.right - s.left
            val feather = (w * 0.35f).coerceIn(fontPx * 0.12f, fontPx * 0.40f)
            // Edge travels from "just before the first letter" to "just past the last letter"
            val centre = s.left - feather + sp * (w + 2f * feather)
            val brush = Brush.horizontalGradient(
                colors = listOf(lit, litClear),
                startX = centre - feather,
                endX = centre + feather
            )
            clipRect(left = s.left, top = s.top, right = s.right, bottom = s.bottom) {
                drawText(layout, brush = brush)
            }
        }
    }
}

private fun DrawScope.drawKaraoke(
    layout: TextLayoutResult,
    geo: KaraokeGeo?,
    pos: Long,
    lit: Color,
    fontPx: Float,
    drawBase: () -> Unit
) {
    drawBase()
    // No word timing (plain LRC / line-synced TTML): the whole line simply lights up
    if (geo == null) drawText(layout, color = lit)
    else drawSweep(layout, geo.units, pos, lit, fontPx)
}



/* ────────────────────────────────── Queue view ────────────────────────────────── */

@Composable
private fun QueueContent(
    album: String,
    continueItems: List<QueueEntry>,
    autoplayItems: List<NowPlayingListItem>,
    shuffleOn: Boolean,
    repeatMode: RepeatMode,
    autoplayOn: Boolean,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onAutoplay: () -> Unit,
    onContinueClick: (Int) -> Unit,
    onAutoplayItemClick: (NowPlayingListItem) -> Unit,
    onHistoryItemClick: (NowPlayingListItem) -> Unit,
    scrollConnection: NestedScrollConnection,
    onAtTop: () -> Unit
) {
    val history = NowPlayingHistory.items
    var clearing by remember { mutableStateOf(false) }
    LaunchedEffect(clearing) {
        if (clearing) {
            delay(380.milliseconds) // let the collapse animation finish, then really clear
            NowPlayingHistory.clear()
            clearing = false
        }
    }
    val showHistory = history.isNotEmpty() && !clearing
    val showAutoplay = autoplayOn && autoplayItems.isNotEmpty()
    val placeholder = PillBg

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (showHistory) 2 else 0
    )
    val density = LocalDensity.current

    // Which section header is pinned at the top (and how far the next one is pushing it up)
    val pinned by remember(listState, density) {
        derivedStateOf {
            val visible = listState.layoutInfo.visibleItemsInfo
            val first = visible.firstOrNull { it.size > 0 && sectionOfKey(it.key) != null }
                ?: return@derivedStateOf null
            val section = sectionOfKey(first.key) ?: return@derivedStateOf null
            val headerPx = with(density) { headerHeight(section).toPx() }
            val next = visible.firstOrNull { v ->
                v.size > 0 &&
                        (v.key as? String)?.endsWith("_header") == true &&
                        sectionOfKey(v.key) != section
            }
            val push = if (next != null && next.offset < headerPx) {
                (next.offset - headerPx).coerceIn(-headerPx, 0f)
            } else 0f
            PinnedState(section, push, headerPx + push)
        }
    }
    val atTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0 }
    }
    LaunchedEffect(atTop) { if (atTop) onAtTop() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = HPad, end = HPad, top = 15.dp)
        ) {
            TogglePill(
                active = shuffleOn,
                onClick = onShuffle,
                iconKey = "playback_shuffle",
                fallbackVector = Icons.Filled.Shuffle,
                description = "Shuffle",
                modifier = Modifier.weight(1f)
            )
            TogglePill(
                active = repeatMode != RepeatMode.OFF,
                onClick = onRepeat,
                iconKey = if (repeatMode == RepeatMode.ONE) "playback_repeat_one" else "playback_repeat",
                fallbackVector = if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                description = when (repeatMode) {
                    RepeatMode.OFF -> "Repeat Off"
                    RepeatMode.ALL -> "Repeat All"
                    RepeatMode.ONE -> "Repeat One"
                },
                modifier = Modifier.weight(1f)
            )
            TogglePill(
                active = autoplayOn,
                onClick = onAutoplay,
                icon = Icons.Filled.AllInclusive,
                description = "Autoplay",
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(scrollConnection)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .fadingEdges(bottom = 20.dp, cutTop = { pinned?.cutY ?: 0f })
            ) {
                // History
                item(key = "hist_header") {
                    Reveal(
                        visible = showHistory,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        SectionHeader(QueueSection.History, album, onClear = { clearing = true })
                    }
                }
                item(key = "hist_rows") {
                    Reveal(
                        visible = showHistory,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            history.forEach { item ->
                            QueueSongRow(
                                    title = item.title,
                                    artist = item.artist,
                                    imageUrl = item.imageUrl,
                                    coverColor = placeholder,
                                    onClick = { onHistoryItemClick(item) },
                                    isExplicit = item.isExplicit,
                                    rowHeight = 54.dp
                                )
                            }
                        }
                    }
                }

                // Continue Playing
                item(key = "cont_header") {
                    SectionHeader(QueueSection.Continue, album, onClear = {})
                }
                itemsIndexed(continueItems, key = { _, entry -> "cont_${entry.item.id}" }) { idx, entry ->
                    QueueSongRow(
                        title = entry.item.title,
                        artist = entry.item.artist,
                        imageUrl = entry.item.imageUrl,
                        coverColor = placeholder,
                        onClick = { onContinueClick(entry.originalIndex) },
                        isExplicit = entry.item.isExplicit,
                        canReorder = !shuffleOn,
                        onMoveUp = {
                            if (idx > 0) {
                                val targetQueueIdx = continueItems[idx - 1].originalIndex
                                PlayerManager.moveQueueItem(entry.originalIndex, targetQueueIdx)
                            }
                        },
                        onMoveDown = {
                            if (idx < continueItems.lastIndex) {
                                val targetQueueIdx = continueItems[idx + 1].originalIndex
                                PlayerManager.moveQueueItem(entry.originalIndex, targetQueueIdx)
                            }
                        }
                    )
                }

                // Autoplay
                if (showAutoplay) {
                    item(key = "auto_header") {
                        SectionHeader(QueueSection.Autoplay, album, onClear = {})
                    }
                    itemsIndexed(autoplayItems, key = { index, item -> "auto_${item.id}_$index" }) { _, item ->
                        QueueSongRow(
                            title = item.title,
                            artist = item.artist,
                            imageUrl = item.imageUrl,
                            coverColor = placeholder,
                            onClick = { onAutoplayItemClick(item) },
                            isExplicit = item.isExplicit
                        )
                    }
                }
                item(key = "end_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
            }

            // Pinned (sticky) section header drawn above the list
            pinned?.let { p ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { translationY = p.translationY }
                ) {
                    SectionHeader(p.section, album, onClear = { clearing = true })
                }
            }
        }
    }
}

private fun sectionOfKey(key: Any?): QueueSection? {
    val k = key as? String ?: return null
    return when {
        k.startsWith("hist_") -> QueueSection.History
        k.startsWith("cont_") -> QueueSection.Continue
        k.startsWith("auto_") -> QueueSection.Autoplay
        else -> null
    }
}

private fun headerHeight(section: QueueSection): Dp =
    if (section == QueueSection.History) HistoryHeaderHeight else SectionHeaderHeight

@Composable
private fun SectionHeader(section: QueueSection, album: String, onClear: () -> Unit) {
    when (section) {
        QueueSection.History -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(HistoryHeaderHeight)
                .padding(horizontal = HPad)
        ) {
            Text("History", fontSize = 18.sp, fontWeight = FontWeight(750), color = Ink)
            Text(
                text = "Clear",
                fontSize = 14.sp,
                color = SoftInk,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onClear() }
            )
        }

        QueueSection.Continue -> Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(SectionHeaderHeight)
                .padding(start = HPad, end = HPad, top = 3.dp)
        ) {
            Text("Continue Playing", fontSize = 18.sp, fontWeight = FontWeight(750), color = Ink)
            Text("From $album", fontSize = 14.sp, color = FaintInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        QueueSection.Autoplay -> Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(SectionHeaderHeight)
                .padding(start = HPad, end = HPad, top = 3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.AllInclusive,
                    contentDescription = null,
                    tint = Ink,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Autoplay",
                    fontSize = 18.sp,
                    fontWeight = FontWeight(750),
                    color = Ink,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            Text("Similar music will keep playing", fontSize = 14.sp, color = FaintInk)
        }
    }
}

@Composable
private fun TogglePill(
    active: Boolean,
    onClick: () -> Unit,
    iconKey: String,
    fallbackVector: ImageVector,
    description: String,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        if (active) AppTheme.colors.accent else PillBg,
        tween(220), label = "pill_bg"
    )
    val tint by animateColorAsState(
        if (active) AppTheme.colors.onAccent else Ink,
        tween(220), label = "pill_tint"
    )

    PressableBox(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier
            .height(PillHeight)
            .clip(CircleShape)
            .background(bg)
    ) {
        PackableIcon(
            iconKey = iconKey,
            contentDescription = description,
            tint = tint,
            fallbackVector = fallbackVector,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun TogglePill(
    active: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        if (active) AppTheme.colors.accent else PillBg,
        tween(220), label = "pill_bg"
    )
    val tint by animateColorAsState(
        if (active) AppTheme.colors.onAccent else Ink,
        tween(220), label = "pill_tint"
    )
    PressableBox(
        onClick = onClick,
        pressedScale = 0.96f,
        modifier = modifier
            .height(PillHeight)
            .clip(CircleShape)
            .background(bg)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}


/* ─────────────────────────── Bottom playback controls ─────────────────────────── */

@Composable
private fun PlayerControls(
    isPlaying: Boolean,
    isVideo: Boolean = false,
    qualityLabel: String?,
    qualityBadgeKey: String?,
    mode: NpMode,
    onQualityClick: () -> Unit = {},
    onLyricsClick: () -> Unit,
    onCastClick: () -> Unit,
    onQueueClick: () -> Unit
) {
    val totalDurMs = PlayerManager.durationMs
    val currentPosMs = PlayerManager.currentPositionMs
    val progressFraction = if (totalDurMs > 0L) {
        (currentPosMs.toFloat() / totalDurMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    if (!isDragging) scrubFraction = progressFraction
    var barWidthPx by remember { mutableIntStateOf(1) }
    val barHeight by animateDpAsState(if (isDragging) 10.dp else 6.dp, label = "bar_height")
    val shownPos = if (isDragging) (scrubFraction * totalDurMs).toLong() else currentPosMs

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HPad)
    ) {
        // Progress bar
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .onSizeChanged { barWidthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val newFrac = (offset.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        scrubFraction = newFrac
                        PlayerManager.seekToFraction(newFrac)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubFraction = (change.position.x / barWidthPx.toFloat()).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            PlayerManager.seekToFraction(scrubFraction)
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(CircleShape)
                    .background(PillBg)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(scrubFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Ink)
                )
            }
        }

        // 0:00   [Lossless]   -2:38
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            Text(
                text = formatMillis(shownPos),
                fontSize = 11.sp,
                color = FaintInk,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            if (qualityLabel != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onQualityClick
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    if (qualityBadgeKey != null) {
                        PackableIcon(
                            iconKey = qualityBadgeKey,
                            contentDescription = qualityLabel,
                            tint = SoftInk,
                            fallbackVector = if (qualityBadgeKey == "spatial_audio") Icons.Filled.SurroundSound else Icons.Filled.GraphicEq,
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .size(15.dp)
                        )
                    }

                    Text(
                        text = qualityLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SoftInk
                    )
                }
            }
            Text(
                text = "-${formatMillis((totalDurMs - shownPos).coerceAtLeast(0L))}",
                fontSize = 11.sp,
                color = FaintInk,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        Spacer(modifier = Modifier.height(52.dp))

        // Rewind · Play/Pause · Fast-forward
        // Rewind · Play/Pause · Fast-forward
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
        ) {
            PressableBox(
                onClick = { PlayerManager.skipPrevious() },
                modifier = Modifier
                    .size(64.dp)
                    .offset(x = (-100).dp)
            ) {
                PackableIcon(
                    iconKey = "playback_prev",
                    contentDescription = "Previous",
                    tint = Ink,
                    fallbackVector = Icons.Filled.SkipPrevious,
                    modifier = Modifier.size(48.dp)
                )
            }

            PressableBox(
                onClick = { PlayerManager.togglePlayPause() },
                modifier = Modifier.size(72.dp)
            ) {
                Crossfade(targetState = isPlaying, animationSpec = tween(150), label = "play_pause") { playing ->
                    PackableIcon(
                        iconKey = if (playing) "playback_pause" else "playback_play",
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = Ink,
                        fallbackVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        modifier = Modifier.size(58.dp)
                    )
                }
            }

            PressableBox(
                onClick = { PlayerManager.skipNext() },
                modifier = Modifier
                    .size(64.dp)
                    .offset(x = 100.dp)
            ) {
                PackableIcon(
                    iconKey = "playback_next",
                    contentDescription = "Next",
                    tint = Ink,
                    fallbackVector = Icons.Filled.SkipNext,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(55.dp))

        // Lyrics · Cast · Queue
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            ModeButton(
                active = !isVideo && mode == NpMode.Lyrics,
                enabled = !isVideo,
                onClick = onLyricsClick,
                useFilledState = true,
                inactiveTint = if (isVideo) FaintInk.copy(alpha = 0.35f) else Ink,
                modifier = Modifier.offset(x = (-115).dp)
            ) { tint ->
                PackableIcon(
                    iconKey = if (!isVideo && mode == NpMode.Lyrics) "playback_lyrics_filled" else "playback_lyrics",
                    contentDescription = "Lyrics",
                    tint = tint,
                    fallbackVector = if (!isVideo && mode == NpMode.Lyrics) Icons.Filled.FormatQuote else Icons.Outlined.FormatQuote,
                    modifier = Modifier.size(28.dp)
                )
            }
            ModeButton(
                active = false,
                onClick = onCastClick,
                modifier = Modifier
            ) { tint ->
                PackableIcon(
                    iconKey = "output_cast",
                    contentDescription = "Cast",
                    tint = tint,
                    fallbackVector = Icons.Filled.Cast,
                    modifier = Modifier.size(26.dp)
                )
            }

            ModeButton(
                active = mode == NpMode.Queue,
                onClick = onQueueClick,
                useFilledState = true,
                modifier = Modifier.offset(x = 115.dp)
            ) { tint ->
                PackableIcon(
                    iconKey = if (mode == NpMode.Queue) "playback_queue_active" else "playback_queue",
                    contentDescription = "Up Next Queue",
                    tint = tint,
                    fallbackVector = Icons.AutoMirrored.Filled.QueueMusic,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun ModeButton(
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    useFilledState: Boolean = false,
    inactiveTint: Color = Ink,
    icon: @Composable (Color) -> Unit
) {
    val bg = when {
        useFilledState -> Color.Transparent
        active -> AppTheme.colors.accent
        else -> Color.Transparent
    }
    val tint = when {
        useFilledState -> inactiveTint
        active -> AppTheme.colors.onAccent
        else -> inactiveTint
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(44.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(bg)
        ) { icon(tint) }
    }
}
/* ───────────────────────────────── Compact header ───────────────────────────────── */

@Composable
fun MiniPlayerHeader(
    songTitle: String,
    artistName: String,
    imageUrl: String? = null,
    coverColor: Color,
    isExplicit: Boolean,
    isFavourite: Boolean,
    onTitleArtistClick: () -> Unit = {},
    onFavouriteClick: () -> Unit,
    onMoreClick: () -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = HPad, end = HPad - 7.dp, top = 24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(MiniArtSize)
                .clip(RoundedCornerShape(4.dp))
                .background(coverColor)
        ) {
            if (imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = imageUrl,
                    contentDescription = songTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTitleArtistClick
                )
                .padding(horizontal = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = songTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight(750),
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isExplicit) ExplicitBadge(size = 11.dp, modifier = Modifier.padding(start = 5.dp))
            }
            Text(
                text = artistName,
                fontSize = 14.sp,
                color = SoftInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CircleIconButton(
            iconKey = if (isFavourite) "rating_star_filled" else "rating_star",
            fallbackVector = if (isFavourite) Icons.Filled.Star else Icons.Filled.StarBorder,
            description = "Favourite",
            onClick = onFavouriteClick
        )
        CircleIconButton(
            iconKey = "action_more",
            fallbackVector = Icons.Filled.MoreHoriz,
            description = "More",
            onClick = onMoreClick
        )
    }
}

@Composable
fun QueueSongRow(
    title: String,
    artist: String,
    imageUrl: String? = null,
    coverColor: Color,
    onClick: () -> Unit = {},
    isExplicit: Boolean = false,
    rowHeight: Dp = 56.dp,
    artWidth: Dp = 44.dp,
    canReorder: Boolean = false,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {}
) {
    val rowHeightPx = with(LocalDensity.current) { rowHeight.toPx() }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val currentOnMoveUp by androidx.compose.runtime.rememberUpdatedState(onMoveUp)
    val currentOnMoveDown by androidx.compose.runtime.rememberUpdatedState(onMoveDown)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .zIndex(if (isDragging) 10f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                scaleX = if (isDragging) 1.02f else 1f
                scaleY = if (isDragging) 1.02f else 1f
            }
            .background(if (isDragging) AppTheme.colors.surfaceCard else Color.Transparent)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClick() }
            .padding(horizontal = HPad)
    ) {
        Box(
            modifier = Modifier
                .size(width = artWidth, height = 44.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(coverColor)
        ) {
            if (imageUrl != null) {
                StaticOriginalImage(
                    imageUrl = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 15.dp, end = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isExplicit) ExplicitBadge(size = 11.dp, modifier = Modifier.padding(start = 5.dp))
            }
            Text(
                text = artist,
                fontSize = 11.sp,
                color = FaintInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .then(
                    if (canReorder) {
                        Modifier.pointerInput(rowHeightPx) {
                            detectVerticalDragGestures(
                                onDragStart = { isDragging = true },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffsetY += dragAmount
                                    val threshold = rowHeightPx * 0.55f
                                    while (dragOffsetY > threshold) {
                                        currentOnMoveDown()
                                        dragOffsetY -= rowHeightPx
                                    }
                                    while (dragOffsetY < -threshold) {
                                        currentOnMoveUp()
                                        dragOffsetY += rowHeightPx
                                    }
                                },
                                onDragEnd = {
                                    dragOffsetY = 0f
                                    isDragging = false
                                },
                                onDragCancel = {
                                    dragOffsetY = 0f
                                    isDragging = false
                                }
                            )
                        }
                    } else Modifier
                )
        ) {
            ReorderHandle()
        }
    }
}

/* ───────────────────────────── Small building blocks ───────────────────────────── */

/**
 * AnimatedVisibility wrapper. Calling AnimatedVisibility directly inside a Box / LazyColumn that is
 * itself nested in a Column picks up the outer ColumnScope and fails to compile; going through
 * this top-level function avoids that.
 */
@Composable
private fun Reveal(
    visible: Boolean,
    enter: androidx.compose.animation.EnterTransition,
    exit: androidx.compose.animation.ExitTransition,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(visible = visible, enter = enter, exit = exit) { content() }
}

@Composable
private fun CircleIconButton(
    iconKey: String,
    fallbackVector: ImageVector,
    description: String,
    tint: Color = Ink,
    onClick: () -> Unit
) {
    // 40dp touch target around a 26dp visible circle
    PressableBox(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
        ) {
            PackableIcon(
                iconKey = iconKey,
                contentDescription = description,
                tint = tint,
                fallbackVector = fallbackVector,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ExplicitBadge(size: Dp, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(2.dp))
            .background(Ink)
    ) {
        Text(
            text = "E",
            fontSize = (size.value * 0.68f).sp,
            fontWeight = FontWeight.Bold,
            color = ScreenBackground
        )
    }
}


@Composable
private fun ReorderHandle() {
    val color = FaintInk
    Canvas(modifier = Modifier.size(width = 16.dp, height = 15.dp)) {
        val stroke = 1.3.dp.toPx()
        for (i in 0..3) {
            val y = stroke / 2f + (size.height - stroke) * i / 3f
            drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

/** Box that scales down slightly while pressed (no ripple). */
@Composable
private fun PressableBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressedScale: Float = 0.88f,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "press_scale"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        content = content
    )
}

/** Rounded play / pause / rewind / fast-forward glyphs, sized like the screenshots. */
@Composable
private fun TransportGlyph(glyph: Glyph, modifier: Modifier = Modifier, color: Color = Color.Black) {
    val box = when (glyph) {
        Glyph.Play -> DpSize(38.dp, 36.dp)
        Glyph.Pause -> DpSize(30.dp, 36.dp)
        Glyph.Rewind, Glyph.Forward -> DpSize(41.dp, 25.dp)
    }
    Canvas(modifier = modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        when (glyph) {
            Glyph.Play -> {
                val s = 7.dp.toPx()
                val p = Path().apply {
                    moveTo(s / 2, s / 2)
                    lineTo(w - s / 2, h / 2)
                    lineTo(s / 2, h - s / 2)
                    close()
                }
                drawPath(p, color)
                drawPath(p, color, style = Stroke(width = s, join = StrokeJoin.Round))
            }

            Glyph.Pause -> {
                val barW = 13.dp.toPx()
                val r = 4.5.dp.toPx()
                drawRoundRect(color, Offset.Zero, Size(barW, h), CornerRadius(r, r))
                drawRoundRect(color, Offset(w - barW, 0f), Size(barW, h), CornerRadius(r, r))
            }

            Glyph.Rewind, Glyph.Forward -> {
                val s = 5.dp.toPx()
                val half = w / 2f
                val pointsLeft = glyph == Glyph.Rewind
                listOf(0f to half, half to w).forEach { (x0, x1) ->
                    val p = Path().apply {
                        if (pointsLeft) {
                            moveTo(x0 + s / 2, h / 2)
                            lineTo(x1 - s / 2, s / 2)
                            lineTo(x1 - s / 2, h - s / 2)
                        } else {
                            moveTo(x1 - s / 2, h / 2)
                            lineTo(x0 + s / 2, s / 2)
                            lineTo(x0 + s / 2, h - s / 2)
                        }
                        close()
                    }
                    drawPath(p, color)
                    drawPath(p, color, style = Stroke(width = s, join = StrokeJoin.Round))
                }
            }
        }
    }
}

/** Speech bubble with quote marks (the lyrics button icon). */
@Composable
private fun LyricsBubbleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .size(width = 20.dp, height = 19.dp)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        val w = size.width
        val h = size.height
        val bodyH = h * 0.82f
        val r = 4.dp.toPx()
        drawRoundRect(color, Offset.Zero, Size(w, bodyH), CornerRadius(r, r))
        val tail = Path().apply {
            moveTo(w * 0.22f, bodyH - 1f)
            lineTo(w * 0.22f, h)
            lineTo(w * 0.44f, bodyH - 1f)
            close()
        }
        drawPath(tail, color)
        // quote marks cut out of the bubble
        val qr = w * 0.085f
        val qy = bodyH * 0.40f
        listOf(w * 0.36f, w * 0.63f).forEach { cx ->
            drawCircle(Color.Black, radius = qr, center = Offset(cx, qy), blendMode = BlendMode.Clear)
            val qTail = Path().apply {
                moveTo(cx - qr, qy)
                lineTo(cx + qr, qy)
                lineTo(cx - qr * 0.4f, qy + qr * 2.7f)
                close()
            }
            drawPath(qTail, Color.Black, blendMode = BlendMode.Clear)
        }
    }
}

/** Small "lossless" wave mark used in the quality chip. */
@Composable
private fun LosslessGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.1.dp.toPx()
        listOf(0.46f, 0.32f, 0.18f).forEach { amp ->
            val path = Path()
            val steps = 28
            for (i in 0..steps) {
                val p = i / steps.toFloat()
                val x = w * p
                val y = h / 2f + sin((p * 2.0 * PI).toFloat()) * h * amp
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/* ───────────────────────────── Cast dialog (look-alike) ───────────────────────────── */

@Composable
private fun CastChooserDialog(onDismiss: () -> Unit) {
    val connected = PcCastManager.connectedDevice
    val devices = PcCastManager.discoveredDevices
    val scanning = PcCastManager.isScanning

    LaunchedEffect(Unit) {
        PcCastManager.scanForPcReceivers()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .clip(RoundedCornerShape(18.dp))
                    .shadow(12.dp)
                    .background(AppTheme.colors.surfaceGrouped)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(horizontal = 24.dp, vertical = 22.dp)
            ) {
            Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cast to:", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text(
                        text = if (scanning) "Scanning..." else "Refresh",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SoftInk,
                        modifier = Modifier.clickable(enabled = !scanning) {
                            PcCastManager.scanForPcReceivers()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (scanning && devices.isEmpty()) {
                    Text("Looking for devices...", fontSize = 13.sp, color = SoftInk)
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        color = Ink,
                        trackColor = PillBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                } else if (devices.isEmpty() && connected == null) {
                    Text(
                        text = "Cant find your device? Tap Refresh.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = SoftInk
                    )
                } else {
                    devices.forEach { device ->
                        val isThisConnected = connected?.id == device.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isThisConnected) PillBg else Color.Transparent)
                                .clickable {
                                    if (!isThisConnected) {
                                        PcCastManager.connect(device)
                                    }
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        ) {
                            PackableIcon(
                                iconKey = "output_cast",
                                contentDescription = null,
                                tint = Ink,
                                fallbackVector = Icons.Filled.Cast,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(
                                    text = device.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Ink
                                )
                                Text(
                                    text = if (isThisConnected) "Connected · Playing on PC" else device.host,
                                    fontSize = 12.sp,
                                    color = SoftInk
                                )
                            }
                        }
                    }
                }

                if (connected != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Disconnect",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Ink,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    PcCastManager.disconnect(resumeLocal = true)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun AudioQualityDialog(
    title: String,
    subtitle: String,
    badgeKey: String?,
    onDismiss: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .shadow(16.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppTheme.colors.surfaceGrouped)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .padding(top = 30.dp, bottom = 18.dp, start = 24.dp, end = 24.dp)
            ) {
                if (badgeKey != null) {
                    PackableIcon(
                        iconKey = badgeKey,
                        contentDescription = title,
                        tint = Ink,
                        fallbackVector = if (badgeKey == "spatial_audio") Icons.Filled.SurroundSound else Icons.Filled.GraphicEq,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    color = SoftInk
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Settings",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSettingsClick() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OK",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

/* ───────────────────────────────── Helpers ───────────────────────────────── */

/** Fades list content out at the top / bottom edge, and can hard-clip the area under a pinned header. */
private fun Modifier.fadingEdges(
    top: Dp = 0.dp,
    bottom: Dp = 0.dp,
    cutTop: () -> Float = { 0f }
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val cut = cutTop()
        if (cut > 0f) {
            drawRect(color = Color.Black, size = Size(size.width, cut), blendMode = BlendMode.Clear)
        }
        val t = top.toPx()
        if (t > 0f) {
            drawRect(
                brush = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = t),
                size = Size(size.width, t),
                blendMode = BlendMode.DstIn
            )
        }
        val b = bottom.toPx()
        if (b > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black, 1f to Color.Transparent,
                    startY = size.height - b, endY = size.height
                ),
                topLeft = Offset(0f, size.height - b),
                size = Size(size.width, b),
                blendMode = BlendMode.DstIn
            )
        }
    }

private fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

fun formatMillis(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
fun NowPlayingScreenPreview() {
    NowPlayingScreen(
        lyrics = listOf(
            LyricLine(0, "First line of a sample lyric"),
            LyricLine(4_000, "Second line sits right below it"),
            LyricLine(8_000, "Third line shows the fade")
        )
    )
}
