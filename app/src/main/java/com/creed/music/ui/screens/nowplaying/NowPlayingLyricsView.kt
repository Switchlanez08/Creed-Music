package com.creed.music.ui.screens.nowplaying

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.creed.music.PlayerManager
import com.creed.music.ui.theme.AppTheme
import kotlin.math.abs

@Composable
fun LyricsContent(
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
                // Ignore tiny 1-2ms clock jitter; apply real playback & seeks immediately
                if (rawPos >= livePosMs || livePosMs - rawPos > 120L) livePosMs = rawPos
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

    val lyricInk = if (AppTheme.colors.isOledDark) Color.White else Color.Black

    Text(
        text = line.text,
        color = lyricInk.copy(alpha = LyricDimAlpha),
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

        // Exact typographic horizontal span on every visual row this word touches
        val pieces = mutableListOf<Triple<Int, Float, Float>>()
        for (r in layout.getLineForOffset(s)..layout.getLineForOffset(te - 1)) {
            val rs = maxOf(s, layout.getLineStart(r))
            val re = minOf(te, layout.getLineEnd(r))
            if (re <= rs) continue
            val startX = layout.getHorizontalPosition(rs, usePrimaryDirection = true)
            val endX = if (re >= layout.getLineEnd(r)) {
                layout.getLineRight(r)
            } else {
                layout.getHorizontalPosition(re, usePrimaryDirection = true)
            }
            val boxLeft = minOf(startX, endX, layout.getBoundingBox(rs).left)
            val boxRight = maxOf(startX, endX, layout.getBoundingBox(re - 1).right)
            pieces += Triple(r, boxLeft, boxRight)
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
 * Computes one continuous horizontal sweep position per visual row from the timed words,
 * eliminating per-word clipping seams, clipped glyph overhangs, and inter-word stutters.
 */
private fun DrawScope.drawSweep(
    layout: TextLayoutResult,
    units: List<UnitGeo>,
    pos: Long,
    lit: Color,
    fontPx: Float
) {
    val litClear = lit.copy(alpha = 0f)
    val feather = (fontPx * 0.35f).coerceAtLeast(8f)

    for (r in 0 until layout.lineCount) {
        val rowLeft = layout.getLineLeft(r)
        val rowRight = layout.getLineRight(r)
        if (rowRight <= rowLeft) continue

        // Find the furthest horizontal sweep edge reached on visual row `r`
        var rowSweepX = rowLeft - feather
        var anyStarted = false

        for (u in units) {
            val p = unitProgress(u, pos)
            if (p <= 0f) continue
            for (s in u.segs) {
                if (s.row != r) continue
                anyStarted = true
                val segX = if (p >= 1f) {
                    s.right
                } else {
                    val sp = ((p - s.from) / (s.to - s.from).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
                    s.left + sp * (s.right - s.left)
                }
                if (segX > rowSweepX) rowSweepX = segX
            }
        }

        if (!anyStarted) continue

        val lastWordRight = units
            .flatMap { it.segs }
            .filter { it.row == r }
            .maxOfOrNull { it.right } ?: rowRight

        clipRect(
            left = 0f,
            top = layout.getLineTop(r),
            right = size.width,
            bottom = layout.getLineBottom(r)
        ) {
            // Once the row's last word finishes, draw solid `color = lit` (100% pure white/black, identical to normal lyrics)
            if (rowSweepX >= lastWordRight - 0.5f) {
                drawText(textLayoutResult = layout, color = lit)
            } else {
                val brush = Brush.horizontalGradient(
                    0.0f to lit,
                    0.65f to lit,
                    1.0f to litClear,
                    startX = rowSweepX - feather,
                    endX = rowSweepX + feather
                )
                // Explicit alpha = 1f overrides TextStyle's 0.42f dim alpha so the sweep is 100% pure white/black
                drawText(textLayoutResult = layout, brush = brush, alpha = 1f)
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
    if (geo == null) {
        drawText(textLayoutResult = layout, color = lit)
    } else {
        drawSweep(layout, geo.units, pos, lit, fontPx)
    }
}
