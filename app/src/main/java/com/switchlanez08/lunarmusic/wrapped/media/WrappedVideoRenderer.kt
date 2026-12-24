package com.switchlanez08.lunarmusic.wrapped.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.view.View
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.switchlanez08.lunarmusic.AnimatedCoverManager
import com.switchlanez08.lunarmusic.AppSettingsManager
import com.switchlanez08.lunarmusic.PlayingTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------------------------------------------------------------------------
// Data the video is drawn from. Plain data only: no composables, no stats classes,
// so the same object feeds both the live preview and the MP4 export.
// ---------------------------------------------------------------------------

data class VideoRankItem(
    val title: String,
    val sub: String,
    /** 0..1, used for bar lengths (top song = 1) */
    val fraction: Float = 1f,
    val art: Bitmap? = null,
    /** Cover image url; when the server has a motion cover (mp4) for it, the export plays it instead of [art]. */
    val motionUrl: String? = null,
    /** Artist logo; drawn in place of [title] when present. */
    val logo: Bitmap? = null
)

data class VideoGenre(val name: String, val percent: Float)

data class WrappedVideoData(
    val headline: String,              // "Wrapped ’26" or "All Time"
    val periodLabel: String,           // "2026", "December", "All time"
    val totalMinutes: Int,
    val minutesPerDay: Int?,           // null for All time
    val artist: VideoRankItem?,
    val artistNote: String = "",       // "#1 out of 312 artists"
    val songs: List<VideoRankItem> = emptyList(),   // top 5
    val album: VideoRankItem? = null,
    val albumNote: String = "",
    val genres: List<VideoGenre> = emptyList(),     // up to 4
    val streakDays: Int = 0,
    val recap: List<VideoRankItem> = emptyList(),   // up to 3 tiles
    /** keys: "artist", "songs", "album", "recap" -> song that plays under those scenes */
    val tracks: Map<String, PlayingTrack?> = emptyMap()
)

// ---------------------------------------------------------------------------
// The renderer. Every scene is a pure function of time, so the exact same
// drawFrame() call produces the live preview and each exported video frame.
// ---------------------------------------------------------------------------

class WrappedVideoRenderer(private val data: WrappedVideoData) {

    // ---- motion covers (export and live preview) ----
    private val motion = ConcurrentHashMap<String, WrappedVideoExporter.MotionCoverSampler>()
    @Volatile private var motionOn = false
    @Volatile private var released = false
    fun isMotionReady(): Boolean = motionOn
    private val prepareMutex = Mutex()
    private val drawLock = Any()

    /**
     * Downloads (or reuses the cached copy of) the motion cover for the top artist, song and album.
     * Covers without an mp4 on the server simply keep their still image. Safe to call from both the
     * live preview and the exporter; repeated calls reuse samplers already opened.
     */
    suspend fun prepareMotion(context: Context) {
        if (released || !AppSettingsManager.animatedArtEnabled) return
        prepareMutex.withLock {
            if (released || !AppSettingsManager.animatedArtEnabled) return
            val urls = buildList {
                data.artist?.motionUrl?.let { add(it) }
                data.album?.motionUrl?.let { add(it) }
            }.distinct()
            for (u in urls) {
                if (released) return
                if (motion.containsKey(u)) continue
                val sampler = WrappedVideoExporter.MotionCoverSampler.openFromServerOrFile(context, u, null)
                    ?: runCatching {
                        AnimatedCoverManager.getCachedMotionCoverFile(context, u)
                    }.getOrNull()?.let { WrappedVideoExporter.MotionCoverSampler.open(it) }
                    ?: continue
                var kept = false
                synchronized(drawLock) {
                    if (!released) {
                        motion[u] = sampler
                        motionOn = true
                        kept = true
                    }
                }
                if (!kept) {
                    sampler.release()
                    return
                }
            }
            motionOn = motion.isNotEmpty()
        }
    }

    /** The frame to draw for [item] at scene time [t]: a motion frame during export, otherwise the still. */
    private fun coverOf(item: VideoRankItem, t: Long): Bitmap? {
        if (!motionOn) return item.art
        val frames = item.motionUrl?.let { motion[it] } ?: return item.art
        return frames.getFrameAtMs(t) ?: item.art
    }

    class Scene(
        val id: String,
        val durationMs: Long,
        val audioKey: String?,
        val draw: (Canvas, Long) -> Unit
    )

    data class AudioSpan(val track: PlayingTrack, val startMs: Long, val lengthMs: Long)

    companion object {
        const val W = 1080f
        const val H = 1920f
        const val TRANSITION_MS = 450L
        private const val FADE_OUT_MS = 400L
    }

    private object Ease {
        fun outCubic(x: Float) = 1f - (1f - x).pow(3)
        fun outExpo(x: Float) = if (x >= 1f) 1f else 1f - 2f.pow(-10f * x)
        fun outBack(x: Float): Float {
            val c1 = 1.70158f
            val c3 = c1 + 1f
            return 1f + c3 * (x - 1f).pow(3) + c1 * (x - 1f).pow(2)
        }
        fun inOutCubic(x: Float) = if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
    }

