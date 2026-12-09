package com.creed.music

import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.creed.music.ui.theme.AppColors
import com.creed.music.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class NowPlayingAdaptiveGradient(
    val isActive: Boolean,
    val topColor: Color,
    val middleColor: Color,
    val bottomColor: Color,
    val ink: Color,
    val softInk: Color,
    val faintInk: Color,
    val pillFill: Color
)

private object ArtworkColorCache {
    private val detailCache = LinkedHashMap<String, AppColors>()
    private val nowPlayingCache = LinkedHashMap<String, Triple<Color, Color, Color>>()

    fun getDetail(url: String): AppColors? = synchronized(detailCache) { detailCache[url] }
    fun putDetail(url: String, colors: AppColors) = synchronized(detailCache) {
        if (detailCache.size > 120) detailCache.remove(detailCache.keys.first())
        detailCache[url] = colors
    }

    fun getNowPlaying(url: String): Triple<Color, Color, Color>? =
        synchronized(nowPlayingCache) { nowPlayingCache[url] }

    fun putNowPlaying(url: String, triple: Triple<Color, Color, Color>) =
        synchronized(nowPlayingCache) {
            if (nowPlayingCache.size > 120) nowPlayingCache.remove(nowPlayingCache.keys.first())
            nowPlayingCache[url] = triple
        }
}

object ActiveScreenTheme {
    var activeTopUrl by mutableStateOf<String?>(null)
    val colorsByUrl = androidx.compose.runtime.mutableStateMapOf<String, AppColors>()
}

private suspend fun loadSmallBitmap(context: android.content.Context, url: String): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val request = ImageRequest.Builder(context)
                .data(url)
                .size(160, 160)
                .allowHardware(false)
                .build()
            val result = Coil.imageLoader(context).execute(request)
            (result as? SuccessResult)?.drawable?.toBitmap(width = 160, height = 160)
        }.getOrNull()
    }

private fun clampDetailHsl(argb: Int): AppColors {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    val hue = hsl[0]
    val sat = hsl[1]
    val light = hsl[2]

    // Only ultra-bright near-white covers use a light pastel surface;
    // normal & bright photos clamp into a rich mid-dark band so white logos & text pop.
    val isUltraLightCover = light >= 0.86f && sat <= 0.12f
    return if (isUltraLightCover) {
        val mappedSat = sat.coerceIn(0.03f, 0.10f)
        val mappedLight = light.coerceIn(0.88f, 0.93f)
        val bg = Color(ColorUtils.HSLToColor(floatArrayOf(hue, mappedSat, mappedLight)))
        val card = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (mappedSat * 0.9f), (mappedLight - 0.05f))))
        val bar = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (mappedSat * 0.9f), (mappedLight - 0.03f)))).copy(alpha = 0.98f)
        val ink = Color(0xFF1C1C1E)
        AppColors(
            isOledDark = false,
            background = bg,
            surface = bg,
            surfaceCard = ink.copy(alpha = 0.07f),
            surfaceGrouped = card,
            floatingBar = bar,
            pillFill = ink.copy(alpha = 0.09f),
            ink = ink,
            softInk = ink.copy(alpha = 0.68f),
            faintInk = ink.copy(alpha = 0.50f),
            border = ink.copy(alpha = 0.12f),
            divider = ink.copy(alpha = 0.10f),
            accent = ink,
            onAccent = Color.White
        )
    } else {
        val mappedSat = if (sat < 0.06f) sat else sat.coerceIn(0.18f, 0.48f)
        val mappedLight = light.coerceIn(0.26f, 0.36f)
        val bg = Color(ColorUtils.HSLToColor(floatArrayOf(hue, mappedSat, mappedLight)))
        val card = Color(ColorUtils.HSLToColor(floatArrayOf(hue, mappedSat, (mappedLight - 0.04f).coerceAtLeast(0.16f))))
        val bar = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (mappedSat * 0.85f), (mappedLight - 0.07f).coerceAtLeast(0.14f)))).copy(alpha = 0.98f)
        val ink = Color.White
        AppColors(
            isOledDark = true,
            background = bg,
            surface = bg,
            surfaceCard = ink.copy(alpha = 0.13f),
            surfaceGrouped = card,
            floatingBar = bar,
            pillFill = ink.copy(alpha = 0.16f),
            ink = ink,
            softInk = ink.copy(alpha = 0.78f),
            faintInk = ink.copy(alpha = 0.56f),
            border = ink.copy(alpha = 0.18f),
            divider = ink.copy(alpha = 0.14f),
            accent = Color.White,
            onAccent = bg
        )
    }
}

private fun pickUnifiedPrimaryRgb(palette: Palette): Int {
    val maxPop = palette.swatches.maxOfOrNull { it.population }?.coerceAtLeast(1) ?: 1
    // Balance population (what your eye sees most) with moderate saturation preference,
    // while penalizing near-black borders (like the black bars on Loodi) and pure white backgrounds.
    val best = palette.swatches
        .filter { it.population >= maxPop * 0.05f }
        .maxByOrNull { swatch ->
            val sat = swatch.hsl[1]
            val light = swatch.hsl[2]
            val popRatio = swatch.population.toFloat() / maxPop.toFloat()
            val borderPenalty = when {
                light < 0.09f -> 0.12f   // Ignore black letterbox bars
                light > 0.92f -> 0.20f   // Ignore white margins
                else -> 1.0f
            }
            (popRatio * 1.8f + sat * 1.1f) * borderPenalty
        }
        ?: palette.dominantSwatch
        ?: palette.vibrantSwatch
        ?: palette.mutedSwatch

    return best?.rgb ?: Color(0xFF1E293B).toArgb()
}

