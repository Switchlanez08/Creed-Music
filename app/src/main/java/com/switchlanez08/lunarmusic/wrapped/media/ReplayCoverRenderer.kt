package com.switchlanez08.lunarmusic.wrapped.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.switchlanez08.lunarmusic.wrapped.model.WrappedTab
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

private val MonthlyGradientPalettes: List<List<Color>> = listOf(
    listOf(Color(0xFFE6B432), Color(0xFF7BC485), Color(0xFFF39C38)), // Amber / Sage / Tangerine
    listOf(Color(0xFF3A7BD5), Color(0xFF00D2FF), Color(0xFF6A82FB)), // Ocean / Sky / Periwinkle
    listOf(Color(0xFFFF5F6D), Color(0xFFFFC371), Color(0xFFFF758C)), // Coral / Peach / Rose
    listOf(Color(0xFF8E2DE2), Color(0xFF4A00E0), Color(0xFFDA22FF)), // Violet / Indigo / Magenta
    listOf(Color(0xFF11998E), Color(0xFF38EF7D), Color(0xFF1CB5E0)), // Emerald / Mint / Cyan
    listOf(Color(0xFFF7971E), Color(0xFFFFD200), Color(0xFFFF512F)), // Marigold / Gold / Sunset
    listOf(Color(0xFFEC008C), Color(0xFFFC6767), Color(0xFFFF8E53)), // Fuchsia / Salmon / Warm Orange
    listOf(Color(0xFF00B4DB), Color(0xFF0083B0), Color(0xFF43CEA2)), // Cerulean / Deep Teal / Seafoam
    listOf(Color(0xFFB24592), Color(0xFFF15F79), Color(0xFFFF9A9E)), // Plum / Flamingo / Blush
    listOf(Color(0xFF56AB2F), Color(0xFFA8E063), Color(0xFF2BC0E4)), // Forest / Lime / Aqua
    listOf(Color(0xFFFC466B), Color(0xFF3F5EFB), Color(0xFF9D50BB)), // Crimson / Electric Blue / Orchid
    listOf(Color(0xFFFF8008), Color(0xFFFFC837), Color(0xFFEE0979))  // Tangerine / Sunburst / Ruby
)

fun replayGradientColorsFor(tab: WrappedTab, date: LocalDate = LocalDate.now()): List<Color> {
    val monthSeed = date.year.toLong() * 100L + date.monthValue.toLong()
    val rng = Random(monthSeed)
    val shuffled = MonthlyGradientPalettes.shuffled(rng)
    return when (tab) {
        WrappedTab.MONTH -> shuffled[0]
        WrappedTab.ALL_TIME -> shuffled[1]
        WrappedTab.YEAR -> shuffled[2]
    }
}

