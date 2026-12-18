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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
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
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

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
    val isCasting = com.creed.music.PcCastManager.isConnected
    var livePosMs by remember { mutableLongStateOf(PlayerManager.currentPositionMs) }

    LaunchedEffect(isPlaying, isCasting) {
        if (!isPlaying) {
            livePosMs = if (isCasting) {
                com.creed.music.PcCastManager.remotePositionMs
            } else {
                PlayerManager.exoPlayer?.currentPosition ?: PlayerManager.currentPositionMs
            }
            return@LaunchedEffect
        }
        while (true) {
            withFrameNanos {
                val rawPos = if (com.creed.music.PcCastManager.isConnected) {
                    com.creed.music.PcCastManager.interpolatedRemotePositionMs()
                } else {
                    PlayerManager.exoPlayer?.currentPosition ?: PlayerManager.currentPositionMs
                }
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
                .fadingEdges(top = 72.dp, bottom = 95.dp)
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
private const val LyricDimAlpha = 0.5f

/** Reference look: no blur on inactive lines. Set true to bring back the soft depth blur. */
private const val InactiveLineBlurEnabled = false
/** Blur syllables that haven't started yet on the active line (needs Compose UI 1.7+, Android 12+). */
private const val UnsungBlurEnabled = false
/** Soft halo around every sung letter. Strength is a share of the font size / of the ink alpha. */
private const val SungGlowRadius = 0.08f
private const val SungGlowAlpha = 0.45f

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
        targetValue = if (isActive) 1f else (0.62f - 0.12f * (near - 1).coerceAtLeast(0)).coerceAtLeast(0.26f),
        animationSpec = tween(durationMillis = 380),
        label = "lyric_alpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.0f else 0.84f,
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
        animationSpec = tween(durationMillis = if (isActive) 120 else 160),
        label = "lyric_lit"
    )

    val staticBlur by animateDpAsState(
        targetValue = if (isActive || !InactiveLineBlurEnabled) 0.dp else (near * 0.65f).dp,
        animationSpec = tween(durationMillis = 380),
        label = "lyric_blur"
    )
    val haptic = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()
    val blurLayer = rememberGraphicsLayer()
    val fontSize = if (line.isBackground) 20.sp else 32.sp
    val lineHeight = if (line.isBackground) 32.sp else 42.sp

    var textLayout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
    // Where every word really sits on screen. Rebuilt only when the text is (re)laid out.
    val geo = remember(line, endMs, textLayout) { textLayout?.let { buildKaraokeGeo(line, endMs, it, textMeasurer) } }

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
        style = TextStyle(
            // Keep the full line box (no trimming) so glyph tails/parentheses never overflow the text bounds
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None
            )
        ),
        fontWeight = FontWeight(900),
        letterSpacing = (-0.5).sp,
        onTextLayout = { textLayout = it },
        textAlign = when (line.align) {
            LyricAlign.Start -> TextAlign.Start
            LyricAlign.Center -> TextAlign.Center
            LyricAlign.End -> TextAlign.End
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(if (staticBlur > 0.dp) Modifier.blur(staticBlur, BlurredEdgeTreatment.Unbounded) else Modifier)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                translationY = cascadeY
                transformOrigin = TransformOrigin(originX, 0.5f)
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            // Padding sits INSIDE the blur/graphics layer so blurred glyph descenders aren't clipped
            .padding(
                top = if (tightTop) 4.dp else 12.dp,
                bottom = if (line.isBackground) 6.dp else 16.dp
            )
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
                    blurLayer = blurLayer,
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
private class UnitGeo(
    val startMs: Long,
    val endMs: Long,
    val segs: List<WordSeg>,
    /** Pre-measured copy of just this syllable, only for long single-row syllables (used for the glow). */
    val glow: TextLayoutResult?
)

/** The area of the line "owned" by one syllable piece: spans to the midpoint of the gaps around it. */
private class Slot(val unit: UnitGeo, val rect: Rect)

private class KaraokeGeo(val units: List<UnitGeo>, val slots: List<Slot>)

/** Measures where each timed span sits in the laid-out text. Returns null for lines without word timing. */
private fun buildKaraokeGeo(
    line: LyricLine,
    lineEndMs: Long,
    layout: TextLayoutResult,
    textMeasurer: TextMeasurer
): KaraokeGeo? {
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
        val glow = if (end - start >= LongSyllableMs && segs.size == 1) {
            textMeasurer.measure(
                text = text.substring(s, te),
                style = layout.layoutInput.style,
                softWrap = false,
                maxLines = 1
            )
        } else null
        units += UnitGeo(start, end, segs, glow)
    }

    // Carve every visual row into one slot per syllable piece (used to blur unsung syllables)
    val big = 10_000f
    val slots = mutableListOf<Slot>()
    val byRow = units.flatMap { u -> u.segs.map { seg -> u to seg } }.groupBy { it.second.row }
    for ((row, list) in byRow) {
        val sorted = list.sortedBy { it.second.left }
        val rowTop = if (row == 0) -big else layout.getLineTop(row)
        val rowBottom = if (row == layout.lineCount - 1) big else layout.getLineBottom(row)
        for (i in sorted.indices) {
            val seg = sorted[i].second
            val left = if (i == 0) -big else (sorted[i - 1].second.right + seg.left) / 2f
            val right = if (i == sorted.lastIndex) big else (seg.right + sorted[i + 1].second.left) / 2f
            slots += Slot(sorted[i].first, Rect(left, rowTop, maxOf(left, right), rowBottom))
        }
    }
    return KaraokeGeo(units, slots)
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
    // Soft halo around every sung letter. The shadow follows the glyph alpha, so it also
    // fades in along the sweep edge and out with the line. Light ink (light theme) gets none.
    val glowRadius = fontPx * SungGlowRadius
    val glowShadow = if (lit.luminance() >= 0.5f) {
        Shadow(color = lit.copy(alpha = lit.alpha * SungGlowAlpha), offset = Offset.Zero, blurRadius = glowRadius)
    } else null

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

        val topPadPx = if (r == 0) maxOf(6.dp.toPx(), glowRadius * 1.5f) else 0f
        val bottomPadPx = if (r == layout.lineCount - 1) maxOf(8.dp.toPx(), glowRadius * 1.5f) else 0f
        clipRect(
            left = -glowRadius * 2f,
            top = layout.getLineTop(r) - topPadPx,
            right = size.width + glowRadius * 2f,
            bottom = layout.getLineBottom(r) + bottomPadPx
        ) {
            // Once the row's last word finishes, draw solid `color = lit` (100% pure white/black, identical to normal lyrics)
            if (rowSweepX >= lastWordRight - 0.5f) {
                drawText(textLayoutResult = layout, color = lit, shadow = glowShadow)
            } else {
                val brush = Brush.horizontalGradient(
                    0.0f to lit,
                    0.65f to lit,
                    1.0f to litClear,
                    startX = rowSweepX - feather,
                    endX = rowSweepX + feather
                )
                // Explicit alpha = 1f overrides TextStyle's 0.42f dim alpha so the sweep is 100% pure white/black
                drawText(textLayoutResult = layout, brush = brush, alpha = 1f, shadow = glowShadow)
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
    blurLayer: GraphicsLayer,
    drawBase: () -> Unit
) {
    if (geo == null) {
        drawBase()
        drawText(textLayoutResult = layout, color = lit)
    } else {
        if (UnsungBlurEnabled) drawBaseWithUnsungBlur(layout, geo, pos, fontPx, blurLayer, drawBase) else drawBase()
        drawSweep(layout, geo.units, pos, lit, fontPx)
        drawLongSyllableGlow(layout, geo.units, pos, lit, fontPx)
    }
}

/* ─────────────────────────── Unsung-syllable blur ─────────────────────────── */

/** How long a syllable takes to go from blurred to sharp once it starts. */
private const val UnsungFadeMs = 260L

/** Draws [block] at partial opacity (used to cross-fade blurred ↔ sharp). */
private fun DrawScope.withLayerAlpha(alpha: Float, block: DrawScope.() -> Unit) {
    val scope = this
    drawIntoCanvas { canvas ->
        val paint = Paint().apply { this.alpha = alpha.coerceIn(0f, 1f) }
        canvas.saveLayer(Rect(-10_000f, -10_000f, 10_000f, 10_000f), paint)
        scope.block()
        canvas.restore()
    }
}

/**
 * The line's base (dim) text, with syllables that haven't started yet drawn blurred.
 * Once a syllable starts it cross-fades to sharp.
 */
private fun DrawScope.drawBaseWithUnsungBlur(
    layout: TextLayoutResult,
    geo: KaraokeGeo,
    pos: Long,
    fontPx: Float,
    blurLayer: GraphicsLayer,
    drawBase: () -> Unit
) {
    val sharp = Path()
    val blurred = Path()
    var sharpCount = 0
    var blurredCount = 0
    val fading = ArrayList<Pair<Slot, Float>>()

    for (slot in geo.slots) {
        val t = ((pos - slot.unit.startMs).toFloat() / UnsungFadeMs).coerceIn(0f, 1f)
        when {
            t >= 1f -> { sharp.addRect(slot.rect); sharpCount++ }
            t <= 0f -> { blurred.addRect(slot.rect); blurredCount++ }
            else -> fading += slot to t
        }
    }

    if (sharpCount > 0) clipPath(sharp) { drawBase() }

    if (blurredCount > 0 || fading.isNotEmpty()) {
        // Capture the text into a layer with spare room around it so the blur halo is never cut off
        val blurPx = (fontPx * 0.085f).coerceIn(3f, 12f)
        val m = ceil(blurPx * 3f).toInt()
        blurLayer.renderEffect = BlurEffect(blurPx, blurPx, TileMode.Decal)
        blurLayer.record(this, layoutDirection, IntSize(size.width.toInt() + 2 * m, size.height.toInt() + 2 * m)) {
            translate(m.toFloat(), m.toFloat()) { drawBase() }
        }
        blurLayer.topLeft = IntOffset(-m, -m)

        if (blurredCount > 0) clipPath(blurred) { drawLayer(blurLayer) }

        for ((slot, t) in fading) {
            val r = slot.rect
            clipRect(r.left, r.top, r.right, r.bottom) {
                withLayerAlpha(1f - t) { drawLayer(blurLayer) }
                withLayerAlpha(t) { drawBase() }
            }
        }
    }
}

/* ─────────────────────────── Long-syllable glow ─────────────────────────── */

/** Syllables held at least this long get the bloom. Shorter ones only get the normal sung glow. */
private const val LongSyllableMs = 700L
/** How long the bloom takes to release after the syllable ends. */
private const val GlowFadeMs = 750L
/** Hold time over which the bloom reaches full size / strength. */
private const val GlowFullAtMs = 2500L

private fun smoothstep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Bloom on held syllables (modern streaming UI style).
 *  • Two tight layers (a bright core and a slightly wider edge glow) that hug the letter shapes.
 *  • It swells while the note is held (longer notes get bigger and brighter), breathes gently,
 *    then releases smoothly once the syllable ends.
 *  • The syllable is drawn from its own pre-measured text, so there is no clipping box, and
 *    like the sweep it only exists behind the soft sweep edge.
 * Only drawn for light ink (dark theme).
 */
private fun DrawScope.drawLongSyllableGlow(
    layout: TextLayoutResult,
    units: List<UnitGeo>,
    pos: Long,
    lit: Color,
    fontPx: Float
) {
    if (lit.luminance() < 0.5f || lit.alpha <= 0.01f) return
    val feather = (fontPx * 0.35f).coerceAtLeast(8f)
    val litClear = lit.copy(alpha = 0f)

    for (u in units) {
        val glow = u.glow ?: continue
        if (pos < u.startMs) continue
        val dur = u.endMs - u.startMs
        val held = pos <= u.endMs

        // How "long" this note is: 0 at the threshold, 1 at GlowFullAtMs
        val longness = smoothstep((dur - LongSyllableMs).toFloat() / (GlowFullAtMs - LongSyllableMs).toFloat())

        // Swell: quick pop-in, then keeps growing toward the end of the note
        val sinceStart = (pos - u.startMs).toFloat()
        val popIn = smoothstep(sinceStart / 450f)
        val swell = 0.55f + 0.45f * smoothstep(sinceStart / dur.toFloat())
        // Release: smooth fade once the note is over
        val release = if (held) 1f else 1f - smoothstep((pos - u.endMs).toFloat() / GlowFadeMs)
        val intensity = popIn * swell * release
        if (intensity <= 0.01f) continue

        // Gentle breathing while the note is held
        val breath = if (held) 1f + 0.10f * sin(pos / 850f * 2f * PI.toFloat()) else 1f

        val amp = 0.40f + 0.60f * longness
        // Kept tight on purpose: the glow hugs the letter edges and never turns into a haze
        val bloomRadius = fontPx * (0.13f + 0.09f * longness) * (0.6f + 0.4f * intensity)
        val coreRadius = fontPx * (0.05f + 0.03f * longness) * (0.7f + 0.3f * intensity)
        val bloomAlpha = (0.50f * amp * intensity * breath).coerceIn(0f, 1f)
        val coreAlpha = (0.80f * amp * intensity).coerceIn(0f, 1f)

        val bloom = Shadow(color = lit.copy(alpha = bloomAlpha), offset = Offset.Zero, blurRadius = bloomRadius)
        val core = Shadow(color = lit.copy(alpha = coreAlpha), offset = Offset.Zero, blurRadius = coreRadius)

        val seg = u.segs[0]
        val topLeft = Offset(seg.left, layout.getLineTop(seg.row))
        val p = unitProgress(u, pos)

        if (p >= 1f) {
            drawText(textLayoutResult = glow, color = lit, topLeft = topLeft, shadow = bloom)
            drawText(textLayoutResult = glow, color = lit, topLeft = topLeft, shadow = core)
        } else {
            val edge = p * (seg.right - seg.left)
            val brush = Brush.horizontalGradient(
                0.0f to lit,
                0.65f to lit,
                1.0f to litClear,
                startX = edge - feather,
                endX = edge + feather
            )
            drawText(textLayoutResult = glow, brush = brush, topLeft = topLeft, alpha = 1f, shadow = bloom)
            drawText(textLayoutResult = glow, brush = brush, topLeft = topLeft, alpha = 1f, shadow = core)
        }
    }
}