    // ---- paints and typefaces (reused every frame, nothing allocated in hot paths where avoidable) ----
    private val fmt: NumberFormat = NumberFormat.getIntegerInstance(Locale.US)
    private val black = Typeface.create("sans-serif-black", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val clipPath = Path()
    private val revealPath = Path()
    private val blurCache = HashMap<Bitmap, Bitmap>()
    private val tintCache = HashMap<Bitmap, Int>()

    // ---- small helpers ----
    private fun prog(t: Long, start: Long, dur: Long): Float =
        ((t - start).toFloat() / dur.toFloat()).coerceIn(0f, 1f)

    private fun argb(alpha: Float, color: Int): Int =
        Color.argb((alpha.coerceIn(0f, 1f) * 255f).toInt(), Color.red(color), Color.green(color), Color.blue(color))

    private fun text(
        c: Canvas, s: String, x: Float, y: Float, size: Float,
        color: Int = Color.WHITE, alpha: Float = 1f,
        align: Paint.Align = Paint.Align.LEFT, face: Typeface = black,
        maxW: Float = 0f, spacing: Float = 0f
    ) {
        if (alpha <= 0f || s.isEmpty()) return
        tp.reset()
        tp.isAntiAlias = true
        tp.typeface = face
        tp.textAlign = align
        tp.letterSpacing = spacing
        var sz = size
        tp.textSize = sz
        if (maxW > 0f) {
            while (tp.measureText(s) > maxW && sz > 22f) {
                sz -= 2f
                tp.textSize = sz
            }
        }
        tp.color = argb(alpha, color)
        c.drawText(s, x, y, tp)
    }

    /** Text that slides up out of an invisible line, like a title reveal. */
    private fun revealText(
        c: Canvas, s: String, x: Float, baseline: Float, size: Float, t: Long, startMs: Long,
        align: Paint.Align = Paint.Align.CENTER, face: Typeface = black,
        maxW: Float = 0f, alpha: Float = 1f
    ) {
        val pr = Ease.outCubic(prog(t, startMs, 650))
        if (pr <= 0f) return
        c.save()
        c.clipRect(0f, baseline - size * 1.05f, W, baseline + size * 0.3f)
        text(c, s, x, baseline + (1f - pr) * size * 1.1f, size, alpha = alpha, align = align, face = face, maxW = maxW)
        c.restore()
    }

    private fun fadeIn(t: Long, startMs: Long, dur: Long = 500) = Ease.outCubic(prog(t, startMs, dur))

    private fun cropSrc(b: Bitmap, dstW: Float, dstH: Float): Rect {
        val target = dstW / dstH
        val src = b.width.toFloat() / b.height.toFloat()
        return if (src > target) {
            val w = (b.height * target).toInt().coerceAtLeast(1)
            val l = (b.width - w) / 2
            Rect(l, 0, l + w, b.height)
        } else {
            val h = (b.width / target).toInt().coerceAtLeast(1)
            val tp0 = (b.height - h) / 2
            Rect(0, tp0, b.width, tp0 + h)
        }
    }

    private fun art(c: Canvas, b: Bitmap?, r: RectF, radius: Float, alpha: Float = 1f) {
        if (alpha <= 0f || r.width() < 2f || r.height() < 2f) return
        c.save()
        clipPath.reset()
        clipPath.addRoundRect(r, radius, radius, Path.Direction.CW)
        c.clipPath(clipPath)
        if (b != null) {
            bmpPaint.alpha = (alpha * 255f).toInt()
            c.drawBitmap(b, cropSrc(b, r.width(), r.height()), r, bmpPaint)
        } else {
            fill.shader = null
            fill.color = argb(alpha * 0.18f, Color.WHITE)
            c.drawRect(r, fill)
        }
        c.restore()
    }

    /** Draws [b] scaled to fit inside [box], centred, keeping its aspect ratio. */
    private fun logoFit(c: Canvas, b: Bitmap, box: RectF, alpha: Float) {
        if (alpha <= 0f) return
        val scale = min(box.width() / b.width, box.height() / b.height)
        val w = b.width * scale
        val h = b.height * scale
        val dst = RectF(box.centerX() - w / 2f, box.centerY() - h / 2f, box.centerX() + w / 2f, box.centerY() + h / 2f)
        bmpPaint.alpha = (alpha * 255f).toInt()
        c.drawBitmap(b, null, dst, bmpPaint)
    }

    private fun tintOf(b: Bitmap?): Int {
        if (b == null) return Color.rgb(52, 38, 120)
        return tintCache.getOrPut(b) {
            val px = Bitmap.createScaledBitmap(b, 1, 1, true).getPixel(0, 0)
            val hsv = FloatArray(3)
            Color.colorToHSV(px, hsv)
            hsv[1] = max(hsv[1], 0.5f)
            hsv[2] = 0.55f
            Color.HSVToColor(hsv)
        }
    }

    private fun blurred(b: Bitmap): Bitmap = blurCache.getOrPut(b) {
        val aspect = b.height.toFloat() / b.width.toFloat()
        val mid = Bitmap.createScaledBitmap(b, 144, (144f * aspect).toInt().coerceAtLeast(1), true)
        val small = Bitmap.createScaledBitmap(mid, 36, (36f * aspect).toInt().coerceAtLeast(1), true)
        if (mid !== b && mid !== small) mid.recycle()
        small
    }

    /** Blurred artwork glow with a slow zoom, tinted and darkened so text always reads. */
    private fun backdrop(c: Canvas, art: Bitmap?, t: Long, dur: Long) {
        val tint = tintOf(art)
        c.drawColor(Color.rgb(10, 10, 10))
        if (art != null) {
            val bl = blurred(art)
            val k = 1.25f + 0.15f * (t.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            val w = W * k
            val h = H * k
            val dst = RectF((W - w) / 2f, (H - h) / 2f, (W + w) / 2f, (H + h) / 2f)
            bmpPaint.alpha = 255
            c.drawBitmap(bl, cropSrc(bl, dst.width(), dst.height()), dst, bmpPaint)
        } else {
            c.drawColor(tint)
        }
        fill.shader = LinearGradient(
            0f, 0f, 0f, H,
            intArrayOf(argb(0.30f, tint), argb(0.88f, Color.BLACK)),
            null, Shader.TileMode.CLAMP
        )
        fill.color = Color.WHITE
        c.drawRect(0f, 0f, W, H, fill)
        fill.shader = null
    }

    private fun kicker(c: Canvas, label: String, t: Long) {
        val a = fadeIn(t, 100)
        text(c, label, 80f, 200f - (1f - a) * 30f, 38f, alpha = a * 0.8f, face = medium, spacing = 0.25f)
    }

    // ---- the scenes ----
    private val firstArt: Bitmap? =
        data.artist?.art ?: data.songs.firstOrNull()?.art ?: data.album?.art ?: data.recap.firstOrNull()?.art

    val scenes: List<Scene> = buildList {
        val d = data

        // 1. Intro: title lines slide up over pulsing rings
        add(Scene("intro", 2800, null) { c, t ->
            backdrop(c, firstArt, t, 2800)
            for (i in 0 until 3) {
                val pr = (t - i * 350L).toFloat() / 1600f
                if (pr in 0f..1f) {
                    stroke.color = argb((1f - pr) * 0.5f, Color.WHITE)
                    stroke.strokeWidth = 6f
                    c.drawCircle(W / 2f, 820f, 180f + pr * 620f, stroke)
                }
            }
            val lines = d.headline.split(" ")
            lines.forEachIndexed { i, ln ->
                revealText(c, ln, W / 2f, 760f + i * 200f, 200f, t, 250L + i * 200L, maxW = 920f)
            }
            revealText(
                c, d.periodLabel, W / 2f, 760f + lines.size * 200f + 40f, 64f, t, 1000,
                face = medium, alpha = 0.8f
            )
        })

        // 2. Minutes: big count-up with an equalizer along the bottom
        add(Scene("minutes", 3600, null) { c, t ->
            backdrop(c, d.songs.firstOrNull()?.art ?: firstArt, t, 3600)
            kicker(c, "YOU LISTENED FOR", t)
            val v = (d.totalMinutes * Ease.outExpo(prog(t, 250, 2100))).toInt()
            text(c, fmt.format(v), W / 2f, 880f, 250f, align = Paint.Align.CENTER, maxW = 940f)
            text(c, "MINUTES", W / 2f, 985f, 70f, alpha = fadeIn(t, 900), align = Paint.Align.CENTER, face = medium, spacing = 0.3f)
            d.minutesPerDay?.let {
                text(c, "That’s about ${fmt.format(it)} a day", W / 2f, 1110f, 54f, alpha = fadeIn(t, 2200) * 0.85f, align = Paint.Align.CENTER, face = medium)
            }
            val n = 20
            val barW = 28f
            val gap = 14f
            val x0 = (W - (n * barW + (n - 1) * gap)) / 2f
            fill.shader = null
            for (i in 0 until n) {
                val rise = Ease.outCubic(prog(t, 100L + i * 40L, 600))
                val hgt = (60f + 150f * (0.5f + 0.5f * sin(t / 190f + i * 0.65f))) * rise
                fill.color = argb(0.85f, Color.WHITE)
                c.drawRoundRect(x0 + i * (barW + gap), 1700f - hgt, x0 + i * (barW + gap) + barW, 1700f, 14f, 14f, fill)
            }
        })

        // 3. Top artist: round artwork springs in, giant rank number behind it
        d.artist?.let { item ->
            add(Scene("artist", 5000, "artist") { c, t ->
                backdrop(c, item.art, t, 5000)
                kicker(c, "YOUR TOP ARTIST", t)
                text(c, "1", W / 2f, 1180f, 1100f, alpha = Ease.outCubic(prog(t, 0, 900)) * 0.10f, align = Paint.Align.CENTER)
                val enter = prog(t, 150, 900)
                val size = 640f * Ease.outBack(enter) * (1f + 0.05f * prog(t, 1000, 4000))
                val cx = W / 2f
                val cy = 760f
                c.save()
                c.rotate((1f - Ease.outCubic(enter)) * -8f, cx, cy)
                if (size > 4f) {
                    stroke.color = argb(0.25f * fadeIn(t, 500), Color.WHITE)
                    stroke.strokeWidth = 5f
                    c.drawCircle(cx, cy, size / 2f + 26f, stroke)
                }
                art(c, coverOf(item, t), RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f), size / 2f)
                c.restore()
                if (item.logo != null) {
                    val a = fadeIn(t, 900)
                    val lift = (1f - a) * 40f
                    logoFit(c, item.logo, RectF(W / 2f - 440f, 1145f + lift, W / 2f + 440f, 1305f + lift), a)
                } else {
                    revealText(c, item.title, W / 2f, 1290f, 110f, t, 900, maxW = 900f)
                }
                text(c, item.sub, W / 2f, 1375f, 48f, alpha = fadeIn(t, 1500) * 0.85f, align = Paint.Align.CENTER, face = medium)
                text(c, d.artistNote, W / 2f, 1445f, 40f, alpha = fadeIn(t, 1900) * 0.6f, align = Paint.Align.CENTER, face = medium)
            })
        }

        // 4. Top songs: five rows slide in one after another, bars grow behind them
        if (d.songs.isNotEmpty()) {
            add(Scene("songs", 5200, "songs") { c, t ->
                backdrop(c, d.songs.first().art, t, 5200)
                kicker(c, "YOUR TOP SONGS", t)
                d.songs.take(5).forEachIndexed { i, s ->
                    val pr = Ease.outCubic(prog(t, 350L + i * 280L, 700))
                    val y = 340f + i * 250f
                    c.save()
                    c.translate((1f - pr) * 260f, 0f)
                    val bw = (W - 160f) * (0.35f + 0.65f * s.fraction.coerceIn(0f, 1f)) * Ease.outCubic(prog(t, 500L + i * 280L, 1200))
                    fill.shader = null
                    fill.color = argb(0.10f * pr, Color.WHITE)
                    c.drawRoundRect(80f, y, 80f + bw, y + 200f, 36f, 36f, fill)
                    art(c, coverOf(s, t), RectF(100f, y + 15f, 270f, y + 185f), 24f, pr)
                    text(c, "${i + 1}", W - 110f, y + 135f, 100f, alpha = 0.22f * pr, align = Paint.Align.RIGHT)
                    text(c, s.title, 300f, y + 95f, 54f, alpha = pr, maxW = 600f)
                    text(c, s.sub, 300f, y + 155f, 38f, alpha = 0.7f * pr, face = medium, maxW = 600f)
                    c.restore()
                }
            })
        }

        // 5. Top album: a vinyl slides out from behind the cover and spins
        d.album?.let { item ->
            add(Scene("album", 4200, "album") { c, t ->
                backdrop(c, item.art, t, 4200)
                kicker(c, "YOUR TOP ALBUM", t)
                val cx = 420f
                val cy = 800f
                val slide = Ease.outCubic(prog(t, 700, 1200))
                val vx = cx + 300f * slide
                if (slide > 0f) {
                    fill.shader = null
                    fill.color = Color.rgb(14, 14, 14)
                    c.drawCircle(vx, cy, 330f, fill)
                    stroke.strokeWidth = 3f
                    var r = 130f
                    while (r < 320f) {
                        stroke.color = argb(0.07f, Color.WHITE)
                        c.drawCircle(vx, cy, r, stroke)
                        r += 22f
                    }
                    c.save()
                    c.rotate(t * 0.12f, vx, cy)
                    stroke.strokeWidth = 14f
                    stroke.color = argb(0.14f, Color.WHITE)
                    c.drawArc(RectF(vx - 250f, cy - 250f, vx + 250f, cy + 250f), -20f, 40f, false, stroke)
                    c.restore()
                    fill.color = tintOf(item.art)
                    c.drawCircle(vx, cy, 110f, fill)
                    fill.color = Color.rgb(10, 10, 10)
                    c.drawCircle(vx, cy, 14f, fill)
                }
                val size = 640f * Ease.outBack(prog(t, 150, 900))
                if (size > 4f) {
                    art(c, coverOf(item, t), RectF(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f), 28f)
                }
                revealText(c, item.title, W / 2f, 1290f, 100f, t, 1100, maxW = 920f)
                text(c, item.sub, W / 2f, 1375f, 48f, alpha = fadeIn(t, 1700) * 0.85f, align = Paint.Align.CENTER, face = medium, maxW = 920f)
                text(c, d.albumNote, W / 2f, 1445f, 38f, alpha = fadeIn(t, 2100) * 0.6f, align = Paint.Align.CENTER, face = medium, maxW = 920f)
            })
        }

        // 6. Genres: percentage counts up, bars grow in turn
        if (d.genres.isNotEmpty()) {
            add(Scene("genres", 3400, "album") { c, t ->
                backdrop(c, d.album?.art ?: firstArt, t, 3400)
                kicker(c, "YOUR SOUND", t)
                val top = d.genres.first()
                val v = (top.percent * Ease.outExpo(prog(t, 200, 1400))).roundToInt()
                text(c, "$v%", 80f, 720f, 300f)
                revealText(c, top.name, 80f, 860f, 100f, t, 600, align = Paint.Align.LEFT, maxW = 920f)
                d.genres.take(4).forEachIndexed { i, g ->
                    val pr = Ease.outCubic(prog(t, 800L + i * 200L, 800))
                    val y = 1040f + i * 150f
                    text(c, g.name, 80f, y, 46f, alpha = pr, maxW = 640f)
                    text(c, "${g.percent.roundToInt()}%", W - 80f, y, 46f, alpha = 0.7f * pr, align = Paint.Align.RIGHT, face = medium)
                    fill.shader = null
                    fill.color = argb(0.12f, Color.WHITE)
                    c.drawRoundRect(80f, y + 26f, W - 80f, y + 46f, 10f, 10f, fill)
                    fill.color = argb(0.95f * pr, Color.WHITE)
                    val frac = if (top.percent > 0f) g.percent / top.percent else 0f
                    c.drawRoundRect(80f, y + 26f, 80f + (W - 160f) * frac.coerceIn(0f, 1f) * pr, y + 46f, 10f, 10f, fill)
                }
            })
        }

        // 7. Streak: number counts up, dots light one by one
        if (d.streakDays > 0) {
            add(Scene("streak", 3000, "album") { c, t ->
                backdrop(c, d.artist?.art ?: firstArt, t, 3000)
                kicker(c, "YOUR LONGEST STREAK", t)
                val v = (d.streakDays * Ease.outExpo(prog(t, 250, 1500))).toInt()
                text(c, "$v", W / 2f, 900f, 380f, align = Paint.Align.CENTER, maxW = 900f)
                text(c, "DAYS IN A ROW", W / 2f, 1015f, 64f, alpha = fadeIn(t, 900) * 0.85f, align = Paint.Align.CENTER, face = medium, spacing = 0.3f)
                val n = 14
                val lit = min(d.streakDays, n)
                fill.shader = null
                for (i in 0 until n) {
                    val on = if (i < lit) prog(t, 1000L + i * 90L, 250) else 0f
                    fill.color = argb(0.15f + 0.85f * on, Color.WHITE)
                    c.drawCircle(80f + i * (920f / (n - 1)), 1250f, 22f, fill)
                }
            })
        }

        // 8. Recap: three covers flip in, then the outro
        if (d.recap.isNotEmpty()) {
            add(Scene("recap", 4500, "recap") { c, t ->
                backdrop(c, d.recap.first().art ?: firstArt, t, 4500)
                kicker(c, "YOUR TOP 3", t)
                val items = d.recap.take(3)
                val tile = 280f
                val gap = 40f
                val x0 = (W - (items.size * tile + (items.size - 1) * gap)) / 2f
                items.forEachIndexed { i, it ->
                    val flip = Ease.outCubic(prog(t, 300L + i * 250L, 800))
                    val cx = x0 + i * (tile + gap) + tile / 2f
                    c.save()
                    c.scale(max(flip, 0.001f), 1f, cx, 700f)
                    art(c, coverOf(it, t), RectF(cx - tile / 2f, 560f, cx + tile / 2f, 560f + tile), 28f, flip)
                    text(c, it.title, cx, 920f, 36f, alpha = flip, align = Paint.Align.CENTER, maxW = tile)
                    c.restore()
                }
                text(c, "Lunar Music", W / 2f, 1250f, 84f, alpha = fadeIn(t, 2300, 700), align = Paint.Align.CENTER)
                text(c, "${d.headline} · ${d.periodLabel}", W / 2f, 1340f, 44f, alpha = fadeIn(t, 2600, 700) * 0.75f, align = Paint.Align.CENTER, face = medium)
            })
        }
    }

    /** Start time of every scene. Each scene overlaps the next by TRANSITION_MS. */
    val starts: LongArray = LongArray(scenes.size).also { arr ->
        var acc = 0L
        scenes.forEachIndexed { i, s ->
            arr[i] = acc
            acc += s.durationMs - TRANSITION_MS
        }
    }

    val totalDurationMs: Long = starts.last() + scenes.last().durationMs

    fun activeAudioKeyAt(timeMs: Long): String {
        val t = timeMs.coerceIn(0L, (totalDurationMs - 1L).coerceAtLeast(0L))
        var idx = 0
        for (i in scenes.indices) if (starts[i] <= t) idx = i
        return scenes[idx].audioKey ?: "artist"
    }

    /** Which song plays when. Neighbouring scenes with the same song are merged into one span. */
    fun audioSpans(): List<AudioSpan> {
        val fallback = data.tracks.values.firstOrNull { it != null }
        val spans = mutableListOf<AudioSpan>()
        scenes.forEachIndexed { i, s ->
            val track = (s.audioKey?.let { data.tracks[it] } ?: fallback) ?: return@forEachIndexed
            val start = starts[i]
            val end = start + s.durationMs
            val last = spans.lastOrNull()
            if (last != null && last.track.id == track.id) {
                spans[spans.lastIndex] = last.copy(lengthMs = max(last.lengthMs, end - last.startMs))
            } else {
                spans.add(AudioSpan(track, start, end - start))
            }
        }
        return spans
    }

    /** Draws the frame at [timeMs] scaled to widthPx x heightPx. */
    fun drawFrame(canvas: Canvas, widthPx: Int, heightPx: Int, timeMs: Long) {
        synchronized(drawLock) {
            if (released) return
            val t = timeMs.coerceIn(0L, totalDurationMs - 1L)
            canvas.save()
            canvas.scale(widthPx / W, heightPx / H)
            canvas.clipRect(0f, 0f, W, H)

            var idx = 0
            for (i in scenes.indices) if (starts[i] <= t) idx = i
            val local = t - starts[idx]
            if (idx > 0 && local < TRANSITION_MS) {
                val out = scenes[idx - 1]
                out.draw(canvas, min(t - starts[idx - 1], out.durationMs))
                val pr = Ease.inOutCubic((local.toFloat() / TRANSITION_MS.toFloat()).coerceIn(0f, 1f))
                canvas.save()
                revealPath.reset()
                revealPath.addCircle(W / 2f, H * 0.78f, pr * hypot(W, H) * 1.1f, Path.Direction.CW)
                canvas.clipPath(revealPath)
                scenes[idx].draw(canvas, local)
                canvas.restore()
            } else {
                scenes[idx].draw(canvas, local)
            }

            val untilEnd = totalDurationMs - t
            if (untilEnd < FADE_OUT_MS) {
                canvas.drawColor(argb(1f - untilEnd.toFloat() / FADE_OUT_MS.toFloat(), Color.BLACK))
            }
            canvas.restore()
        }
    }

    /** Frees the blurred copies and motion samplers. Call when the renderer is no longer needed. */
    fun release() {
        synchronized(drawLock) {
            if (released) return
            released = true
            blurCache.values.forEach { runCatching { it.recycle() } }
            blurCache.clear()
            tintCache.clear()
            motion.values.forEach { it.release() }
            motion.clear()
            motionOn = false
        }
    }
}

// ---------------------------------------------------------------------------
// Artwork loading (Coil). Bitmaps must be software so they can be sampled and drawn on any canvas.
// ---------------------------------------------------------------------------

object WrappedVideoAssets {
    suspend fun loadBitmap(context: Context, url: String?, size: Int = 900): Bitmap? {
        if (url.isNullOrBlank()) return null
        return runCatching {
            val req = ImageRequest.Builder(context).data(url).size(size).allowHardware(false).build()
            val res = context.imageLoader.execute(req)
            ((res as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
        }.getOrNull()
    }
}

// ---------------------------------------------------------------------------
// Live preview: the share page can show the real video without exporting anything.
// ---------------------------------------------------------------------------

@Composable
fun WrappedVideoPreview(
    renderer: WrappedVideoRenderer,
    modifier: Modifier = Modifier,
    playing: Boolean = true,
    onActiveAudioKey: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    // Decode the mp4 motion covers once per renderer so the live preview shows them too.
    LaunchedEffect(renderer) {
        withContext(Dispatchers.IO) { renderer.prepareMotion(context.applicationContext) }
    }
    AndroidView(
        factory = { ctx -> WrappedPreviewView(ctx) },
        update = { view -> view.update(renderer, playing, onActiveAudioKey) },
        modifier = modifier.aspectRatio(9f / 16f).clip(RoundedCornerShape(24.dp))
    )
}

/**
 * Renders [WrappedVideoRenderer] frames on its own thread into double-buffered bitmaps so
 * motion-cover decoding never touches the UI thread. The same renderer is used for export.
 */
private class WrappedPreviewView(context: Context) : View(context) {
    companion object {
        private const val RENDER_W = 540   // 720x1280 if you want it sharper and the device can keep up
        private const val RENDER_H = 960
        private const val FRAME_MS = 33L  // ~30 fps
    }

    private val stateLock = Any()
    private val frameLock = Any()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val clipPath = Path()
    private val dst = RectF()

    private var front: Bitmap? = null
    private var back: Bitmap? = null

    @Volatile private var renderer: WrappedVideoRenderer? = null
    @Volatile private var playing = true
    @Volatile private var attached = false
    private var worker: Thread? = null

    private var timeMs = 0L
    private var anchorElapsed = SystemClock.elapsedRealtime()
    private var lastMotionReady = false
    @Volatile private var onAudioKey: ((String) -> Unit)? = null
    private var lastReportedAudioKey: String? = null

    fun update(r: WrappedVideoRenderer, p: Boolean, audioCb: ((String) -> Unit)? = null) {
        val now = SystemClock.elapsedRealtime()
        onAudioKey = audioCb
        synchronized(stateLock) {
            val changed = renderer !== r
            if (changed) {
                renderer = r
                timeMs = 0L
                anchorElapsed = now
                lastReportedAudioKey = null
            } else if (playing && !p) {
                val total = renderer?.totalDurationMs ?: 1L
                if (total > 0) timeMs = (timeMs + (now - anchorElapsed)) % total
            } else if (!playing && p) {
                anchorElapsed = now
            }
            playing = p
        }
        if (attached) startWorkerIfNeeded()
    }

    private fun startWorkerIfNeeded() {
        if (worker != null) return
        val t = Thread({
            while (attached) {
                val start = SystemClock.uptimeMillis()
                val r = renderer
                if (r != null && playing) {
                    val now = SystemClock.elapsedRealtime()
                    val motionNow = r.isMotionReady()
                    val pos = synchronized(stateLock) {
                        if (motionNow && !lastMotionReady) {
                            lastMotionReady = true
                            timeMs = 0L
                            anchorElapsed = now
                            lastReportedAudioKey = null
                        } else if (!motionNow) {
                            lastMotionReady = false
                        }
                        val total = r.totalDurationMs
                        if (total <= 0L) 0L else (timeMs + (now - anchorElapsed)) % total
                    }
                    val key = r.activeAudioKeyAt(pos)
                    if (key != lastReportedAudioKey) {
                        lastReportedAudioKey = key
                        post { onAudioKey?.invoke(key) }
                    }
                    renderFrame(r, pos)
                }
                val spent = SystemClock.uptimeMillis() - start
                val budget = if (playing) FRAME_MS else 120L
                val sleep = budget - spent
                if (sleep > 0L) {
                    try {
                        Thread.sleep(sleep)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
            }
        }, "WrappedVideoPreview")
        t.isDaemon = true
        worker = t
        t.start()
    }

    private fun renderFrame(r: WrappedVideoRenderer, t: Long) {
        if (!attached) return
        synchronized(frameLock) {
            if (front == null || back == null) {
                front?.recycle()
                back?.recycle()
                front = Bitmap.createBitmap(RENDER_W, RENDER_H, Bitmap.Config.ARGB_8888)
                back = Bitmap.createBitmap(RENDER_W, RENDER_H, Bitmap.Config.ARGB_8888)
            }
        }
        val target = synchronized(frameLock) { back } ?: return
        val canvas = Canvas(target)
        r.drawFrame(canvas, target.width, target.height, t)
        synchronized(frameLock) {
            val tmp = front
            front = back
            back = tmp
        }
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        synchronized(frameLock) {
            val bmp = front ?: return
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0f || h <= 0f) return
            val radius = 24f * resources.displayMetrics.density
            clipPath.reset()
            clipPath.addRoundRect(0f, 0f, w, h, radius, radius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(clipPath)
            dst.set(0f, 0f, w, h)
            canvas.drawBitmap(bmp, null, dst, paint)
            canvas.restore()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
        startWorkerIfNeeded()
    }

    override fun onDetachedFromWindow() {
        attached = false
        val w = worker
        worker = null
        w?.interrupt()
        val joined = w == null || runCatching { w.join(250); !w.isAlive }.getOrDefault(false)
        synchronized(frameLock) {
            if (joined) {
                front?.recycle()
                back?.recycle()
            }
            front = null
            back = null
        }
        super.onDetachedFromWindow()
    }
}

// ---------------------------------------------------------------------------
// Exporter: same encoder / muxer / audio approach as WrappedVideoExporter, but the frames
// come from WrappedVideoRenderer instead of share-card screenshots.
//
// Needs one change in WrappedVideoExporter.kt: make decodeTrackPcm `internal` instead of `private`.
// ---------------------------------------------------------------------------

object WrappedAnimatedExporter {
    private const val W = 1080
    private const val H = 1920
    private const val FPS = 30
    private const val BIT_RATE = 9_000_000
    private const val SAMPLE_RATE = 44_100
    private const val CHANNELS = 2
    private const val AUDIO_CROSSFADE_MS = 1_500L
    private const val TAG = "WrappedAnimatedExporter"

    suspend fun export(
        context: Context,
        renderer: WrappedVideoRenderer,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val outputFile = File(appCtx.cacheDir, "wrapped_animated.mp4")
        if (outputFile.exists()) outputFile.delete()
        onProgress(0.02f)
        renderer.prepareMotion(appCtx)

        val totalMs = renderer.totalDurationMs
        val totalSamples = ((totalMs * SAMPLE_RATE) / 1000L).toInt()
        val pcm = buildAudio(appCtx, renderer.audioSpans(), totalSamples) { onProgress(0.05f + it * 0.25f) }

        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: Surface? = null

        try {
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, W, H).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                inputSurface = createInputSurface()
                start()
            }
            val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, CHANNELS).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val videoInfo = MediaCodec.BufferInfo()
            val audioInfo = MediaCodec.BufferInfo()
            var videoTrack = -1
            var audioTrack = -1
            var muxerStarted = false
            var videoSamples = 0L
            var pcmCursor = 0
            val samplesPerFrame = SAMPLE_RATE / FPS
            val totalFrames = ((totalMs * FPS) / 1000L).toInt()

            fun drain(encoder: MediaCodec, info: MediaCodec.BufferInfo, isVideo: Boolean, eos: Boolean) {
                if (eos && isVideo) encoder.signalEndOfInputStream()
                while (true) {
                    val status = encoder.dequeueOutputBuffer(info, 2_000L)
                    when {
                        status == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) break
                        status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val fmt = encoder.outputFormat
                            if (isVideo) videoTrack = muxer!!.addTrack(fmt) else audioTrack = muxer!!.addTrack(fmt)
                            if (videoTrack >= 0 && audioTrack >= 0 && !muxerStarted) {
                                muxer!!.start()
                                muxerStarted = true
                            }
                        }
                        status >= 0 -> {
                            val buf = encoder.getOutputBuffer(status)
                            val real = buf != null && info.size > 0 &&
                                    (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            if (real && isVideo) {
                                // Exact frame timing, independent of how long drawing took
                                info.presentationTimeUs = (videoSamples * 1_000_000L) / FPS
                                videoSamples++
                            }
                            if (real && muxerStarted && buf != null) {
                                buf.position(info.offset)
                                buf.limit(info.offset + info.size)
                                muxer!!.writeSampleData(if (isVideo) videoTrack else audioTrack, buf, info)
                            }
                            encoder.releaseOutputBuffer(status, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            fun feedAudio(upTo: Int, finish: Boolean) {
                val enc = audioEncoder!!
                while (pcmCursor < upTo || (finish && pcmCursor <= totalSamples)) {
                    val inIdx = enc.dequeueInputBuffer(2_000L)
                    if (inIdx < 0) break
                    val inBuf = enc.getInputBuffer(inIdx) ?: break
                    inBuf.clear()
                    val maxSamples = inBuf.remaining() / (CHANNELS * 2)
                    val remaining = totalSamples - pcmCursor
                    if (remaining <= 0) {
                        enc.queueInputBuffer(inIdx, 0, 0, (pcmCursor * 1_000_000L) / SAMPLE_RATE, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        pcmCursor++
                        break
                    }
                    val count = min(maxSamples, remaining)
                    val shorts = inBuf.order(ByteOrder.nativeOrder()).asShortBuffer()
                    val startIdx = pcmCursor * CHANNELS
                    for (i in 0 until count * CHANNELS) {
                        shorts.put((pcm[startIdx + i].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                    }
                    val pts = (pcmCursor * 1_000_000L) / SAMPLE_RATE
                    pcmCursor += count
                    enc.queueInputBuffer(inIdx, 0, count * CHANNELS * 2, pts, 0)
                }
                drain(enc, audioInfo, isVideo = false, eos = finish)
            }

            // Register the audio track before the first video keyframe arrives
            feedAudio(min(totalSamples, samplesPerFrame * 4), finish = false)

            for (frame in 0 until totalFrames) {
                ensureActive()
                val timeMs = (frame * 1000L) / FPS
                val surface = inputSurface!!
                val canvas = surface.lockCanvas(null)
                try {
                    renderer.drawFrame(canvas, W, H, timeMs)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }
                drain(videoEncoder!!, videoInfo, isVideo = true, eos = false)
                feedAudio(min(totalSamples, (frame + 1) * samplesPerFrame), finish = false)
                if (frame % 15 == 0) onProgress(0.30f + (frame.toFloat() / totalFrames.toFloat()) * 0.68f)
            }

            drain(videoEncoder!!, videoInfo, isVideo = true, eos = true)
            feedAudio(totalSamples, finish = true)
            onProgress(1f)
            outputFile
        } catch (t: Throwable) {
            Log.e(TAG, "Animated export failed", t)
            null
        } finally {
            runCatching { videoEncoder?.stop(); videoEncoder?.release() }
            runCatching { audioEncoder?.stop(); audioEncoder?.release() }
            runCatching { inputSurface?.release() }
            runCatching { if (muxer != null) { muxer.stop(); muxer.release() } }
        }
    }

    private fun buildAudio(
        context: Context,
        spans: List<WrappedVideoRenderer.AudioSpan>,
        totalSamples: Int,
        onProgress: (Float) -> Unit
    ): FloatArray {
        val out = FloatArray(totalSamples * CHANNELS)
        val xfade = ((AUDIO_CROSSFADE_MS * SAMPLE_RATE) / 1000L).toInt()
        spans.forEachIndexed { idx, span ->
            val start = ((span.startMs * SAMPLE_RATE) / 1000L).toInt()
            val len = ((span.lengthMs * SAMPLE_RATE) / 1000L).toInt()
            val isLast = idx == spans.lastIndex
            val needed = len + if (isLast) 0 else xfade
            val decoded = WrappedVideoExporter.decodeTrackPcm(context, span.track, 35_000L, needed)
            if (decoded.isNotEmpty()) {
                val available = decoded.size / CHANNELS
                val fadeIn = if (idx == 0) SAMPLE_RATE else xfade
                val fadeOut = if (isLast) SAMPLE_RATE * 2 else xfade
                for (f in 0 until min(needed, available)) {
                    val dst = start + f
                    if (dst >= totalSamples) break
                    val gIn = if (f < fadeIn) (f.toFloat() / fadeIn).let { it * it } else 1f
                    val gOut = if (f >= needed - fadeOut) ((needed - f).toFloat() / fadeOut).let { it * it } else 1f
                    val g = gIn * gOut
                    out[dst * CHANNELS] += decoded[f * CHANNELS] * g
                    out[dst * CHANNELS + 1] += decoded[f * CHANNELS + 1] * g
                }
            }
            onProgress((idx + 1).toFloat() / spans.size.coerceAtLeast(1).toFloat())
        }
        return out
    }
}
