package com.switchlanez08.lunarmusic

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
import com.switchlanez08.lunarmusic.ui.theme.AppColors
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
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
                .size(100, 100)
                .allowHardware(false)
                .build()
            val result = Coil.imageLoader(context).execute(request)
            (result as? SuccessResult)?.drawable?.toBitmap(width = 100, height = 100)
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
        // Any saturation below 0.14f is visually grayscale/neutral (prevents B&W photos from turning green/olive)
        val isNeutral = sat < 0.14f
        val mappedSat = if (isNeutral) 0f else sat.coerceIn(0.20f, 0.48f)
        // Keep predominantly black covers (like Dr. Dre 2001) deep charcoal instead of washed-out grey
        val mappedLight = when {
            light < 0.14f && isNeutral -> 0.13f
            light < 0.16f -> light.coerceIn(0.16f, 0.24f)
            else -> light.coerceIn(0.25f, 0.34f)
        }
        val bg = Color(ColorUtils.HSLToColor(floatArrayOf(hue, mappedSat, mappedLight)))
        val card = Color(ColorUtils.HSLToColor(floatArrayOf(hue, mappedSat, (mappedLight - 0.04f).coerceAtLeast(0.10f))))
        val bar = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (mappedSat * 0.85f), (mappedLight - 0.06f).coerceAtLeast(0.09f)))).copy(alpha = 0.98f)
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
    val totalPop = palette.swatches.sumOf { it.population }.coerceAtLeast(1)
    val maxPop = palette.swatches.maxOfOrNull { it.population }?.coerceAtLeast(1) ?: 1

    val blackPop = palette.swatches.filter { it.hsl[2] < 0.12f }.sumOf { it.population }
    val isPredominantlyBlack = blackPop.toFloat() / totalPop.toFloat() >= 0.72f

    // Look for genuinely chromatic swatches (sat >= 0.16f) first so real colors (like DAMN. red or STATIC crimson)
    // beat white shirts / grey concrete, without amplifying tiny JPEG compression noise.
    val bestChromatic = palette.swatches
        .filter { it.population >= maxPop * 0.04f && it.hsl[1] >= 0.16f && it.hsl[2] in 0.10f..0.88f }
        .maxByOrNull { swatch ->
            val sat = swatch.hsl[1]
            val popRatio = swatch.population.toFloat() / maxPop.toFloat()
            popRatio * 1.6f + sat * 1.5f
        }

    // If the cover is 72%+ pure black (e.g. Dr. Dre 2001) and only has tiny accent pixels, keep it deep charcoal
    if (isPredominantlyBlack && (bestChromatic == null || bestChromatic.population < totalPop * 0.12f)) {
        return Color(0xFF161618).toArgb()
    }

    if (bestChromatic != null) {
        return bestChromatic.rgb
    }

    // Monochrome / grayscale cover (e.g. OCTANE): return true neutral charcoal (sat = 0) so it never tints green
    val dominantLight = palette.dominantSwatch?.hsl?.get(2) ?: 0.22f
    if (dominantLight >= 0.86f) {
        return Color(0xFFECECEE).toArgb()
    }
    val neutralL = dominantLight.coerceIn(0.14f, 0.26f)
    return ColorUtils.HSLToColor(floatArrayOf(0f, 0f, neutralL))
}

private fun buildUnifiedNowPlayingGradient(primaryArgb: Int): Triple<Color, Color, Color> {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(primaryArgb, hsl)
    val hue = hsl[0]
    val rawSat = hsl[1]
    val rawLight = hsl[2]

    // Ultra-bright near-white covers get a clean luminous light gradient matching Detail pages
    if (rawLight >= 0.86f && rawSat <= 0.12f) {
        val sat = rawSat.coerceIn(0.0f, 0.08f)
        val top = Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.93f)))
        val mid = Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.89f)))
        val bot = Color(ColorUtils.HSLToColor(floatArrayOf(hue, sat, 0.84f)))
        return Triple(top, mid, bot)
    }

    val isNeutral = rawSat < 0.14f
    val baseSat = if (isNeutral) 0f else rawSat.coerceIn(0.28f, 0.60f)
    val topL = if (rawLight < 0.15f && isNeutral) 0.18f else 0.36f
    val midL = if (rawLight < 0.15f && isNeutral) 0.13f else 0.28f
    val botL = if (rawLight < 0.15f && isNeutral) 0.09f else 0.19f

    val top = Color(ColorUtils.HSLToColor(floatArrayOf(hue, baseSat, topL)))
    val mid = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (baseSat * 0.94f).coerceIn(0f, 0.58f), midL)))
    val bot = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (baseSat * 0.86f).coerceIn(0f, 0.54f), botL)))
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
            Palette.from(bmp).maximumColorCount(16).clearFilters().generate()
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
            Palette.from(bmp).maximumColorCount(16).clearFilters().generate()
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