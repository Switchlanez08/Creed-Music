package com.switchlanez08.lunarmusic.wrapped.media

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.widget.Toast
import kotlinx.coroutines.delay
import com.switchlanez08.lunarmusic.AnimatedCoverManager
import com.switchlanez08.lunarmusic.DownloadManager
import com.switchlanez08.lunarmusic.JellyfinManager
import com.switchlanez08.lunarmusic.PlayingTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteOrder
import kotlin.math.min

data class ExportCardSpec(
    val cardBitmap: Bitmap,
    val motionCoverImageUrl: String? = null,
    val coverNormRect: RectF? = null,
    val cornerRadiusRatio: Float = 0.045f,
    val track: PlayingTrack? = null
)

object WrappedVideoExporter {
    private const val WIDTH = 720
    private const val HEIGHT = 1280
    private const val FPS = 30
    private const val BIT_RATE = 4_500_000
    private const val CARD_DURATION_MS = 7_000L
    private const val CARD_TRANSITION_MS = 500L
    private const val AUDIO_CROSSFADE_MS = 3_000L
    private const val SAMPLE_RATE = 44_100
    private const val CHANNEL_COUNT = 2

    /**
     * Fallback cover position used when the caller didn't supply a measured
     * coverNormRect (i.e. the share-card composable never ran onGloballyPositioned
     * to fill coverNormRects). Values are fractions of the card's width/height:
     * (left, top, right, bottom). Tune these four numbers to match your actual
     * share-card layout if the animation appears in the wrong place.
     */
    private val DEFAULT_COVER_RECT = RectF(0.06f, 0.04f, 0.94f, 0.58f)

    suspend fun exportShareCardsVideo(
        context: Context,
        cards: List<ExportCardSpec>,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        if (cards.isEmpty()) return@withContext null
        val appCtx = context.applicationContext
        val outputFile = File(appCtx.cacheDir, "wrapped_share.mp4")
        if (outputFile.exists()) outputFile.delete()

        // Error-level summary so it can't be hidden by an "Error only" logcat filter
        Log.e(
            "WrappedVideoExporter",
            "EXPORT START cards=${cards.size} " +
                    "urls=${cards.map { it.motionCoverImageUrl != null }} " +
                    "rects=${cards.map { it.coverNormRect != null }} " +
                    "out=${outputFile.absolutePath}"
        )

        onProgress(0.02f)

        val scaledCardBitmaps = cards.map { spec ->
            val dst = calculateCenteredCardRect(spec.cardBitmap)
            val w = dst.width().toInt().coerceAtLeast(1)
            val h = dst.height().toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(spec.cardBitmap, w, h, true)
        }

        val motionSamplers = cards.mapIndexed { idx, spec ->
            val url = spec.motionCoverImageUrl
            if (url != null) {
                val usingDefault = spec.coverNormRect == null
                val sampler = MotionCoverSampler.openFromServerOrFile(appCtx, url, null)
                    ?: AnimatedCoverManager.getCachedMotionCoverFile(appCtx, url)?.let { MotionCoverSampler.open(it) }
                Log.e(
                    "WrappedVideoExporter",
                    "Card $idx motion ${if (sampler != null) "READY" else "NONE"}: " +
                            "rect=${if (usingDefault) "DEFAULT" else "provided"}"
                )
                sampler
            } else {
                Log.e(
                    "WrappedVideoExporter",
                    "Card $idx motion SKIPPED: url=false"
                )
                null
            }
        }
        Log.e(
            "WrappedVideoExporter",
            "Motion samplers active: ${motionSamplers.count { it != null }} / ${cards.size}"
        )

        val totalDurationMs = cards.size * CARD_DURATION_MS
        val totalSamplesPerChannel = ((totalDurationMs * SAMPLE_RATE) / 1000L).toInt()
        val mixedPcm = buildCrossfadedAudio(appCtx, cards, totalSamplesPerChannel) { audioProg ->
            onProgress(0.05f + audioProg * 0.25f)
        }

        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: Surface? = null

        try {
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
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

            val audioFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE, CHANNEL_COUNT).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }

            muxer = MediaMuxer(outputFile.absolutePath, 0)

