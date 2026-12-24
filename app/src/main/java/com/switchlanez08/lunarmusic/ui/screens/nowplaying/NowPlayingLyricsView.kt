package com.switchlanez08.lunarmusic.ui.screens.nowplaying

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.TextUnit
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
import com.switchlanez08.lunarmusic.PlayerManager
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

/** Kept outside the composable so the choice carries across songs and screen changes (until the app process ends). */
private object LyricsLanguagePrefs {
    var showPronunciation by mutableStateOf(false)
    var showTranslation by mutableStateOf(false)
    var hideOriginal by mutableStateOf(false)
}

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
    val isCasting = com.switchlanez08.lunarmusic.PcCastManager.isConnected
    var livePosMs by remember { mutableLongStateOf(PlayerManager.currentPositionMs) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var isLifecycleStarted by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, _ ->
            isLifecycleStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isPlaying, isCasting, isLifecycleStarted) {
        if (!isPlaying || !isLifecycleStarted) {
            // Keep polling while paused so seeks from anywhere move the highlight
            while (true) {
                livePosMs = if (com.switchlanez08.lunarmusic.PcCastManager.isConnected) {
                    com.switchlanez08.lunarmusic.PcCastManager.remotePositionMs
                } else {
                    PlayerManager.exoPlayer?.currentPosition ?: PlayerManager.currentPositionMs
                }
                if (!isLifecycleStarted) return@LaunchedEffect
                delay(200L)
            }
        }
        while (true) {
            withFrameNanos {
                val rawPos = if (com.switchlanez08.lunarmusic.PcCastManager.isConnected) {
                    com.switchlanez08.lunarmusic.PcCastManager.interpolatedRemotePositionMs()
                } else {
                    PlayerManager.exoPlayer?.currentPosition ?: PlayerManager.currentPositionMs
                }
                if (kotlin.math.abs(rawPos - livePosMs) >= 25L || livePosMs - rawPos > 100L) {
                    livePosMs = rawPos
                }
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

    // For each line: when the instrumental break before it began, or -1 if there is none
    val gapStarts = remember(lyrics, ends) {
        var sungUntil = 0L
        LongArray(lyrics.size) { i ->
            val gap = if (lyrics[i].startMs - sungUntil >= MinBreakMs) sungUntil else -1L
            if (ends[i] != Long.MAX_VALUE) sungUntil = maxOf(sungUntil, ends[i])
            gap
        }
    }

    // 220ms pre-roll so the scroll glides smoothly into place right as the vocal begins.
    // During a break, focus moves to the upcoming line, which is where the dots are.
    val focusIdx by remember(lyrics) {
        derivedStateOf {
            val breakIdx = lyrics.indices.firstOrNull {
                gapStarts[it] >= 0L && livePosMs >= gapStarts[it] && livePosMs < lyrics[it].startMs
            }
            breakIdx ?: lyrics.indexOfLast { !it.isBackground && it.startMs <= (livePosMs + 220L) }
        }
    }

    var languageMenuExpanded by remember { mutableStateOf(false) }

    // True from the moment the user drags until 3s after the list comes to rest
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var userBrowsing by remember(lyrics) { mutableStateOf(false) }
    LaunchedEffect(isDragged) {
        if (isDragged) {
            languageMenuExpanded = false
            userBrowsing = true
        } else if (userBrowsing) {
            snapshotFlow { listState.isScrollInProgress }.first { !it }
            delay(ResumeScrollDelayMs)
            userBrowsing = false
        }
    }

    LaunchedEffect(focusIdx, userBrowsing) {
        if (focusIdx >= 0 && !userBrowsing) {
            val previous = lyrics.getOrNull(focusIdx - 1)
            val previousShowing = previous != null && previous.isBackground &&
                    livePosMs + 220L >= previous.startMs && livePosMs < ends[focusIdx - 1]
            val target = if (previousShowing) focusIdx - 1 else focusIdx
            val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }
            if (visibleItem != null) {
                listState.animateScrollBy(
                    value = visibleItem.offset.toFloat(),
                    animationSpec = spring(dampingRatio = 0.92f, stiffness = 115f)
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

    val hasPronunciation = remember(lyrics) { lyrics.any { !it.pronunciationText.isNullOrBlank() } }
    val hasTranslation = remember(lyrics) { lyrics.any { !it.translation.isNullOrBlank() } }
    val showLanguageMenuButton = hasPronunciation || hasTranslation

    val prefs = LyricsLanguagePrefs
    val showPronunciation = prefs.showPronunciation
    val showTranslation = prefs.showTranslation
    val hideOriginal = prefs.hideOriginal

    val effectiveShowPronunciation = showPronunciation && hasPronunciation
    val effectiveShowTranslation = showTranslation && hasTranslation
    val effectiveHideOriginal = hideOriginal && (effectiveShowPronunciation || effectiveShowTranslation)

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
                val inBreak by remember(line) {
                    derivedStateOf {
                        gapStarts[index] >= 0L && livePosMs >= gapStarts[index] && livePosMs < line.startMs
                    }
                }
                val showLine by remember(line) {
                    derivedStateOf {
                        !line.isBackground || (livePosMs + 220L >= line.startMs && livePosMs < ends[index])
                    }
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = inBreak,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        BreakDots(
                            startMs = gapStarts[index],
                            endMs = line.startMs,
                            currentPosProvider = { livePosMs }
                        )
                    }
                    AnimatedVisibility(
                        visible = showLine,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        LyricLineItem(
                            line = line,
                            endMs = ends[index],
                            currentPosProvider = { livePosMs },
                            signedOffset = if (focus < 0) index + 1 else index - focus,
                            blurEnabled = !userBrowsing,
                            showPronunciation = effectiveShowPronunciation,
                            showTranslation = effectiveShowTranslation,
                            hideOriginal = effectiveHideOriginal,
                            onClick = {
                                if (durationMs > 0L) {
                                    // +2ms so float rounding can't land just before the line
                                    PlayerManager.seekToFraction(((line.startMs + 2L).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f))
                                    livePosMs = line.startMs
                                    userBrowsing = false
                                }
                            }
                        )
                    }
                }
            }
        }

        if (showLanguageMenuButton) {
            val iconInk = if (AppTheme.colors.isOledDark) Color.White else Color.Black
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = HPad, bottom = 20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnimatedVisibility(
                        visible = languageMenuExpanded,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (hasTranslation) {
                                LanguagePill("Translation", showTranslation, iconInk) {
                                    val next = !showTranslation
                                    prefs.showTranslation = next
                                    if (!next && !showPronunciation) prefs.hideOriginal = false
                                }
                            }
                            if (hasPronunciation) {
                                LanguagePill("Pronunciation", showPronunciation, iconInk) {
                                    val next = !showPronunciation
                                    prefs.showPronunciation = next
                                    if (!next && !showTranslation) prefs.hideOriginal = false
                                }
                            }
                            LanguagePill("Hide original", effectiveHideOriginal, iconInk) {
                                val nextHide = !effectiveHideOriginal
                                prefs.hideOriginal = nextHide
                                if (nextHide && !effectiveShowPronunciation && !effectiveShowTranslation) {
                                    if (hasPronunciation) prefs.showPronunciation = true
                                    else if (hasTranslation) prefs.showTranslation = true
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = { languageMenuExpanded = !languageMenuExpanded },
                        modifier = Modifier
                            .size(40.dp)
                            .background(ScreenBackground, CircleShape)
                            .border(1.dp, iconInk.copy(alpha = 0.16f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = "Pronunciation and Translation",
                            tint = if (effectiveShowPronunciation || effectiveShowTranslation) {
                                iconInk
                            } else {
                                iconInk.copy(alpha = 0.55f)
                            }
                        )
                    }
                }
            }
        }
    }
}

/** A floating toggle in the Now Playing background colour: outlined when off, solid ink when on. */
@Composable
private fun LanguagePill(label: String, checked: Boolean, ink: Color, onClick: () -> Unit) {
    val background = ScreenBackground
    Text(
        text = label,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (checked) background else ink,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (checked) ink else background)
            .border(1.dp, ink.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp)
    )
}

/** Silences at least this long get the dots. */
private const val MinBreakMs = 5000L
private const val ResumeScrollDelayMs = 3000L

/** Three dots that fill in turn over an instrumental break and breathe while it lasts. */
@Composable
private fun BreakDots(startMs: Long, endMs: Long, currentPosProvider: () -> Long) {
    val ink = if (AppTheme.colors.isOledDark) Color.White else Color.Black
    Canvas(modifier = Modifier.fillMaxWidth().height(52.dp)) {
        val pos = currentPosProvider()
        val progress = ((pos - startMs).toFloat() / (endMs - startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
        val breath = 1f + 0.12f * sin((pos - startMs) / 2400f * 2f * PI.toFloat())
        val radius = 6.dp.toPx()
        for (i in 0 until 3) {
            val fill = (progress * 3f - i).coerceIn(0f, 1f)
            drawCircle(
                color = ink.copy(alpha = 0.25f + 0.75f * fill),
                radius = radius * breath,
                center = Offset(radius * 1.5f + i * radius * 3.4f, size.height / 2f)
            )
        }
    }
}

/** Every lyric line rests at this ink level; the lit sweep is painted on top while the line is sung. */
private const val LyricDimAlpha = 0.5f

/** Soft depth blur on inactive lines (Android 12+). Off: re-blurring many moving lines is expensive. */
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
    blurEnabled: Boolean,
    showPronunciation: Boolean,
    showTranslation: Boolean,
    hideOriginal: Boolean,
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
        targetValue = if (isActive) 1.0f else 0.92f,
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
        targetValue = if (isActive || !blurEnabled || !InactiveLineBlurEnabled) 0.dp else (near * 1.1f).dp,
        animationSpec = tween(durationMillis = 380),
        label = "lyric_blur"
    )
    val haptic = LocalHapticFeedback.current
    val fontSize = if (line.isBackground) 20.sp else 32.sp
    val lineHeight = if (line.isBackground) 32.sp else 42.sp

    val promotePronunciation = hideOriginal && showPronunciation && !line.pronunciationText.isNullOrBlank()
    val primaryLine = remember(line, promotePronunciation) {
        if (promotePronunciation) {
            line.copy(
                text = line.pronunciationText!!,
                words = line.pronunciationWords
            )
        } else {
            line
        }
    }

    val originX = when (line.align) {
        LyricAlign.Start -> 0f
        LyricAlign.Center -> 0.5f
        LyricAlign.End -> 1f
    }
    val textAlign = when (line.align) {
        LyricAlign.Start -> TextAlign.Start
        LyricAlign.Center -> TextAlign.Center
        LyricAlign.End -> TextAlign.End
    }

    val lyricInk = if (AppTheme.colors.isOledDark) Color.White else Color.Black

    Column(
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
                top = 12.dp,
                bottom = if (line.isBackground) 6.dp else 16.dp
            )
    ) {
        if (!hideOriginal || promotePronunciation) {
            KaraokeText(
                line = primaryLine,
                endMs = endMs,
                currentPosProvider = currentPosProvider,
                isActive = isActive,
                litAlpha = { litAlpha },
                ink = lyricInk,
                fontSize = fontSize,
                lineHeight = lineHeight,
                fontWeight = FontWeight(900),
                letterSpacing = (-0.5).sp,
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (showPronunciation && !promotePronunciation && !line.pronunciationText.isNullOrBlank()) {
            val pronunciationLine = remember(line) {
                line.copy(text = line.pronunciationText!!, words = line.pronunciationWords)
            }
            KaraokeText(
                line = pronunciationLine,
                endMs = endMs,
                currentPosProvider = currentPosProvider,
                isActive = isActive,
                litAlpha = { litAlpha },
                ink = lyricInk,
                fontSize = if (line.isBackground) 14.sp else 18.sp,
                lineHeight = if (line.isBackground) 20.sp else 25.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
                glow = false,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            )
        }

        if (showTranslation && !line.translation.isNullOrBlank()) {
            val translationOnly = hideOriginal && !promotePronunciation
            Text(
                text = line.translation,
                // Lights up as a whole line: translated words do not map onto the sung syllables
                color = lyricInk.copy(alpha = LyricDimAlpha + 0.35f * litAlpha),
                fontSize = if (translationOnly) 24.sp else 17.sp,
                lineHeight = if (translationOnly) 32.sp else 23.sp,
                fontWeight = if (translationOnly) FontWeight.Bold else FontWeight.SemiBold,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (translationOnly) 0.dp else 4.dp)
            )
        }
    }
}

/** Dim text with the word-timed sweep painted over it. Used for both the lyric and its pronunciation. */
@Composable
private fun KaraokeText(
    line: LyricLine,
    endMs: Long,
    currentPosProvider: () -> Long,
    isActive: Boolean,
    litAlpha: () -> Float,
    ink: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    fontWeight: FontWeight,
    letterSpacing: TextUnit,
    textAlign: TextAlign,
    modifier: Modifier = Modifier,
    glow: Boolean = true
) {
    val textMeasurer = rememberTextMeasurer()
    val blurLayer = rememberGraphicsLayer()
    var textLayout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
    // Where every word really sits on screen. Rebuilt only when the text is (re)laid out.
    val geo = remember(line, endMs, textLayout) {
        textLayout?.let { buildKaraokeGeo(line, endMs, it, textMeasurer) }
    }

    Text(
        text = line.text,
        color = ink.copy(alpha = LyricDimAlpha),
        fontSize = fontSize,
        lineHeight = lineHeight,
        // Keep the full line box so glyph tails never overflow the text bounds
        style = TextStyle(
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None
            )
        ),
        fontWeight = fontWeight,
        letterSpacing = letterSpacing,
        onTextLayout = { textLayout = it },
        textAlign = textAlign,
        // The sweep is painted in the DRAW phase, so playback position never triggers recomposition
        modifier = modifier.drawWithContent {
            val layout = textLayout
            val lit = litAlpha()
            if (layout == null || !(isActive || lit > 0.001f)) {
                drawContent()
                return@drawWithContent
            }
            drawKaraoke(
                layout = layout,
                geo = geo,
                pos = currentPosProvider(),
                lit = ink.copy(alpha = lit),
                fontPx = fontSize.toPx(),
                blurLayer = blurLayer,
                glow = glow,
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

private class KaraokeGeo(val units: List<UnitGeo>, val slots: List<Slot>) {
    /** Right edge of the last word on each visual row, computed once instead of every frame. */
    val rowRight: Map<Int, Float> = units.flatMap { it.segs }
        .groupBy { it.row }
        .mapValues { (_, segs) -> segs.maxOf { it.right } }
}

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
    geo: KaraokeGeo,
    pos: Long,
    lit: Color,
    fontPx: Float,
    glow: Boolean
) {
    val units = geo.units
    val litClear = lit.copy(alpha = 0f)
    val feather = (fontPx * 0.35f).coerceAtLeast(8f)
    // Soft halo around every sung letter. The shadow follows the glyph alpha, so it also
    // fades in along the sweep edge and out with the line. Light ink (light theme) gets none.
    val glowRadius = fontPx * SungGlowRadius
    val glowShadow = if (glow && lit.luminance() >= 0.5f) {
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

        val lastWordRight = geo.rowRight[r] ?: rowRight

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
    glow: Boolean,
    drawBase: () -> Unit
) {
    if (geo == null) {
        drawBase()
        drawText(textLayoutResult = layout, color = lit)
    } else {
        if (UnsungBlurEnabled) drawBaseWithUnsungBlur(layout, geo, pos, fontPx, blurLayer, drawBase) else drawBase()
        drawSweep(layout, geo, pos, lit, fontPx, glow)
        if (glow) drawLongSyllableGlow(layout, geo.units, pos, lit, fontPx)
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