private fun buildUnifiedNowPlayingGradient(primaryArgb: Int): Triple<Color, Color, Color> {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(primaryArgb, hsl)
    val hue = hsl[0]
    val rawSat = hsl[1]
    val rawLight = hsl[2]

    // Ultra-bright near-white covers get a clean luminous light gradient matching Detail pages
    if (rawLight >= 0.86f && rawSat <= 0.12f) {
        val sat = rawSat.coerceIn(0.03f, 0.10f)
        val top = Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.93f)))
        val mid = Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.89f)))
        val bot = Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.84f)))
        return Triple(top, mid, bot)
    }

    // Same hue from top to bottom (no clashing brown/orange bottom), centered around Detail's 0.31f lightness
    val baseSat = if (rawSat < 0.06f) rawSat else rawSat.coerceIn(0.32f, 0.62f)
    val top = Color(ColorUtils.HSLToColor(floatArrayOf(hue, baseSat, 0.37f)))
    val mid = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (baseSat * 0.94f).coerceIn(0f, 0.60f), 0.29f)))
    val bot = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (baseSat * 0.86f).coerceIn(0f, 0.56f), 0.20f)))
    return Triple(top, mid, bot)
}

@Composable
fun rememberDetailAdaptiveColors(imageUrl: String?): AppColors {
    val baseColors = AppTheme.colors
    val context = LocalContext.current
    if (!AppSettingsManager.adaptiveBackgroundEnabled || imageUrl.isNullOrBlank()) {
        return baseColors
    }

    var extracted by remember(imageUrl) { mutableStateOf(ArtworkColorCache.getDetail(imageUrl)) }

    LaunchedEffect(imageUrl) {
        if (extracted != null) return@LaunchedEffect
        val bmp = loadSmallBitmap(context, imageUrl) ?: return@LaunchedEffect
        val palette = withContext(Dispatchers.Default) {
            Palette.from(bmp).maximumColorCount(24).clearFilters().generate()
        }
        val primaryRgb = pickUnifiedPrimaryRgb(palette)
        val mapped = clampDetailHsl(primaryRgb)
        ArtworkColorCache.putDetail(imageUrl, mapped)
        extracted = mapped
    }

    val target = extracted ?: baseColors
    val bg by animateColorAsState(target.background, tween(420), label = "detail_bg")
    val ink by animateColorAsState(target.ink, tween(420), label = "detail_ink")
    val floatingBar by animateColorAsState(target.floatingBar, tween(420), label = "detail_floating")
    val resolved = target.copy(
        background = bg,
        surface = bg,
        ink = ink,
        floatingBar = floatingBar
    )
    androidx.compose.runtime.SideEffect {
        if (extracted != null) {
            ActiveScreenTheme.colorsByUrl[imageUrl] = resolved
        } else {
            ActiveScreenTheme.colorsByUrl.remove(imageUrl)
        }
    }
    return resolved
}

@Composable
fun rememberNowPlayingAdaptiveGradient(imageUrl: String?): NowPlayingAdaptiveGradient {
    val baseColors = AppTheme.colors
    val context = LocalContext.current
    val isAdaptive = AppSettingsManager.adaptiveBackgroundEnabled && !imageUrl.isNullOrBlank()
    if (!isAdaptive) {
        return NowPlayingAdaptiveGradient(
            isActive = false,
            topColor = baseColors.background,
            middleColor = baseColors.background,
            bottomColor = baseColors.background,
            ink = baseColors.ink,
            softInk = baseColors.softInk,
            faintInk = baseColors.faintInk,
            pillFill = baseColors.pillFill
        )
    }

    val nonNullUrl = imageUrl ?: ""

    var stops by remember(nonNullUrl) { mutableStateOf(ArtworkColorCache.getNowPlaying(nonNullUrl)) }

    LaunchedEffect(nonNullUrl) {
        if (stops != null) return@LaunchedEffect
        val bmp = loadSmallBitmap(context, nonNullUrl) ?: return@LaunchedEffect
        val palette = withContext(Dispatchers.Default) {
            Palette.from(bmp).maximumColorCount(24).clearFilters().generate()
        }

        val primaryRgb = pickUnifiedPrimaryRgb(palette)
        val triple = buildUnifiedNowPlayingGradient(primaryRgb)
        ArtworkColorCache.putNowPlaying(nonNullUrl, triple)
        stops = triple
    }

    val defaultTop = Color(0xFF1C1C1E)
    val defaultMid = Color(0xFF141416)
    val defaultBot = Color(0xFF0D0D0F)

    val topAnim by animateColorAsState(stops?.first ?: defaultTop, tween(650), label = "np_top")
    val midAnim by animateColorAsState(stops?.second ?: defaultMid, tween(650), label = "np_mid")
    val botAnim by animateColorAsState(stops?.third ?: defaultBot, tween(650), label = "np_bot")

    val isLightBg = ColorUtils.calculateLuminance(midAnim.toArgb()) > 0.55
    val activeInk = if (isLightBg) Color(0xFF1C1C1E) else Color.White

    return NowPlayingAdaptiveGradient(
        isActive = true,
        topColor = topAnim,
        middleColor = midAnim,
        bottomColor = botAnim,
        ink = activeInk,
        softInk = activeInk.copy(alpha = if (isLightBg) 0.68f else 0.76f),
        faintInk = activeInk.copy(alpha = if (isLightBg) 0.48f else 0.54f),
        pillFill = activeInk.copy(alpha = if (isLightBg) 0.09f else 0.16f)
    )
}