            val videoBufferInfo = MediaCodec.BufferInfo()
            val audioBufferInfo = MediaCodec.BufferInfo()
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var muxerStarted = false

            val totalFrames = ((totalDurationMs * FPS) / 1000L).toInt()
            val framesPerCard = ((CARD_DURATION_MS * FPS) / 1000L).toInt()
            val transitionFrames = ((CARD_TRANSITION_MS * FPS) / 1000L).toInt()

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            }
            val clipPath = Path()

            var pcmSampleCursor = 0
            val samplesPerFrame = SAMPLE_RATE / FPS

            // The encoder stamps surface frames with the wall clock, so a frame that takes
            // longer than 33 ms to draw stretches the video (slow motion / stutter).
            // Every video frame is re-stamped here at exactly frame number / FPS instead.
            var videoSampleCount = 0L

            fun drainEncoder(encoder: MediaCodec, info: MediaCodec.BufferInfo, isVideo: Boolean, endOfStream: Boolean) {
                if (endOfStream && isVideo) {
                    encoder.signalEndOfInputStream()
                }
                while (true) {
                    val status = encoder.dequeueOutputBuffer(info, 2_000L)
                    when {
                        status == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                        status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val newFormat = encoder.outputFormat
                            if (isVideo) videoTrackIndex = muxer!!.addTrack(newFormat)
                            else audioTrackIndex = muxer!!.addTrack(newFormat)
                            if (videoTrackIndex >= 0 && audioTrackIndex >= 0 && !muxerStarted) {
                                muxer!!.start()
                                muxerStarted = true
                            }
                        }
                        status >= 0 -> {
                            val encodedData = encoder.getOutputBuffer(status)
                            val isRealSample = encodedData != null && info.size > 0 &&
                                    (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            if (isRealSample && isVideo) {
                                info.presentationTimeUs = (videoSampleCount * 1_000_000L) / FPS
                                videoSampleCount++
                            }
                            if (isRealSample && muxerStarted && encodedData != null) {
                                encodedData.position(info.offset)
                                encodedData.limit(info.offset + info.size)
                                muxer!!.writeSampleData(if (isVideo) videoTrackIndex else audioTrackIndex, encodedData, info)
                            }
                            encoder.releaseOutputBuffer(status, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            fun feedAudioSamples(upToSample: Int, finish: Boolean) {
                while (pcmSampleCursor < upToSample || (finish && pcmSampleCursor <= totalSamplesPerChannel)) {
                    val inIdx = audioEncoder!!.dequeueInputBuffer(2_000L)
                    if (inIdx < 0) break
                    val inBuf = audioEncoder.getInputBuffer(inIdx) ?: break
                    inBuf.clear()
                    val maxSamples = inBuf.remaining() / (CHANNEL_COUNT * 2)
                    val remaining = totalSamplesPerChannel - pcmSampleCursor
                    if (remaining <= 0) {
                        audioEncoder.queueInputBuffer(
                            inIdx, 0, 0,
                            (pcmSampleCursor * 1_000_000L) / SAMPLE_RATE,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                        pcmSampleCursor++
                        break
                    }
                    val count = min(maxSamples, remaining)
                    val shortBuf = inBuf.order(ByteOrder.nativeOrder()).asShortBuffer()
                    val startFloatIdx = pcmSampleCursor * CHANNEL_COUNT
                    for (i in 0 until count * CHANNEL_COUNT) {
                        val clamped = mixedPcm[startFloatIdx + i].coerceIn(-1f, 1f)
                        shortBuf.put((clamped * 32767f).toInt().toShort())
                    }
                    val ptsUs = (pcmSampleCursor * 1_000_000L) / SAMPLE_RATE
                    pcmSampleCursor += count
                    audioEncoder.queueInputBuffer(inIdx, 0, count * CHANNEL_COUNT * 2, ptsUs, 0)
                }
                drainEncoder(audioEncoder!!, audioBufferInfo, isVideo = false, endOfStream = finish)
            }

            fun drawCardToCanvas(canvas: Canvas, cardIndex: Int, cardTimeMs: Long, alpha: Int) {
                val spec = cards[cardIndex]
                val cardBmp = scaledCardBitmaps[cardIndex]
                val dst = calculateCenteredCardRect(cardBmp)
                paint.alpha = alpha
                canvas.drawBitmap(cardBmp, null, dst, paint)

                val sampler = motionSamplers[cardIndex]
                if (sampler != null) {
                    // Prefer the measured rect; fall back to DEFAULT_COVER_RECT if
                    // the share-card composable never populated coverNormRects.
                    val norm = spec.coverNormRect ?: DEFAULT_COVER_RECT
                    val frameBmp = sampler.getFrameAtMs(cardTimeMs)
                    if (frameBmp != null) {
                        val coverRect = RectF(
                            dst.left + norm.left * dst.width(),
                            dst.top + norm.top * dst.height(),
                            dst.left + norm.right * dst.width(),
                            dst.top + norm.bottom * dst.height()
                        )
                        val radius = coverRect.width() * spec.cornerRadiusRatio
                        // Fill the cover without stretching (crop the sides of a non-square video)
                        val targetRatio = coverRect.width() / coverRect.height()
                        val srcRatio = frameBmp.width.toFloat() / frameBmp.height.toFloat()
                        val src = if (srcRatio > targetRatio) {
                            val w = (frameBmp.height * targetRatio).toInt()
                            val left = (frameBmp.width - w) / 2
                            Rect(left, 0, left + w, frameBmp.height)
                        } else {
                            val h = (frameBmp.width / targetRatio).toInt()
                            val top = (frameBmp.height - h) / 2
                            Rect(0, top, frameBmp.width, top + h)
                        }
                        val saveCount = canvas.saveLayer(coverRect, null)
                        canvas.drawBitmap(frameBmp, src, coverRect, paint)
                        clipPath.reset()
                        clipPath.addRoundRect(coverRect, radius, radius, Path.Direction.CW)
                        canvas.drawPath(clipPath, maskPaint)
                        canvas.restoreToCount(saveCount)
                    }
                }
            }

            // Prime audio encoder first so audioTrackIndex is registered before frame 0's video keyframe
            feedAudioSamples(min(totalSamplesPerChannel, samplesPerFrame * 4), finish = false)

            for (frame in 0 until totalFrames) {
                val cardIdx = (frame / framesPerCard).coerceIn(0, cards.lastIndex)
                val frameInCard = frame % framesPerCard
                val cardTimeMs = (frameInCard * 1000L) / FPS

                val frameStartMs = SystemClock.elapsedRealtime()
                val canvas = inputSurface!!.lockCanvas(null)
                try {
                    canvas.drawColor(Color.rgb(10, 10, 10))
                    drawCardToCanvas(canvas, cardIdx, cardTimeMs, 255)

                    if (cardIdx < cards.lastIndex && frameInCard >= framesPerCard - transitionFrames) {
                        val t = ((frameInCard - (framesPerCard - transitionFrames)).toFloat() / transitionFrames.toFloat()).coerceIn(0f, 1f)
                        drawCardToCanvas(canvas, cardIdx + 1, 0L, (t * 255f).toInt())
                    }
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }
                val elapsedFrameMs = SystemClock.elapsedRealtime() - frameStartMs
                val targetFrameMs = 1000L / FPS
                if (elapsedFrameMs < targetFrameMs) {
                    delay(targetFrameMs - elapsedFrameMs)
                }

                drainEncoder(videoEncoder!!, videoBufferInfo, isVideo = true, endOfStream = false)
                feedAudioSamples(min(totalSamplesPerChannel, (frame + 1) * samplesPerFrame), finish = false)

                if (frame % 15 == 0) {
                    onProgress(0.30f + (frame.toFloat() / totalFrames.toFloat()) * 0.68f)
                }
            }

            drainEncoder(videoEncoder!!, videoBufferInfo, isVideo = true, endOfStream = true)
            feedAudioSamples(totalSamplesPerChannel, finish = true)
            onProgress(1f)
            outputFile
        } catch (t: Throwable) {
            Log.e("WrappedVideoExporter", "Failed to export Share video", t)
            withContext(Dispatchers.Main) {
                Toast.makeText(appCtx, "Export error: ${t.message}", Toast.LENGTH_LONG).show()
            }
            null
        } finally {
            motionSamplers.forEach { it?.release() }
            scaledCardBitmaps.forEach { it.recycle() }
            runCatching { videoEncoder?.stop(); videoEncoder?.release() }
            runCatching { audioEncoder?.stop(); audioEncoder?.release() }
            runCatching { inputSurface?.release() }
            runCatching { if (muxer != null) { muxer.stop(); muxer.release() } }
        }
    }

    private fun calculateCenteredCardRect(bmp: Bitmap): RectF {
        val padX = 48f
        val padY = 84f
        val availW = WIDTH - padX * 2f
        val availH = HEIGHT - padY * 2f
        val aspect = if (bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 0.62f
        var drawW = availW
        var drawH = drawW / aspect
        if (drawH > availH) {
            drawH = availH
            drawW = drawH * aspect
        }
        val left = (WIDTH - drawW) / 2f
        val top = (HEIGHT - drawH) / 2f
        return RectF(left, top, left + drawW, top + drawH)
    }

    private fun buildCrossfadedAudio(
        context: Context,
        cards: List<ExportCardSpec>,
        totalSamplesPerChannel: Int,
        onProgress: (Float) -> Unit
    ): FloatArray {
        val out = FloatArray(totalSamplesPerChannel * CHANNEL_COUNT)
        val crossfadeSamples = ((AUDIO_CROSSFADE_MS * SAMPLE_RATE) / 1000L).toInt()
        val cardSamples = ((CARD_DURATION_MS * SAMPLE_RATE) / 1000L).toInt()

        data class AudioSpan(val track: PlayingTrack, val startSample: Int, val lengthSamples: Int)
        val spans = mutableListOf<AudioSpan>()
        cards.forEachIndexed { idx, spec ->
            val track = spec.track ?: return@forEachIndexed
            val start = idx * cardSamples
            val last = spans.lastOrNull()
            if (last != null && last.track.id == track.id && last.startSample + last.lengthSamples == start) {
                spans[spans.lastIndex] = last.copy(lengthSamples = last.lengthSamples + cardSamples)
            } else {
                spans.add(AudioSpan(track, start, cardSamples))
            }
        }

        spans.forEachIndexed { spanIdx, span ->
            val extraTail = if (spanIdx < spans.lastIndex) crossfadeSamples else 0
            val neededSamples = span.lengthSamples + extraTail
            val decoded = decodeTrackPcm(context, span.track, startOffsetMs = 30_000L, neededSamples = neededSamples)
            if (decoded.isNotEmpty()) {
                val availableFrames = decoded.size / CHANNEL_COUNT
                val fadeInFrames = if (spanIdx == 0) SAMPLE_RATE else crossfadeSamples
                val fadeOutFrames = if (spanIdx == spans.lastIndex) SAMPLE_RATE * 2 else crossfadeSamples

                for (f in 0 until min(neededSamples, availableFrames)) {
                    val dstFrame = span.startSample + f
                    if (dstFrame >= totalSamplesPerChannel) break

                    val inGain = if (f < fadeInFrames) {
                        val t = f.toFloat() / fadeInFrames.toFloat()
                        t * t
                    } else 1f

                    val outGain = if (f >= neededSamples - fadeOutFrames) {
                        val t = (neededSamples - f).toFloat() / fadeOutFrames.toFloat()
                        t * t
                    } else 1f

                    val gain = inGain * outGain
                    val srcIdx = f * CHANNEL_COUNT
                    val dstIdx = dstFrame * CHANNEL_COUNT
                    out[dstIdx] += decoded[srcIdx] * gain
                    out[dstIdx + 1] += decoded[srcIdx + 1] * gain
                }
            }
            onProgress((spanIdx + 1).toFloat() / spans.size.coerceAtLeast(1).toFloat())
        }
        return out
    }

    private fun fetchTempAudioFile(context: Context, track: PlayingTrack): File? {
        DownloadManager.getLocalFile(track.id)?.let { return it }
        val baseUrl = JellyfinManager.api?.baseUrl?.trimEnd('/') ?: return null
        val token = JellyfinManager.api?.accessToken ?: return null
        val tempFile = File(context.cacheDir, "export_audio_${track.id}.m4a")
        if (tempFile.exists() && tempFile.length() > 16_384L) return tempFile

        val streamUrl = "$baseUrl/Audio/${track.id}/stream.m4a?static=false&audioCodec=aac&audioBitRate=192000&maxStreamingBitrate=192000&api_key=$token"
        return runCatching {
            val conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("X-Emby-Token", token)
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        val buf = ByteArray(16_384)
                        var total = 0L
                        while (total < 2_500_000L) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            total += n
                        }
                    }
                }
                conn.disconnect()
                tempFile.takeIf { it.exists() && it.length() > 16_384L }
            } else {
                conn.disconnect()
                null
            }
        }.getOrNull()
    }

    internal fun decodeTrackPcm(
        context: Context,
        track: PlayingTrack,
        startOffsetMs: Long,
        neededSamples: Int
    ): FloatArray {
        val audioFile = fetchTempAudioFile(context, track) ?: return FloatArray(0)

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(audioFile.absolutePath)

            var audioTrackIdx = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if (fmt.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    audioTrackIdx = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || inputFormat == null) return FloatArray(0)

            extractor.selectTrack(audioTrackIdx)
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) inputFormat.getLong(MediaFormat.KEY_DURATION) else 0L
            val targetSeekUs = if (durationUs > 20_000_000L) {
                (durationUs * 0.28).toLong().coerceIn(15_000_000L, 60_000_000L)
            } else {
                startOffsetMs * 1000L
            }
            if (durationUs > targetSeekUs + 5_000_000L) {
                extractor.seekTo(targetSeekUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            val srcRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val srcChannels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val out = FloatArray(neededSamples * CHANNEL_COUNT)
            var outSampleCursor = 0
            val info = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            val ratio = srcRate.toDouble() / SAMPLE_RATE.toDouble()
            var srcPos = 0.0

            while (!sawOutputEos && outSampleCursor < neededSamples) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 5_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.nativeOrder()).asShortBuffer()
                        val totalShorts = shortBuf.remaining()
                        val srcFrames = totalShorts / srcChannels

                        while (srcPos.toInt() < srcFrames && outSampleCursor < neededSamples) {
                            val sf = srcPos.toInt()
                            val left = shortBuf.get(sf * srcChannels) / 32768f
                            val right = if (srcChannels > 1) shortBuf.get(sf * srcChannels + 1) / 32768f else left
                            out[outSampleCursor * 2] = left
                            out[outSampleCursor * 2 + 1] = right
                            outSampleCursor++
                            srcPos += ratio
                        }
                        srcPos -= srcFrames
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) sawOutputEos = true
                }
            }
            out
        } catch (t: Throwable) {
            Log.e("WrappedVideoExporter", "Audio decode failed for ${track.title}: ${t.message}", t)
            FloatArray(0)
        } finally {
            runCatching { codec?.stop(); codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Reads a motion cover into a list of small JPEG frames.
     *
     * Uses MediaMetadataRetriever instead of MediaCodec+Surface+ImageReader.
     * The Surface/ImageReader path is fragile: on many devices/codecs, decoders
     * don't render frames to the ImageReader reliably, so we captured either 0
     * frames (returns null -> static cover) or only 2-3 frames (jumpy animation).
     *
     * The MP4 files returned by AnimatedCoverManager can be anywhere from a few
     * seconds to a full song length. We only sample the first 7 seconds (the
     * card duration) at 30 fps — sampling evenly across a 3-minute MP4 would
     * leave too few frames inside the 7-second card window and the animation
     * would look frozen even though frames are being picked.
     */
    internal class MotionCoverSampler(
        private val jpegFrames: List<ByteArray>,
        private val durationMs: Long
    ) {
        private var cachedIndex = -1
        private var cachedBitmap: Bitmap? = null

        fun getFrameAtMs(timeMs: Long): Bitmap? {
            if (jpegFrames.isEmpty()) return null
            val idx = if (durationMs <= 0L || jpegFrames.size == 1) {
                0
            } else {
                // Round instead of floor so 30fps cardTime maps 1:1 onto source frames
                val t = timeMs % durationMs
                (((t * jpegFrames.size + durationMs / 2) / durationMs).toInt())
                    .coerceIn(0, jpegFrames.lastIndex)
            }
            if (idx == cachedIndex) return cachedBitmap
            val bytes = jpegFrames[idx]
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return cachedBitmap
            cachedIndex = idx
            cachedBitmap = bmp
            return bmp
        }

        fun release() {
            cachedBitmap = null
            cachedIndex = -1
        }

        companion object {
            /** Sample at 15 fps over 5s (75 frames) so decoding finishes in under a second. */
            private const val CAPTURE_FPS = 15
            private const val MAX_FRAMES = 90
            private const val TARGET_DIM = 540
            private const val JPEG_QUALITY = 85
            /** Longest scene in WrappedVideoRenderer is ~5.2s. */
            private const val MAX_CAPTURE_DURATION_MS = 5_000L

            private fun compressFrame(bitmap: Bitmap, jpeg: ByteArrayOutputStream): ByteArray {
                val scaled = if (bitmap.width > TARGET_DIM || bitmap.height > TARGET_DIM) {
                    val scale = TARGET_DIM.toFloat() / maxOf(bitmap.width, bitmap.height)
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt().coerceAtLeast(1),
                        (bitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    ).also { if (it !== bitmap) bitmap.recycle() }
                } else bitmap
                jpeg.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, jpeg)
                scaled.recycle()
                return jpeg.toByteArray()
            }

            /**
             * Reads the first frames of the video one after another (every real frame, no
             * seeking). Returns the frames and how long that stretch of video lasts.
             */
            @SuppressLint("NewApi")
            private fun readFramesInOrder(
                retriever: MediaMetadataRetriever,
                fullDurationMs: Long,
                wantedMs: Long,
                jpeg: ByteArrayOutputStream
            ): Pair<List<ByteArray>, Long>? {
                return try {
                    val total = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                        ?.toIntOrNull() ?: return null
                    if (total <= 1 || fullDurationMs <= 0L) return null
                    val sourceFps = total * 1000.0 / fullDurationMs
                    val want = ((wantedMs / 1000.0) * sourceFps).toInt().coerceIn(2, minOf(total, MAX_FRAMES))
                    val params = MediaMetadataRetriever.BitmapParams().apply {
                        setPreferredConfig(Bitmap.Config.ARGB_8888)
                    }
                    val out = ArrayList<ByteArray>(want)
                    var index = 0
                    while (index < want) {
                        val chunk = minOf(6, want - index)
                        val bitmaps = retriever.getFramesAtIndex(index, chunk, params)
                        if (bitmaps.isEmpty()) break
                        bitmaps.forEach { out.add(compressFrame(it, jpeg)) }
                        index += bitmaps.size
                    }
                    if (out.size < 2) null else out to ((out.size * 1000.0) / sourceFps).toLong()
                } catch (t: Throwable) {
                    Log.e("MotionCoverSampler", "Reading frames in order failed", t)
                    null
                }
            }

            fun openFromServerOrFile(context: Context, imageUrl: String, fallbackFile: File?): MotionCoverSampler? {
                val itemId = Regex("/Items/([a-fA-F0-9\\-]{32,36})/Images/", RegexOption.IGNORE_CASE)
                    .find(imageUrl)?.groupValues?.getOrNull(1)
                    ?: Regex("([a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}|[a-fA-F0-9]{32})")
                        .find(imageUrl)?.groupValues?.getOrNull(1)
                val baseUrl = JellyfinManager.api?.baseUrl?.trimEnd('/')

                if (itemId != null && baseUrl != null) {
                    val zipFile = File(context.applicationContext.cacheDir, "motion_frames_$itemId.zip")
                    if (!zipFile.exists() || zipFile.length() < 1024L) {
                        val tmpZip = File(context.applicationContext.cacheDir, "motion_frames_$itemId.tmp")
                        var conn: HttpURLConnection? = null
                        try {
                            conn = (URL("$baseUrl/MotionCover/$itemId/frames").openConnection() as HttpURLConnection).apply {
                                connectTimeout = 3_000
                                readTimeout = 8_000
                                JellyfinManager.api?.accessToken?.let { setRequestProperty("X-Emby-Token", it) }
                            }
                            if (conn.responseCode in 200..299) {
                                conn.inputStream.use { input ->
                                    tmpZip.outputStream().use { output -> input.copyTo(output) }
                                }
                                if (tmpZip.exists() && tmpZip.length() > 1024L) {
                                    if (zipFile.exists()) zipFile.delete()
                                    tmpZip.renameTo(zipFile)
                                }
                            }
                        } catch (_: Throwable) {
                            tmpZip.delete()
                        } finally {
                            runCatching { conn?.disconnect() }
                        }
                    }

                    if (zipFile.exists() && zipFile.length() > 1024L) {
                        val frames = runCatching {
                            val entries = ArrayList<Pair<String, ByteArray>>(150)
                            java.util.zip.ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                                var entry = zis.nextEntry
                                while (entry != null) {
                                    if (!entry.isDirectory) {
                                        entries.add(entry.name to zis.readBytes())
                                    }
                                    entry = zis.nextEntry
                                }
                            }
                            entries.sortedBy { it.first }.map { it.second }
                        }.getOrNull()

                        if (frames != null && frames.size >= 2) {
                            val actualDurationMs = ((frames.size * 1000L) / 30L).coerceAtLeast(1_000L)
                            return MotionCoverSampler(frames, actualDurationMs)
                        }
                    }
                }

                return fallbackFile?.let { open(it) }
            }

            fun open(file: File): MotionCoverSampler? {
                val retriever = MediaMetadataRetriever()
                return try {
                    retriever.setDataSource(file.absolutePath)
                    val fullDurationMs = retriever
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    if (fullDurationMs <= 0L) {
                        Log.e(
                            "MotionCoverSampler",
                            "open: no duration for ${file.name}"
                        )
                        return null
                    }

                    // Only sample the first 7 s of the MP4. Sampling evenly across a
                    // full-length song leaves too few frames inside the 7-second card
                    // window, making the animation look frozen.
                    val effectiveDurationMs = min(fullDurationMs, MAX_CAPTURE_DURATION_MS)
                    val frameCount = ((effectiveDurationMs * CAPTURE_FPS) / 1000L)
                        .toInt()
                        .coerceIn(1, MAX_FRAMES)

                    val frames = ArrayList<ByteArray>(frameCount)
                    val jpeg = ByteArrayOutputStream(64 * 1024)

                    for (i in 0 until frameCount) {
                        val timeUs = (i.toLong() * effectiveDurationMs * 1000L) / frameCount
                        val bitmap = try {
                            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                        } catch (_: Throwable) {
                            null
                        }
                        if (bitmap == null) {
                            // Keep the timing right: repeat the previous frame rather than skipping
                            frames.lastOrNull()?.let { frames.add(it) }
                            continue
                        }
                        frames.add(compressFrame(bitmap, jpeg))
                    }

                    // Some phones answer every "give me the frame at this time" request with the
                    // nearest key frame, which turns the cover into a few still pictures.
                    // If that happened, read the frames one after another instead.
                    val distinct = frames.map { it.contentHashCode() }.toSet().size
                    var loopMs = effectiveDurationMs
                    var finalFrames: List<ByteArray> = frames
                    if (Build.VERSION.SDK_INT >= 28 && frames.size >= 8 && distinct < frames.size / 4) {
                        Log.e(
                            "MotionCoverSampler",
                            "Only $distinct distinct frames out of ${frames.size}, reading frames in order instead"
                        )
                        val sequential = readFramesInOrder(retriever, fullDurationMs, effectiveDurationMs, jpeg)
                        if (sequential != null && sequential.first.size > distinct) {
                            finalFrames = sequential.first
                            loopMs = sequential.second
                        }
                    }

                    // Error level so it can't be hidden by an "Error only" logcat filter
                    Log.e(
                        "MotionCoverSampler",
                        "open: captured ${frames.size}/$frameCount " +
                                "distinct=$distinct fullDuration=${fullDurationMs}ms effectiveDuration=${effectiveDurationMs}ms " +
                                "file=${file.name}"
                    )

                    if (finalFrames.isEmpty()) null
                    else MotionCoverSampler(finalFrames, loopMs)
                } catch (t: Throwable) {
                    Log.e("MotionCoverSampler", "open failed for ${file.name}", t)
                    null
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }
    }
}