fun renderReplayCoverPng(
    tab: WrappedTab,
    date: LocalDate,
    heroBigText: String
): ByteArray {
    val size = 1000
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val colors = replayGradientColorsFor(tab, date)
    val c0 = colors.getOrElse(0) { Color(0xFFFF8008) }.toArgb()
    val c1 = colors.getOrElse(1) { Color(0xFFFFC837) }.toArgb()
    val c2 = colors.getOrElse(2) { Color(0xFFEE0979) }.toArgb()
    val deepBase = lerp(colors.getOrElse(0) { Color(0xFFFF8008) }, Color.Black, 0.38f).toArgb()

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.shader = LinearGradient(
        0f, 0f, size.toFloat(), size.toFloat(),
        intArrayOf(deepBase, c0, c2),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)

    paint.shader = RadialGradient(
        size * 0.28f, size * 0.30f, size * 0.68f,
        intArrayOf(c2, android.graphics.Color.TRANSPARENT),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawCircle(size * 0.28f, size * 0.30f, size * 0.68f, paint)

    paint.shader = RadialGradient(
        size * 0.72f, size * 0.68f, size * 0.64f,
        intArrayOf(c1, android.graphics.Color.TRANSPARENT),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawCircle(size * 0.72f, size * 0.68f, size * 0.64f, paint)

    paint.shader = RadialGradient(
        size * 0.50f, size * 0.42f, size * 0.55f,
        intArrayOf(android.graphics.Color.argb(66, 255, 255, 255), android.graphics.Color.TRANSPARENT),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawCircle(size * 0.50f, size * 0.42f, size * 0.55f, paint)
    paint.shader = null

    val kickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(230, 255, 255, 255)
        textSize = 62f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("Replay", 76f, 136f, kickerPaint)

    val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textSize = when (tab) {
            WrappedTab.YEAR -> 340f
            WrappedTab.ALL_TIME -> 195f
            WrappedTab.MONTH -> if (heroBigText.length >= 8) 145f else 185f
        }
    }
    val fm = heroPaint.fontMetrics
    val centerY = size * 0.54f - (fm.ascent + fm.descent) / 2f
    canvas.drawText(heroBigText, size / 2f, centerY, heroPaint)

    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
    bmp.recycle()
    return out.toByteArray()
}

@Composable
fun AnimatedReplayCover(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    fadeToColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val c0 = colors.getOrElse(0) { Color(0xFFFF8008) }
    val c1 = colors.getOrElse(1) { Color(0xFFFFC837) }
    val c2 = colors.getOrElse(2) { Color(0xFFEE0979) }
    val deepBase = lerp(c0, Color.Black, 0.38f)

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        )
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val elapsedSecState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        var lastTickNanos = -1L
        val baseOffsetSec = elapsedSecState.floatValue
        var startNanos = -1L
        while (true) {
            withFrameNanos { nowNanos ->
                if (startNanos < 0L) startNanos = nowNanos
                if (lastTickNanos < 0L || nowNanos - lastTickNanos >= 33_000_000L) {
                    lastTickNanos = nowNanos
                    elapsedSecState.floatValue = baseOffsetSec + ((nowNanos - startNanos) / 1_000_000_000.0).toFloat()
                }
            }
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .drawBehind {
                val elapsedSec = elapsedSecState.floatValue
                val phase1 = elapsedSec * 1.15f
                val phase2 = -elapsedSec * 0.85f
                val pulse = 1f + 0.18f * sin(elapsedSec * 1.5f)
                val w = size.width
                val h = size.height
                val maxDim = maxOf(w, h).coerceAtLeast(1f)

                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(deepBase, c0, c2),
                        start = Offset(
                            x = w * (0.15f + 0.35f * cos(phase1)),
                            y = h * (0.10f + 0.20f * sin(phase1))
                        ),
                        end = Offset(
                            x = w * (0.85f + 0.35f * sin(phase1)),
                            y = h * (0.90f + 0.20f * cos(phase1))
                        )
                    )
                )

                val orb1Center = Offset(
                    x = w * (0.28f + 0.42f * cos(phase1)),
                    y = h * (0.30f + 0.36f * sin(phase1))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c2.copy(alpha = 0.92f), c2.copy(alpha = 0f)),
                        center = orb1Center,
                        radius = maxDim * 0.68f * pulse
                    ),
                    center = orb1Center,
                    radius = maxDim * 0.68f * pulse
                )

                val orb2Center = Offset(
                    x = w * (0.72f + 0.40f * cos(phase2)),
                    y = h * (0.68f + 0.36f * sin(phase2))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c1.copy(alpha = 0.90f), c1.copy(alpha = 0f)),
                        center = orb2Center,
                        radius = maxDim * 0.64f * (2f - pulse)
                    ),
                    center = orb2Center,
                    radius = maxDim * 0.64f * (2f - pulse)
                )

                val sheenCenter = Offset(
                    x = w * (0.50f + 0.44f * sin(phase1 * 0.8f)),
                    y = h * (0.45f + 0.38f * cos(phase2 * 0.8f))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.26f), Color.Transparent),
                        center = sheenCenter,
                        radius = maxDim * 0.55f
                    ),
                    center = sheenCenter,
                    radius = maxDim * 0.55f
                )

                if (fadeToColor != null) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.50f to fadeToColor.copy(alpha = 0.18f),
                            0.76f to fadeToColor.copy(alpha = 0.78f),
                            0.92f to fadeToColor,
                            1.0f to fadeToColor
                        )
                    )
                }
            }
    ) {
        content()
    }
}
